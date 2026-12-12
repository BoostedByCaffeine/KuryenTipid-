package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.kuryenTipidDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kuryentipid_preferences"
)

class PreferencesRepository(context: Context) {

    private val dataStore = context.applicationContext.kuryenTipidDataStore

    private val moshi: Moshi = Moshi.Builder()
        .add(PowerProfileJsonAdapter())
        .add(UsagePatternJsonAdapter())
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val stateAdapter = moshi.adapter(PersistedAppState::class.java)

    val appStateFlow: Flow<PersistedAppState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val rawJson = prefs[KEY_APP_STATE]
            if (rawJson.isNullOrBlank()) {
                AppliancePresets.defaultPersistedState()
            } else {
                runCatching { stateAdapter.fromJson(rawJson) }
                    .getOrNull()
                    ?: AppliancePresets.defaultPersistedState()
            }
        }

    suspend fun saveState(state: PersistedAppState) {
        val json = stateAdapter.toJson(state)
        dataStore.edit { prefs ->
            prefs[KEY_APP_STATE] = json
        }
    }

    companion object {
        private val KEY_APP_STATE = stringPreferencesKey("persisted_app_state_v1")
    }
}
