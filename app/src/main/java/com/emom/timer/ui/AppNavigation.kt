package com.emom.timer.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.emom.timer.cast.CastButton
import com.emom.timer.data.Settings
import com.emom.timer.domain.Status
import com.emom.timer.domain.TimerConfig
import com.emom.timer.ui.edit.EditTimerScreen
import com.emom.timer.ui.settings.SettingsScreen
import com.emom.timer.ui.timers.TimerListScreen
import com.emom.timer.ui.workout.WorkoutActions
import com.emom.timer.ui.workout.WorkoutScreen
import java.util.UUID

/** The library's own duration for the back arrow. */
private const val FADE_MS = 700

@Composable
fun AppNavigation(viewModel: AppViewModel, timers: List<TimerConfig>, settings: Settings) {
    val nav = rememberNavController()
    val controller = viewModel.controller
    val workout by controller.state.collectAsStateWithLifecycle()

    NavHost(
        nav,
        startDestination = "timers",
        // By default the back gesture shrinks the screen, unlike the back arrow. Fade in both cases.
        predictivePopEnterTransition = { fadeIn(tween(FADE_MS)) },
        predictivePopExitTransition = { fadeOut(tween(FADE_MS)) },
    ) {
        composable("timers") {
            val active = workout
                ?.takeIf { it.status == Status.RUNNING || it.status == Status.PAUSED }
                ?.timeline?.config
            // Leaving a timer that is not in progress gives headset buttons back to the music.
            LaunchedEffect(Unit) { controller.release() }
            val current by controller.current.collectAsStateWithLifecycle(null)
            TimerListScreen(
                timers = timers,
                active = active,
                current = current,
                onOpen = { timer ->
                    if (timer.id != active?.id) controller.load(timer)
                    // Right away: the screen itself only resumes once its opening animation ends.
                    controller.hold()
                    nav.navigate("workout/${timer.id}") { launchSingleTop = true }
                },
                onNew = { nav.navigate("edit/new") { launchSingleTop = true } },
                onEdit = { nav.navigate("edit/${it.id}") { launchSingleTop = true } },
                onDelete = { viewModel.delete(it.id) },
                onAppearance = { nav.navigate("appearance") { launchSingleTop = true } },
            )
        }
        composable("edit/{id}") { entry ->
            val id = entry.arguments?.getString("id")
            val existing = timers.find { it.id == id }
            val newId = rememberSaveable { UUID.randomUUID().toString() }
            EditTimerScreen(
                initial = remember { existing ?: TimerConfig(newId, "") },
                isNew = id == "new",
                onSave = { viewModel.save(it); nav.popBackStack("timers", false) },
                onBack = { nav.popBackStack("timers", false) },
            )
        }
        composable("workout/{id}") { entry ->
            val id = entry.arguments?.getString("id")
            // After process death the screen is restored but the workout is gone: load it again.
            LaunchedEffect(Unit) {
                if (controller.state.value == null) timers.find { it.id == id }?.let(controller::load)
            }
            val config = workout?.timeline?.config
            LifecycleResumeEffect(config?.id, config?.headsetControls) {
                controller.hold()
                onPauseOrDispose {}
            }
            val toggle = rememberToggle(viewModel)
            val castAvailable by viewModel.castAvailable.collectAsStateWithLifecycle()
            workout?.let { state ->
                WorkoutScreen(
                    state = state,
                    actions = remember(toggle) {
                        WorkoutActions(toggle, controller::reset)
                    },
                    onBack = { nav.popBackStack("timers", false) },
                    appBarActions = { if (castAvailable) CastButton() },
                )
            }
        }
        composable("appearance") {
            SettingsScreen(settings, viewModel::updateSettings) { nav.popBackStack("timers", false) }
        }
    }
}

/**
 * Starts right away and, on first use, also asks for notification permission. The workout runs
 * with or without it; only the notification controls depend on the answer.
 */
@Composable
private fun rememberToggle(viewModel: AppViewModel): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var asked by rememberSaveable { mutableStateOf(false) }
    return remember(viewModel, launcher) {
        {
            viewModel.controller.toggle()
            if (!asked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                asked = true
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
