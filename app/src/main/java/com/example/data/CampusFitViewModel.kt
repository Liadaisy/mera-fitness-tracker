package com.example.data

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

enum class CampusFitTab {
    TODAY,
    WEEK,
}

data class CampusFitUiState(
    val today: LocalDay,
    val goalMinutes: Int = InputValidation.DEFAULT_GOAL_MINUTES,
    val activities: List<ActivityEntry> = emptyList(),
    val waterEntries: List<WaterEntry> = emptyList(),
    val selectedTab: CampusFitTab = CampusFitTab.TODAY,
    val selectedDayKey: String = today.isoKey,
    val isLogSheetOpen: Boolean = false,
    val isGoalDialogOpen: Boolean = false,
    val isClearAllDialogOpen: Boolean = false,
    val lastDeletedActivity: ActivityEntry? = null,
) {
    val todayEntries: List<ActivityEntry>
        get() = activities
            .filter { it.dateKey == today.isoKey }
            .sortedByDescending { it.createdAtMillis }

    val todayActiveMinutes: Int
        get() = activities
            .filter { it.dateKey == today.isoKey }
            .sumOf { it.minutes }

    val todayWaterEntries: List<WaterEntry>
        get() = waterEntries.filter { it.dateKey == today.isoKey }

    val todayWaterMl: Int
        get() = todayWaterEntries.sumOf { it.amountMl }

    val todayWaterCount: Int
        get() = todayWaterEntries.size

    val canUndoWaterToday: Boolean
        get() = todayWaterEntries.isNotEmpty()

    val ringFraction: Float
        get() = ProgressMath.ringFraction(todayActiveMinutes, goalMinutes)

    val ringPercent: Int
        get() = ProgressMath.ringPercent(todayActiveMinutes, goalMinutes)

    val isGoalReached: Boolean
        get() = todayActiveMinutes >= goalMinutes

    val remainingMinutes: Int
        get() = (goalMinutes - todayActiveMinutes).coerceAtLeast(0)

    val weekDays: List<DaySummary>
        get() {
            val days = LocalDay.lastSevenDays(today)
            return days.map { day ->
                val dayEntries = activities
                    .filter { it.dateKey == day.isoKey }
                    .sortedByDescending { it.createdAtMillis }
                val dayWaterMl = waterEntries
                    .filter { it.dateKey == day.isoKey }
                    .sumOf { it.amountMl }
                DaySummary(
                    day = day,
                    isToday = day.isoKey == today.isoKey,
                    activeMinutes = dayEntries.sumOf { it.minutes },
                    waterMl = dayWaterMl,
                    entries = dayEntries,
                )
            }
        }

    val weekTotalMinutes: Int
        get() = weekDays.sumOf { it.activeMinutes }

    val weekDailyAverageMinutes: Int
        get() = if (weekDays.isEmpty()) 0 else weekTotalMinutes / weekDays.size

    val weekMaxMinutes: Int
        get() = maxOf(goalMinutes, weekDays.maxOfOrNull { it.activeMinutes } ?: 0, 1)

    val isWeekEmpty: Boolean
        get() = weekDays.all { it.activeMinutes == 0 && it.waterMl == 0 }

    val selectedDaySummary: DaySummary
        get() {
            val summaries = weekDays
            return summaries.firstOrNull { it.day.isoKey == selectedDayKey } ?: summaries.last()
        }
}

