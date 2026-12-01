package com.dugcanlift.liftocr

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The bundled language data is `tessdata_fast` 4.1.0's `eng.traineddata`, the same bytes as
 * dugcanlift-kit's `ocr/eng.traineddata`, and the size and hash the reader checks its installed
 * copy against. Copy it from the kit; never replace it here alone.
 */
class SharedOcrFilesTest {
    private val asset = File("src/main/assets/${TesseractRecipeReader.ASSET}")

    @Test fun theLanguageDataIsThePinnedFile() {
        assertEquals(TesseractRecipeReader.ENG_SIZE, asset.length())
        assertEquals(TesseractRecipeReader.ENG_SHA256, TesseractRecipeReader.sha256(asset.inputStream()))
    }

    /** The instrumented tests' pictures are the kit's `ocr/fixtures/`, pinned by `ocr-files.sha256`. */
    @Test fun theTestPicturesAreTheKitsBytes() {
        val dir = File("src/androidTest/assets/ocr")
        val lines = File(dir, "ocr-files.sha256").readLines()
            .mapNotNull { Regex("""^([0-9a-f]{64}) {2}fixtures/(.+)$""").find(it)?.destructured }
            .associate { (sum, name) -> name to sum }
        val copies = dir.listFiles()!!.map { it.name }.filter { it != "ocr-files.sha256" }.sorted()
        assertEquals("copy every file in dugcanlift-kit/ocr/fixtures/, and only those", lines.keys.sorted(), copies)
        for (name in copies) {
            assertEquals("$name: copy it and ocr-files.sha256 from the kit together",
                lines[name], TesseractRecipeReader.sha256(File(dir, name).inputStream()))
        }
    }

    @Test fun decodingIsSampledDownToTwiceTheCap() {
        assertEquals(6000, PhotoDecoding.MAX_DECODED_SIDE_PX)
        assertEquals(1, PhotoDecoding.sampleSize(4032, 3024))
        assertEquals(1, PhotoDecoding.sampleSize(1170, 6000))
        assertEquals(2, PhotoDecoding.sampleSize(8064, 6048))
        assertEquals(4, PhotoDecoding.sampleSize(12100, 100))
    }
}
