package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ActivityType
import com.example.data.CampusFitRepository
import com.example.data.CampusFitTab
import com.example.data.CampusFitViewModel
import com.example.data.InputValidation
import com.example.data.MinutesValidationError
import com.example.data.MinutesValidationResult
import com.example.ui.theme.CampusFitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CampusFitRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var repository: CampusFitRepository

    private var fakeClockMillis: Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 31, 10, 15, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val prefs = context.getSharedPreferences(CampusFitRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        repository = CampusFitRepository(prefs)
    }

    private fun createViewModel(): CampusFitViewModel {
        return CampusFitViewModel(
            repository = repository,
            clock = { fakeClockMillis },
            startMidnightTicker = false,
        )
    }

    @Test
    fun `full checklist scenario via viewmodel and persistence`() {
        val vm = createViewModel()

        // 1. Start with empty data -> zero totals and seven labelled days
        with(vm.uiState.value) {
            assertEquals(0, todayActiveMinutes)
            assertEquals(0, todayWaterMl)
            assertEquals(0, weekTotalMinutes)
            assertEquals(30, goalMinutes)
            assertEquals(7, weekDays.size)
            assertTrue(weekDays.all { it.activeMinutes == 0 })
            assertTrue(isWeekEmpty)
        }

        // 2. Try blank, 0, -5 and 2.5 minutes -> no entry saved
        val blanks = vm.logActivity(ActivityType.WALKING, "")
        val zero = vm.logActivity(ActivityType.WALKING, "0")
        val negative = vm.logActivity(ActivityType.WALKING, "-5")
        val decimal = vm.logActivity(ActivityType.WALKING, "2.5")
        val tooHigh = vm.logActivity(ActivityType.WALKING, "1441")

        assertEquals(MinutesValidationResult.Invalid(MinutesValidationError.BLANK), blanks)
        assertEquals(MinutesValidationResult.Invalid(MinutesValidationError.OUT_OF_RANGE), zero)
        assertEquals(MinutesValidationResult.Invalid(MinutesValidationError.OUT_OF_RANGE), negative)
        assertEquals(MinutesValidationResult.Invalid(MinutesValidationError.NOT_WHOLE), decimal)
        assertEquals(MinutesValidationResult.Invalid(MinutesValidationError.OUT_OF_RANGE), tooHigh)
        assertTrue(vm.uiState.value.todayEntries.isEmpty())

        // 3. Add 12 minutes walking and 18 badminton -> 30 minutes today and this week
        assertTrue(vm.logActivity(ActivityType.WALKING, "12") is MinutesValidationResult.Valid)
        assertTrue(vm.logActivity(ActivityType.BADMINTON, "18") is MinutesValidationResult.Valid)
        with(vm.uiState.value) {
            assertEquals(30, todayActiveMinutes)
            assertEquals(30, weekTotalMinutes)
            assertEquals(2, todayEntries.size)
            assertEquals(1.0f, ringFraction, 0.0001f)
            assertEquals(100, ringPercent)
            assertTrue(isGoalReached)
        }

        // 4. Set goal to 20 -> full ring with 30 still displayed
        assertTrue(vm.updateGoal("20") is MinutesValidationResult.Valid)
        with(vm.uiState.value) {
            assertEquals(20, goalMinutes)
            assertEquals(30, todayActiveMinutes)
            assertEquals(1.0f, ringFraction, 0.0001f)
            assertEquals(100, ringPercent)
            assertTrue(isGoalReached)
        }

        // 5. Delete the walk -> 18 minutes and 90%
        val walkEntry = vm.uiState.value.todayEntries.first { it.type == ActivityType.WALKING }
        vm.deleteActivity(walkEntry.id)
        with(vm.uiState.value) {
            assertEquals(18, todayActiveMinutes)
            assertEquals(18, weekTotalMinutes)
            assertEquals(90, ringPercent)
            assertEquals(0.9f, ringFraction, 0.0001f)
            assertFalse(isGoalReached)
        }

        // 6. Add water twice and undo once -> 250 mL
        vm.addWater250Ml()
        vm.addWater250Ml()
        assertEquals(500, vm.uiState.value.todayWaterMl)
        vm.undoLastWaterToday()
        assertEquals(250, vm.uiState.value.todayWaterMl)
        assertEquals(1, vm.uiState.value.todayWaterCount)

        // 7. Close and reopen the app -> 18 minutes, 250 mL and goal of 20
        val reopened = createViewModel()
        with(reopened.uiState.value) {
            assertEquals(18, todayActiveMinutes)
            assertEquals(250, todayWaterMl)
            assertEquals(20, goalMinutes)
            assertEquals(90, ringPercent)
            assertEquals(18, weekTotalMinutes)
        }

        // 8. Cancel clear-all -> all entries remain
        reopened.openClearAllDialog()
        assertTrue(reopened.uiState.value.isClearAllDialogOpen)
        reopened.closeClearAllDialog()
        assertFalse(reopened.uiState.value.isClearAllDialogOpen)
        with(reopened.uiState.value) {
            assertEquals(18, todayActiveMinutes)
            assertEquals(250, todayWaterMl)
            assertEquals(20, goalMinutes)
        }
    }

    @Test
    fun `midnight rollover moves today to zero while keeping yesterday in week`() {
        val vm = createViewModel()
        vm.logActivity(ActivityType.WALKING, "12")
        vm.addWater250Ml()
        val oldTodayKey = vm.uiState.value.today.isoKey

        // Advance clock past midnight to next local day
        fakeClockMillis = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 1, 0, 1, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        vm.refreshDateIfChanged()

        with(vm.uiState.value) {
            assertEquals("2027-01-01", today.isoKey)
            assertEquals(0, todayActiveMinutes)
            assertEquals(0, todayWaterMl)
            assertEquals(12, weekTotalMinutes)
            val yesterdaySummary = weekDays.first { it.day.isoKey == oldTodayKey }
            assertEquals(12, yesterdaySummary.activeMinutes)
            assertEquals(250, yesterdaySummary.waterMl)
        }
    }

    @Test
    fun `undo delete restores activity and confirm clear resets state`() {
        val vm = createViewModel()
        vm.logActivity(ActivityType.GYM, "25")
        val entryId = vm.uiState.value.todayEntries.single().id

        vm.deleteActivity(entryId)
        assertEquals(0, vm.uiState.value.todayActiveMinutes)

        vm.undoDeleteActivity()
        assertEquals(25, vm.uiState.value.todayActiveMinutes)

        vm.updateGoal("45")
        vm.addWater250Ml()
        vm.clearAllData()

        with(vm.uiState.value) {
            assertEquals(0, todayActiveMinutes)
            assertEquals(0, todayWaterMl)
            assertEquals(InputValidation.DEFAULT_GOAL_MINUTES, goalMinutes)
            assertTrue(activities.isEmpty())
            assertTrue(waterEntries.isEmpty())
        }
    }

    @Test
    fun `compose ui flow validates input logs activities edits goal and switches to week`() {
        val vm = createViewModel()
        composeTestRule.setContent {
            CampusFitTheme {
                CampusFitApp(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        // Empty initial UI
        composeTestRule.onNodeWithTag("today_active_minutes_value", useUnmergedTree = true)
            .assertIsDisplayed()
        assertEquals(0, vm.uiState.value.todayActiveMinutes)
        assertEquals(0, vm.uiState.value.todayWaterMl)

        // Open sheet and test invalid input inline (blank, 0, -5, 2.5)
        composeTestRule.onNodeWithTag("today_scroll_list")
            .performScrollToNode(hasTestTag("log_activity_button"))
        composeTestRule.onNodeWithTag("log_activity_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("log_activity_save_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Enter the number of minutes.", useUnmergedTree = true)
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("log_activity_minutes_input").performTextInput("0")
        composeTestRule.onNodeWithTag("log_activity_save_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Enter a whole number from 1 to 1440.", useUnmergedTree = true)
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("log_activity_minutes_input").performTextClearance()
        composeTestRule.onNodeWithTag("log_activity_minutes_input").performTextInput("-5")
        composeTestRule.onNodeWithTag("log_activity_save_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Enter a whole number from 1 to 1440.", useUnmergedTree = true)
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("log_activity_minutes_input").performTextClearance()
        composeTestRule.onNodeWithTag("log_activity_minutes_input").performTextInput("2.5")
        composeTestRule.onNodeWithTag("log_activity_save_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Enter a whole number (no decimals).", useUnmergedTree = true)
            .assertIsDisplayed()

        // Fix to valid 12 walking
        composeTestRule.onNodeWithTag("log_activity_minutes_input").performTextClearance()
        composeTestRule.onNodeWithTag("log_activity_minutes_input").performTextInput("12")
        composeTestRule.onNodeWithTag("log_activity_save_button").performClick()
        composeTestRule.waitForIdle()

        // Add 18 badminton
        composeTestRule.onNodeWithTag("today_scroll_list")
            .performScrollToNode(hasTestTag("log_activity_button"))
        composeTestRule.onNodeWithTag("log_activity_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("activity_type_badminton").performClick()
        composeTestRule.onNodeWithTag("log_activity_minutes_input").performTextInput("18")
        composeTestRule.onNodeWithTag("log_activity_save_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(30, vm.uiState.value.todayActiveMinutes)
        composeTestRule.onNodeWithTag("today_scroll_list")
            .performScrollToNode(hasTestTag("today_progress_ring"))
        composeTestRule.onNodeWithText("30", useUnmergedTree = true).assertIsDisplayed()

        // Edit goal to 20 -> full ring with 30 still displayed
        composeTestRule.onNodeWithTag("edit_goal_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("goal_dialog_input").performTextClearance()
        composeTestRule.onNodeWithTag("goal_dialog_input").performTextInput("20")
        composeTestRule.onNodeWithTag("goal_dialog_save").performClick()
        composeTestRule.waitForIdle()
        assertEquals(20, vm.uiState.value.goalMinutes)
        assertEquals(30, vm.uiState.value.todayActiveMinutes)
        assertEquals(1.0f, vm.uiState.value.ringFraction, 0.0001f)
        composeTestRule.onNodeWithText("30", useUnmergedTree = true).assertIsDisplayed()

        // Switch to Week tab and confirm weekly total and 7 days exist
        composeTestRule.onNodeWithTag("tab_week").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("week_total_value").assertIsDisplayed()
        composeTestRule.onNodeWithText("30 min").assertIsDisplayed()
        assertEquals(7, vm.uiState.value.weekDays.size)

        // Tap clear-all then cancel -> data remains
        composeTestRule.onNodeWithTag("week_clear_all_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("clear_all_cancel_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("30 min").assertIsDisplayed()

        // Switch back to Today tab
        vm.selectTab(CampusFitTab.TODAY)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("30", useUnmergedTree = true).assertIsDisplayed()
    }
}
