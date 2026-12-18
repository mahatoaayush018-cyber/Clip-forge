package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.AspectRatioPreset
import com.example.data.CaptionStyle
import com.example.data.HookMode
import com.example.data.HookStyle
import com.example.data.StudioPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "clipforge_prefs")

class SettingsStore(private val context: Context) {
    private object Keys {
        val DEFAULT_DURATION = intPreferencesKey("default_duration_sec")
        val DEFAULT_ASPECT_RATIO = stringPreferencesKey("default_aspect_ratio")
        val DEFAULT_HOOK_MODE = stringPreferencesKey("default_hook_mode")
        val DEFAULT_HOOK_STYLE = stringPreferencesKey("default_hook_style")
        val DEFAULT_CAPTION_STYLE = stringPreferencesKey("default_caption_style")
        val AUTO_SILENCE_REMOVAL = booleanPreferencesKey("auto_silence_removal")
        val AUTO_SPEAKER_TRACKING = booleanPreferencesKey("auto_speaker_tracking")
        val DYNAMIC_ZOOM = booleanPreferencesKey("dynamic_zoom")
        val SMOOTH_TRANSITIONS = booleanPreferencesKey("smooth_transitions")
        val WORD_BY_WORD_CAPTIONS = booleanPreferencesKey("word_by_word_captions")
        val SELF_HOSTED_BACKEND_URL = stringPreferencesKey("self_hosted_backend_url")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.studioDataStore.data.map { prefs ->
        StudioPreferences(
            defaultDurationSec = prefs[Keys.DEFAULT_DURATION] ?: 30,
            defaultAspectRatio = prefs[Keys.DEFAULT_ASPECT_RATIO]?.let {
                runCatching { AspectRatioPreset.valueOf(it) }.getOrNull()
            } ?: AspectRatioPreset.VERTICAL_9_16,
            defaultHookMode = prefs[Keys.DEFAULT_HOOK_MODE]?.let {
                runCatching { HookMode.valueOf(it) }.getOrNull()
            } ?: HookMode.BOTH,
            defaultHookStyle = prefs[Keys.DEFAULT_HOOK_STYLE]?.let {
                runCatching { HookStyle.valueOf(it) }.getOrNull()
            } ?: HookStyle.CURIOSITY,
            defaultCaptionStyle = prefs[Keys.DEFAULT_CAPTION_STYLE]?.let {
                runCatching { CaptionStyle.valueOf(it) }.getOrNull()
            } ?: CaptionStyle.STUDIO_POP,
            autoSilenceRemoval = prefs[Keys.AUTO_SILENCE_REMOVAL] ?: true,
            autoSpeakerTracking = prefs[Keys.AUTO_SPEAKER_TRACKING] ?: true,
            dynamicZoom = prefs[Keys.DYNAMIC_ZOOM] ?: true,
            smoothTransitions = prefs[Keys.SMOOTH_TRANSITIONS] ?: true,
            wordByWordCaptions = prefs[Keys.WORD_BY_WORD_CAPTIONS] ?: true,
            selfHostedBackendUrl = prefs[Keys.SELF_HOSTED_BACKEND_URL].orEmpty()
        )
    }

    suspend fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        context.studioDataStore.edit { prefs ->
            val current = StudioPreferences(
                defaultDurationSec = prefs[Keys.DEFAULT_DURATION] ?: 30,
                defaultAspectRatio = prefs[Keys.DEFAULT_ASPECT_RATIO]?.let {
                    runCatching { AspectRatioPreset.valueOf(it) }.getOrNull()
                } ?: AspectRatioPreset.VERTICAL_9_16,
                defaultHookMode = prefs[Keys.DEFAULT_HOOK_MODE]?.let {
                    runCatching { HookMode.valueOf(it) }.getOrNull()
                } ?: HookMode.BOTH,
                defaultHookStyle = prefs[Keys.DEFAULT_HOOK_STYLE]?.let {
                    runCatching { HookStyle.valueOf(it) }.getOrNull()
                } ?: HookStyle.CURIOSITY,
                defaultCaptionStyle = prefs[Keys.DEFAULT_CAPTION_STYLE]?.let {
                    runCatching { CaptionStyle.valueOf(it) }.getOrNull()
                } ?: CaptionStyle.STUDIO_POP,
                autoSilenceRemoval = prefs[Keys.AUTO_SILENCE_REMOVAL] ?: true,
                autoSpeakerTracking = prefs[Keys.AUTO_SPEAKER_TRACKING] ?: true,
                dynamicZoom = prefs[Keys.DYNAMIC_ZOOM] ?: true,
                smoothTransitions = prefs[Keys.SMOOTH_TRANSITIONS] ?: true,
                wordByWordCaptions = prefs[Keys.WORD_BY_WORD_CAPTIONS] ?: true,
                selfHostedBackendUrl = prefs[Keys.SELF_HOSTED_BACKEND_URL].orEmpty()
            )
            val updated = transform(current)
            prefs[Keys.DEFAULT_DURATION] = updated.defaultDurationSec
            prefs[Keys.DEFAULT_ASPECT_RATIO] = updated.defaultAspectRatio.name
            prefs[Keys.DEFAULT_HOOK_MODE] = updated.defaultHookMode.name
            prefs[Keys.DEFAULT_HOOK_STYLE] = updated.defaultHookStyle.name
            prefs[Keys.DEFAULT_CAPTION_STYLE] = updated.defaultCaptionStyle.name
            prefs[Keys.AUTO_SILENCE_REMOVAL] = updated.autoSilenceRemoval
            prefs[Keys.AUTO_SPEAKER_TRACKING] = updated.autoSpeakerTracking
            prefs[Keys.DYNAMIC_ZOOM] = updated.dynamicZoom
            prefs[Keys.SMOOTH_TRANSITIONS] = updated.smoothTransitions
            prefs[Keys.WORD_BY_WORD_CAPTIONS] = updated.wordByWordCaptions
            prefs[Keys.SELF_HOSTED_BACKEND_URL] = updated.selfHostedBackendUrl.trim()
        }
    }
}
