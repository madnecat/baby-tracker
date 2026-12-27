package fr.candelaresi.serelina.android

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import fr.candelaresi.serelina.ui.lockscreen.TimerNotifications
import fr.candelaresi.serelina.ui.lockscreen.timerNotifications

/** Demande l'autorisation de notifier (Android 13 et plus) au premier minuteur lancé, pas à l'ouverture : on voit à quoi elle sert. */
@Composable
fun AskForNotifications(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val wanted by TimerNotifications.permissionWanted.collectAsState()
    val question = rememberLauncherForActivityResult(RequestPermission()) { granted -> if (granted) timerNotifications(context).allowed() }
    LaunchedEffect(wanted) { if (wanted) question.launch(Manifest.permission.POST_NOTIFICATIONS) }
}
