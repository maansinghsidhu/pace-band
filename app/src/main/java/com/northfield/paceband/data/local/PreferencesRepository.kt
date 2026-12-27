package com.northfield.paceband.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.paceBandDataStore: DataStore<Preferences> by preferencesDataStore(name = "pace_band_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Daylight"),
    DARK("Night"),
}

data class UserPreferences(
    val useMetric: Boolean = true,
    val dynamicColorEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val proPreviewEnabled: Boolean = false,
    val activePlanId: String = "",
    val lastVdot: Double = 49.6,
    val lastCloudSyncMillis: Long = 0L,
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val USE_METRIC = booleanPreferencesKey("use_metric")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PRO_PREVIEW = booleanPreferencesKey("pro_preview")
        val ACTIVE_PLAN_ID = stringPreferencesKey("active_plan_id")
        val LAST_VDOT = doublePreferencesKey("last_vdot")
        val LAST_CLOUD_SYNC = longPreferencesKey("last_cloud_sync_millis")
    }

    val preferencesFlow: Flow<UserPreferences> = context.paceBandDataStore.data
        .map { prefs ->
            UserPreferences(
                useMetric = prefs[Keys.USE_METRIC] ?: true,
                dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: false,
                themeMode = ThemeMode.entries.find { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.SYSTEM,
                proPreviewEnabled = prefs[Keys.PRO_PREVIEW] ?: false,
                activePlanId = prefs[Keys.ACTIVE_PLAN_ID] ?: "",
                lastVdot = prefs[Keys.LAST_VDOT] ?: 49.6,
                lastCloudSyncMillis = prefs[Keys.LAST_CLOUD_SYNC] ?: 0L,
            )
        }
        .flowOn(Dispatchers.IO)

    suspend fun getSnapshot(): UserPreferences = withContext(Dispatchers.IO) {
        preferencesFlow.first()
    }

    suspend fun setUseMetric(useMetric: Boolean) {
        withContext(Dispatchers.IO) {
            context.paceBandDataStore.edit { it[Keys.USE_METRIC] = useMetric }
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            context.paceBandDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        withContext(Dispatchers.IO) {
            context.paceBandDataStore.edit { it[Keys.THEME_MODE] = mode.name }
        }
    }

    suspend fun setProPreviewEnabled(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            context.paceBandDataStore.edit { it[Keys.PRO_PREVIEW] = enabled }
        }
    }

    suspend fun setActivePlanId(planId: String) {
        withContext(Dispatchers.IO) {
            context.paceBandDataStore.edit { it[Keys.ACTIVE_PLAN_ID] = planId }
        }
    }

    suspend fun setLastVdot(vdot: Double) {
        withContext(Dispatchers.IO) {
            context.paceBandDataStore.edit { it[Keys.LAST_VDOT] = vdot }
        }
    }

    suspend fun setLastCloudSyncMillis(millis: Long) {
        withContext(Dispatchers.IO) {
            context.paceBandDataStore.edit { it[Keys.LAST_CLOUD_SYNC] = millis }
        }
    }
}
