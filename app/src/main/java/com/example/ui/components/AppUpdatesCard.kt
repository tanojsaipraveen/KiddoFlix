package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.remote.GitHubReleaseInfo
import com.example.data.remote.GitHubUpdateClient
import com.example.ui.viewmodel.AppUpdateUiState
import com.example.util.AppUpdateInstaller
import com.example.util.formatFileSize
import com.example.util.formatRelativeDate
import java.io.File

@Composable
fun AppUpdatesCard(
    savedRepo: String,
    lastCheckMs: Long,
    updateState: AppUpdateUiState,
    repoError: String?,
    onSaveRepo: (String) -> Unit,
    onCheckForUpdate: (String) -> Unit,
    onStartInAppUpdate: (Context, GitHubReleaseInfo) -> Unit,
    onCancelInAppUpdate: (GitHubReleaseInfo) -> Unit,
    onInstallPermissionUpdated: (Context) -> Unit,
    onClearRepoError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var repoInput by remember(savedRepo) { mutableStateOf(savedRepo) }
    var dismissedPromptNonce by remember { mutableLongStateOf(0L) }
    var lastLaunchedInstallToken by remember { mutableLongStateOf(0L) }
    var waitingForInstallPerm by remember { mutableStateOf(false) }
    var installError by remember { mutableStateOf<String?>(null) }

    val isChecking = updateState is AppUpdateUiState.Checking
    val isDownloading = updateState is AppUpdateUiState.Downloading
    val hasUnsavedChanges = repoInput.trim() != savedRepo.trim()

    LaunchedEffect(savedRepo) {
        if (repoInput.isBlank() && savedRepo.isNotBlank()) {
            repoInput = savedRepo
        }
    }

    // Automatically launch Android's package installer once download finishes (if permitted)
    LaunchedEffect(updateState) {
        if (updateState is AppUpdateUiState.ReadyToInstall &&
            !updateState.needsPermission &&
            updateState.installToken != lastLaunchedInstallToken
        ) {
            lastLaunchedInstallToken = updateState.installToken
            installError = null
            AppUpdateInstaller.launchPackageInstaller(context, File(updateState.apkPath))
                .onFailure { err ->
                    installError = err.message ?: "Could not open Android installer."
                }
        }
    }

    // Resume straight into the installer once the user enables "Install unknown apps"
    DisposableEffect(lifecycleOwner, waitingForInstallPerm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && waitingForInstallPerm) {
                waitingForInstallPerm = false
                onInstallPermissionUpdated(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_updates_card"),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "App Updates (GitHub)",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = buildString {
                    append("Current version: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
                    if (lastCheckMs > 0L) {
                        append(" • Checked ${formatRelativeDate(lastCheckMs)}")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = repoInput,
                onValueChange = {
                    repoInput = it
                    onClearRepoError()
                },
                label = { Text("GitHub Repository") },
                placeholder = { Text("owner/kiddoflix or https://github.com/...") },
                supportingText = {
                    Text(
                        repoError ?: "Updates download inside KiddoFlix and launch the Android installer.",
                        color = if (repoError != null) colors.tertiary else colors.onSurfaceVariant
                    )
                },
                isError = repoError != null,
                singleLine = true,
                enabled = !isDownloading,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_repo_input")
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasUnsavedChanges || savedRepo.isBlank()) {
                    OutlinedButton(
                        onClick = { onSaveRepo(repoInput) },
                        enabled = repoInput.isNotBlank() && !isChecking && !isDownloading,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_github_repo_button")
                    ) {
                        Text("Save Repo")
                    }
                }
                Button(
                    onClick = {
                        installError = null
                        onCheckForUpdate(repoInput.ifBlank { savedRepo })
                    },
                    enabled = !isChecking && !isDownloading && (savedRepo.isNotBlank() || repoInput.isNotBlank()),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("check_updates_button")
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            color = colors.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Checking…")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Check Updates")
                    }
                }
            }

            when (updateState) {
                is AppUpdateUiState.UpToDate -> {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Up to date",
                                tint = colors.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "You're up to date!",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onPrimaryContainer
                                )
                                Text(
                                    text = "Latest GitHub release is ${updateState.latestTag}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                is AppUpdateUiState.UpdateAvailable -> {
                    val release = updateState.release
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.secondaryContainer.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, colors.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_available_banner")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (updateState.alreadyDownloaded) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.NewReleases
                                    },
                                    contentDescription = "Update ready",
                                    tint = colors.onSecondaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            updateState.alreadyDownloaded -> "Latest build already downloaded"
                                            release.isBranchFallback -> "Update ready on GitHub"
                                            else -> "Update available: ${release.tagName}"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onSecondaryContainer
                                    )
                                    val sizeLabel = if (release.apkSizeBytes > 0L) {
                                        " • ${formatFileSize(release.apkSizeBytes)}"
                                    } else ""
                                    val dateLabel = if (release.isBranchFallback && release.publishedAt.length >= 10) {
                                        " • ${release.publishedAt.take(10)}"
                                    } else ""
                                    Text(
                                        text = "${release.title}$sizeLabel$dateLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSecondaryContainer.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (release.releaseNotes.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = release.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSecondaryContainer,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onStartInAppUpdate(context, release) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("update_now_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.InstallMobile,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (updateState.alreadyDownloaded) "Reinstall Update" else "Update Now")
                                }
                                TextButton(
                                    onClick = { openVerifiedGitHubUrl(context, release.releaseUrl) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("view_release_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("GitHub")
                                }
                            }
                        }
                    }
                }

                is AppUpdateUiState.Downloading -> {
                    val fraction = if (updateState.totalBytes > 0L) {
                        (updateState.downloadedBytes.toFloat() / updateState.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else null
                    val pct = fraction?.let { (it * 100).toInt() }
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_downloading_banner")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (pct != null) "Updating in app… $pct%" else "Downloading update…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onPrimaryContainer
                                )
                                TextButton(
                                    onClick = { onCancelInAppUpdate(updateState.release) },
                                    modifier = Modifier.testTag("cancel_update_button")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Cancel")
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            if (fraction != null) {
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    color = colors.primary,
                                    trackColor = colors.surface
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    color = colors.primary,
                                    trackColor = colors.surface
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = buildString {
                                    append(formatFileSize(updateState.downloadedBytes))
                                    if (updateState.totalBytes > 0L) {
                                        append(" / ")
                                        append(formatFileSize(updateState.totalBytes))
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                is AppUpdateUiState.ReadyToInstall -> {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.primaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, colors.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_ready_banner")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (updateState.needsPermission) {
                                    "Allow app installs to finish updating"
                                } else {
                                    "Update ready to install!"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onPrimaryContainer
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (updateState.needsPermission) {
                                    "Android needs one-time permission for KiddoFlix to install updates from your GitHub repo."
                                } else {
                                    "Tap Install Now if the Android update screen didn't open automatically."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onPrimaryContainer.copy(alpha = 0.88f)
                            )
                            if (installError != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = installError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.tertiary
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    installError = null
                                    if (updateState.needsPermission && !AppUpdateInstaller.canRequestPackageInstalls(context)) {
                                        waitingForInstallPerm = true
                                        AppUpdateInstaller.launchInstallUnknownAppsSettings(context)
                                    } else {
                                        AppUpdateInstaller.launchPackageInstaller(context, File(updateState.apkPath))
                                            .onFailure { err ->
                                                installError = err.message ?: "Could not open Android installer."
                                            }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("install_update_button")
                            ) {
                                Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (updateState.needsPermission) "Allow Installs & Update" else "Install Update")
                            }
                        }
                    }
                }

                is AppUpdateUiState.Error -> {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.tertiaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Update check issue",
                                tint = colors.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = updateState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                AppUpdateUiState.Idle, AppUpdateUiState.Checking -> Unit
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Downloads directly inside KiddoFlix with package verification before Android prompts to install.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }

    // Automatically ask "Update Now?" right after Check Updates finds a release/APK
    if (updateState is AppUpdateUiState.UpdateAvailable &&
        updateState.promptNonce > 0L &&
        updateState.promptNonce != dismissedPromptNonce
    ) {
        val release = updateState.release
        AlertDialog(
            onDismissRequest = { dismissedPromptNonce = updateState.promptNonce },
            containerColor = colors.surface,
            title = {
                Text(
                    text = if (updateState.alreadyDownloaded) "Reinstall Latest Build?" else "Update KiddoFlix?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val sizeLabel = if (release.apkSizeBytes > 0L) {
                        " (${formatFileSize(release.apkSizeBytes)})"
                    } else ""
                    Text(
                        text = if (release.isBranchFallback) {
                            "A GitHub build (${release.tagName}) is ready$sizeLabel. It will download inside the app and open the installer automatically."
                        } else {
                            "Version ${release.tagName} is available$sizeLabel. It will download inside the app and open the installer automatically."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    if (release.releaseNotes.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surfaceVariant
                        ) {
                            Text(
                                text = release.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurface,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        dismissedPromptNonce = updateState.promptNonce
                        onStartInAppUpdate(context, release)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    ),
                    modifier = Modifier.testTag("dialog_update_now_button")
                ) {
                    Text(if (updateState.alreadyDownloaded) "Reinstall" else "Update Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { dismissedPromptNonce = updateState.promptNonce }) {
                    Text("Later", color = colors.onSurfaceVariant)
                }
            }
        )
    }
}

private fun openVerifiedGitHubUrl(context: Context, rawUrl: String) {
    if (!GitHubUpdateClient.isAllowedGitHubUrl(rawUrl)) return
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    runCatching { context.startActivity(intent) }
}
