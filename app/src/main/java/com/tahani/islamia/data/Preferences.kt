package com.tahani.islamia.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore("settings")

class Preferences(private val context: Context) {
    private val fontKey = stringPreferencesKey("default_font")
    private val qualityKey = stringPreferencesKey("export_size")
    private val neverUpdateKey = booleanPreferencesKey("never_show_update")

    val font = context.settingsStore.data.map { it[fontKey] ?: "تجوّل" }
    val quality = context.settingsStore.data.map { it[qualityKey] ?: "قصة 1080 × 1920" }
    val neverUpdate = context.settingsStore.data.map { it[neverUpdateKey] ?: false }

    suspend fun setFont(value: String) { context.settingsStore.edit { it[fontKey] = value } }
    suspend fun setQuality(value: String) { context.settingsStore.edit { it[qualityKey] = value } }
    suspend fun setNeverUpdate(value: Boolean) { context.settingsStore.edit { it[neverUpdateKey] = value } }
}
