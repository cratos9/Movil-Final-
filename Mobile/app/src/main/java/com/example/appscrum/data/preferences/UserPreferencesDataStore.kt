package com.example.appscrum.data.preferences

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

private val Context.workflowDataStore by preferencesDataStore(name = "workflow_preferences")

class UserPreferencesDataStore(context: Context) {
    val dataStore = context.workflowDataStore
}