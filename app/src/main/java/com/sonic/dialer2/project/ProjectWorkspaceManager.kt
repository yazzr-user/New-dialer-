package com.sonic.dialer2.project

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class WorkspaceFileEntry(
    val relativePath: String,
    val sizeBytes: Long,
    val isEditableResource: Boolean
)

data class ApkInspectionReport(
    val fileName: String,
    val filePath: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val installedPackageName: String,
    val installedVersionCode: Long,
    val signerSha256: String,
    val installedSignerSha256: String,
    val packageMatches: Boolean,
    val signerMatches: Boolean,
    val versionIsUpgradeOrEqual: Boolean,
    val canUpdateInPlace: Boolean,
    val statusMessage: String
)

/**
 * Safely imports/browses/updates/exports resource project ZIP workspaces using SAF
 * and validates candidate update APKs (packageName, versionCode, signer SHA-256)
 * before handing off to Android's package installer via FileProvider.
 *
 * Honest platform boundary: Android apps cannot recompile or rewrite their own
 * signed Kotlin DEX bytecode at runtime. Source/DEX changes must be rebuilt via
 * Gradle/GitHub Actions using the same persistent signing keystore.
 */
class ProjectWorkspaceManager(private val context: Context) {

    private val workspaceDir = File(context.filesDir, "project_workspace").apply { mkdirs() }
    private val updatesDir = File(context.filesDir, "updates").apply { mkdirs() }
    private val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }

    fun listWorkspaceFiles(): List<WorkspaceFileEntry> {
        if (!workspaceDir.exists()) return emptyList()
        return workspaceDir.walkTopDown()
            .filter { it.isFile }
            .map { file ->
                val rel = file.relativeTo(workspaceDir).path.replace(File.separatorChar, '/')
                val ext = file.extension.lowercase()
                WorkspaceFileEntry(
                    relativePath = rel,
                    sizeBytes = file.length(),
                    isEditableResource = ext in EDITABLE_EXTENSIONS
                )
            }
            .sortedBy { it.relativePath.lowercase() }
            .toList()
    }

    /**
     * Extracts a SAF-selected ZIP archive into `filesDir/project_workspace`,
     * strictly preventing Zip Slip path traversal and limiting total uncompressed size.
     */
    fun importProjectZip(uri: Uri): Result<Int> = runCatching {
        val canonicalRoot = workspaceDir.canonicalPath + File.separator
        if (workspaceDir.exists()) {
            workspaceDir.deleteRecursively()
        }
        workspaceDir.mkdirs()

        var fileCount = 0
        var totalBytes = 0L
        val buffer = ByteArray(8192)

        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val candidate = File(workspaceDir, entry.name)
                        val canonicalTarget = candidate.canonicalPath
                        if (!canonicalTarget.startsWith(canonicalRoot)) {
                            throw SecurityException("Blocked unsafe ZIP path: ${entry.name}")
                        }
                        if (fileCount >= MAX_ZIP_ENTRIES) {
                            throw IllegalStateException("ZIP contains too many entries (limit $MAX_ZIP_ENTRIES).")
                        }
                        candidate.parentFile?.mkdirs()
                        FileOutputStream(candidate).use { out ->
                            while (true) {
                                val read = zis.read(buffer)
                                if (read <= 0) break
                                totalBytes += read
                                if (totalBytes > MAX_UNCOMPRESSED_BYTES) {
                                    throw IllegalStateException("ZIP exceeds 80 MB safety limit for 4 GB RAM devices.")
                                }
                                out.write(buffer, 0, read)
                            }
                        }
                        fileCount++
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: throw IllegalStateException("Unable to open selected ZIP archive.")

        fileCount
    }

    /**
     * Replaces a specific resource/text file inside the imported workspace safely.
     */
    fun replaceWorkspaceFile(relativePath: String, replacementUri: Uri): Result<String> = runCatching {
        val canonicalRoot = workspaceDir.canonicalPath + File.separator
        val target = File(workspaceDir, relativePath)
        if (!target.canonicalPath.startsWith(canonicalRoot)) {
            throw SecurityException("Invalid target path.")
        }
        target.parentFile?.mkdirs()
        context.contentResolver.openInputStream(replacementUri)?.use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Unable to read replacement file.")
        relativePath
    }

    /**
     * Exports the current workspace directory back to a SAF destination URI as a ZIP.
     */
    fun exportWorkspaceZip(destinationUri: Uri): Result<Int> = runCatching {
        val files = workspaceDir.walkTopDown().filter { it.isFile }.toList()
        var written = 0
        context.contentResolver.openOutputStream(destinationUri)?.use { raw ->
            ZipOutputStream(raw).use { zos ->
                files.forEach { file ->
                    val rel = file.relativeTo(workspaceDir).path.replace(File.separatorChar, '/')
                    zos.putNextEntry(ZipEntry(rel))
                    FileInputStream(file).use { fis -> fis.copyTo(zos) }
                    zos.closeEntry()
                    written++
                }
            }
        } ?: throw IllegalStateException("Unable to open export destination.")
        written
    }

    /**
     * Copies a candidate APK into `filesDir/updates/` and verifies packageName,
     * versionCode, and signer SHA-256 against the currently installed Dialer 2.0 build.
     */
    fun stageAndInspectApk(uri: Uri, displayName: String = "update-candidate.apk"): Result<ApkInspectionReport> = runCatching {
        val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "update-candidate.apk" }
        val stagedFile = File(updatesDir, safeName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(stagedFile).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Unable to read candidate APK.")

        val pm = context.packageManager
        val archiveInfo = getArchivePackageInfo(pm, stagedFile.absolutePath)
            ?: throw IllegalArgumentException("Selected file is not a valid Android APK.")
        val installedInfo = getInstalledPackageInfo(pm, context.packageName)

        val candidatePkg = archiveInfo.packageName.orEmpty()
        val candidateVersionName = archiveInfo.versionName.orEmpty().ifBlank { "?" }
        val candidateVersionCode = getLongVersionCodeCompat(archiveInfo)
        val installedVersionCode = getLongVersionCodeCompat(installedInfo)

        val candidateSha = extractSignerSha256(archiveInfo)
        val installedSha = extractSignerSha256(installedInfo)

        val packageMatches = candidatePkg == context.packageName
        val signerMatches = candidateSha.isNotBlank() && candidateSha.equals(installedSha, ignoreCase = true)
        val versionOk = candidateVersionCode >= installedVersionCode
        val canUpdate = packageMatches && signerMatches && versionOk

        val status = when {
            !packageMatches -> "Blocked: package mismatch ($candidatePkg != ${context.packageName}). Would install as a separate app."
            !signerMatches -> "Blocked: signing key SHA-256 differs. Android requires uninstall/reinstall unless both APKs use the same persistent keystore."
            !versionOk -> "Blocked: versionCode downgrade ($candidateVersionCode < $installedVersionCode). Android blocks downgrades."
            else -> "Verified: same package, same signing certificate, compatible versionCode. Ready to update in-place."
        }

        ApkInspectionReport(
            fileName = stagedFile.name,
            filePath = stagedFile.absolutePath,
            packageName = candidatePkg,
            versionName = candidateVersionName,
            versionCode = candidateVersionCode,
            installedPackageName = context.packageName,
            installedVersionCode = installedVersionCode,
            signerSha256 = candidateSha.ifBlank { "Unavailable" },
            installedSignerSha256 = installedSha.ifBlank { "Unavailable" },
            packageMatches = packageMatches,
            signerMatches = signerMatches,
            versionIsUpgradeOrEqual = versionOk,
            canUpdateInPlace = canUpdate,
            statusMessage = status
        )
    }

    fun buildInstallIntent(apkFilePath: String): Result<Intent> = runCatching {
        val file = File(apkFilePath)
        val canonicalUpdates = updatesDir.canonicalPath + File.separator
        if (!file.exists() || !file.canonicalPath.startsWith(canonicalUpdates)) {
            throw SecurityException("APK file not found inside staged updates directory.")
        }
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun clearStagedUpdates() {
        updatesDir.listFiles()?.forEach { it.delete() }
    }

    fun getInstalledVersionSummary(): String {
        val info = getInstalledPackageInfo(context.packageManager, context.packageName)
        val vName = info.versionName.orEmpty().ifBlank { "?" }
        val vCode = getLongVersionCodeCompat(info)
        val sha = extractSignerSha256(info)
        val shortSha = if (sha.length >= 16) "${sha.take(8)}…${sha.takeLast(8)}" else sha
        return "${context.packageName} · v$vName ($vCode) · Cert $shortSha"
    }

    private fun getArchivePackageInfo(pm: PackageManager, path: String): PackageInfo? {
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(flag.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(path, flag)
        }
    }

    private fun getInstalledPackageInfo(pm: PackageManager, pkg: String): PackageInfo {
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flag.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, flag)
        }
    }

    private fun getLongVersionCodeCompat(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    private fun extractSignerSha256(info: PackageInfo): String {
        val certBytes: ByteArray = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return ""
            val sigs = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            sigs?.firstOrNull()?.toByteArray() ?: return ""
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray() ?: return ""
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }

    companion object {
        private const val MAX_ZIP_ENTRIES = 2500
        private const val MAX_UNCOMPRESSED_BYTES = 80L * 1024L * 1024L
        private val EDITABLE_EXTENSIONS = setOf(
            "json", "xml", "txt", "md", "png", "jpg", "jpeg", "webp", "ttf", "otf", "wav", "ogg", "mp3"
        )
    }
}
