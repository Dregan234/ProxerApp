@file:Suppress("FunctionNaming")

package me.proxer.tv.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import me.proxer.tv.ui.components.TvConfirmDialog
import me.proxer.tv.ui.components.TvDialogFrame
import me.proxer.tv.ui.components.TvMessageDialog
import me.proxer.tv.ui.theme.ProxerSurfaceElevated
import me.proxer.tv.update.DownloadProgress
import me.proxer.tv.update.UpdateInfo
import me.proxer.tv.update.UpdateUiState
import me.proxer.tv.update.formatDownloadProgress

@Composable
fun UpdateDialogHost(
    state: UpdateUiState,
    onUpdate: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    onOpenInstallSettings: () -> Unit
) {
    when (state) {
        UpdateUiState.Idle -> Unit
        is UpdateUiState.Available -> TvConfirmDialog(
            title = "Aktualisierung verfügbar",
            message = updateMessage(state.update),
            confirmLabel = "Aktualisieren",
            dismissLabel = "Später",
            onConfirm = onUpdate,
            onDismiss = onSkip
        )
        is UpdateUiState.Downloading -> UpdateDownloadingDialog(state)
        UpdateUiState.PermissionRequired -> TvConfirmDialog(
            title = "Installation erlauben",
            message = "Erlaube Proxer.Me, Apps aus dieser Quelle zu installieren, um das Update abzuschließen.",
            confirmLabel = "Einstellungen öffnen",
            dismissLabel = "Abbrechen",
            onConfirm = onOpenInstallSettings,
            onDismiss = onDismiss,
            focusConfirmInitially = true
        )
        is UpdateUiState.Error -> TvMessageDialog(
            title = "Update fehlgeschlagen",
            message = state.message,
            onDismiss = onDismiss
        )
        is UpdateUiState.UpToDate -> TvMessageDialog(
            title = "Keine Aktualisierung verfügbar",
            message = "Du verwendest bereits die neueste Version (${state.currentVersion}).",
            onDismiss = onDismiss
        )
    }
}

private fun updateMessage(update: UpdateInfo): String {
    val header = "Version ${update.latestVersion} ist verfügbar. " +
        "Du verwendest Version ${update.currentVersion}."
    val notes = update.releaseNotes.trim()
    if (notes.isBlank()) return header

    val releaseName = update.releaseName.takeIf {
        it.isNotBlank() &&
            !it.equals(update.latestVersion, ignoreCase = true) &&
            !it.equals("Version ${update.latestVersion}", ignoreCase = true)
    }

    return buildString {
        append(header)
        append("\n\n")
        if (releaseName != null) {
            append(releaseName)
            append("\n")
        }
        append(notes)
    }
}

@Composable
private fun UpdateDownloadingDialog(state: UpdateUiState.Downloading) {
    TvDialogFrame(onDismiss = {}) {
        Text("Update wird heruntergeladen", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Version ${state.update.latestVersion}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )

        val progress = DownloadProgress(state.receivedBytes, state.totalBytes)
        val fraction = progress.fraction

        if (fraction != null) {
            Box(
                modifier = Modifier
                    .padding(top = 22.dp)
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(ProxerSurfaceElevated, RoundedCornerShape(3.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp))
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = ProxerSurfaceElevated,
                    strokeWidth = 3.dp
                )
            }
        }

        Text(
            text = formatDownloadProgress(progress),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 14.dp)
        )
        Text(
            text = "Bitte schließe die App nicht.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
