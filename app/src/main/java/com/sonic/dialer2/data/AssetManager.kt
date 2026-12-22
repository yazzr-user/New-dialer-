package com.sonic.dialer2.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

@Serializable
enum class AssetKind {
    FONT,
    IMAGE,
    ICON
}

@Serializable
data class ImportedAsset(
    val id: String,
    val kind: AssetKind,
    val displayName: String,
    val fileName: String,
    val sha256: String,
    val sizeBytes: Long,
    val category: String = "Imported",
    val favorite: Boolean = false,
    val addedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Safe app-private asset store for imported fonts (.ttf/.otf), images, and icons.
 * Deduplicates by SHA-256, validates headers/sizes, caches Compose FontFamily instances,
 * and never modifies original gallery or system files.
 */
class AssetManager(private val context: Context) {

    private val rootDir = File(context.filesDir, "assets").apply { mkdirs() }
    private val fontsDir = File(context.filesDir, "fonts").apply { mkdirs() }
    private val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
    private val iconsDir = File(context.filesDir, "icons").apply { mkdirs() }
    private val indexFile = File(rootDir, "asset_index.json")

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    private val fontCache = mutableMapOf<String, FontFamily>()

    private val _assets = MutableStateFlow(loadIndex())
    val assets: StateFlow<List<ImportedAsset>> = _assets.asStateFlow()

    fun totalStorageBytes(): Long = _assets.value.sumOf { it.sizeBytes }

    fun fonts(): List<ImportedAsset> = _assets.value.filter { it.kind == AssetKind.FONT }
    fun images(): List<ImportedAsset> = _assets.value.filter { it.kind == AssetKind.IMAGE }
    fun icons(): List<ImportedAsset> = _assets.value.filter { it.kind == AssetKind.ICON }

    fun resolveFile(asset: ImportedAsset): File {
        val dir = when (asset.kind) {
            AssetKind.FONT -> fontsDir
            AssetKind.IMAGE -> imagesDir
            AssetKind.ICON -> iconsDir
        }
        return File(dir, asset.fileName)
    }

    fun resolveImageUri(assetId: String): String? {
        val asset = _assets.value.firstOrNull { it.id == assetId } ?: return null
        val file = resolveFile(asset)
        return if (file.exists()) Uri.fromFile(file).toString() else null
    }

    fun resolveFontFamily(fontFamilyId: String): FontFamily {
        return when (fontFamilyId) {
            "system", "" -> FontFamily.Default
            "sans" -> FontFamily.SansSerif
            "serif" -> FontFamily.Serif
            "mono" -> FontFamily.Monospace
            else -> fontCache.getOrPut(fontFamilyId) {
                val asset = _assets.value.firstOrNull { it.id == fontFamilyId && it.kind == AssetKind.FONT }
                val file = asset?.let { resolveFile(it) }
                if (file != null && file.exists()) {
                    runCatching { FontFamily(Typeface.createFromFile(file)) }
                        .getOrDefault(FontFamily.Default)
                } else {
                    FontFamily.Default
                }
            }
        }
    }

    fun importFont(uri: Uri): Result<ImportedAsset> = runCatching {
        val bytes = readCappedBytes(uri, MAX_FONT_BYTES)
        require(isValidFontBytes(bytes)) { "Unsupported or corrupted font file. Use a valid TTF or OTF font." }
        val displayName = queryDisplayName(uri) ?: "Custom Font"
        val ext = if (displayName.endsWith(".otf", true) || isOtfHeader(bytes)) "otf" else "ttf"
        storeAssetBytes(AssetKind.FONT, displayName, ext, bytes, category = "Imported Fonts")
    }

    fun importImage(uri: Uri): Result<ImportedAsset> = runCatching {
        val bytes = readCappedBytes(uri, MAX_IMAGE_BYTES)
        require(isValidImageBytes(bytes)) { "Unsupported image format. Use JPG, PNG, WebP, or GIF." }
        val displayName = queryDisplayName(uri) ?: "Custom Image"
        val ext = guessImageExt(bytes)
        storeAssetBytes(AssetKind.IMAGE, displayName, ext, bytes, category = "Imported Images")
    }

    fun importIcon(uri: Uri): Result<ImportedAsset> = runCatching {
        val bytes = readCappedBytes(uri, MAX_ICON_BYTES)
        require(isValidImageBytes(bytes)) { "Unsupported icon format. Use PNG, WebP, or JPG." }
        val displayName = queryDisplayName(uri) ?: "Custom Icon"
        val ext = guessImageExt(bytes)
        storeAssetBytes(AssetKind.ICON, displayName, ext, bytes, category = "Imported Icons")
    }

    fun importRawAsset(kind: AssetKind, displayName: String, ext: String, bytes: ByteArray): Result<ImportedAsset> = runCatching {
        val cap = when (kind) {
            AssetKind.FONT -> MAX_FONT_BYTES
            AssetKind.IMAGE -> MAX_IMAGE_BYTES
            AssetKind.ICON -> MAX_ICON_BYTES
        }
        require(bytes.size <= cap) { "Asset exceeds allowed size limit." }
        if (kind == AssetKind.FONT) require(isValidFontBytes(bytes)) { "Invalid font header in package." }
        if (kind == AssetKind.IMAGE || kind == AssetKind.ICON) require(isValidImageBytes(bytes)) { "Invalid image header in package." }
        storeAssetBytes(kind, displayName, ext, bytes)
    }

    private fun storeAssetBytes(
        kind: AssetKind,
        displayName: String,
        ext: String,
        bytes: ByteArray,
        category: String = "Imported"
    ): ImportedAsset {
        val sha = sha256Hex(bytes)
        _assets.value.firstOrNull { it.sha256 == sha && it.kind == kind }?.let { existing ->
            if (resolveFile(existing).exists()) return existing
        }
        val safeExt = ext.filter { it.isLetterOrDigit() }.lowercase().ifBlank { "bin" }
        val id = "${kind.name.lowercase()}_${sha.take(12)}"
        val fileName = "$id.$safeExt"
        val dir = when (kind) {
            AssetKind.FONT -> fontsDir
            AssetKind.IMAGE -> imagesDir
            AssetKind.ICON -> iconsDir
        }
        File(dir, fileName).writeBytes(bytes)
        fontCache.remove(id)

        val cleanName = displayName.substringAfterLast('/').substringAfterLast('\\').take(60)
        val entry = ImportedAsset(
            id = id,
            kind = kind,
            displayName = cleanName,
            fileName = fileName,
            sha256 = sha,
            sizeBytes = bytes.size.toLong(),
            category = category
        )
        val next = listOf(entry) + _assets.value.filterNot { it.id == id }
        saveIndex(next)
        return entry
    }

    fun toggleFavorite(id: String) {
        saveIndex(_assets.value.map { if (it.id == id) it.copy(favorite = !it.favorite) else it })
    }

    fun removeAsset(id: String) {
        val target = _assets.value.firstOrNull { it.id == id } ?: return
        runCatching { resolveFile(target).delete() }
        fontCache.remove(id)
        saveIndex(_assets.value.filterNot { it.id == id })
    }

    fun clearUnused(usedRefs: Set<String>) {
        val keep = mutableListOf<ImportedAsset>()
        _assets.value.forEach { asset ->
            val fileUri = Uri.fromFile(resolveFile(asset)).toString()
            if (usedRefs.contains(asset.id) || usedRefs.contains(fileUri) || usedRefs.contains(asset.fileName)) {
                keep.add(asset)
            } else {
                runCatching { resolveFile(asset).delete() }
                fontCache.remove(asset.id)
            }
        }
        saveIndex(keep)
    }

    private fun readCappedBytes(uri: Uri, maxBytes: Long): ByteArray {
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                total += read
                require(total <= maxBytes) { "File is too large (limit ${maxBytes / (1024 * 1024)} MB)." }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        } ?: error("Unable to open selected file.")
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun loadIndex(): List<ImportedAsset> = runCatching {
        if (!indexFile.exists()) return emptyList()
        json.decodeFromString<List<ImportedAsset>>(indexFile.readText())
            .filter { resolveFile(it).exists() }
    }.getOrDefault(emptyList())

    private fun saveIndex(list: List<ImportedAsset>) {
        _assets.value = list
        runCatching { indexFile.writeText(json.encodeToString(list)) }
    }

    companion object {
        const val MAX_FONT_BYTES = 10L * 1024L * 1024L
        const val MAX_IMAGE_BYTES = 15L * 1024L * 1024L
        const val MAX_ICON_BYTES = 4L * 1024L * 1024L

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun isOtfHeader(bytes: ByteArray): Boolean {
            return bytes.size >= 4 &&
                bytes[0] == 'O'.code.toByte() &&
                bytes[1] == 'T'.code.toByte() &&
                bytes[2] == 'T'.code.toByte() &&
                bytes[3] == 'O'.code.toByte()
        }

        fun isValidFontBytes(bytes: ByteArray): Boolean {
            if (bytes.size < 16) return false
            val ttf = bytes[0] == 0.toByte() && bytes[1] == 1.toByte() && bytes[2] == 0.toByte() && bytes[3] == 0.toByte()
            val appleTrue = bytes[0] == 't'.code.toByte() && bytes[1] == 'r'.code.toByte() &&
                bytes[2] == 'u'.code.toByte() && bytes[3] == 'e'.code.toByte()
            val ttc = bytes[0] == 't'.code.toByte() && bytes[1] == 't'.code.toByte() &&
                bytes[2] == 'c'.code.toByte() && bytes[3] == 'f'.code.toByte()
            return ttf || appleTrue || ttc || isOtfHeader(bytes)
        }

        fun isValidImageBytes(bytes: ByteArray): Boolean {
            if (bytes.size < 12) return false
            val jpg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
            val png = bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() &&
                bytes[2] == 'N'.code.toByte() && bytes[3] == 'G'.code.toByte()
            val gif = bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 'F'.code.toByte()
            val webp = bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
                bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
            return jpg || png || gif || webp
        }

        fun guessImageExt(bytes: ByteArray): String = when {
            bytes.size >= 4 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() -> "png"
            bytes.size >= 3 && bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() -> "gif"
            bytes.size >= 12 && bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() -> "webp"
            else -> "jpg"
        }
    }
}
