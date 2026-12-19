package io.github.circleratio.daynight

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class ManifestTest {
    @Test
    fun noPermissions() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("uses-permission"))
    }
}
