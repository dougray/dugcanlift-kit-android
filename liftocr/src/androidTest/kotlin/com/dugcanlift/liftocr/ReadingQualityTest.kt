package com.dugcanlift.liftocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dugcanlift.kit.PhotoRecipeText
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Tesseract on a device, held to the quality bar every Android and web build shares: each of
 * dugcanlift-kit's three synthetic pictures (`ocr/fixtures/`, copied byte for byte into
 * `src/androidTest/assets/ocr/` and pinned by `ocr-files.sha256`) reads at a word accuracy of at
 * least 0.90 against `recipe.txt`. Run by CI's emulator job (`connectedDebugAndroidTest`).
 */
@RunWith(AndroidJUnit4::class)
class ReadingQualityTest {
    private val testContext: Context = InstrumentationRegistry.getInstrumentation().context
    private val appContext: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val reader = TesseractRecipeReader(appContext)

    @After fun close() = reader.close()

    private fun asset(name: String): ByteArray {
        // TODO(liftocr): drop once dugcanlift-kit's ocr/fixtures are copied in (shopping-aisles).
        assumeTrue("dugcanlift-kit's ocr/fixtures are not copied in yet",
            testContext.assets.list("ocr")?.contains(name) == true)
        return testContext.assets.open("ocr/$name").use { it.readBytes() }
    }
    private fun bitmap(name: String): Bitmap =
        BitmapFactory.decodeByteArray(asset(name), 0, asset(name).size, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })
    private val reference: String by lazy { String(asset("recipe.txt"), Charsets.UTF_8) }

    /** A file:// URI the content resolver opens, for the paths that take a URI. */
    private fun uriOf(name: String): Uri {
        val file = File(appContext.cacheDir, name)
        file.writeBytes(asset(name))
        return Uri.fromFile(file)
    }

    private fun read(name: String): String = runBlocking { PhotoRecipeText.join(listOf(reader.blocks(bitmap(name)))) }

    private fun assertReads(name: String, text: String, expected: String = reference) {
        val accuracy = PhotoRecipeText.wordAccuracy(expected, text)
        assertTrue("$name read at $accuracy:\n$text", accuracy >= 0.90)
    }

    @Test fun lightPictureReads() = assertReads("light.png", read("light.png"))

    @Test fun darkPictureReads() = assertReads("dark.png", read("dark.png"))

    @Test fun pagePictureReads() = assertReads("page.png", read("page.png"))

    @Test fun aRotatedPhotoReadsUpright() = assertReads("exif-6.jpg", runBlocking { reader.text(listOf(uriOf("exif-6.jpg"))) })

    @Test fun picturesJoinInTheOrderGiven() {
        val text = runBlocking { reader.text(listOf(uriOf("light.png"), uriOf("dark.png"))) }
        assertReads("light + dark", text, reference.trim() + "\n\n" + reference.trim())
    }

    /**
     * A long scrolling screenshot, 1170 × 6000, rendered here: read in strips (3000 px, 100 px
     * overlapping), the text still reads, and no line is doubled at a seam.
     */
    @Test fun aTallScreenshotIsReadInStrips() {
        // Prose, not a table: lines that all start "Step n:" form a column PSM_AUTO reads apart.
        val words = listOf("flour", "butter", "sugar", "eggs", "milk", "salt", "yeast", "honey", "lemon", "garlic")
        val verbs = listOf("Add", "Then fold in", "Slowly whisk", "Stir in", "Mix the", "Gently beat")
        val repeated = (1..60).map { n -> "${verbs[n % verbs.size]} ${n * 5} grams of ${words[n % words.size]} until smooth" }
        val tall = render(repeated, width = 1170, height = 6000, ink = Color.BLACK, paper = Color.WHITE, textSize = 40f)
        val text = runBlocking { PhotoRecipeText.join(listOf(reader.blocks(tall))) }
        assertReads("tall", text, repeated.joinToString("\n"))
    }

    /** Needs no fixture: white text on a dark card, as a TikTok caption is, rendered here. */
    @Test fun aRenderedDarkCaptionReads() {
        val lines = listOf("Garlic butter pasta", "Serves 4", "8 oz spaghetti", "3 tbsp butter",
            "4 cloves garlic, minced", "1 cup grated parmesan", "Boil the pasta until tender.",
            "Melt the butter and cook the garlic for two minutes.", "Toss everything together and serve.")
        val picture = render(lines, width = 1080, height = 1500, ink = Color.WHITE, paper = Color.rgb(24, 24, 28), textSize = 44f)
        val text = runBlocking { PhotoRecipeText.join(listOf(reader.blocks(picture))) }
        assertReads("rendered dark", text, lines.joinToString("\n"))
    }

    @Test fun aPictureWithNoTextReadsNothing() {
        val blank = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(120, 160, 90)) }
        assertEquals("", runBlocking { PhotoRecipeText.join(listOf(reader.blocks(blank))) })
    }

    private fun render(lines: List<String>, width: Int, height: Int, ink: Int, paper: Int, textSize: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(paper)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            this.textSize = textSize
            typeface = Typeface.SANS_SERIF
        }
        val step = textSize * 1.6f
        var y = 60f + textSize
        for (line in lines) {
            if (y > height - 20) break
            canvas.drawText(line, 48f, y, paint)
            y += step
        }
        return bitmap
    }
}
