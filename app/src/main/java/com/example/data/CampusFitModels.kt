package com.example.data

import androidx.annotation.StringRes
import com.example.R
import kotlin.math.roundToInt

enum class ActivityType(
    val storageKey: String,
    @StringRes val labelRes: Int,
) {
    WALKING("walking", R.string.activity_walking),
    CYCLING("cycling", R.string.activity_cycling),
    BADMINTON("badminton", R.string.activity_badminton),
    GYM("gym", R.string.activity_gym),
    OTHER("other", R.string.activity_other);

    companion object {
        fun fromStorageKey(key: String?): ActivityType {
            return entries.firstOrNull { it.storageKey == key } ?: OTHER
        }
    }
}

data class ActivityEntry(
    val id: String,
    val dateKey: String,
    val type: ActivityType,
    val minutes: Int,
    val createdAtMillis: Long,
)

data class WaterEntry(
    val id: String,
    val dateKey: String,
    val amountMl: Int = InputValidation.WATER_STEP_ML,
    val createdAtMillis: Long,
)

data class DaySummary(
    val day: LocalDay,
    val isToday: Boolean,
    val activeMinutes: Int,
    val waterMl: Int,
    val entries: List<ActivityEntry>,
)

enum class MinutesValidationError(@StringRes val activityMessageRes: Int, @StringRes val goalMessageRes: Int) {
    BLANK(
        activityMessageRes = R.string.error_minutes_blank,
        goalMessageRes = R.string.error_goal_blank,
    ),
    NOT_WHOLE(
        activityMessageRes = R.string.error_minutes_not_whole,
        goalMessageRes = R.string.error_goal_not_whole,
    ),
    OUT_OF_RANGE(
        activityMessageRes = R.string.error_minutes_range,
        goalMessageRes = R.string.error_goal_range,
    ),
}

sealed interface MinutesValidationResult {
    data class Valid(val minutes: Int) : MinutesValidationResult
    data class Invalid(val error: MinutesValidationError) : MinutesValidationResult
}

object InputValidation {
    const val MIN_MINUTES = 1
    const val MAX_MINUTES = 1440
    const val DEFAULT_GOAL_MINUTES = 30
    const val WATER_STEP_ML = 250

    private val signedIntegerRegex = Regex("^[+-]?\\d+$")

    fun validateWholeMinutes(rawInput: String): MinutesValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return MinutesValidationResult.Invalid(MinutesValidationError.BLANK)
        }
        if (!signedIntegerRegex.matches(trimmed)) {
            return MinutesValidationResult.Invalid(MinutesValidationError.NOT_WHOLE)
        }
        val parsed = trimmed.toIntOrNull()
            ?: return MinutesValidationResult.Invalid(MinutesValidationError.OUT_OF_RANGE)
        if (parsed !in MIN_MINUTES..MAX_MINUTES) {
            return MinutesValidationResult.Invalid(MinutesValidationError.OUT_OF_RANGE)
        }
        return MinutesValidationResult.Valid(parsed)
    }
}

object ProgressMath {
    fun ringFraction(activeMinutes: Int, goalMinutes: Int): Float {
        if (goalMinutes <= 0 || activeMinutes <= 0) return 0f
        return (activeMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Capped percentage (0..100) for the progress ring readout while the actual minutes stay uncapped.
     */
    fun ringPercent(activeMinutes: Int, goalMinutes: Int): Int {
        if (goalMinutes <= 0 || activeMinutes <= 0) return 0
        val raw = ((activeMinutes.toDouble() / goalMinutes.toDouble()) * 100.0).roundToInt()
        return raw.coerceIn(0, 100)
    }
}
