package dev.couvrefeu.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.couvrefeu.AppContainer
import dev.couvrefeu.CouvreFeuApp
import dev.couvrefeu.domain.model.AppTheme
import dev.couvrefeu.ui.block.BlockActivity
import dev.couvrefeu.ui.common.containerFactory
import dev.couvrefeu.ui.edit.EditScreen
import dev.couvrefeu.ui.edit.EditViewModel
import dev.couvrefeu.ui.home.HomeScreen
import dev.couvrefeu.ui.home.HomeViewModel
import dev.couvrefeu.ui.journal.JournalScreen
import dev.couvrefeu.ui.journal.JournalViewModel
import dev.couvrefeu.ui.onboarding.PinSetupScreen
import dev.couvrefeu.ui.onboarding.PinViewModel
import dev.couvrefeu.ui.settings.SettingsScreen
import dev.couvrefeu.ui.settings.SettingsViewModel
import dev.couvrefeu.ui.theme.CouvreFeuTheme
import dev.couvrefeu.ui.theme.Tokens
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val container get() = (application as CouvreFeuApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val themes = container.settings.settings.map { it.theme }
        setContent {
            val theme by themes.collectAsState(initial = AppTheme.LIGHT)
            val dark = when (theme) {
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
                AppTheme.SYSTEM -> isSystemInDarkTheme()
            }
            // Icônes de la barre d'état lisibles sur le fond du thème choisi
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            CouvreFeuTheme(dark = dark) { AppNavigation(container) }
        }
    }

    override fun onResume() {
        super.onResume()
        // Pendant un blocage, l'application entière cède la place à l'écran de blocage
        lifecycleScope.launch {
            val block = container.settings.current().activeBlock
            if (block != null && container.coordinator.remainingMs(block) > 0) BlockActivity.launch(this@MainActivity)
        }
    }
}

private object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val EDIT = "edit?id={id}"
    const val SETTINGS = "settings"
    const val JOURNAL = "journal"
    const val CHANGE_PIN = "pin"

    fun edit(id: Long?) = if (id == null) "edit" else "edit?id=$id"
}

@Composable
private fun AppNavigation(container: AppContainer) {
    val settings by container.settings.settings.collectAsState(initial = null)
    val loaded = settings ?: run {
        Box(
            Modifier
                .fillMaxSize()
                .background(Tokens.Bg)
        )
        return
    }
    val start = remember { if (loaded.pin == null) Routes.ONBOARDING else Routes.HOME }
    val nav = rememberNavController()

    NavHost(navController = nav, startDestination = start) {
        composable(Routes.ONBOARDING) {
            PinSetupScreen(
                vm = viewModel(factory = containerFactory(::PinViewModel)),
                changing = false,
                onDone = { nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } } },
                onCancel = null
            )
        }
        composable(Routes.HOME) {
            HomeScreen(
                vm = viewModel(factory = containerFactory(::HomeViewModel)),
                onAdd = { nav.navigate(Routes.edit(null)) },
                onEdit = { nav.navigate(Routes.edit(it)) },
                onSettings = { nav.navigate(Routes.SETTINGS) },
                onJournal = { nav.navigate(Routes.JOURNAL) }
            )
        }
        composable(
            Routes.EDIT,
            arguments = listOf(
                navArgument("id") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) { entry ->
            val id = entry.arguments?.getLong("id")?.takeIf { it >= 0 }
            EditScreen(
                vm = viewModel(key = "edit-$id", factory = containerFactory { EditViewModel(it, id) }),
                onDone = { nav.popBackStack() }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                vm = viewModel(factory = containerFactory(::SettingsViewModel)),
                onBack = { nav.popBackStack() },
                onChangePin = { nav.navigate(Routes.CHANGE_PIN) },
                onJournal = { nav.navigate(Routes.JOURNAL) }
            )
        }
        composable(Routes.JOURNAL) {
            JournalScreen(vm = viewModel(factory = containerFactory(::JournalViewModel)), onBack = {
                nav.popBackStack()
            })
        }
        composable(Routes.CHANGE_PIN) {
            PinSetupScreen(
                vm = viewModel(factory = containerFactory(::PinViewModel)),
                changing = true,
                onDone = { nav.popBackStack() },
                onCancel = { nav.popBackStack() }
            )
        }
    }
}
