package com.relogio.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private enum class Screen { Clock, Settings }

@Composable
fun RelogioApp(vm: RelogioViewModel) {
    var screen by remember { mutableStateOf(Screen.Clock) }
    var showAgenda by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current

    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshAgenda()
                vm.refreshDuolingo()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = showAgenda || screen == Screen.Settings) {
        if (showAgenda) {
            showAgenda = false
        } else {
            screen = Screen.Clock
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when (screen) {
            Screen.Clock -> ClockScreen(
                vm = vm,
                showAgenda = showAgenda,
                onShake = {
                    showAgenda = true
                    vm.refreshAgenda(force = true)
                    vm.refreshDuolingo(force = true)
                },
                onCloseAgenda = { showAgenda = false },
                onOpenSettings = {
                    showAgenda = false
                    screen = Screen.Settings
                },
            )

            Screen.Settings -> SettingsScreen(
                vm = vm,
                onBack = { screen = Screen.Clock },
            )
        }
    }
}
