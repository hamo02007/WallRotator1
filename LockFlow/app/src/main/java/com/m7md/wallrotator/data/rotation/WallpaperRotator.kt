package com.m7md.wallrotator.data.rotation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.m7md.wallrotator.core.model.RotationTrigger
import com.m7md.wallrotator.core.model.WallpaperId
import com.m7md.wallrotator.core.model.WallpaperItem
import com.m7md.wallrotator.core.time.TimeSource
import com.m7md.wallrotator.data.library.LibraryCodec
import com.m7md.wallrotator.data.library.WallpaperFiles
import com.m7md.wallrotator.data.settings.PreferenceKeys
import com.m7md.wallrotator.data.settings.PreferencesMapper
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Read-decide-write in ONE DataStore transaction → never advances twice from the same state. */
@Singleton
class WallpaperRotator @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val files: WallpaperFiles,
    private val time: TimeSource,
    private val random: Random,
) {
    private val mutex = Mutex()

    suspend fun advance(): WallpaperItem? = mutex.withLock {
        var chosen: WallpaperItem? = null
        dataStore.edit { prefs -> chosen = step(prefs) }
        chosen
    }

    suspend fun advanceIfDue(toleranceMs: Long): WallpaperItem? = mutex.withLock {
        var chosen: WallpaperItem? = null
        dataStore.edit { prefs ->
            val rotation = PreferencesMapper.rotation(prefs)
            val next = prefs[PreferenceKeys.NEXT_ROTATION_AT] ?: 0L
            val due = rotation.enabled &&
                rotation.trigger is RotationTrigger.Every &&
                next > 0L &&
                time.nowMillis() >= next - toleranceMs
            if (due) chosen = step(prefs)
        }
        chosen
    }

    private fun step(prefs: MutablePreferences): WallpaperItem? {
        val items = LibraryCodec.decode(prefs[PreferenceKeys.LIBRARY_JSON])
        if (items.isEmpty()) return null
        val rotation = PreferencesMapper.rotation(prefs)
        val currentName = prefs[PreferenceKeys.CURRENT_WALLPAPER_URI]?.let { WallpaperFiles.fileNameOf(it) }
        val currentId = items.firstOrNull { it.fileName == currentName }?.id
        val bag = prefs[PreferenceKeys.SHUFFLE_BAG].orEmpty().map { WallpaperId(it) }.toSet()

        val decision = RotationPolicy.next(
            items = items.map { it.id },
            current = currentId,
            mode = rotation.mode,
            shownInCycle = bag,
            random = random,
        ) ?: return null
        val item = items.firstOrNull { it.id == decision.next } ?: return null

        val now = time.nowMillis()
        prefs[PreferenceKeys.CURRENT_WALLPAPER_URI] = files.uriStringOf(item)
        prefs[PreferenceKeys.SHUFFLE_BAG] = decision.shownInCycle.map { it.raw }.toSet()
        prefs[PreferenceKeys.LAST_ROTATION_AT] = now
        val trigger = rotation.trigger
        if (rotation.enabled && trigger is RotationTrigger.Every) {
            prefs[PreferenceKeys.NEXT_ROTATION_AT] = now + trigger.minutes * MILLIS_PER_MINUTE
        } else {
            prefs.remove(PreferenceKeys.NEXT_ROTATION_AT)
        }
        return item
    }

    companion object {
        private const val MILLIS_PER_MINUTE = 60_000L
        const val WORKER_TOLERANCE_MS: Long = 60_000L
        const val ALARM_TOLERANCE_MS: Long = 5_000L
        const val ENGINE_TOLERANCE_MS: Long = 1_000L
    }
}
