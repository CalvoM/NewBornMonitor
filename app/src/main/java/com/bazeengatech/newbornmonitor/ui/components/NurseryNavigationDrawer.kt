package com.bazeengatech.newbornmonitor.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bazeengatech.newbornmonitor.Baby
import com.bazeengatech.newbornmonitor.R

@Composable
fun NurseryNavigationDrawer(
    activeBaby: Baby,
    isDarkTheme: Boolean,
    onHomeClick: () -> Unit,
    onFeedingClick: () -> Unit,
    onSleepClick: () -> Unit,
    onDiapersClick: () -> Unit = {},
    onMilestonesClick: () -> Unit,
    onTimelineClick: () -> Unit,
    onManageChildrenClick: () -> Unit,
    onBackupCloudClick: () -> Unit,
    onToggleNightMode: () -> Unit
) {
    val itemShape = RoundedCornerShape(16.dp)
    val itemColors = NavigationDrawerItemDefaults.colors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurface
    )

    ModalDrawerSheet(
        modifier = Modifier.width(304.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        drawerContentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Header: Active Baby & quick switch affordance
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onManageChildrenClick)
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BabyAvatar(baby = activeBaby, size = 48.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeBaby.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.drawer_switch_child),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.drawer_section_track),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )

                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text(stringResource(R.string.drawer_home)) },
                    selected = true,
                    onClick = onHomeClick,
                    shape = itemShape,
                    colors = itemColors
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.ChildCare, contentDescription = null) },
                    label = { Text(stringResource(R.string.home_action_feed)) },
                    selected = false,
                    onClick = onFeedingClick,
                    shape = itemShape,
                    colors = itemColors
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Bedtime, contentDescription = null) },
                    label = { Text(stringResource(R.string.home_action_sleep)) },
                    selected = false,
                    onClick = onSleepClick,
                    shape = itemShape,
                    colors = itemColors
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.BabyChangingStation, contentDescription = null) },
                    label = { Text(stringResource(R.string.diaper_screen_title)) },
                    selected = false,
                    onClick = onDiapersClick,
                    shape = itemShape,
                    colors = itemColors
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                    label = { Text(stringResource(R.string.home_action_milestones)) },
                    selected = false,
                    onClick = onMilestonesClick,
                    shape = itemShape,
                    colors = itemColors
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Timeline, contentDescription = null) },
                    label = { Text(stringResource(R.string.home_action_timeline)) },
                    selected = false,
                    onClick = onTimelineClick,
                    shape = itemShape,
                    colors = itemColors
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )

                Text(
                    text = stringResource(R.string.drawer_section_manage),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )

                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Group, contentDescription = null) },
                    label = { Text(stringResource(R.string.drawer_your_children)) },
                    selected = false,
                    onClick = onManageChildrenClick,
                    shape = itemShape,
                    colors = itemColors
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.CloudUpload, contentDescription = null) },
                    label = { Text(stringResource(R.string.drawer_backup_cloud)) },
                    selected = false,
                    onClick = onBackupCloudClick,
                    shape = itemShape,
                    colors = itemColors
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            NavigationDrawerItem(
                icon = {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = null,
                        tint = if (isDarkTheme) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                },
                label = {
                    Text(
                        stringResource(
                            if (isDarkTheme) R.string.switch_to_day_mode else R.string.switch_to_night_mode
                        )
                    )
                },
                selected = false,
                onClick = onToggleNightMode,
                shape = itemShape,
                colors = itemColors
            )
        }
    }
}
