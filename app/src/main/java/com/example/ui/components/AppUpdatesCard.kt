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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.remote.GitHubUpdateClient
import com.example.ui.viewmodel.AppUpdateUiState
import com.example.util.formatFileSize
import com.example.util.formatRelativeDate

@Composable
fun AppUpdatesCard(
    savedRepo: String,
    lastCheckMs: Long,
    updateState: AppUpdateUiState,
    repoError: String?,
    onSaveRepo: (String) -> Unit,
    onCheckForUpdate: (String) -> Unit,
    onClearRepoError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    var repoInput by remember(savedRepo) { mutableStateOf(savedRepo) }
    val isChecking = updateState is AppUpdateUiState.Checking
    val hasUnsavedChanges = repoInput.trim() != savedRepo.trim()

    LaunchedEffect(savedRepo) {
        if (repoInput.isBlank() && savedRepo.isNotBlank()) {
            repoInput = savedRepo
        }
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
                        repoError ?: "Checks public GitHub Releases with no API key needed.",
                        color = if (repoError != null) colors.tertiary else colors.onSurfaceVariant
                    )
                },
                isError = repoError != null,
                singleLine = true,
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
                        enabled = repoInput.isNotBlank() && !isChecking,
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
                        onCheckForUpdate(repoInput.ifBlank { savedRepo })
                    },
                    enabled = !isChecking && (savedRepo.isNotBlank() || repoInput.isNotBlank()),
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
                                    imageVector = Icons.Rounded.NewReleases,
                                    contentDescription = "New update available",
                                    tint = colors.onSecondaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (release.isBranchFallback) {
                                            "Latest APK on GitHub"
                                        } else {
                                            "Update available: ${release.tagName}"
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
                                    maxLines = 6,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val targetUrl = release.apkDownloadUrl ?: release.releaseUrl
                                Button(
                                    onClick = { openVerifiedGitHubUrl(context, targetUrl) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("download_update_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (release.apkDownloadUrl != null) "Download APK" else "Get Update")
                                }
                                if (release.apkDownloadUrl != null) {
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
                                        Text(if (release.isBranchFallback) "Open" else "Notes")
                                    }
                                }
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
                text = "Downloads open in your browser so you stay in control of every update install.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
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
