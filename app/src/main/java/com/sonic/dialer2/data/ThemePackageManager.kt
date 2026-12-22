package com.sonic.dialer2.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class ThemePackageManifest(
    val formatVersion: Int = 1,
    val themeId: String,
    val name: String,
    val author: String = "User",
    val description: String = "",
    val minDialerVersion: Int = 2,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val includedAssets: List<String> = emptyList()
)

@Serializable
data class SavedThemeItem(
    val id: String,
    val name: String,
    val category: String = "Complete",
    val isBuiltIn: Boolean = false,
    val config: DialerLayoutConfig
)

/**
 * Offline ZIP-based theme package importer/exporter & local Theme Library.
 * Strictly validates ZIP entries against zip-slip path traversal, forbidden scripts,
 * corrupted archives, excessive uncompressed sizes, and schema mismatches.
 */
class ThemePackageManager(
    private val context: Context,
    private val assetManager: AssetManager
) {
    private val themesDir = File(context.filesDir, "themes").apply { mkdirs() }
    private val libraryFile = File(themesDir, "theme_library.json")
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    private val _library = MutableStateFlow(loadLibrary())
    val library: StateFlow<List<SavedThemeItem>> = _library.asStateFlow()

    fun saveTheme(name: String, config: DialerLayoutConfig, category: String = "Complete"): SavedThemeItem {
        val cleanName = name.trim().ifBlank { "Custom Theme" }.take(40)
        val id = "user_${System.currentTimeMillis()}"
        val item = SavedThemeItem(
            id = id,
            name = cleanName,
            category = category,
            isBuiltIn = false,
            config = config.copy(themeId = id, presetName = cleanName)
        )
        persistUserThemes(listOf(item) + userThemes())
        return item
    }

    fun renameTheme(id: String, newName: String) {
        val clean = newName.trim().ifBlank { return }.take(40)
        val updated = userThemes().map {
            if (it.id == id) it.copy(name = clean, config = it.config.copy(presetName = clean)) else it
        }
        persistUserThemes(updated)
    }

    fun duplicateTheme(id: String): SavedThemeItem? {
        val src = _library.value.firstOrNull { it.id == id } ?: return null
        return saveTheme("${src.name} Copy", src.config, src.category)
    }

    fun deleteTheme(id: String) {
        persistUserThemes(userThemes().filterNot { it.id == id })
    }

    fun exportThemeZip(targetUri: Uri, config: DialerLayoutConfig, author: String = "User"): Result<Long> = runCatching {
        val zipBytes = buildThemeZipBytes(config, assetManager, author)
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            out.write(zipBytes)
        } ?: error("Could not open destination for export.")
        zipBytes.size.toLong()
    }

    fun importThemeZip(sourceUri: Uri): Result<SavedThemeItem> = runCatching {
        val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: error("Could not open theme archive.")
        val parsed = parseAndValidateThemeZip(bytes)
        // Re-import bundled fonts/images/icons safely
        parsed.assets.forEach { (entryPath, data) ->
            val fileName = entryPath.substringAfterLast('/')
            val ext = fileName.substringAfterLast('.', "bin")
            val kind = when {
                entryPath.startsWith("fonts/") -> AssetKind.FONT
                entryPath.startsWith("icons/") -> AssetKind.ICON
                else -> AssetKind.IMAGE
            }
            assetManager.importRawAsset(kind, fileName, ext, data)
        }
        saveTheme(parsed.manifest.name, parsed.config)
    }

    private fun userThemes(): List<SavedThemeItem> = _library.value.filterNot { it.isBuiltIn }

    private fun loadLibrary(): List<SavedThemeItem> {
        val builtIns = BuiltInThemes.all()
        val users = runCatching {
            if (!libraryFile.exists()) emptyList()
            else json.decodeFromString<List<SavedThemeItem>>(libraryFile.readText())
        }.getOrDefault(emptyList())
        return builtIns + users
    }

    private fun persistUserThemes(users: List<SavedThemeItem>) {
        val merged = BuiltInThemes.all() + users
        _library.value = merged
        runCatching { libraryFile.writeText(json.encodeToString(users)) }
    }

    data class ValidatedThemePackage(
        val manifest: ThemePackageManifest,
        val config: DialerLayoutConfig,
        val assets: Map<String, ByteArray>
    )

    companion object {
        const val MAX_ZIP_ENTRIES = 100
        const val MAX_UNCOMPRESSED_BYTES = 40L * 1024L * 1024L
        const val MAX_SINGLE_ENTRY_BYTES = 15L * 1024L * 1024L
        private val BLOCKED_EXTENSIONS = setOf("sh", "dex", "apk", "jar", "js", "py", "exe", "so", "bat", "cmd")
        private val jsonCodec = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

        fun buildThemeZipBytes(
            config: DialerLayoutConfig,
            assetManager: AssetManager?,
            author: String = "User"
        ): ByteArray {
            val out = ByteArrayOutputStream()
            val includedAssets = mutableListOf<String>()

            ZipOutputStream(out).use { zos ->
                // Collect referenced assets from app-private storage if available
                val assetRefs = assetManager?.assets?.value.orEmpty()
                val rawConfigStr = jsonCodec.encodeToString(config)
                val referenced = assetRefs.filter { rawConfigStr.contains(it.id) || rawConfigStr.contains(it.fileName) }

                referenced.forEach { asset ->
                    val file = assetManager?.resolveFile(asset) ?: return@forEach
                    if (!file.exists()) return@forEach
                    val folder = when (asset.kind) {
                        AssetKind.FONT -> "fonts"
                        AssetKind.IMAGE -> "images"
                        AssetKind.ICON -> "icons"
                    }
                    val entryName = "$folder/${asset.fileName}"
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(file.readBytes())
                    zos.closeEntry()
                    includedAssets.add(entryName)
                }

                val manifest = ThemePackageManifest(
                    themeId = config.themeId,
                    name = config.presetName,
                    author = author,
                    includedAssets = includedAssets
                )
                zos.putNextEntry(ZipEntry("manifest.json"))
                zos.write(jsonCodec.encodeToString(manifest).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("theme.json"))
                zos.write(rawConfigStr.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            return out.toByteArray()
        }

        /**
         * Pure JVM-testable ZIP theme validator with strict zip-slip and script rejection.
         */
        fun parseAndValidateThemeZip(zipBytes: ByteArray): ValidatedThemePackage {
            require(zipBytes.isNotEmpty() && zipBytes.size <= MAX_UNCOMPRESSED_BYTES) {
                "Theme ZIP is empty or exceeds maximum allowed size."
            }
            var totalBytes = 0L
            var entryCount = 0
            var manifestText: String? = null
            var themeText: String? = null
            val assets = mutableMapOf<String, ByteArray>()

            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    require(entryCount <= MAX_ZIP_ENTRIES) { "Theme ZIP has too many entries." }

                    val name = entry.name.replace('\\', '/')
                    // Reject absolute paths & directory traversal (Zip Slip protection)
                    require(!name.startsWith("/") && !name.contains("..") && !name.contains(":")) {
                        "Unsafe path rejected inside theme archive: $name"
                    }
                    if (entry.isDirectory) continue

                    val ext = name.substringAfterLast('.', "").lowercase()
                    require(ext !in BLOCKED_EXTENSIONS) {
                        "Disallowed executable/script file rejected inside theme archive: $name"
                    }

                    val bufOut = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var entryLen = 0L
                    while (true) {
                        val read = zis.read(chunk)
                        if (read <= 0) break
                        entryLen += read
                        totalBytes += read
                        require(entryLen <= MAX_SINGLE_ENTRY_BYTES) { "Entry too large: $name" }
                        require(totalBytes <= MAX_UNCOMPRESSED_BYTES) { "Theme package expands beyond 40 MB limit." }
                        bufOut.write(chunk, 0, read)
                    }
                    val data = bufOut.toByteArray()
                    when (name) {
                        "manifest.json" -> manifestText = data.toString(Charsets.UTF_8)
                        "theme.json" -> themeText = data.toString(Charsets.UTF_8)
                        else -> if (name.startsWith("fonts/") || name.startsWith("images/") || name.startsWith("icons/")) {
                            assets[name] = data
                        }
                    }
                    zis.closeEntry()
                }
            }

            require(!manifestText.isNullOrBlank()) { "Theme package is missing manifest.json." }
            require(!themeText.isNullOrBlank()) { "Theme package is missing theme.json." }

            val manifest = jsonCodec.decodeFromString<ThemePackageManifest>(manifestText!!)
            require(manifest.formatVersion == 1) { "Unsupported theme format version: ${manifest.formatVersion}" }

            val config = jsonCodec.decodeFromString<DialerLayoutConfig>(themeText!!)
            require(config.screens.isNotEmpty()) { "Theme package contains no screen layouts." }

            return ValidatedThemePackage(manifest, config, assets)
        }
    }
}