class CampusFitViewModel(
    private val repository: CampusFitRepository,
    private val clock: () -> Long = { System.currentTimeMillis() },
    startMidnightTicker: Boolean = true,
) : ViewModel() {

    private val initialDay = LocalDay.today(clock())
    private val persisted = repository.load()

    private val _uiState = MutableStateFlow(
        CampusFitUiState(
            today = initialDay,
            goalMinutes = persisted.goalMinutes,
            activities = persisted.activities,
            waterEntries = persisted.waterEntries,
            selectedDayKey = initialDay.isoKey,
        ),
    )
    val uiState: StateFlow<CampusFitUiState> = _uiState.asStateFlow()

    // Monotonic timestamp guard so entries logged in the same millisecond keep deterministic order
    private var lastGeneratedMillis: Long = 0L

    init {
        if (startMidnightTicker) {
            scheduleMidnightRefresh()
        }
    }

    private fun nextTimestamp(): Long {
        val now = clock()
        val adjusted = if (now <= lastGeneratedMillis) lastGeneratedMillis + 1L else now
        lastGeneratedMillis = adjusted
        return adjusted
    }

    private fun scheduleMidnightRefresh() {
        viewModelScope.launch {
            while (isActive) {
                val waitMillis = LocalDay.millisUntilNextMidnight(clock()) + 50L
                delay(waitMillis)
                refreshDateIfChanged()
            }
        }
    }

    fun refreshDateIfChanged() {
        val currentToday = LocalDay.today(clock())
        _uiState.update { state ->
            if (state.today == currentToday) {
                state
            } else {
                val newWeekKeys = LocalDay.lastSevenDays(currentToday).map { it.isoKey }.toSet()
                val updatedSelectedDay = if (
                    state.selectedDayKey == state.today.isoKey ||
                    state.selectedDayKey !in newWeekKeys
                ) {
                    currentToday.isoKey
                } else {
                    state.selectedDayKey
                }
                state.copy(
                    today = currentToday,
                    selectedDayKey = updatedSelectedDay,
                )
            }
        }
    }

    fun selectTab(tab: CampusFitTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectDay(dayKey: String) {
        _uiState.update { it.copy(selectedDayKey = dayKey) }
    }

    fun openLogSheet() {
        _uiState.update { it.copy(isLogSheetOpen = true) }
    }

    fun closeLogSheet() {
        _uiState.update { it.copy(isLogSheetOpen = false) }
    }

    fun openGoalDialog() {
        _uiState.update { it.copy(isGoalDialogOpen = true) }
    }

    fun closeGoalDialog() {
        _uiState.update { it.copy(isGoalDialogOpen = false) }
    }

    fun openClearAllDialog() {
        _uiState.update { it.copy(isClearAllDialogOpen = true) }
    }

    fun closeClearAllDialog() {
        _uiState.update { it.copy(isClearAllDialogOpen = false) }
    }

    /**
     * Validates input and logs a single activity for today.
     * Returns the validation result so the sheet can show inline errors or close cleanly on success.
     */
    fun logActivity(type: ActivityType, rawMinutes: String): MinutesValidationResult {
        val result = InputValidation.validateWholeMinutes(rawMinutes)
        if (result !is MinutesValidationResult.Valid) {
            return result
        }

        val currentDay = LocalDay.today(clock())
        val entry = ActivityEntry(
            id = UUID.randomUUID().toString(),
            dateKey = currentDay.isoKey,
            type = type,
            minutes = result.minutes,
            createdAtMillis = nextTimestamp(),
        )

        var stateToSave: PersistedCampusFitState? = null
        _uiState.update { state ->
            val updatedActivities = state.activities + entry
            stateToSave = PersistedCampusFitState(
                goalMinutes = state.goalMinutes,
                activities = updatedActivities,
                waterEntries = state.waterEntries,
            )
            state.copy(
                today = currentDay,
                activities = updatedActivities,
                isLogSheetOpen = false,
            )
        }
        stateToSave?.let(repository::save)
        return result
    }

    fun deleteActivity(entryId: String): ActivityEntry? {
        var removedEntry: ActivityEntry? = null
        var stateToSave: PersistedCampusFitState? = null
        _uiState.update { state ->
            val target = state.activities.firstOrNull { it.id == entryId } ?: return@update state
            removedEntry = target
            val updatedActivities = state.activities.filterNot { it.id == entryId }
            stateToSave = PersistedCampusFitState(
                goalMinutes = state.goalMinutes,
                activities = updatedActivities,
                waterEntries = state.waterEntries,
            )
            state.copy(
                activities = updatedActivities,
                lastDeletedActivity = target,
            )
        }
        stateToSave?.let(repository::save)
        return removedEntry
    }

    fun undoDeleteActivity() {
        var stateToSave: PersistedCampusFitState? = null
        _uiState.update { state ->
            val deleted = state.lastDeletedActivity ?: return@update state
            if (state.activities.any { it.id == deleted.id }) {
                return@update state.copy(lastDeletedActivity = null)
            }
            val updatedActivities = state.activities + deleted
            stateToSave = PersistedCampusFitState(
                goalMinutes = state.goalMinutes,
                activities = updatedActivities,
                waterEntries = state.waterEntries,
            )
            state.copy(
                activities = updatedActivities,
                lastDeletedActivity = null,
            )
        }
        stateToSave?.let(repository::save)
    }

    fun clearLastDeletedActivity() {
        _uiState.update { it.copy(lastDeletedActivity = null) }
    }

    fun addWater250Ml() {
        val currentDay = LocalDay.today(clock())
        val entry = WaterEntry(
            id = UUID.randomUUID().toString(),
            dateKey = currentDay.isoKey,
            amountMl = InputValidation.WATER_STEP_ML,
            createdAtMillis = nextTimestamp(),
        )
        var stateToSave: PersistedCampusFitState? = null
        _uiState.update { state ->
            val updatedWater = state.waterEntries + entry
            stateToSave = PersistedCampusFitState(
                goalMinutes = state.goalMinutes,
                activities = state.activities,
                waterEntries = updatedWater,
            )
            state.copy(
                today = currentDay,
                waterEntries = updatedWater,
            )
        }
        stateToSave?.let(repository::save)
    }

    fun undoLastWaterToday() {
        var stateToSave: PersistedCampusFitState? = null
        _uiState.update { state ->
            val currentToday = state.today.isoKey
            val lastTodayWater = state.waterEntries
                .filter { it.dateKey == currentToday }
                .maxByOrNull { it.createdAtMillis }
                ?: return@update state
            val updatedWater = state.waterEntries.filterNot { it.id == lastTodayWater.id }
            stateToSave = PersistedCampusFitState(
                goalMinutes = state.goalMinutes,
                activities = state.activities,
                waterEntries = updatedWater,
            )
            state.copy(waterEntries = updatedWater)
        }
        stateToSave?.let(repository::save)
    }

    fun updateGoal(rawMinutes: String): MinutesValidationResult {
        val result = InputValidation.validateWholeMinutes(rawMinutes)
        if (result !is MinutesValidationResult.Valid) {
            return result
        }
        var stateToSave: PersistedCampusFitState? = null
        _uiState.update { state ->
            stateToSave = PersistedCampusFitState(
                goalMinutes = result.minutes,
                activities = state.activities,
                waterEntries = state.waterEntries,
            )
            state.copy(
                goalMinutes = result.minutes,
                isGoalDialogOpen = false,
            )
        }
        stateToSave?.let(repository::save)
        return result
    }

    fun clearAllData() {
        val empty = repository.clear()
        val currentDay = LocalDay.today(clock())
        _uiState.update { state ->
            state.copy(
                today = currentDay,
                goalMinutes = empty.goalMinutes,
                activities = empty.activities,
                waterEntries = empty.waterEntries,
                selectedDayKey = currentDay.isoKey,
                isClearAllDialogOpen = false,
                lastDeletedActivity = null,
            )
        }
    }

    class Factory(
        private val repository: CampusFitRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CampusFitViewModel(repository = repository) as T
        }
    }
}
