package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.KidProfileEntity
import com.example.ui.theme.CategoryGreen
import com.example.ui.theme.CategoryLavender
import com.example.ui.theme.CategoryMint
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBlue
import com.example.ui.theme.WarmYellow
import kotlin.math.roundToInt

private val PROFILE_AVATAR_KEYS = listOf("star", "rocket", "pet", "music", "book", "sun", "heart", "flower")
private val PROFILE_COLOR_KEYS = listOf("blue", "coral", "yellow", "mint", "lavender", "green")

fun profileAvatarIcon(key: String): ImageVector = when (key) {
    "star" -> Icons.Rounded.Star
    "rocket" -> Icons.Rounded.RocketLaunch
    "pet" -> Icons.Rounded.Pets
    "music" -> Icons.Rounded.MusicNote
    "book" -> Icons.Rounded.AutoStories
    "sun" -> Icons.Rounded.WbSunny
    "heart" -> Icons.Rounded.Favorite
    "flower" -> Icons.Rounded.LocalFlorist
    else -> Icons.Rounded.Face
}

fun profileColor(key: String): Color = when (key) {
    "coral" -> CoralAccent
    "yellow" -> WarmYellow
    "mint" -> CategoryMint
    "lavender" -> CategoryLavender
    "green" -> CategoryGreen
    else -> SoftBlue
}

