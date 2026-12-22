package com.sonic.dialer2.ui.editor

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.project.ApkInspectionReport
import com.sonic.dialer2.project.ProjectWorkspaceManager

@Composable
fun ProjectUpdatePanel(
    projectWorkspace: ProjectWorkspaceManager,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var workspaceFiles by remember { mutableStateOf(projectWorkspace.listWorkspaceFiles()) }
    var apkReport by remember { mutableStateOf<ApkInspectionReport?>(null) }
    var pendingReplacePath by remember { mutableStateOf<String?>(null) }

    val installedSummary = remember { projectWorkspace.getInstalledVersionSummary() }

    fun queryDisplayName(uri: Uri, fallback: String): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull().orEmpty().ifBlank { fallback }
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            projectWorkspace.importProjectZip(uri)
                .onSuccess { count ->
                    workspaceFiles = projectWorkspace.listWorkspaceFiles()
                    onShowMessage("Imported $count workspace files safely.")
                }
                .onFailure { err ->
                    onShowMessage("ZIP import failed: ${err.message}")
                }
        }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            projectWorkspace.exportWorkspaceZip(uri)
                .onSuccess { count -> onShowMessage("Exported $count files to ZIP.") }
                .onFailure { err -> onShowMessage("Export failed: ${err.message}") }
        }
    }

    val replaceFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val rel = pendingReplacePath
        pendingReplacePath = null
        if (uri != null && rel != null) {
            projectWorkspace.replaceWorkspaceFile(rel, uri)
                .onSuccess {
                    workspaceFiles = projectWorkspace.listWorkspaceFiles()
                    onShowMessage("Replaced $rel")
                }
                .onFailure { err -> onShowMessage("Replace failed: ${err.message}") }
        }
    }

    val inspectApkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(uri, "update-candidate.apk")
            projectWorkspace.stageAndInspectApk(uri, name)
                .onSuccess { report ->
                    apkReport = report
                    onShowMessage(if (report.canUpdateInPlace) "APK verified for in-place update." else "Update check flagged an issue.")
                }
                .onFailure { err ->
                    apkReport = null
                    onShowMessage("APK check failed: ${err.message}")
                }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Project File & APK Update Manager", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(installedSummary, color = Color(0xFF93C5FD), fontSize = 11.sp)

        // Honest Platform Boundary Note
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1A170D))
                .border(1.dp, Color(0x66F59E0B), RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("In-Place Update Rules (Honest Android Limit)", color = Color(0xFFFCD34D), fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
            Text(
                "Android apps cannot rewrite their own compiled Kotlin DEX bytecode on-device. For code updates that install over this app without reinstalling, rebuild in GitHub Actions with the same persistent signing keystore and higher versionCode, then verify & install below.",
                color = Color(0xFFE5E7EB),
                fontSize = 10.5.sp
            )
        }

        // Candidate APK Inspector
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                inspectApkLauncher.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
            }) { Text("Inspect Candidate APK", fontSize = 11.sp) }
            if (apkReport != null) {
                OutlinedButton(onClick = {
                    projectWorkspace.clearStagedUpdates()
                    apkReport = null
                    onShowMessage("Cleared staged APK.")
                }) { Text("Clear", fontSize = 11.sp) }
            }
        }

        apkReport?.let { report ->
            val borderColor = if (report.canUpdateInPlace) Color(0xFF4ADE80) else Color(0xFFF87171)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0E1624))
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(report.fileName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Text("Package: ${report.packageName} (${if (report.packageMatches) "match" else "mismatch"})", color = Color.LightGray, fontSize = 10.5.sp)
                Text("Version: v${report.versionName} (${report.versionCode}) vs installed (${report.installedVersionCode})", color = Color.LightGray, fontSize = 10.5.sp)
                Text("Signer SHA-256: ${report.signerSha256.take(29)}… (${if (report.signerMatches) "match" else "mismatch"})", color = Color.LightGray, fontSize = 10.5.sp)
                Text(report.statusMessage, color = borderColor, fontSize = 11.sp, fontWeight = FontWeight.Medium)

                Button(
                    enabled = report.canUpdateInPlace,
                    onClick = {
                        projectWorkspace.buildInstallIntent(report.filePath)
                            .onSuccess { intent ->
                                runCatching { context.startActivity(intent) }
                                    .onFailure { err -> onShowMessage("Installer launch failed: ${err.message}") }
                            }
                            .onFailure { err -> onShowMessage("FileProvider error: ${err.message}") }
                    },
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(if (report.canUpdateInPlace) "Launch In-Place Update Installer" else "Blocked (Incompatible APK)", fontSize = 11.sp)
                }
            }
        }

        // SAF Project ZIP Workspace
        Text("Resource Project ZIP Workspace (${workspaceFiles.size} files)", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream")) }) {
                Text("Import ZIP", fontSize = 11.sp)
            }
            OutlinedButton(
                enabled = workspaceFiles.isNotEmpty(),
                onClick = { exportZipLauncher.launch("sonic-dialer2-workspace.zip") }
            ) {
                Text("Export ZIP", fontSize = 11.sp)
            }
        }

        if (workspaceFiles.isEmpty()) {
            Text("No project ZIP imported yet. Import a resource/theme ZIP via Storage Access Framework to browse or swap assets safely.", color = Color.Gray, fontSize = 11.sp)
        } else {
            workspaceFiles.take(30).forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0A111D))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.relativePath, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${entry.sizeBytes} bytes", color = Color.Gray, fontSize = 9.5.sp)
                    }
                    if (entry.isEditableResource) {
                        OutlinedButton(onClick = {
                            pendingReplacePath = entry.relativePath
                            replaceFileLauncher.launch(arrayOf("*/*"))
                        }) {
                            Text("Replace", fontSize = 10.sp)
                        }
                    }
                }
            }
            if (workspaceFiles.size > 30) {
                Text("Showing first 30 of ${workspaceFiles.size} files.", color = Color.Gray, fontSize = 10.sp)
            }
        }
    }
}
