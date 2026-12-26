package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.parentSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kiddoflix_parent_settings"
)

enum class ThemeMode(val storageValue: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

data class CustomKidsChannel(
    val channelId: String,
    val displayName: String,
    val categoryId: String
)

data class ParentSettings(
    val hasPin: Boolean = false,
    val dailyLimitMinutes: Int = 60, // 0 = unlimited
    val todayWatchedSeconds: Int = 0,
    val usageDateKey: String = currentDateKey(),
    val bedtimeEnabled: Boolean = false,
    val bedtimeStartHour: Int = 20,
    val bedtimeStartMinute: Int = 0,
    val bedtimeEndHour: Int = 7,
    val bedtimeEndMinute: Int = 0,
    val autoPlayNext: Boolean = true,
    val allowExternalLinks: Boolean = false,
    val kidLockModeEnabled: Boolean = false,
    val failedPinAttempts: Int = 0,
    val pinLockoutUntilMs: Long = 0L,
    val wifiOnlyDownloads: Boolean = true,
    val hasDismissedParentTip: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultSleepTimerMinutes: Int = 0,
    val finishCurrentVideoEnabled: Boolean = true,
    val customKidsChannels: List<CustomKidsChannel> = emptyList(),
    val hiddenBuiltInChannelIds: Set<String> = emptySet(),
    val activeProfileId: Long = 1L,
    val profileWatchedSeconds: Map<Long, Int> = emptyMap(),
    val widgetFavoritesOnly: Boolean = false,
    val githubUpdateRepo: String = ParentPreferencesRepository.DEFAULT_GITHUB_REPO,
    val lastUpdateCheckMs: Long = 0L,
    val lastDownloadedApkSha: String = ""
) {
    val isPinLockedOut: Boolean
        get() = pinLockoutUntilMs > System.currentTimeMillis()

    val remainingSecondsToday: Int?
        get() {
            if (dailyLimitMinutes <= 0) return null
            val effectiveSeconds = if (usageDateKey == currentDateKey()) todayWatchedSeconds else 0
            return (dailyLimitMinutes * 60 - effectiveSeconds).coerceAtLeast(0)
        }

    val isDailyLimitReached: Boolean
        get() {
            val remaining = remainingSecondsToday ?: return false
            return remaining <= 0
        }

    val remainingMinutesToday: Int?
        get() {
            val remaining = remainingSecondsToday ?: return null
            return (remaining + 59) / 60
        }

    val isBedtimeNow: Boolean
        get() {
            if (!bedtimeEnabled) return false
            val cal = Calendar.getInstance()
            val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val start = bedtimeStartHour * 60 + bedtimeStartMinute
            val end = bedtimeEndHour * 60 + bedtimeEndMinute
            return if (start <= end) {
                nowMinutes in start until end
            } else {
                nowMinutes >= start || nowMinutes < end
            }
        }
}

fun currentDateKey(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date())
}

class ParentPreferencesRepository(private val context: Context) {

    private object Keys {
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val DAILY_LIMIT_MINUTES = intPreferencesKey("daily_limit_minutes")
        val TODAY_WATCHED_SECONDS = intPreferencesKey("today_watched_seconds")
        val USAGE_DATE_KEY = stringPreferencesKey("usage_date_key")
        val BEDTIME_ENABLED = booleanPreferencesKey("bedtime_enabled")
        val BEDTIME_START_HOUR = intPreferencesKey("bedtime_start_hour")
        val BEDTIME_START_MINUTE = intPreferencesKey("bedtime_start_minute")
        val BEDTIME_END_HOUR = intPreferencesKey("bedtime_end_hour")
        val BEDTIME_END_MINUTE = intPreferencesKey("bedtime_end_minute")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val ALLOW_EXTERNAL_LINKS = booleanPreferencesKey("allow_external_links")
        val KID_LOCK_MODE = booleanPreferencesKey("kid_lock_mode")
        val FAILED_PIN_ATTEMPTS = intPreferencesKey("failed_pin_attempts")
        val PIN_LOCKOUT_UNTIL_MS = longPreferencesKey("pin_lockout_until_ms")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val HAS_DISMISSED_PARENT_TIP = booleanPreferencesKey("has_dismissed_parent_tip")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_SLEEP_TIMER_MINUTES = intPreferencesKey("default_sleep_timer_minutes")
        val FINISH_CURRENT_VIDEO_ENABLED = booleanPreferencesKey("finish_current_video_enabled")
        val CUSTOM_KIDS_CHANNELS = stringPreferencesKey("custom_kids_channels_json")
        val HIDDEN_BUILTIN_CHANNEL_IDS = stringSetPreferencesKey("hidden_builtin_channel_ids")
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val PROFILE_WATCHED_JSON = stringPreferencesKey("profile_watched_seconds_json")
        val WIDGET_FAVORITES_ONLY = booleanPreferencesKey("widget_favorites_only")
        val GITHUB_UPDATE_REPO = stringPreferencesKey("github_update_repo")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val LAST_DOWNLOADED_APK_SHA = stringPreferencesKey("last_downloaded_apk_sha")
    }

