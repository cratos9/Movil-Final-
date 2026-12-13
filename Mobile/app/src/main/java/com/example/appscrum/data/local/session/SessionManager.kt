package com.example.appscrum.data.local.session

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.appscrum.data.local.security.TokenCipher
import kotlinx.coroutines.flow.first

private val Context.sessionDataStore by preferencesDataStore(name = "appscrum_session")

class SessionManager(context: Context) {

    private val dataStore = context.applicationContext.sessionDataStore

    companion object {
        private val ACCESS_TOKEN = stringPreferencesKey("access_token")
        private val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
    }

    suspend fun saveSession(accessToken: String, refreshToken: String) {

        val encryptedAccessToken = TokenCipher.encrypt(accessToken)
        val encryptedRefreshToken = TokenCipher.encrypt(refreshToken)

        dataStore.edit { preferences ->
            preferences[ACCESS_TOKEN] = encryptedAccessToken
            preferences[REFRESH_TOKEN] = encryptedRefreshToken
        }
    }

    suspend fun getAccessToken(): String? {

        val preferences = dataStore.data.first()
        return preferences[ACCESS_TOKEN]?.let { TokenCipher.decrypt(it) }
    }

    suspend fun getRefreshToken(): String? {

        val preferences = dataStore.data.first()
        return preferences[REFRESH_TOKEN]?.let { TokenCipher.decrypt(it) }
    }

    suspend fun clearSession() {

        dataStore.edit { preferences ->
            preferences.remove(ACCESS_TOKEN)
            preferences.remove(REFRESH_TOKEN)
        }
    }

    suspend fun hasSession(): Boolean {
        return getAccessToken() != null && getRefreshToken() != null
    }
}