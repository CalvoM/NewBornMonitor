package com.bazeengatech.newbornmonitor.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bazeengatech.newbornmonitor.ActiveTimerSnapshot
import com.bazeengatech.newbornmonitor.BreastSide
import com.bazeengatech.newbornmonitor.R
import com.bazeengatech.newbornmonitor.TimerSessionType
import com.bazeengatech.newbornmonitor.formatTime
import com.bazeengatech.newbornmonitor.ui.theme.LocalNurseryColors

@Composable
fun ActiveSessionBanner(
    session: ActiveTimerSnapshot,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onTogglePause: () -> Unit,
    onExtend: () -> Unit = {},
    onStopAndSave: () -> Unit
) {
    if (!session.hasActiveSession) return

    val nurseryColors = LocalNurseryColors.current
    val isFeeding = session.sessionType == TimerSessionType.FEEDING
    val containerColor = if (session.isCompleted) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else if (isFeeding) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        nurseryColors.sleepContainer
    }
    val contentColor = if (session.isCompleted) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else if (isFeeding) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        nurseryColors.onSleepContainer
    }
    val accentColor = if (session.isCompleted) {
        MaterialTheme.colorScheme.tertiary
    } else if (isFeeding) {
        MaterialTheme.colorScheme.primary
    } else {
        nurseryColors.sleepAccent
    }

    val sessionLabel = if (isFeeding) {
        val sideShort = stringResource(
            if (session.breastSide == BreastSide.RIGHT) R.string.side_right_short else R.string.side_left_short
        )
        stringResource(R.string.nursing_active, sideShort)
    } else {
        stringResource(R.string.sleep_timer_active)
    }
    val title = if (!session.babyName.isNullOrBlank()) {
        "${session.babyName} • $sessionLabel"
    } else {
        sessionLabel
    }

    val readoutText = when {
        session.isCompleted -> stringResource(R.string.timer_times_up)
        session.isCountdown && session.isRunning ->
            stringResource(R.string.timer_left_format, session.displaySeconds.formatTime())
        session.isCountdown ->
            stringResource(R.string.timer_paused_left_format, session.displaySeconds.formatTime())
        session.isRunning -> session.elapsedSeconds.formatTime()
        else -> stringResource(R.string.timer_paused_format, session.elapsedSeconds.formatTime())
    }

    val infiniteTransition = rememberInfiniteTransition(label = "active_banner_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "active_banner_dot"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            session.isCompleted -> Icons.Default.NotificationsActive
                            isFeeding -> Icons.Default.ChildCare
                            else -> Icons.Default.Bedtime
                        },
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .alpha(if (session.isRunning || session.isCompleted) pulseAlpha else 0.45f)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = readoutText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    Text(
                        text = stringResource(R.string.timer_tap_to_open),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (session.isCompleted) {
                    Button(
                        onClick = onExtend,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.timer_extend_5m_short),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    FilledIconButton(
                        onClick = onTogglePause,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = accentColor,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = if (session.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = stringResource(
                                if (session.isRunning) R.string.timer_pause else R.string.timer_resume
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                FilledIconButton(
                    onClick = onStopAndSave,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = stringResource(R.string.stop_and_save),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            session.progressFraction?.let { progress ->
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = accentColor,
                    trackColor = accentColor.copy(alpha = 0.18f)
                )
            }
        }
    }
}