    private val widgetPrefs by lazy {
        context.getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
    }

    val settings: Flow<ParentSettings> = context.parentSettingsDataStore.data.map { prefs ->
        val today = currentDateKey()
        val storedDate = prefs[Keys.USAGE_DATE_KEY] ?: today
        val activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID] ?: 1L
        val profileMap = decodeProfileWatched(prefs[Keys.PROFILE_WATCHED_JSON], today)
        val watchedSeconds = profileMap[activeProfileId]
            ?: if (activeProfileId == 1L && storedDate == today) prefs[Keys.TODAY_WATCHED_SECONDS] ?: 0 else 0
        ParentSettings(
            hasPin = !prefs[Keys.PIN_HASH].isNullOrBlank(),
            dailyLimitMinutes = prefs[Keys.DAILY_LIMIT_MINUTES] ?: 60,
            todayWatchedSeconds = watchedSeconds,
            usageDateKey = today,
            bedtimeEnabled = prefs[Keys.BEDTIME_ENABLED] ?: false,
            bedtimeStartHour = prefs[Keys.BEDTIME_START_HOUR] ?: 20,
            bedtimeStartMinute = prefs[Keys.BEDTIME_START_MINUTE] ?: 0,
            bedtimeEndHour = prefs[Keys.BEDTIME_END_HOUR] ?: 7,
            bedtimeEndMinute = prefs[Keys.BEDTIME_END_MINUTE] ?: 0,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            allowExternalLinks = prefs[Keys.ALLOW_EXTERNAL_LINKS] ?: false,
            kidLockModeEnabled = prefs[Keys.KID_LOCK_MODE] ?: false,
            failedPinAttempts = prefs[Keys.FAILED_PIN_ATTEMPTS] ?: 0,
            pinLockoutUntilMs = prefs[Keys.PIN_LOCKOUT_UNTIL_MS] ?: 0L,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY_DOWNLOADS] ?: true,
            hasDismissedParentTip = prefs[Keys.HAS_DISMISSED_PARENT_TIP] ?: false,
            themeMode = ThemeMode.fromStorage(prefs[Keys.THEME_MODE]),
            defaultSleepTimerMinutes = prefs[Keys.DEFAULT_SLEEP_TIMER_MINUTES] ?: 0,
            finishCurrentVideoEnabled = prefs[Keys.FINISH_CURRENT_VIDEO_ENABLED] ?: true,
            customKidsChannels = decodeCustomChannels(prefs[Keys.CUSTOM_KIDS_CHANNELS]),
            hiddenBuiltInChannelIds = prefs[Keys.HIDDEN_BUILTIN_CHANNEL_IDS] ?: emptySet(),
            activeProfileId = activeProfileId,
            profileWatchedSeconds = profileMap,
            widgetFavoritesOnly = prefs[Keys.WIDGET_FAVORITES_ONLY] ?: false,
            githubUpdateRepo = prefs[Keys.GITHUB_UPDATE_REPO]?.takeIf { it.isNotBlank() } ?: DEFAULT_GITHUB_REPO,
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
            lastDownloadedApkSha = prefs[Keys.LAST_DOWNLOADED_APK_SHA] ?: ""
        )
    }

    suspend fun setPin(pin: String) {
        val salt = generateSalt()
        val hash = hashPinPbkdf2(salt, pin, PBKDF2_ITERATIONS)
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = context.parentSettingsDataStore.data.first()
        val salt = prefs[Keys.PIN_SALT] ?: return false
        val expected = prefs[Keys.PIN_HASH] ?: return false
        if (expected.startsWith(PBKDF2_PREFIX)) {
            val parts = expected.split('$')
            val iterations = parts.getOrNull(1)?.toIntOrNull() ?: return false
            val expectedHex = parts.getOrNull(2) ?: return false
            val actualHex = pbkdf2Hex(salt, pin, iterations)
            return constantTimeEquals(actualHex, expectedHex)
        }
        // Backward compatibility: verify legacy single-round SHA-256 and upgrade on match
        val legacyActual = sha256Hex("$salt:$pin")
        val matches = constantTimeEquals(legacyActual, expected)
        if (matches) {
            setPin(pin)
        }
        return matches
    }

    suspend fun clearPin() {
        context.parentSettingsDataStore.edit { prefs ->
            prefs.remove(Keys.PIN_SALT)
            prefs.remove(Keys.PIN_HASH)
        }
    }

    suspend fun setDailyLimitMinutes(minutes: Int) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.DAILY_LIMIT_MINUTES] = minutes.coerceIn(0, 240)
        }
    }

    suspend fun addWatchedSeconds(seconds: Int, profileId: Long? = null) {
        if (seconds <= 0) return
        val today = currentDateKey()
        context.parentSettingsDataStore.edit { prefs ->
            val targetId = profileId ?: (prefs[Keys.ACTIVE_PROFILE_ID] ?: 1L)
            val map = decodeProfileWatched(prefs[Keys.PROFILE_WATCHED_JSON], today).toMutableMap()
            val prevForTarget = map[targetId]
                ?: if (targetId == 1L && prefs[Keys.USAGE_DATE_KEY] == today) {
                    prefs[Keys.TODAY_WATCHED_SECONDS] ?: 0
                } else 0
            map[targetId] = prevForTarget + seconds
            prefs[Keys.PROFILE_WATCHED_JSON] = encodeProfileWatched(today, map)
            prefs[Keys.USAGE_DATE_KEY] = today
            if (targetId == 1L) {
                prefs[Keys.TODAY_WATCHED_SECONDS] = map[targetId] ?: 0
            }
        }
    }

    suspend fun resetTodayUsage(profileId: Long? = null) {
        val today = currentDateKey()
        context.parentSettingsDataStore.edit { prefs ->
            val targetId = profileId ?: (prefs[Keys.ACTIVE_PROFILE_ID] ?: 1L)
            val map = decodeProfileWatched(prefs[Keys.PROFILE_WATCHED_JSON], today).toMutableMap()
            map[targetId] = 0
            prefs[Keys.PROFILE_WATCHED_JSON] = encodeProfileWatched(today, map)
            prefs[Keys.USAGE_DATE_KEY] = today
            if (targetId == 1L) {
                prefs[Keys.TODAY_WATCHED_SECONDS] = 0
            }
        }
    }

    suspend fun setActiveProfileId(profileId: Long) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE_ID] = profileId
        }
        widgetPrefs.edit().putLong(KEY_WIDGET_ACTIVE_PROFILE_ID, profileId).apply()
    }

    suspend fun setWidgetFavoritesOnly(enabled: Boolean) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.WIDGET_FAVORITES_ONLY] = enabled
        }
        widgetPrefs.edit().putBoolean(KEY_WIDGET_FAVORITES_ONLY, enabled).apply()
    }

    suspend fun setGithubUpdateRepo(repoSlug: String) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.GITHUB_UPDATE_REPO] = repoSlug.trim()
        }
    }

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_MS] = timestampMs
        }
    }

    suspend fun setLastDownloadedApkSha(sha: String) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.LAST_DOWNLOADED_APK_SHA] = sha.trim()
        }
    }

    suspend fun setBedtime(
        enabled: Boolean,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.BEDTIME_ENABLED] = enabled
            prefs[Keys.BEDTIME_START_HOUR] = startHour.coerceIn(0, 23)
            prefs[Keys.BEDTIME_START_MINUTE] = startMinute.coerceIn(0, 59)
            prefs[Keys.BEDTIME_END_HOUR] = endHour.coerceIn(0, 23)
            prefs[Keys.BEDTIME_END_MINUTE] = endMinute.coerceIn(0, 59)
        }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.AUTO_PLAY_NEXT] = enabled
        }
    }

    suspend fun setAllowExternalLinks(enabled: Boolean) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.ALLOW_EXTERNAL_LINKS] = enabled
        }
    }

    suspend fun setKidLockModeEnabled(enabled: Boolean) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.KID_LOCK_MODE] = enabled
        }
    }

    suspend fun setFinishCurrentVideoEnabled(enabled: Boolean) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.FINISH_CURRENT_VIDEO_ENABLED] = enabled
        }
    }

    suspend fun addCustomKidsChannel(channel: CustomKidsChannel) {
        context.parentSettingsDataStore.edit { prefs ->
            val current = decodeCustomChannels(prefs[Keys.CUSTOM_KIDS_CHANNELS])
                .filterNot { it.channelId == channel.channelId }
                .toMutableList()
            current.add(channel)
            prefs[Keys.CUSTOM_KIDS_CHANNELS] = encodeCustomChannels(current)
        }
    }

    suspend fun removeCustomKidsChannel(channelId: String) {
        context.parentSettingsDataStore.edit { prefs ->
            val updated = decodeCustomChannels(prefs[Keys.CUSTOM_KIDS_CHANNELS])
                .filterNot { it.channelId == channelId }
            prefs[Keys.CUSTOM_KIDS_CHANNELS] = encodeCustomChannels(updated)
        }
    }

    suspend fun setBuiltInChannelHidden(channelId: String, hidden: Boolean) {
        context.parentSettingsDataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_BUILTIN_CHANNEL_IDS] ?: emptySet()).toMutableSet()
            if (hidden) current.add(channelId) else current.remove(channelId)
            prefs[Keys.HIDDEN_BUILTIN_CHANNEL_IDS] = current
        }
    }

    suspend fun recordFailedPinAttempt(): Long {
        var lockoutUntil = 0L
        context.parentSettingsDataStore.edit { prefs ->
            val nextAttempts = (prefs[Keys.FAILED_PIN_ATTEMPTS] ?: 0) + 1
            if (nextAttempts >= MAX_PIN_ATTEMPTS) {
                lockoutUntil = System.currentTimeMillis() + PIN_LOCKOUT_DURATION_MS
                prefs[Keys.FAILED_PIN_ATTEMPTS] = 0
                prefs[Keys.PIN_LOCKOUT_UNTIL_MS] = lockoutUntil
            } else {
                prefs[Keys.FAILED_PIN_ATTEMPTS] = nextAttempts
            }
        }
        return lockoutUntil
    }

    suspend fun resetPinFailures() {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.FAILED_PIN_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.WIFI_ONLY_DOWNLOADS] = enabled
        }
    }

    suspend fun dismissParentTip() {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.HAS_DISMISSED_PARENT_TIP] = true
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.storageValue
        }
    }

    suspend fun setDefaultSleepTimerMinutes(minutes: Int) {
        val allowed = if (minutes in listOf(0, 15, 30, 45)) minutes else 0
        context.parentSettingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_SLEEP_TIMER_MINUTES] = allowed
        }
    }

    suspend fun isWifiOnlyDownloadsEnabled(): Boolean =
        context.parentSettingsDataStore.data.first()[Keys.WIFI_ONLY_DOWNLOADS] ?: true

    companion object {
        const val DEFAULT_GITHUB_REPO = "tanojsaipraveen/KiddoFlix"
        const val MAX_PIN_ATTEMPTS = 5
        const val PIN_LOCKOUT_DURATION_MS = 30_000L
        private const val PBKDF2_PREFIX = "pbkdf2$"
        private const val PBKDF2_ITERATIONS = 100_000
        private const val PBKDF2_KEY_BITS = 256
        const val WIDGET_PREFS_NAME = "kiddoflix_widget_prefs"
        const val KEY_WIDGET_ACTIVE_PROFILE_ID = "active_profile_id"
        const val KEY_WIDGET_FAVORITES_ONLY = "widget_favorites_only"

        fun isWidgetFavoritesOnlySync(context: Context): Boolean =
            context.getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_WIDGET_FAVORITES_ONLY, false)

        fun getWidgetActiveProfileIdSync(context: Context): Long =
            context.getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_WIDGET_ACTIVE_PROFILE_ID, 1L)
    }

    private fun decodeProfileWatched(json: String?, today: String): Map<Long, Int> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(json)
            if (root.optString("date") != today) return emptyMap()
            val counts = root.optJSONObject("counts") ?: return emptyMap()
            buildMap {
                val keys = counts.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val id = key.toLongOrNull() ?: continue
                    put(id, counts.optInt(key, 0).coerceAtLeast(0))
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeProfileWatched(today: String, map: Map<Long, Int>): String {
        val counts = JSONObject()
        map.forEach { (id, secs) ->
            counts.put(id.toString(), secs.coerceAtLeast(0))
        }
        return JSONObject()
            .put("date", today)
            .put("counts", counts)
            .toString()
    }

    private fun decodeCustomChannels(json: String?): List<CustomKidsChannel> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    val cat = obj.optString("category").trim().ifBlank { "rhymes" }
                    if (id.isNotEmpty() && name.isNotEmpty()) {
                        add(CustomKidsChannel(id, name, cat))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeCustomChannels(channels: List<CustomKidsChannel>): String {
        val array = JSONArray()
        channels.forEach { channel ->
            val obj = JSONObject()
                .put("id", channel.channelId)
                .put("name", channel.displayName)
                .put("category", channel.categoryId)
            array.put(obj)
        }
        return array.toString()
    }

    private fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun hashPinPbkdf2(salt: String, pin: String, iterations: Int): String =
        "$PBKDF2_PREFIX$iterations$${pbkdf2Hex(salt, pin, iterations)}"

    private fun pbkdf2Hex(salt: String, pin: String, iterations: Int): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt.toByteArray(Charsets.UTF_8), iterations, PBKDF2_KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded.joinToString("") { "%02x".format(it) }
        } finally {
            spec.clearPassword()
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
}
