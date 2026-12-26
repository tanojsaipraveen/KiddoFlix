package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.CustomKidsChannel
import com.example.data.remote.KidsBrowseCategory
import com.example.data.remote.TrustedKidsChannel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrustedChannelsCard(
    builtInChannels: List<TrustedKidsChannel>,
    customChannels: List<CustomKidsChannel>,
    hiddenBuiltInIds: Set<String>,
    isVerifying: Boolean,
    errorMessage: String?,
    onToggleBuiltIn: (channelId: String, visible: Boolean) -> Unit,
    onAddCustomChannel: (rawInput: String, customName: String, category: KidsBrowseCategory, onSuccess: () -> Unit) -> Unit,
    onRemoveCustomChannel: (CustomKidsChannel) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var showBuiltInList by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    val visibleBuiltInCount = builtInChannels.count { it.channelId !in hiddenBuiltInIds }

    Surface(
        modifier = modifier.fillMaxWidth(),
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
                    imageVector = Icons.Rounded.Explore,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Browse Channels",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$visibleBuiltInCount of ${builtInChannels.size} built-in active • ${customChannels.size} custom added",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )

            // Custom Channels list
            if (customChannels.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Your Custom Channels",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    customChannels.forEach { channel ->
                        val cat = KidsBrowseCategory.fromId(channel.categoryId)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.primaryContainer.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.2f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = channel.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = cat.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveCustomChannel(channel) },
                                    modifier = Modifier.testTag("remove_custom_channel_${channel.channelId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove ${channel.displayName}",
                                        tint = colors.tertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    onClearError()
                    showAddDialog = true
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_custom_channel_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Custom Kids Channel")
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showBuiltInList = !showBuiltInList },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("toggle_builtin_channels_button")
            ) {
                Icon(
                    imageVector = if (showBuiltInList) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (showBuiltInList) "Hide Built-In Channels" else "Manage Built-In Channels (${builtInChannels.size})")
            }

            AnimatedVisibility(visible = showBuiltInList) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    builtInChannels.forEachIndexed { index, channel ->
                        val isVisible = channel.channelId !in hiddenBuiltInIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = channel.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = channel.category.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isVisible,
                                onCheckedChange = { checked -> onToggleBuiltIn(channel.channelId, checked) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.surface,
                                    checkedTrackColor = colors.primary,
                                    checkedBorderColor = colors.primary,
                                    uncheckedThumbColor = colors.onSurfaceVariant,
                                    uncheckedTrackColor = colors.surfaceVariant,
                                    uncheckedBorderColor = colors.onSurfaceVariant.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier.testTag("builtin_channel_switch_${channel.channelId}")
                            )
                        }
                        if (index < builtInChannels.lastIndex) {
                            HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var channelInput by remember { mutableStateOf("") }
        var displayName by remember { mutableStateOf("") }
        val selectableCategories = remember {
            KidsBrowseCategory.entries.filter { it != KidsBrowseCategory.ALL }
        }
        var selectedCategory by remember { mutableStateOf(KidsBrowseCategory.RHYMES) }

        AlertDialog(
            onDismissRequest = {
                if (!isVerifying) {
                    onClearError()
                    showAddDialog = false
                }
            },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "Add Kids Channel",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Paste a YouTube channel link (/channel/UC…) or 24-character UC… ID. We'll verify its official public feed — no API key needed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = channelInput,
                        onValueChange = {
                            channelInput = it
                            if (errorMessage != null) onClearError()
                        },
                        label = { Text("Channel link or UC… ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_channel_id_input")
                    )
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display name (optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_channel_name_input")
                    )
                    Text(
                        text = "Category in Browse",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        selectableCategories.forEach { cat ->
                            val selected = cat == selectedCategory
                            FilterChip(
                                selected = selected,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.primary,
                                    selectedLabelColor = colors.onPrimary
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.tertiary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isVerifying && channelInput.isNotBlank(),
                    onClick = {
                        onAddCustomChannel(channelInput, displayName, selectedCategory) {
                            showAddDialog = false
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("confirm_add_custom_channel_button")
                ) {
                    if (isVerifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Checking…")
                    } else {
                        Text("Verify & Add")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isVerifying,
                    onClick = {
                        onClearError()
                        showAddDialog = false
                    }
                ) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            }
        )
    }
}
