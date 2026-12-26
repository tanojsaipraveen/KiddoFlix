package com.example.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CategoryGreen
import com.example.ui.theme.CategoryGreenContentDark
import com.example.ui.theme.CategoryGreenDark
import com.example.ui.theme.CategoryGreenLight
import com.example.ui.theme.CategoryGreenOnDark
import com.example.ui.theme.CategoryLavender
import com.example.ui.theme.CategoryLavenderContentDark
import com.example.ui.theme.CategoryLavenderDark
import com.example.ui.theme.CategoryLavenderLight
import com.example.ui.theme.CategoryLavenderOnDark
import com.example.ui.theme.CategoryMint
import com.example.ui.theme.CategoryMintContentDark
import com.example.ui.theme.CategoryMintDark
import com.example.ui.theme.CategoryMintLight
import com.example.ui.theme.CategoryMintOnDark
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralContentDark
import com.example.ui.theme.CoralDark
import com.example.ui.theme.CoralLight
import com.example.ui.theme.CoralOnDark
import com.example.ui.theme.DarkNavy
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBlue
import com.example.ui.theme.SoftBlueContainerDark
import com.example.ui.theme.SoftBlueContentDark
import com.example.ui.theme.SoftBlueDark
import com.example.ui.theme.SoftBlueLight
import com.example.ui.theme.SoftBlueOnDark
import com.example.ui.theme.WarmYellow
import com.example.ui.theme.WarmYellowContainerDark
import com.example.ui.theme.WarmYellowContentDark
import com.example.ui.theme.WarmYellowDark
import com.example.ui.theme.WarmYellowLight
import com.example.ui.theme.WarmYellowOnDark
import com.example.ui.theme.isKiddoDarkTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return ""
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun formatSecondsShort(seconds: Int): String {
    if (seconds < 60) return "${seconds}s"
    val mins = seconds / 60
    return if (mins < 60) "${mins}m" else "${mins / 60}h ${mins % 60}m"
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    }
}

fun formatClockTime(hour: Int, minute: Int): String {
    val period = if (hour >= 12) "PM" else "AM"
    val displayHour = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format(Locale.US, "%d:%02d %s", displayHour, minute, period)
}

fun formatRelativeDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.US)
    return sdf.format(Date(timestamp))
}

data class CategoryVisual(
    val icon: ImageVector,
    val accent: Color,
    val onAccent: Color,
    val container: Color,
    val contentOnContainer: Color
)

@Composable
fun categoryVisual(iconKey: String, colorKey: String): CategoryVisual {
    val dark = isKiddoDarkTheme
    return categoryVisual(iconKey, colorKey, dark)
}

fun categoryVisual(iconKey: String, colorKey: String, darkTheme: Boolean): CategoryVisual {
    val icon = when (iconKey.lowercase()) {
        "cartoon" -> Icons.Rounded.SmartDisplay
        "learning" -> Icons.Rounded.School
        "rhymes" -> Icons.Rounded.ChildCare
        "stories" -> Icons.Rounded.AutoStories
        "animals" -> Icons.Rounded.Pets
        "music" -> Icons.Rounded.MusicNote
        else -> Icons.Rounded.Star
    }
    val (accent, onAccent, container, onContainer) = if (darkTheme) {
        when (colorKey.lowercase()) {
            "yellow" -> listOf(WarmYellowOnDark, DarkNavy, WarmYellowContainerDark, WarmYellowContentDark)
            "coral" -> listOf(CoralOnDark, DarkNavy, CoralContainerDark, CoralContentDark)
            "lavender" -> listOf(CategoryLavenderOnDark, DarkNavy, CategoryLavenderDark, CategoryLavenderContentDark)
            "green" -> listOf(CategoryGreenOnDark, DarkNavy, CategoryGreenDark, CategoryGreenContentDark)
            "mint" -> listOf(CategoryMintOnDark, DarkNavy, CategoryMintDark, CategoryMintContentDark)
            else -> listOf(SoftBlueOnDark, DarkNavy, SoftBlueContainerDark, SoftBlueContentDark)
        }
    } else {
        when (colorKey.lowercase()) {
            "yellow" -> listOf(WarmYellow, DarkNavy, WarmYellowLight, WarmYellowDark)
            "coral" -> listOf(CoralAccent, PureWhite, CoralLight, CoralDark)
            "lavender" -> listOf(CategoryLavender, PureWhite, CategoryLavenderLight, CategoryLavender)
            "green" -> listOf(CategoryGreen, PureWhite, CategoryGreenLight, CategoryGreen)
            "mint" -> listOf(CategoryMint, PureWhite, CategoryMintLight, CategoryMint)
            else -> listOf(SoftBlue, PureWhite, SoftBlueLight, SoftBlueDark)
        }
    }
    return CategoryVisual(
        icon = icon,
        accent = accent,
        onAccent = onAccent,
        container = container,
        contentOnContainer = onContainer
    )
}

val AvailableColorKeys = listOf("blue", "yellow", "coral", "lavender", "green", "mint")
val AvailableIconKeys = listOf("cartoon", "learning", "rhymes", "stories", "animals", "music", "star")
