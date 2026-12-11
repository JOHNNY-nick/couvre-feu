package dev.couvrefeu.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.couvrefeu.AppContainer
import dev.couvrefeu.CouvreFeuApp
import dev.couvrefeu.system.DeviceState

/** Fabrique de ViewModel branchée sur le conteneur de dépendances manuel. */
inline fun <reified VM : ViewModel> containerFactory(
    crossinline create: (AppContainer) -> VM
): ViewModelProvider.Factory =
    viewModelFactory {
        initializer { create((this[APPLICATION_KEY] as CouvreFeuApp).container) }
    }

/** Instantané des droits accordés, affiché sur l'accueil et dans les réglages. */
data class DeviceChecks(
    val exactAlarms: Boolean = true,
    val notifications: Boolean = true,
    val admin: Boolean = false,
    val deviceOwner: Boolean = false,
    val fullScreen: Boolean = true,
    val overlay: Boolean = true,
    val noNetwork: Boolean = true
)

fun DeviceState.checks() = DeviceChecks(
    exactAlarms = canScheduleExactAlarms(),
    notifications = notificationsAllowed(),
    admin = isAdminActive(),
    deviceOwner = isDeviceOwner(),
    fullScreen = canUseFullScreenIntent(),
    overlay = canDrawOverlays(),
    noNetwork = !hasNetworkPermission()
)
