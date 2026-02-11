package com.pratha.vehiwallet.core.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "session_preferences")

@Singleton
class SessionPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val rememberKey = booleanPreferencesKey("remember_me")

    val rememberMeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[rememberKey] ?: true
    }

    suspend fun setRememberMe(value: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[rememberKey] = value
        }
    }
}
