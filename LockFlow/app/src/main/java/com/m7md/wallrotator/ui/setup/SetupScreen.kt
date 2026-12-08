package com.m7md.wallrotator.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m7md.wallrotator.R
import com.m7md.wallrotator.data.system.LockScreenStatus
import com.m7md.wallrotator.ui.components.ScreenHeader
import com.m7md.wallrotator.ui.components.SectionCard

@Composable
fun SetupRoute(
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(SetupEvent.Refresh)
        onPauseOrDispose { }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SetupEffect.Launch -> {
                    val opened = SystemScreens.launch(context, effect.screen)
                    if (!opened) snackbarHostState.showSnackbar(context.getString(R.string.setup_open_failed))
                }
            }
        }
    }

    SetupScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}

@Composable
fun SetupScreen(
    state: SetupUiState,
    onEvent: (SetupEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        SetupUiState.Loading -> Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is SetupUiState.Ready -> SetupContent(state = state, onEvent = onEvent, modifier = modifier)
    }
}

@Composable
private fun SetupContent(
    state: SetupUiState.Ready,
    onEvent: (SetupEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = state.status
    val lockText = when (status.liveWallpaperLock) {
        LockScreenStatus.ACTIVE -> stringResource(R.string.setup_lock_active)
        LockScreenStatus.INACTIVE -> stringResource(R.string.setup_lock_inactive)
        LockScreenStatus.UNKNOWN -> stringResource(R.string.setup_lock_unknown)
    }
    val wallpaperBody = stringResource(R.string.setup_wallpaper_body) + "\n" + lockText
    val notificationNote: String? = when {
        status.notificationAccess && !state.listenerConnected -> stringResource(R.string.setup_listener_waiting)
        !status.notificationAccess -> stringResource(R.string.setup_restricted_steps)
        else -> null
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header", contentType = "header") {
            ScreenHeader(
                title = stringResource(R.string.setup_title),
                subtitle = stringResource(R.string.setup_subtitle),
            )
        }
        item(key = "wallpaper", contentType = "step") {
            SetupStep(
                title = stringResource(R.string.setup_wallpaper_title),
                body = wallpaperBody,
                done = status.liveWallpaperHome && status.liveWallpaperLock != LockScreenStatus.INACTIVE,
                actionLabel = stringResource(R.string.setup_wallpaper_action),
                onAction = { onEvent(SetupEvent.Open(SystemScreen.LIVE_WALLPAPER)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "notifications", contentType = "step") {
            SetupStep(
                title = stringResource(R.string.setup_notifications_title),
                body = stringResource(R.string.setup_notifications_body),
                done = status.notificationAccess,
                actionLabel = stringResource(R.string.setup_notifications_action),
                onAction = { onEvent(SetupEvent.Open(SystemScreen.NOTIFICATION_ACCESS)) },
                modifier = Modifier.fillMaxWidth(),
                note = notificationNote,
                secondaryLabel = stringResource(R.string.setup_restricted_action),
                onSecondary = { onEvent(SetupEvent.Open(SystemScreen.APP_DETAILS)) },
            )
        }
        if (status.exactAlarmsRequired) {
            item(key = "alarms", contentType = "step") {
                SetupStep(
                    title = stringResource(R.string.setup_alarms_title),
                    body = stringResource(R.string.setup_alarms_body),
                    done = status.exactAlarmsAllowed,
                    actionLabel = stringResource(R.string.setup_alarms_action),
                    onAction = { onEvent(SetupEvent.Open(SystemScreen.EXACT_ALARMS)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item(key = "battery", contentType = "step") {
            SetupStep(
                title = stringResource(R.string.setup_battery_title),
                body = stringResource(R.string.setup_battery_body),
                done = status.batteryUnrestricted,
                actionLabel = stringResource(R.string.setup_battery_action),
                onAction = { onEvent(SetupEvent.Open(SystemScreen.BATTERY)) },
                modifier = Modifier.fillMaxWidth(),
                note = stringResource(R.string.setup_autostart_note),
                secondaryLabel = stringResource(R.string.setup_autostart_action),
                onSecondary = { onEvent(SetupEvent.Open(SystemScreen.APP_DETAILS)) },
            )
        }
        item(key = "system_clock", contentType = "note") {
            SectionCard(
                title = stringResource(R.string.setup_system_clock_title),
                subtitle = stringResource(R.string.setup_system_clock_body),
                modifier = Modifier.fillMaxWidth(),
                content = {},
            )
        }
    }
}

@Composable
private fun SetupStep(
    title: String,
    body: String,
    done: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    SectionCard(title = title, subtitle = body, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (done) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
            )
            Text(
                text = stringResource(if (done) R.string.status_done else R.string.status_needed),
                style = MaterialTheme.typography.labelLarge,
                color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
            )
        }
        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(onClick = onAction, modifier = Modifier.fillMaxWidth()) {
            Text(text = actionLabel)
        }
        if (secondaryLabel != null && onSecondary != null) {
            OutlinedButton(onClick = onSecondary, modifier = Modifier.fillMaxWidth()) {
                Text(text = secondaryLabel)
            }
        }
    }
}