@Composable
fun KidProfileAvatar(
    avatarKey: String,
    colorKey: String,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val bg = profileColor(colorKey)
    val iconTint = if (colorKey == "yellow") Color(0xFF263238) else PureWhite
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = profileAvatarIcon(avatarKey),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

/**
 * Compact sibling avatar switcher row shown on Home when 2+ profiles exist.
 */
@Composable
fun HomeProfileSwitcherRow(
    profiles: List<KidProfileEntity>,
    activeProfileId: Long,
    onSelectProfile: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("home_profile_switcher"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        profiles.forEach { profile ->
            val selected = profile.id == activeProfileId
            val accent = profileColor(profile.colorKey)
            Surface(
                onClick = { onSelectProfile(profile.id) },
                shape = RoundedCornerShape(24.dp),
                color = if (selected) accent.copy(alpha = 0.16f) else colors.surface,
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accent else colors.outline
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("profile_chip_${profile.id}")
            ) {
                Row(
                    modifier = Modifier.padding(start = 7.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KidProfileAvatar(
                        avatarKey = profile.avatarKey,
                        colorKey = profile.colorKey,
                        size = 32.dp
                    )
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ManageKidProfilesCard(
    profiles: List<KidProfileEntity>,
    activeProfileId: Long,
    watchedSecondsByProfile: Map<Long, Int>,
    onSelectProfile: (Long) -> Unit,
    onAddProfile: (name: String, avatarKey: String, colorKey: String, dailyLimitMinutes: Int) -> Unit,
    onUpdateProfile: (KidProfileEntity, name: String, avatarKey: String, colorKey: String, dailyLimitMinutes: Int) -> Unit,
    onDeleteProfile: (KidProfileEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<KidProfileEntity?>(null) }
    var deletingProfile by remember { mutableStateOf<KidProfileEntity?>(null) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("parent_kid_profiles_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Kid Profiles",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Each child gets separate favorites, continue-watching, history, and daily screen-time limits.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                profiles.forEach { profile ->
                    val isActive = profile.id == activeProfileId
                    val accent = profileColor(profile.colorKey)
                    val watchedMin = ((watchedSecondsByProfile[profile.id] ?: 0) + 59) / 60
                    val limitLabel = if (profile.dailyLimitMinutes <= 0) {
                        "Unlimited"
                    } else {
                        "${watchedMin}m / ${profile.dailyLimitMinutes}m today"
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isActive) accent.copy(alpha = 0.12f) else colors.surfaceVariant,
                        border = BorderStroke(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) accent else colors.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectProfile(profile.id) }
                            .testTag("manage_profile_row_${profile.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KidProfileAvatar(
                                avatarKey = profile.avatarKey,
                                colorKey = profile.colorKey,
                                size = 40.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isActive) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = accent
                                        ) {
                                            Text(
                                                text = "Active",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (profile.colorKey == "yellow") Color(0xFF263238) else PureWhite,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = limitLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { editingProfile = profile },
                                modifier = Modifier.testTag("edit_profile_${profile.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit ${profile.name}",
                                    tint = colors.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (profiles.size > 1) {
                                IconButton(
                                    onClick = { deletingProfile = profile },
                                    modifier = Modifier.testTag("delete_profile_${profile.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete ${profile.name}",
                                        tint = colors.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_kid_profile_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Kid Profile")
            }
        }
    }

    if (showCreateDialog) {
        KidProfileEditorDialog(
            title = "Add Kid Profile",
            initialName = "",
            initialAvatarKey = PROFILE_AVATAR_KEYS[profiles.size % PROFILE_AVATAR_KEYS.size],
            initialColorKey = PROFILE_COLOR_KEYS[profiles.size % PROFILE_COLOR_KEYS.size],
            initialDailyLimit = 60,
            confirmLabel = "Create",
            onDismiss = { showCreateDialog = false },
            onSave = { name, avatar, color, limit ->
                onAddProfile(name, avatar, color, limit)
                showCreateDialog = false
            }
        )
    }

    editingProfile?.let { profile ->
        KidProfileEditorDialog(
            title = "Edit Profile",
            initialName = profile.name,
            initialAvatarKey = profile.avatarKey,
            initialColorKey = profile.colorKey,
            initialDailyLimit = profile.dailyLimitMinutes,
            confirmLabel = "Save",
            onDismiss = { editingProfile = null },
            onSave = { name, avatar, color, limit ->
                onUpdateProfile(profile, name, avatar, color, limit)
                editingProfile = null
            }
        )
    }

    deletingProfile?.let { profile ->
        AlertDialog(
            onDismissRequest = { deletingProfile = null },
            containerColor = colors.surface,
            title = { Text("Remove ${profile.name}?", color = colors.onSurface) },
            text = {
                Text(
                    "Their personal favorites and watch history will be cleared. Shared videos stay in the library.",
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProfile(profile)
                        deletingProfile = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProfile = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun KidProfileEditorDialog(
    title: String,
    initialName: String,
    initialAvatarKey: String,
    initialColorKey: String,
    initialDailyLimit: Int,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onSave: (name: String, avatarKey: String, colorKey: String, dailyLimitMinutes: Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(initialName) }
    var avatarKey by remember { mutableStateOf(initialAvatarKey) }
    var colorKey by remember { mutableStateOf(initialColorKey) }
    var limitMinutes by remember { mutableIntStateOf(initialDailyLimit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KidProfileAvatar(avatarKey = avatarKey, colorKey = colorKey, size = 36.dp)
                Text(title, color = colors.onSurface)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 18) name = it },
                    label = { Text("Child's Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )

                Text("Avatar", style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PROFILE_AVATAR_KEYS.forEach { key ->
                        val selected = key == avatarKey
                        Surface(
                            onClick = { avatarKey = key },
                            shape = CircleShape,
                            color = if (selected) profileColor(colorKey).copy(alpha = 0.22f) else colors.surfaceVariant,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) profileColor(colorKey) else colors.outline
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = profileAvatarIcon(key),
                                    contentDescription = key,
                                    tint = if (selected) profileColor(colorKey) else colors.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                Text("Color", style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PROFILE_COLOR_KEYS.forEach { key ->
                        val selected = key == colorKey
                        val swatch = profileColor(key)
                        Surface(
                            onClick = { colorKey = key },
                            shape = CircleShape,
                            color = swatch,
                            border = if (selected) BorderStroke(3.dp, colors.onSurface) else null,
                            modifier = Modifier.size(48.dp)
                        ) {
                            if (selected) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Selected $key",
                                        tint = if (key == "yellow") Color(0xFF263238) else PureWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                val limitText = if (limitMinutes == 0) "Unlimited" else "$limitMinutes min / day"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Daily Limit", style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
                    Text(limitText, style = MaterialTheme.typography.labelLarge, color = colors.primary)
                }
                Slider(
                    value = limitMinutes.toFloat(),
                    onValueChange = { limitMinutes = (it / 15f).roundToInt() * 15 },
                    valueRange = 0f..180f,
                    steps = 11,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.primary,
                        activeTrackColor = colors.primary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim().ifBlank { "Kid" }, avatarKey, colorKey, limitMinutes) },
                enabled = name.isNotBlank() || initialName.isNotBlank(),
                modifier = Modifier.testTag("profile_save_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
