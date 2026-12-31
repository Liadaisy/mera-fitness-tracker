package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.CampusFitRepository
import com.example.data.CampusFitTab
import com.example.data.CampusFitViewModel
import com.example.ui.components.ClearAllConfirmDialog
import com.example.ui.components.EditGoalDialog
import com.example.ui.components.LogActivitySheet
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.WeekScreen
import com.example.ui.theme.CampusFitTheme
import com.example.ui.theme.PastelBackground
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barColor = PastelBackground.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(barColor, barColor),
            navigationBarStyle = SystemBarStyle.light(barColor, barColor),
        )
        setContent {
            CampusFitTheme {
                val context = LocalContext.current
                val viewModel: CampusFitViewModel = viewModel(
                    factory = CampusFitViewModel.Factory(CampusFitRepository(context)),
                )
                CampusFitApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun CampusFitApp(
    viewModel: CampusFitViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh today's date whenever the app returns to the foreground (e.g., after midnight)
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDateIfChanged()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Back button from Week returns cleanly to Today
    BackHandler(enabled = uiState.selectedTab == CampusFitTab.WEEK) {
        viewModel.selectTab(CampusFitTab.TODAY)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState)
            },
            bottomBar = {
                if (!useRail) {
                    CampusFitBottomBar(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = viewModel::selectTab,
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                if (useRail) {
                    CampusFitNavigationRail(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = viewModel::selectTab,
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (uiState.selectedTab) {
                        CampusFitTab.TODAY -> {
                            TodayScreen(
                                uiState = uiState,
                                onLogActivityClick = viewModel::openLogSheet,
                                onEditGoalClick = viewModel::openGoalDialog,
                                onAddWaterClick = viewModel::addWater250Ml,
                                onUndoWaterClick = viewModel::undoLastWaterToday,
                                onDeleteActivityClick = { entry ->
                                    val removed = viewModel.deleteActivity(entry.id)
                                    if (removed != null) {
                                        val message = context.getString(
                                            R.string.entry_deleted_snackbar,
                                            context.getString(removed.type.labelRes),
                                            removed.minutes,
                                        )
                                        val undoLabel = context.getString(R.string.snackbar_undo)
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val result = snackbarHostState.showSnackbar(
                                                message = message,
                                                actionLabel = undoLabel,
                                                duration = SnackbarDuration.Short,
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                viewModel.undoDeleteActivity()
                                            } else {
                                                viewModel.clearLastDeletedActivity()
                                            }
                                        }
                                    }
                                },
                                onClearAllClick = viewModel::openClearAllDialog,
                            )
                        }

                        CampusFitTab.WEEK -> {
                            WeekScreen(
                                uiState = uiState,
                                onSelectDay = viewModel::selectDay,
                                onClearAllClick = viewModel::openClearAllDialog,
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.isLogSheetOpen) {
        LogActivitySheet(
            onDismiss = viewModel::closeLogSheet,
            onSave = viewModel::logActivity,
        )
    }

    if (uiState.isGoalDialogOpen) {
        EditGoalDialog(
            currentGoalMinutes = uiState.goalMinutes,
            onDismiss = viewModel::closeGoalDialog,
            onSave = viewModel::updateGoal,
        )
    }

    if (uiState.isClearAllDialogOpen) {
        ClearAllConfirmDialog(
            onDismiss = viewModel::closeClearAllDialog,
            onConfirmClear = {
                viewModel.clearAllData()
                val clearedMessage = context.getString(R.string.clear_all_done_snackbar)
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = clearedMessage,
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
    }
}

@Composable
private fun CampusFitBottomBar(
    selectedTab: CampusFitTab,
    onSelectTab: (CampusFitTab) -> Unit,
) {
    androidx.compose.foundation.layout.Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars,
        ) {
            NavigationBarItem(
                selected = selectedTab == CampusFitTab.TODAY,
                onClick = { onSelectTab(CampusFitTab.TODAY) },
                icon = {
                    Icon(
                        imageVector = if (selectedTab == CampusFitTab.TODAY) {
                            Icons.Filled.Today
                        } else {
                            Icons.Outlined.Today
                        },
                        contentDescription = null,
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.tab_today),
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("tab_today"),
            )

            NavigationBarItem(
                selected = selectedTab == CampusFitTab.WEEK,
                onClick = { onSelectTab(CampusFitTab.WEEK) },
                icon = {
                    Icon(
                        imageVector = if (selectedTab == CampusFitTab.WEEK) {
                            Icons.Filled.BarChart
                        } else {
                            Icons.Outlined.BarChart
                        },
                        contentDescription = null,
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.tab_week),
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("tab_week"),
            )
        }
    }
}

@Composable
private fun CampusFitNavigationRail(
    selectedTab: CampusFitTab,
    onSelectTab: (CampusFitTab) -> Unit,
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        NavigationRailItem(
            selected = selectedTab == CampusFitTab.TODAY,
            onClick = { onSelectTab(CampusFitTab.TODAY) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == CampusFitTab.TODAY) {
                        Icons.Filled.Today
                    } else {
                        Icons.Outlined.Today
                    },
                    contentDescription = null,
                )
            },
            label = { Text(stringResource(R.string.tab_today)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier.testTag("tab_today_rail"),
        )
        NavigationRailItem(
            selected = selectedTab == CampusFitTab.WEEK,
            onClick = { onSelectTab(CampusFitTab.WEEK) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == CampusFitTab.WEEK) {
                        Icons.Filled.BarChart
                    } else {
                        Icons.Outlined.BarChart
                    },
                    contentDescription = null,
                )
            },
            label = { Text(stringResource(R.string.tab_week)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier.testTag("tab_week_rail"),
        )
    }
}
