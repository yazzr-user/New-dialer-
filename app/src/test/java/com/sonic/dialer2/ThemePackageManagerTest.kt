package com.sonic.dialer2

import com.sonic.dialer2.data.DefaultLayouts
import com.sonic.dialer2.data.ThemePackageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ThemePackageManagerTest {

    private fun makeZip(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            entries.forEach { (name, data) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun `round trip theme ZIP build and validate succeeds`() {
        val original = DefaultLayouts.createDefault().copy(presetName = "Oceanic Test")
        val bytes = ThemePackageManager.buildThemeZipBytes(original, assetManager = null, author = "Tester")
        val parsed = ThemePackageManager.parseAndValidateThemeZip(bytes)
        assertEquals("Oceanic Test", parsed.manifest.name)
        assertEquals("Tester", parsed.manifest.author)
        assertEquals(4, parsed.config.screens.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects zip slip traversal paths`() {
        val badZip = makeZip(
            mapOf(
                "../evil.txt" to "boom".toByteArray(),
                "manifest.json" to "{}".toByteArray(),
                "theme.json" to "{}".toByteArray()
            )
        )
        ThemePackageManager.parseAndValidateThemeZip(badZip)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects executable script entries`() {
        val badZip = makeZip(
            mapOf(
                "scripts/run.sh" to "echo hi".toByteArray(),
                "manifest.json" to "{}".toByteArray(),
                "theme.json" to "{}".toByteArray()
            )
        )
        ThemePackageManager.parseAndValidateThemeZip(badZip)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects archive missing manifest`() {
        val badZip = makeZip(mapOf("theme.json" to "{}".toByteArray()))
        ThemePackageManager.parseAndValidateThemeZip(badZip)
    }

    @Test
    fun `built in theme export preserves valid structure`() {
        val cfg = DefaultLayouts.createDefault()
        val zip = ThemePackageManager.buildThemeZipBytes(cfg, null)
        assertTrue(zip.size > 100)
        val parsed = ThemePackageManager.parseAndValidateThemeZip(zip)
        assertEquals(cfg.themeId, parsed.config.themeId)
    }
}
