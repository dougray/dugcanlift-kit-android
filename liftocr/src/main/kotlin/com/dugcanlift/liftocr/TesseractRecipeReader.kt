package com.dugcanlift.liftocr

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.dugcanlift.kit.PhotoPreparation
import com.dugcanlift.kit.PhotoRecipeText
import com.dugcanlift.kit.PreparedStrip
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/**
 * Reads the text in up to four pictures, on the device, with Tesseract (Tesseract4Android, LSTM
 * only, `eng` from `tessdata_fast` bundled in this library). The Android half of "Import from a
 * photo": the result goes into the caption editor's box exactly as a paste does.
 *
 * Nothing leaves the device and nothing is kept: each picture is decoded into memory, prepared
 * ([PhotoPreparation]), read strip by strip, and recycled; the language data is copied once from
 * this library's assets into `noBackupFilesDir`, where Tesseract can open it by path, and is never
 * backed up. No permission: the pictures arrive as Photo Picker content URIs.
 *
 * One reader reads one batch at a time (a second call waits). [close] frees Tesseract's memory.
 */
class TesseractRecipeReader(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val lock = Mutex()
    private var api: TessBaseAPI? = null

    /** The pictures' text, [PhotoRecipeText.join]ed in the order given; "" when none had any. */
    suspend fun text(uris: List<Uri>): String = withContext(Dispatchers.Default) {
        lock.withLock {
            val pictures = uris.take(PhotoRecipeText.MAX_PICTURES).map { uri ->
                coroutineContext.ensureActive()
                val bitmap = PhotoDecoding.decode(appContext, uri)
                try { blocksLocked(bitmap) } finally { bitmap.recycle() }
            }
            PhotoRecipeText.join(pictures)
        }
    }

    /** One picture's blocks of lines, prepared and read in strips. The bitmap is the caller's. */
    suspend fun blocks(bitmap: Bitmap): List<List<String>> = withContext(Dispatchers.Default) {
        lock.withLock { blocksLocked(bitmap) }
    }

    private suspend fun blocksLocked(bitmap: Bitmap): List<List<String>> {
        val w = bitmap.width
        val h = bitmap.height
        val argb = IntArray(w * h)
        bitmap.getPixels(argb, 0, w, 0, 0, w, h)
        val strips = PhotoPreparation.prepare(argb, w, h)
        val read = strips.map { strip ->
            coroutineContext.ensureActive()
            readStrip(strip)
        }
        return PhotoRecipeText.joinStrips(read)
    }

    private fun readStrip(strip: PreparedStrip): List<List<String>> {
        val tess = engine()
        val bytes = ByteArray(strip.gray.size) { strip.gray[it].toByte() }
        tess.setImage(bytes, strip.width, strip.height, 1, strip.width)
        tess.getUTF8Text() // runs the recognition the iterator walks
        val blocks = ArrayList<MutableList<String>>()
        val iterator = tess.resultIterator
        if (iterator != null) {
            try {
                iterator.begin()
                do {
                    if (blocks.isEmpty() || iterator.isAtBeginningOf(TessBaseAPI.PageIteratorLevel.RIL_BLOCK)) {
                        blocks += ArrayList<String>()
                    }
                    iterator.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)?.let { blocks.last() += it }
                } while (iterator.next(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE))
            } finally {
                iterator.delete()
            }
        }
        tess.clear()
        return blocks
    }

    private fun engine(): TessBaseAPI {
        api?.let { return it }
        val root = installLanguageData(appContext)
        val tess = TessBaseAPI()
        check(tess.init(root.absolutePath, LANGUAGE, TessBaseAPI.OEM_LSTM_ONLY)) { "Tesseract did not start" }
        tess.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
        api = tess
        return tess
    }

    override fun close() {
        api?.recycle()
        api = null
    }

    companion object {
        const val LANGUAGE = "eng"

        /** `tessdata_fast` 4.1.0 `eng.traineddata`: the dugcanlift-kit `ocr/` bytes. */
        const val ENG_SHA256 = "7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2"
        const val ENG_SIZE = 4_113_088L

        internal const val ASSET = "tessdata/eng.traineddata"

        /**
         * Copies the language data out of the assets once, into `noBackupFilesDir/liftocr/tessdata/`
         * (never backed up), and returns the folder Tesseract is given. Skipped when a copy of the
         * right size and hash is already there; a torn or stale copy is replaced.
         */
        fun installLanguageData(context: Context): File {
            val root = File(context.noBackupFilesDir, "liftocr")
            val target = File(root, "tessdata/$LANGUAGE.traineddata")
            if (target.length() == ENG_SIZE && sha256(target.inputStream()) == ENG_SHA256) return root
            target.parentFile?.mkdirs()
            val partial = File(target.parentFile, "$LANGUAGE.traineddata.partial")
            context.assets.open(ASSET).use { input -> partial.outputStream().use { input.copyTo(it) } }
            check(partial.length() == ENG_SIZE && sha256(partial.inputStream()) == ENG_SHA256) {
                "the bundled language data is not the pinned file"
            }
            check(partial.renameTo(target)) { "could not install the language data" }
            return root
        }

        internal fun sha256(input: InputStream): String = input.use { stream ->
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
