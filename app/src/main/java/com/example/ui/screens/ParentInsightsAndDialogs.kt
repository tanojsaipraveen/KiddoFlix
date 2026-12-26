package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSummary
import com.example.data.local.VideoEntity
import com.example.data.repository.DailyWatchStat
import com.example.util.AvailableColorKeys
import com.example.util.AvailableIconKeys
import com.example.util.categoryVisual

@Composable
fun WeeklyScreenTimeChart(
    stats: List<DailyWatchStat>,
    dailyLimitMinutes: Int,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val totalMinutes = stats.sumOf { it.minutesWatched }
    val maxVal = maxOf(
        stats.maxOfOrNull { it.minutesWatched } ?: 0,
        if (dailyLimitMinutes > 0) dailyLimitMinutes else 30,
        15
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Last 7 Days", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(
                text = "$totalMinutes min total",
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary
            )
        }
        Spacer(Modifier.height(10.dp))

        if (stats.isEmpty()) {
            Text(
                "Watch activity will appear here as your child plays videos.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        } else {
            val outlineColor = colors.outline
            val secondaryColor = colors.secondary
            val emptyBarColor = colors.primaryContainer
            val todayBarColor = colors.tertiary
            val normalBarColor = colors.primary

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .testTag("weekly_screen_time_chart")
            ) {
                val count = stats.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.56f).coerceAtMost(28.dp.toPx())
                val chartHeight = size.height

                // Soft baseline
                drawLine(
                    color = outlineColor,
                    start = Offset(0f, chartHeight),
                    end = Offset(size.width, chartHeight),
                    strokeWidth = 2f
                )

                // Optional daily limit reference line
                if (dailyLimitMinutes in 1 until maxVal) {
                    val limitY = chartHeight * (1f - dailyLimitMinutes.toFloat() / maxVal.toFloat())
                    drawLine(
                        color = secondaryColor,
                        start = Offset(0f, limitY),
                        end = Offset(size.width, limitY),
                        strokeWidth = 3f
                    )
                }

                stats.forEachIndexed { index, item ->
                    val centerX = slotWidth * index + slotWidth / 2f
                    val fraction = (item.minutesWatched.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val barHeight = if (item.minutesWatched == 0) 6.dp.toPx() else (fraction * (chartHeight - 4.dp.toPx())).coerceAtLeast(10.dp.toPx())
                    val color = when {
                        item.minutesWatched == 0 -> emptyBarColor
                        item.isToday -> todayBarColor
                        dailyLimitMinutes > 0 && item.minutesWatched >= dailyLimitMinutes -> secondaryColor
                        else -> normalBarColor
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(centerX - barWidth / 2f, chartHeight - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                stats.forEach { item ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (item.minutesWatched > 0) "${item.minutesWatched}m" else "—",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.isToday) colors.tertiary else colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (item.isToday) "Today" else item.dayLabel.take(3),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.isToday) colors.onSurface else colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditVideoDialog(
    video: VideoEntity,
    categories: List<CategoryEntity>,
    playlists: List<PlaylistSummary>,
    initialPlaylistIds: List<Long>,
    onDismiss: () -> Unit,
    onSave: (title: String, categoryId: Long?, playlistIds: List<Long>) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var title by remember(video.id) { mutableStateOf(video.title) }
    var selectedCategoryId by remember(video.id) { mutableStateOf(video.categoryId) }
    val selectedPlaylists = remember(video.id, initialPlaylistIds) {
        mutableStateListOf<Long>().apply { addAll(initialPlaylistIds) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text("Edit Video", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_video_title_input")
                )
                if (categories.isNotEmpty()) {
                    Text("Category", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            val selected = selectedCategoryId == cat.id
                            val vis = categoryVisual(cat.iconKey, cat.colorKey)
                            FilterChip(
                                selected = selected,
                                onClick = { selectedCategoryId = if (selected) null else cat.id },
                                label = { Text(cat.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = vis.accent,
                                    selectedLabelColor = vis.onAccent
                                )
                            )
                        }
                    }
                }
                if (playlists.isNotEmpty()) {
                    Text("Playlists", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        playlists.forEach { summary ->
                            val pid = summary.playlist.id
                            val selected = pid in selectedPlaylists
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) selectedPlaylists.remove(pid)
                                    else selectedPlaylists.add(pid)
                                },
                                label = { Text(summary.playlist.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.secondary,
                                    selectedLabelColor = colors.onSecondary
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, selectedCategoryId, selectedPlaylists.toList()) },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                modifier = Modifier.testTag("save_edit_video_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EditPlaylistDialog(
    playlist: PlaylistEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, colorKey: String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var name by remember(playlist?.id) { mutableStateOf(playlist?.name ?: "") }
    var desc by remember(playlist?.id) { mutableStateOf(playlist?.description ?: "") }
    var colorKey by remember(playlist?.id) { mutableStateOf(playlist?.colorKey ?: "blue") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                if (playlist == null) "New Playlist" else "Edit Playlist",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AvailableColorKeys.take(6).forEach { key ->
                        val vis = categoryVisual("star", key)
                        Surface(
                            onClick = { colorKey = key },
                            shape = RoundedCornerShape(10.dp),
                            color = vis.accent,
                            border = if (colorKey == key) BorderStroke(3.dp, colors.onSurface) else null,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                        ) {}
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, desc, colorKey) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                )
            ) {
                Text(if (playlist == null) "Create" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorDialog(
    category: CategoryEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, colorKey: String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var name by remember(category?.id) { mutableStateOf(category?.name ?: "") }
    var colorKey by remember(category?.id) { mutableStateOf(category?.colorKey ?: "yellow") }
    var iconKey by remember(category?.id) { mutableStateOf(category?.iconKey ?: "star") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                if (category == null) "New Category" else "Edit Category",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Icon", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AvailableIconKeys.forEach { key ->
                        val vis = categoryVisual(key, colorKey)
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            label = { Icon(vis.icon, contentDescription = key, modifier = Modifier.size(18.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = vis.accent,
                                selectedLabelColor = vis.onAccent
                            )
                        )
                    }
                }
                Text("Color", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AvailableColorKeys.take(6).forEach { key ->
                        val vis = categoryVisual("star", key)
                        Surface(
                            onClick = { colorKey = key },
                            shape = RoundedCornerShape(10.dp),
                            color = vis.accent,
                            border = if (colorKey == key) BorderStroke(3.dp, colors.onSurface) else null,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                        ) {}
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, iconKey, colorKey) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                )
            ) {
                Text(if (category == null) "Add" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ChangePinDialog(
    onDismiss: () -> Unit,
    onSavePin: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text("Change Parent PIN", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { if (it.length <= 4) pin1 = it.filter(Char::isDigit); error = null },
                    label = { Text("New 4-digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { if (it.length <= 4) pin2 = it.filter(Char::isDigit); error = null },
                    label = { Text("Confirm New PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = colors.tertiary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin1.length != 4 -> error = "Please enter 4 digits."
                        pin1 != pin2 -> error = "PINs do not match."
                        else -> onSavePin(pin1)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                )
            ) {
                Text("Update PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.onSurface) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.tertiary,
                    contentColor = colors.onTertiary
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Keep", color = colors.primary)
            }
        }
    )
}