object BuiltInThemes {
    fun all(): List<SavedThemeItem> {
        val obsidian = DefaultLayouts.createDefault()
        val sapphire = obsidian.copy(
            themeId = "theme_sapphire_glass",
            presetName = "Sapphire Glass",
            palette = obsidian.palette.copy(accentHex = "#38BDF8", surfaceHex = "#0B1F3A", backgroundHex = "#020B18"),
            screens = obsidian.screens.mapValues { (_, s) ->
                s.copy(
                    wallpaperUri = "res://mist_glass",
                    scrimAlpha = 0.42f,
                    background = s.background.copy(
                        kind = BackgroundKind.GRADIENT,
                        gradientStops = listOf("#031329", "#08305E", "#020B18"),
                        imageUri = "res://mist_glass"
                    )
                )
            }
        )
        val champagne = obsidian.copy(
            themeId = "theme_champagne_light",
            presetName = "Champagne Light",
            darkTheme = false,
            palette = obsidian.palette.copy(
                accentHex = "#0F62C5",
                surfaceHex = "#FFFFFF",
                backgroundHex = "#EEF2F7",
                textPrimaryHex = "#0F172A",
                textSecondaryHex = "#475569"
            ),
            screens = obsidian.screens.mapValues { (_, s) ->
                s.copy(
                    scrimAlpha = 0.65f,
                    background = s.background.copy(kind = BackgroundKind.GRADIENT, gradientStops = listOf("#F8FAFC", "#E2E8F0", "#CBD5E1")),
                    elements = s.elements.map { el ->
                        val isCallAction = el.id in setOf("call_btn", "accept_btn", "decline_btn", "end_btn")
                        el.copy(
                            textHex = if (isCallAction) "#FFFFFF" else "#0F172A",
                            backgroundHex = when {
                                isCallAction -> el.backgroundHex
                                el.surfaceMode == SurfaceMode.SOLID -> el.backgroundHex
                                else -> "#CCFFFFFF"
                            }
                        )
                    }
                )
            }
        )
        val emerald = obsidian.copy(
            themeId = "theme_emerald_minimal",
            presetName = "Emerald Minimal",
            palette = obsidian.palette.copy(accentHex = "#10B981", acceptHex = "#059669", backgroundHex = "#030A07"),
            screens = obsidian.screens.mapValues { (_, s) ->
                s.copy(
                    background = s.background.copy(kind = BackgroundKind.GRADIENT, gradientStops = listOf("#03160F", "#062C1E", "#020805")),
                    elements = s.elements.map { el ->
                        if (el.kind == ElementKind.DIAL_KEY) {
                            el.copy(shape = ShapeKind.ROUNDED, cornerRadius = 22f, animation = el.animation.copy(presetId = "breathing", repeatCount = -1, durationSec = 2.6f))
                        } else el
                    }
                )
            }
        )
        val neon = obsidian.copy(
            themeId = "theme_neon_pulse",
            presetName = "Neon Pulse",
            palette = obsidian.palette.copy(accentHex = "#A855F7", backgroundHex = "#070311"),
            screens = obsidian.screens.mapValues { (_, s) ->
                s.copy(
                    background = s.background.copy(kind = BackgroundKind.GRADIENT, gradientStops = listOf("#120526", "#1D093B", "#05020C")),
                    elements = s.elements.map { el ->
                        when {
                            el.id == "caller_photo" || el.id == "call_btn" -> el.copy(
                                borderColorHex = "#C084FC",
                                borderWidthDp = 1.5f,
                                animation = el.animation.copy(presetId = "neon", repeatCount = -1, durationSec = 1.8f)
                            )
                            el.kind == ElementKind.NAME -> el.copy(animation = el.animation.copy(presetId = "rise_spin", durationSec = 0.85f))
                            else -> el
                        }
                    }
                )
            }
        )
        return listOf(
            SavedThemeItem(obsidian.themeId, obsidian.presetName, "Complete", true, obsidian),
            SavedThemeItem(sapphire.themeId, sapphire.presetName, "Complete", true, sapphire),
            SavedThemeItem(champagne.themeId, champagne.presetName, "Complete", true, champagne),
            SavedThemeItem(emerald.themeId, emerald.presetName, "Dialpad", true, emerald),
            SavedThemeItem(neon.themeId, neon.presetName, "Call Screen", true, neon)
        )
    }
}
