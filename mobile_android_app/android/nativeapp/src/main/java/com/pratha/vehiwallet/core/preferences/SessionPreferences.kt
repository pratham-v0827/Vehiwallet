package com.pratha.vehiwallet.core.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "session_preferences")

@Singleton
class SessionPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val rememberKey = booleanPreferencesKey("remember_me")
    private val installIdKey = stringPreferencesKey("app_install_id")

    val rememberMeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[rememberKey] ?: true
    }

    suspend fun setRememberMe(value: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[rememberKey] = value
        }
    }

    suspend fun getOrCreateInstallId(): String {
        val current = context.dataStore.data.map { prefs -> prefs[installIdKey] }.firstOrNull()
        if (!current.isNullOrBlank()) return current
        val generated = UUID.randomUUID().toString()
        context.dataStore.edit { prefs ->
            prefs[installIdKey] = generated
        }
        return generated
    }
}
