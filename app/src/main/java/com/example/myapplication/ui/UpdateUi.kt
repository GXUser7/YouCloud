package com.example.myapplication.ui

import com.example.myapplication.i18n.english
import com.example.myapplication.i18n.tr
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.BuildConfig
import com.example.myapplication.data.UpdateRepository
import com.example.myapplication.data.UpdateState
import com.example.myapplication.data.Version
import java.util.Locale

/** "12,4 МБ" — how big the download is, when the server said. */
private fun megabytes(bytes: Long): String =
    String.format(Locale.US, "%.1f", bytes / 1_048_576f).let { if (english()) it else it.replace('.', ',') } + tr(" МБ")

/**
 * The update row in settings: what is installed, what the last check found, and the one next
 * step — check, download, install or retry — as its button.
 */
@Composable
internal fun UpdateSettingsRow(updates: UpdateRepository) {
    val state by updates.state.collectAsState()
    val context = LocalContext.current
    val busy = state is UpdateState.Checking || state is UpdateState.Downloading

    Column(
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    imageVector = if (state is UpdateState.Failed) Icons.Default.ErrorOutline else Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = tr("Версия %s", BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = when (val s = state) {
                        UpdateState.Idle -> tr("Новые версии берутся из релизов на GitHub")
                        UpdateState.Checking -> tr("Проверяю…")
                        is UpdateState.UpToDate -> tr("Это самая свежая версия")
                        is UpdateState.Available -> tr("Доступна версия %s", s.release.version)
                        is UpdateState.Downloading -> tr("Скачиваю %s…", s.release.version)
                        is UpdateState.Ready -> tr("Версия %s готова к установке", s.release.version)
                        is UpdateState.Failed -> s.message
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state is UpdateState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = {
                    when (state) {
                        is UpdateState.Available -> updates.download()
                        is UpdateState.Ready -> updates.install(context)
                        else -> updates.check(manual = true)
                    }
                },
                enabled = !busy,
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    when (val s = state) {
                        is UpdateState.Available ->
                            if (s.release.sizeBytes > 0) tr("Скачать · %s", megabytes(s.release.sizeBytes)) else tr("Скачать")
                        is UpdateState.Ready -> tr("Установить")
                        is UpdateState.Failed -> tr("Повторить")
                        UpdateState.Checking, is UpdateState.Downloading -> "…"
                        else -> tr("Проверить")
                    }
                )
            }
        }
        val downloading = state as? UpdateState.Downloading
        if (downloading != null) {
            AppLinearProgress(
                progress = downloading.total.takeIf { it > 0 }?.let { downloading.downloaded.toFloat() / it },
                modifier = Modifier.fillMaxWidth()
            )
        }
        val activeRelease = when (val s = state) {
            is UpdateState.Available -> s.release
            is UpdateState.Downloading -> s.release
            is UpdateState.Ready -> s.release
            else -> null
        }
        if (activeRelease != null && Version.isSeparateInstallMigration(activeRelease.version, BuildConfig.VERSION_NAME)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        modifier = Modifier.padding(top = 2.dp).size(20.dp)
                    )
                    Text(
                        text = tr("Версия %s установится отдельным приложением. Чтобы перенести свою информацию, воспользуйтесь кнопками экспорта и импорта в настройках обоих приложений.", activeRelease.version),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        val notes = (state as? UpdateState.Available)?.release?.notes?.takeIf { it.isNotBlank() }
        if (notes != null) {
            Text(
                text = notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * On home, only while there is something to act on: a new version out, downloading, or ready.
 * A small panel-toned card with the next step as its button, dismissable until the next check.
 * When version 8.6 arrives on an older package, also alerts the user once with an explanation
 * that 8.6 installs as a separate app and points straight to Settings -> Export/Import.
 */
@Composable
internal fun UpdateBanner(
    updates: UpdateRepository,
    modifier: Modifier = Modifier,
    onOpenBackupSettings: (() -> Unit)? = null
) {
    val state by updates.state.collectAsState()
    val context = LocalContext.current
    val activeRelease = when (val s = state) {
        is UpdateState.Available -> s.release
        is UpdateState.Downloading -> s.release
        is UpdateState.Ready -> s.release
        else -> null
    }
    val isMigration86 = activeRelease != null &&
        Version.isSeparateInstallMigration(activeRelease.version, BuildConfig.VERSION_NAME)
    var migrationDialogShownVersion by rememberSaveable { mutableStateOf<String?>(null) }
    var showMigrationDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(activeRelease?.version, isMigration86) {
        val version = activeRelease?.version
        if (isMigration86 && version != null && migrationDialogShownVersion != version) {
            migrationDialogShownVersion = version
            showMigrationDialog = true
        }
    }

    if (showMigrationDialog && activeRelease != null) {
        AlertDialog(
            onDismissRequest = { showMigrationDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(tr("Переезд на YouCloud %s", activeRelease.version))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr("Следующее приложение установится отдельно рядом с текущим."),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = tr("Для переноса всей вашей информации (треков, плейлистов, истории, настроек и аккаунтов) сначала нажмите «Экспорт данных» в настройках этого приложения, а после установки %s нажмите «Импорт данных» уже в новом приложении.", activeRelease.version),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                if (onOpenBackupSettings != null) {
                    Button(
                        onClick = {
                            showMigrationDialog = false
                            onOpenBackupSettings()
                        }
                    ) {
                        Text(tr("К экспорту"))
                    }
                } else {
                    Button(onClick = { showMigrationDialog = false }) {
                        Text(tr("Понятно"))
                    }
                }
            },
            dismissButton = {
                if (onOpenBackupSettings != null) {
                    TextButton(onClick = { showMigrationDialog = false }) {
                        Text(tr("Позже"))
                    }
                }
            }
        )
    }

    val visible = state is UpdateState.Available || state is UpdateState.Downloading || state is UpdateState.Ready

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = PanelColors.container,
            contentColor = PanelColors.content
        ) {
            Column(modifier = Modifier.padding(start = 18.dp, top = 10.dp, end = 8.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Kicker(text = tr("Обновление"), color = PanelColors.content.copy(alpha = 0.72f))
                        Text(
                            text = when (val s = state) {
                                is UpdateState.Available -> tr("Вышла версия %s", s.release.version)
                                is UpdateState.Downloading -> tr("Скачиваю %s…", s.release.version)
                                is UpdateState.Ready -> tr("Версия %s готова", s.release.version)
                                else -> ""
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    when (state) {
                        is UpdateState.Available -> PanelActionButton(tr("Скачать"), Icons.Default.Download) { updates.download() }
                        is UpdateState.Ready -> PanelActionButton(tr("Установить"), Icons.Default.SystemUpdate) { updates.install(context) }
                        else -> Unit
                    }
                    if (state !is UpdateState.Downloading) {
                        IconButton(onClick = updates::clear) {
                            Icon(Icons.Default.Close, contentDescription = tr("Скрыть"), tint = PanelColors.content.copy(alpha = 0.72f))
                        }
                    }
                }
                if (isMigration86) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = tr("Следующее приложение установится отдельно. Для переноса данных используйте экспорт и импорт в настройках обоих приложений."),
                        style = MaterialTheme.typography.bodySmall,
                        color = PanelColors.content.copy(alpha = 0.84f),
                        modifier = Modifier.padding(end = 10.dp)
                    )
                    if (onOpenBackupSettings != null) {
                        TextButton(
                            onClick = onOpenBackupSettings,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = tr("Открыть экспорт и импорт"),
                                color = PanelColors.accent
                            )
                        }
                    }
                }
                val downloading = state as? UpdateState.Downloading
                if (downloading != null) {
                    AppLinearProgress(
                        progress = downloading.total.takeIf { it > 0 }?.let { downloading.downloaded.toFloat() / it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, end = 10.dp),
                        color = PanelColors.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun PanelActionButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = PanelColors.accent,
        contentColor = PanelColors.onAccent
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}
