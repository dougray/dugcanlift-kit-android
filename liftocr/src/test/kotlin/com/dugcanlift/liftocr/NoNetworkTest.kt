package com.dugcanlift.liftocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Reading a photo makes no request and needs no permission: no network code and no `http`
 * literal anywhere under `src/main`, and a manifest that declares no `<uses-permission>`.
 */
class NoNetworkTest {
    companion object {
        fun stripComments(code: String): String =
            code.replace(Regex("//[^\n]*"), "").replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "")

        val network = listOf(
            "HttpURLConnection", "HttpsURLConnection", "URLConnection", "openConnection", "OkHttp", "okhttp",
            "java.net.URL", "URL(", "java.net.Socket", "Socket(", "\"http", "DownloadManager", "WebView"
        )

        fun offences(name: String, code: String): List<String> {
            val bare = stripComments(code)
            return network.filter { bare.contains(it) }.map { "$name: $it" } +
                (if (Regex("""\bURL\s+\(""").containsMatchIn(bare)) listOf("$name: URL (") else emptyList())
        }
    }

    @Test fun theCheckSeesWhatItLooksFor() {
        assertEquals(listOf("A.kt: openConnection"), offences("A.kt", "val c = u.openConnection()"))
        assertEquals(emptyList<String>(), offences("A.kt", "// u.openConnection()\nval x = 1"))
        assertEquals(listOf("A.kt: URL("), offences("A.kt", "val u = URL(s)"))
        assertEquals(listOf("A.kt: \"http"), offences("A.kt", "val u = \"https://example.invalid\""))
        assertEquals(listOf("A.kt: URL ("), offences("A.kt", "val u = URL (s)"))
    }

    @Test fun noSourceReachesTheNetwork() {
        val files = File("src/main/kotlin").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("found no sources", files.size >= 2)
        val found = files.flatMap { offences(it.name, it.readText()) }
        assertEquals(emptyList<String>(), found)
    }

    @Test fun theManifestAsksForNoPermission() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("uses-permission"))
    }
}
