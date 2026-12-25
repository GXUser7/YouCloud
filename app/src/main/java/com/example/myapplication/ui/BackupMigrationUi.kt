package com.example.myapplication.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.AppBackupManager
import com.example.myapplication.i18n.english
import com.example.myapplication.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private sealed interface BackupUiState {
    data object Idle : BackupUiState
    data class Working(val exporting: Boolean, val progress: AppBackupManager.Progress) : BackupUiState
    data class ExportDone(val summary: AppBackupManager.Summary) : BackupUiState
    data class ImportDone(val summary: AppBackupManager.Summary) : BackupUiState
    data class Failed(val message: String) : BackupUiState
}

private fun formatBackupSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / 1_048_576.0
    val formatted = if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f", mb / 1024.0)
            .let { if (english()) it else it.replace('.', ',') } + tr(" ГБ")
    } else if (mb >= 1.0) {
        String.format(Locale.US, "%.1f", mb)
            .let { if (english()) it else it.replace('.', ',') } + tr(" МБ")
    } else {
        val kb = (bytes / 1024.0).coerceAtLeast(1.0)
        String.format(Locale.US, "%.0f", kb) + tr(" КБ")
    }
    return formatted
}

private fun restartAppProcess(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
    if (launch != null) {
        context.startActivity(launch)
    }
    (context as? Activity)?.finishAffinity()
    android.os.Process.killProcess(android.os.Process.myPid())
}

/**
 * Settings card for full Export / Import of all YouCloud data (settings, accounts/sessions,
 * downloaded tracks, covers, clips, playlists, saved albums, history, stats, custom track orders).
 * Designed for seamless migration when upgrading across separate package IDs (e.g. v8.6).
 */
@Composable
internal fun BackupMigrationCard() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var includeMedia by remember { mutableStateOf(true) }
    var estimatedBytes by remember { mutableStateOf<Long?>(null) }
    var state by remember { mutableStateOf<BackupUiState>(BackupUiState.Idle) }
    var pendingImportUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var restartPrompt by remember { mutableStateOf<AppBackupManager.Summary?>(null) }

    LaunchedEffect(includeMedia) {
        estimatedBytes = withContext(Dispatchers.IO) {
            runCatching { AppBackupManager.estimateBackupSizeBytes(context.filesDir, includeMedia) }.getOrNull()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            state = BackupUiState.Working(
                exporting = true,
                progress = AppBackupManager.Progress(tr("Подготовка резервной копии…"))
            )
            val result = runCatching {
                AppBackupManager.exportToUri(
                    context = context,
                    uri = uri,
                    includeMedia = includeMedia,
                    onProgress = { progress ->
                        state = BackupUiState.Working(exporting = true, progress = progress)
                    }
                )
            }
            state = result.fold(
                onSuccess = { BackupUiState.ExportDone(it) },
                onFailure = { BackupUiState.Failed(it.message ?: tr("Не удалось выполнить экспорт")) }
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
        }
    }

    val busy = state is BackupUiState.Working

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer)
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SyncAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Перенос данных"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = tr("Экспорт и импорт всей информации: треки, плейлисты, альбомы, история, статистика, настройки и входы в сервисы"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Включить скачанные файлы"),
                        style = MaterialTheme.typography.titleSmall
                    )
                    val sizeText = estimatedBytes?.takeIf { it > 0L }?.let(::formatBackupSize)
                    Text(
                        text = if (includeMedia) {
                            if (sizeText != null) {
                                tr("Аудио, клипы и обложки попадут в архив (~%s)", sizeText)
                            } else {
                                tr("Аудио, клипы и обложки попадут в архив")
                            }
                        } else {
                            tr("Только списки, плейлисты, история, настройки и аккаунты (лёгкий файл)")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = includeMedia,
                    enabled = !busy,
                    onCheckedChange = { includeMedia = it }
                )
            }

            when (val current = state) {
                is BackupUiState.Working -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = current.progress.phase,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        AppLinearProgress(
                            progress = current.progress.fraction,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                is BackupUiState.ExportDone -> {
                    val sizeStr = formatBackupSize(current.summary.totalBytes)
                    Text(
                        text = if (sizeStr.isNotEmpty()) {
                            tr("Экспорт готов: файлов %s (%s). Выберите этот файл в новом приложении через «Импорт».", current.summary.filesCount, sizeStr)
                        } else {
                            tr("Экспорт готов. Выберите этот файл в новом приложении через «Импорт».")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                is BackupUiState.ImportDone -> {
                    Text(
                        text = tr("Импорт завершён: восстановлено файлов %s. Перезапустите приложение, чтобы всё обновилось.", current.summary.filesCount),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                is BackupUiState.Failed -> {
                    Text(
                        text = current.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                BackupUiState.Idle -> Unit
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        exportLauncher.launch(AppBackupManager.suggestedFileName())
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = tr("Экспорт"),
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = tr("Импорт"),
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
        }
    }

    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text(tr("Импортировать данные?")) },
            text = {
                Text(
                    tr("Текущие настройки, плейлисты, история, скачанные треки и аккаунты в этом приложении будут заменены данными из выбранного архива. После импорта приложение перезапустится.")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingImportUri = null
                        scope.launch {
                            state = BackupUiState.Working(
                                exporting = false,
                                progress = AppBackupManager.Progress(tr("Читаю архив резервной копии…"))
                            )
                            val result = runCatching {
                                AppBackupManager.importFromUri(
                                    context = context,
                                    uri = uri,
                                    onProgress = { progress ->
                                        state = BackupUiState.Working(exporting = false, progress = progress)
                                    }
                                )
                            }
                            result.fold(
                                onSuccess = { summary ->
                                    state = BackupUiState.ImportDone(summary)
                                    restartPrompt = summary
                                },
                                onFailure = { error ->
                                    state = BackupUiState.Failed(error.message ?: tr("Не удалось выполнить импорт"))
                                }
                            )
                        }
                    }
                ) {
                    Text(tr("Импортировать"))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) {
                    Text(tr("Отмена"))
                }
            }
        )
    }

    restartPrompt?.let { summary ->
        AlertDialog(
            onDismissRequest = { restartPrompt = null },
            title = { Text(tr("Данные восстановлены")) },
            text = {
                Text(
                    tr("Восстановлено разделов настроек: %s, файлов: %s. Перезапустите YouCloud, чтобы применить все данные и аккаунты.", summary.prefsCount, summary.filesCount)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        restartPrompt = null
                        restartAppProcess(context)
                    }
                ) {
                    Text(tr("Перезапустить"))
                }
            },
            dismissButton = {
                TextButton(onClick = { restartPrompt = null }) {
                    Text(tr("Позже"))
                }
            }
        )
    }
}
