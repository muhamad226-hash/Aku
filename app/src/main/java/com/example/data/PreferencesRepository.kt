package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.PrayerTimeSlot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.reminderDataStore by preferencesDataStore(name = "prayer_reminders")

class PreferencesRepository(private val context: Context) {

    private fun keyFor(slot: PrayerTimeSlot) = booleanPreferencesKey("reminder_${slot.key}")

    val reminderStates: Flow<Map<PrayerTimeSlot, Boolean>> =
        context.reminderDataStore.data.map { prefs ->
            PrayerTimeSlot.entries.associateWith { slot ->
                prefs[keyFor(slot)] ?: false
            }
        }

    suspend fun setReminderEnabled(slot: PrayerTimeSlot, enabled: Boolean) {
        context.reminderDataStore.edit { prefs ->
            prefs[keyFor(slot)] = enabled
        }
    }
}
