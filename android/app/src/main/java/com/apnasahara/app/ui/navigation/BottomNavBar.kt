package com.apnasahara.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.apnasahara.app.R
import com.apnasahara.app.ui.theme.EmergencyRed
import com.apnasahara.app.ui.theme.EmergencyRedDark
import com.apnasahara.app.ui.theme.White

data class BottomNavItem(
    val screen: Screen,
    val labelRes: Int,
    val labelHindiRes: Int,
    val contentDescRes: Int,
    val icon: ImageVector,
    val isEmergency: Boolean = false
)

private val bottomNavItems = listOf(
    BottomNavItem(
        screen = Screen.Home,
        labelRes = R.string.nav_home,
        labelHindiRes = R.string.nav_home_hi,
        contentDescRes = R.string.cd_nav_home,
        icon = Icons.Filled.Home
    ),
    BottomNavItem(
        screen = Screen.Reminders,
        labelRes = R.string.nav_reminders,
        labelHindiRes = R.string.nav_reminders_hi,
        contentDescRes = R.string.cd_nav_reminders,
        icon = Icons.Filled.NotificationsActive
    ),
    BottomNavItem(
        screen = Screen.SOS,
        labelRes = R.string.nav_sos,
        labelHindiRes = R.string.nav_sos_hi,
        contentDescRes = R.string.cd_nav_sos,
        icon = Icons.Filled.Warning,
        isEmergency = true
    ),
    BottomNavItem(
        screen = Screen.FamilyDashboard,
        labelRes = R.string.nav_family,
        labelHindiRes = R.string.nav_family_hi,
        contentDescRes = R.string.cd_nav_family,
        icon = Icons.Filled.Groups
    ),
    BottomNavItem(
        screen = Screen.Settings,
        labelRes = R.string.nav_settings,
        labelHindiRes = R.string.nav_settings_hi,
        contentDescRes = R.string.cd_nav_settings,
        icon = Icons.Filled.Settings
    )
)

@Composable
fun BottomNavBar(
    navController: NavHostController,
    currentRoute: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            bottomNavItems.forEach { item ->
                val isSelected = currentRoute == item.screen.route
                val description = stringResource(item.contentDescRes)

                if (item.isEmergency) {
                    EmergencyNavButton(
                        item = item,
                        isSelected = isSelected,
                        contentDescription = description,
                        onClick = { navigateToTab(navController, item.screen.route) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    StandardNavButton(
                        item = item,
                        isSelected = isSelected,
                        contentDescription = description,
                        onClick = { navigateToTab(navController, item.screen.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StandardNavButton(
    item: BottomNavItem,
    isSelected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
    val tint = if (isSelected) activeColor else inactiveColor

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surface
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.contentDescription = contentDescription }
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(30.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = stringResource(item.labelHindiRes),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(item.labelRes),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = tint.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmergencyNavButton(
    item: BottomNavItem,
    isSelected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isSelected) EmergencyRedDark else EmergencyRed

    Column(
        modifier = modifier
            .padding(horizontal = 2.dp)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = White,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "${stringResource(item.labelRes)} / ${stringResource(item.labelHindiRes)}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = EmergencyRed,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun navigateToTab(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
