package com.example.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class PersistedCampusFitState(
    val goalMinutes: Int = InputValidation.DEFAULT_GOAL_MINUTES,
    val activities: List<ActivityEntry> = emptyList(),
    val waterEntries: List<WaterEntry> = emptyList(),
)

/**
 * Local-only persistence using SharedPreferences and org.json.
 * No network calls, accounts, or permissions required.
 */
class CampusFitRepository(
    private val sharedPreferences: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun load(): PersistedCampusFitState {
        val rawJson = sharedPreferences.getString(KEY_STATE_JSON, null)
            ?: return PersistedCampusFitState()
        return try {
            decodeState(rawJson)
        } catch (_: JSONException) {
            PersistedCampusFitState()
        }
    }

    fun save(state: PersistedCampusFitState) {
        val encoded = encodeState(state)
        sharedPreferences.edit()
            .putString(KEY_STATE_JSON, encoded)
            .commit()
    }

    fun clear(): PersistedCampusFitState {
        val empty = PersistedCampusFitState()
        sharedPreferences.edit()
            .remove(KEY_STATE_JSON)
            .commit()
        return empty
    }

    internal fun encodeState(state: PersistedCampusFitState): String {
        val root = JSONObject()
        root.put(FIELD_GOAL_MINUTES, state.goalMinutes)

        val activitiesArray = JSONArray()
        state.activities.forEach { entry ->
            val obj = JSONObject().apply {
                put(FIELD_ID, entry.id)
                put(FIELD_DATE_KEY, entry.dateKey)
                put(FIELD_TYPE, entry.type.storageKey)
                put(FIELD_MINUTES, entry.minutes)
                put(FIELD_CREATED_AT, entry.createdAtMillis)
            }
            activitiesArray.put(obj)
        }
        root.put(FIELD_ACTIVITIES, activitiesArray)

        val waterArray = JSONArray()
        state.waterEntries.forEach { water ->
            val obj = JSONObject().apply {
                put(FIELD_ID, water.id)
                put(FIELD_DATE_KEY, water.dateKey)
                put(FIELD_AMOUNT_ML, water.amountMl)
                put(FIELD_CREATED_AT, water.createdAtMillis)
            }
            waterArray.put(obj)
        }
        root.put(FIELD_WATER_ENTRIES, waterArray)
        return root.toString()
    }

    internal fun decodeState(rawJson: String): PersistedCampusFitState {
        val root = JSONObject(rawJson)
        val rawGoal = root.optInt(FIELD_GOAL_MINUTES, InputValidation.DEFAULT_GOAL_MINUTES)
        val safeGoal = if (rawGoal in InputValidation.MIN_MINUTES..InputValidation.MAX_MINUTES) {
            rawGoal
        } else {
            InputValidation.DEFAULT_GOAL_MINUTES
        }

        val activities = mutableListOf<ActivityEntry>()
        val activitiesArray = root.optJSONArray(FIELD_ACTIVITIES) ?: JSONArray()
        for (i in 0 until activitiesArray.length()) {
            val obj = activitiesArray.optJSONObject(i) ?: continue
            val id = obj.optString(FIELD_ID)
            val dateKey = obj.optString(FIELD_DATE_KEY)
            val minutes = obj.optInt(FIELD_MINUTES, 0)
            if (id.isNotBlank() && LocalDay.fromIsoKey(dateKey) != null && minutes in InputValidation.MIN_MINUTES..InputValidation.MAX_MINUTES) {
                activities.add(
                    ActivityEntry(
                        id = id,
                        dateKey = dateKey,
                        type = ActivityType.fromStorageKey(obj.optString(FIELD_TYPE)),
                        minutes = minutes,
                        createdAtMillis = obj.optLong(FIELD_CREATED_AT, 0L),
                    ),
                )
            }
        }

        val waterEntries = mutableListOf<WaterEntry>()
        val waterArray = root.optJSONArray(FIELD_WATER_ENTRIES) ?: JSONArray()
        for (i in 0 until waterArray.length()) {
            val obj = waterArray.optJSONObject(i) ?: continue
            val id = obj.optString(FIELD_ID)
            val dateKey = obj.optString(FIELD_DATE_KEY)
            val amountMl = obj.optInt(FIELD_AMOUNT_ML, InputValidation.WATER_STEP_ML)
            if (id.isNotBlank() && LocalDay.fromIsoKey(dateKey) != null && amountMl > 0) {
                waterEntries.add(
                    WaterEntry(
                        id = id,
                        dateKey = dateKey,
                        amountMl = amountMl,
                        createdAtMillis = obj.optLong(FIELD_CREATED_AT, 0L),
                    ),
                )
            }
        }

        return PersistedCampusFitState(
            goalMinutes = safeGoal,
            activities = activities,
            waterEntries = waterEntries,
        )
    }

    companion object {
        const val PREFS_NAME = "campusfit_prefs"
        private const val KEY_STATE_JSON = "campusfit_state_v1"
        private const val FIELD_GOAL_MINUTES = "goalMinutes"
        private const val FIELD_ACTIVITIES = "activities"
        private const val FIELD_WATER_ENTRIES = "waterEntries"
        private const val FIELD_ID = "id"
        private const val FIELD_DATE_KEY = "dateKey"
        private const val FIELD_TYPE = "type"
        private const val FIELD_MINUTES = "minutes"
        private const val FIELD_AMOUNT_ML = "amountMl"
        private const val FIELD_CREATED_AT = "createdAtMillis"
    }
}
