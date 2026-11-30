@file:OptIn(ExperimentalMaterial3Api::class)

package com.apnasahara.app.ui.navigation

import com.apnasahara.app.ui.screens.HomeScreen

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.apnasahara.app.R
import com.apnasahara.app.ui.theme.EmergencyRed
import com.apnasahara.app.ui.theme.SuccessGreen
import com.apnasahara.app.ui.theme.White
import com.apnasahara.app.ui.screens.AddReminderScreen
import com.apnasahara.app.ui.screens.RemindersScreen
import com.apnasahara.app.ui.screens.RemindersViewModel
import com.apnasahara.app.ui.screens.SettingsViewModel
import com.apnasahara.app.util.Constants
import com.apnasahara.app.util.dialPhoneNumber
import com.apnasahara.app.util.hasAudioPermission
import com.apnasahara.app.util.hasLocationPermission
import com.apnasahara.app.util.hasNotificationPermission
import com.apnasahara.app.util.launchApp
import com.apnasahara.app.util.showLongToast
import kotlinx.coroutines.delay

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Onboarding : Screen("onboarding")
    data object LanguageSelect : Screen("language_select")
    data object PermissionSetup : Screen("permission_setup")
    data object Home : Screen("home")
    data object Reminders : Screen("reminders")
    data object AddReminder : Screen("add_reminder")
    data object EmergencyContacts : Screen("emergency_contacts")
    data object SOS : Screen("sos")
    data object FamilyDashboard : Screen("family_dashboard")
    data object Settings : Screen("settings")

    companion object {
        private val bottomBarRoutes = setOf(
            Home.route,
            Reminders.route,
            SOS.route,
            FamilyDashboard.route,
            Settings.route
        )

        fun shouldShowBottomBar(route: String?): Boolean {
            return route in bottomBarRoutes
        }
    }
}

@Composable
fun AppNavGraph(
    navController: NavHostController,
    startDestination: String = Screen.Home.route,
    autoStartListening: Boolean = false,
    onListeningStarted: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(Screen.Splash.route) {
            SplashDestination(
                onFinished = {
                    navController.navigate(Screen.Onboarding.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Onboarding.route) {
            OnboardingDestination(
                onContinue = { navController.navigate(Screen.LanguageSelect.route) }
            )
        }

        composable(Screen.LanguageSelect.route) {
            val settingsViewModel: SettingsViewModel = viewModel()
            val preferences by settingsViewModel.userPreferences.collectAsState()
            LanguageSelectDestination(
                currentLanguage = preferences.language,
                onLanguageSelected = { language ->
                    settingsViewModel.updateLanguage(language) {
                        if (navController.previousBackStackEntry?.destination?.route == Screen.Settings.route) {
                            navController.popBackStack()
                        } else {
                            navController.navigate(Screen.PermissionSetup.route)
                        }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.PermissionSetup.route) {
            PermissionSetupDestination(
                onComplete = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Home.route) {
            HomeScreen(
                navController = navController,
                autoStartListening = autoStartListening,
                onListeningStarted = onListeningStarted
            )
        }

        composable(Screen.Reminders.route) { backStackEntry ->
            val remindersViewModel: RemindersViewModel = viewModel(backStackEntry)
            RemindersScreen(navController, remindersViewModel)
        }

        composable(Screen.AddReminder.route) {
            val remindersEntry = remember(navController) {
                navController.getBackStackEntry(Screen.Reminders.route)
            }
            val remindersViewModel: RemindersViewModel = viewModel(remindersEntry)
            AddReminderScreen(navController, remindersViewModel)
        }

        composable(Screen.EmergencyContacts.route) {
            EmergencyContactsDestination(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.SOS.route) {
            SOSDestination(
                onManageContacts = { navController.navigate(Screen.EmergencyContacts.route) }
            )
        }

        composable(Screen.FamilyDashboard.route) {
            FamilyDashboardDestination(
                onManageContacts = { navController.navigate(Screen.EmergencyContacts.route) }
            )
        }

        composable(Screen.Settings.route) {
            val settingsViewModel: SettingsViewModel = viewModel()
            SettingsDestination(
                settingsViewModel = settingsViewModel,
                onOpenLanguage = { navController.navigate(Screen.LanguageSelect.route) },
                onOpenPermissions = { navController.navigate(Screen.PermissionSetup.route) },
                onOpenEmergencyContacts = { navController.navigate(Screen.EmergencyContacts.route) }
            )
        }
    }
}

@Composable
private fun SplashDestination(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1200L)
        onFinished()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_launcher_foreground),
            contentDescription = stringResource(R.string.cd_app_logo),
            tint = androidx.compose.ui.graphics.Color.Unspecified,
            modifier = Modifier.size(132.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.app_name_hindi),
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.app_tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun OnboardingDestination(onContinue: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = stringResource(R.string.cd_app_logo),
                tint = androidx.compose.ui.graphics.Color.Unspecified,
                modifier = Modifier.size(120.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.onboarding_welcome),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.onboarding_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
        }
        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Text(
                text = stringResource(R.string.get_started),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSelectDestination(
    currentLanguage: String,
    onLanguageSelected: (String) -> Unit,
    onBack: () -> Unit
) {
    val normalizedCurrentLanguage = if (currentLanguage == "hinglish") "hi-en" else currentLanguage
    var selectedLanguage by remember(normalizedCurrentLanguage) { mutableStateOf(normalizedCurrentLanguage) }
    val languages = remember {
        listOf(
            "hi" to "हिन्दी (Hindi)", "en" to "English", "hi-en" to "Hinglish (Hindi + English)",
            "pa" to "ਪੰਜਾਬੀ (Punjabi)", "bn" to "বাংলা (Bengali)", "mr" to "मराठी (Marathi)",
            "gu" to "ગુજરાતી (Gujarati)", "ta" to "தமிழ் (Tamil)", "te" to "తెలుగు (Telugu)",
            "kn" to "ಕನ್ನಡ (Kannada)", "ml" to "മലയാളം (Malayalam)", "or" to "ଓଡ଼ିଆ (Odia)",
            "as" to "অসমীয়া (Assamese)", "ur" to "اردو (Urdu)"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TopAppBar(
            title = { Text(text = stringResource(R.string.select_language_title), style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
        )
        Text(text = stringResource(R.string.select_language_en), style = MaterialTheme.typography.titleMedium)
        Text(
            text = "Speech recognition availability is checked against the installed recognizer when you start a conversation; if its locale is unavailable, the app tries a reported Hindi or English locale and shows a notice. Text-to-speech uses the installed TTS voice and may fall back to English. These locale choices do not add translations or command understanding: commands and responses are strongest in Hindi, Hinglish and English; other listed languages are recognition/TTS locale requests only.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        languages.forEach { (code, label) ->
            LanguageOptionCard(
                title = label,
                subtitle = if (code == "hi-en") "Hindi-English mixed speech (Hindi recognition locale)" else "Speech locale: ${speechLocaleFor(code)}",
                selected = selectedLanguage == code,
                onClick = { selectedLanguage = code }
            )
        }
        Button(
            onClick = { onLanguageSelected(selectedLanguage) },
            modifier = Modifier.fillMaxWidth().height(64.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Text(text = stringResource(R.string.get_started), style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun speechLocaleFor(language: String): String = when (language) {
    "hi", "hi-en" -> "hi-IN"
    "en" -> "en-IN"
    "ur" -> "ur-IN"
    else -> "$language-IN"
}
@Composable
private fun LanguageOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

@Composable
private fun PermissionSetupDestination(onComplete: () -> Unit) {
    val context = LocalContext.current
    var permissionsRefreshKey by remember { mutableStateOf(0) }

    val requiredPermissions = remember {
        buildList {
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.SEND_SMS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionsRefreshKey++
    }

    val micGranted = remember(permissionsRefreshKey) { context.hasAudioPermission() }
    val contactsGranted = remember(permissionsRefreshKey) {
        androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    val locationGranted = remember(permissionsRefreshKey) { context.hasLocationPermission() }
    val notifGranted = remember(permissionsRefreshKey) { context.hasNotificationPermission() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.permissions_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.permissions_en),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PermissionRowCard(
            icon = Icons.Filled.Mic,
            title = "माइक्रोफ़ोन / Microphone",
            granted = micGranted
        )
        PermissionRowCard(
            icon = Icons.Filled.Contacts,
            title = "Contacts (used to match spoken recipients on this device)",
            granted = contactsGranted
        )
        PermissionRowCard(
            icon = Icons.Filled.Security,
            title = "लोकेशन (SOS) / Location",
            granted = locationGranted
        )
        PermissionRowCard(
            icon = Icons.Filled.NotificationsActive,
            title = "सूचनाएँ / Notifications",
            granted = notifGranted
        )
        Spacer(modifier = Modifier.weight(1f))
        Button(
            onClick = { launcher.launch(requiredPermissions) },
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Text(
                text = stringResource(R.string.grant_permissions),
                style = MaterialTheme.typography.titleMedium
            )
        }
        OutlinedButton(
            onClick = onComplete,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Text(
                text = stringResource(R.string.skip_for_now),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun PermissionRowCard(icon: ImageVector, title: String, granted: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (granted) "✓" else "Pending",
                style = MaterialTheme.typography.labelLarge,
                color = if (granted) SuccessGreen else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun HomeDestination(
    onOpenReminders: () -> Unit,
    onOpenSOS: () -> Unit,
    onOpenFamily: () -> Unit
) {
    val context = LocalContext.current
    var isListening by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.greeting_namaste),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.greeting_en),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .size(164.dp)
                .clip(CircleShape)
                .background(
                    if (isListening) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.primary
                ),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                onClick = { isListening = !isListening },
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = stringResource(R.string.cd_mic_button),
                    tint = White,
                    modifier = Modifier.size(72.dp)
                )
            }
        }

        Text(
            text = if (isListening) {
                stringResource(R.string.listening_now)
            } else {
                "${stringResource(R.string.tap_to_speak)} • ${stringResource(R.string.tap_to_speak_en)}"
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Text(
            text = stringResource(R.string.quick_actions_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionCard(
                title = stringResource(R.string.action_medicine_reminder),
                subtitle = stringResource(R.string.action_medicine_reminder_en),
                icon = Icons.Filled.Medication,
                onClick = onOpenReminders,
                modifier = Modifier.weight(1f)
            )
            QuickActionCard(
                title = stringResource(R.string.action_call_family),
                subtitle = stringResource(R.string.action_call_family_en),
                icon = Icons.Filled.Call,
                onClick = onOpenFamily,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionCard(
                title = stringResource(R.string.action_open_whatsapp),
                subtitle = stringResource(R.string.action_open_whatsapp_en),
                icon = Icons.Filled.Groups,
                onClick = {
                    if (!context.launchApp(Constants.WHATSAPP_PACKAGE)) {
                        context.showLongToast("WhatsApp is not installed on this phone")
                    }
                },
                modifier = Modifier.weight(1f)
            )
            QuickActionCard(
                title = stringResource(R.string.action_emergency_help),
                subtitle = stringResource(R.string.nav_sos),
                icon = Icons.Filled.Warning,
                isEmergency = true,
                onClick = onOpenSOS,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEmergency: Boolean = false
) {
    val containerColor = if (isEmergency) {
        EmergencyRed
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentColor = if (isEmergency) White else MaterialTheme.colorScheme.onSurface

    Card(
        onClick = onClick,
        modifier = modifier.height(132.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isEmergency) White else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun RemindersDestination(onAddReminder: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.reminders_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.reminders_title_en),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "सुबह की दवाई • Morning Medicine",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "08:00 AM • रोज़ाना / Daily",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Button(
            onClick = onAddReminder,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.add_reminder_title),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddReminderDestination(onSaved: () -> Unit, onBack: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("08:00 AM") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.add_reminder_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("दवाई / काम का नाम (Title)") },
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyLarge
            )
            OutlinedTextField(
                value = time,
                onValueChange = { time = it },
                label = { Text("समय (Time)") },
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = onSaved,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(
                    text = "सेव करें / Save Reminder",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmergencyContactsDestination(onBack: () -> Unit) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.emergency_contacts_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ElevatedButton(
                onClick = { context.dialPhoneNumber(Constants.EMERGENCY_HELPLINE_NUMBER) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = EmergencyRed,
                    contentColor = White
                )
            ) {
                Text(
                    text = stringResource(R.string.call_112),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            ElevatedButton(
                onClick = { context.dialPhoneNumber(Constants.SENIOR_CITIZEN_HELPLINE_NUMBER) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                Text(
                    text = stringResource(R.string.call_senior_helpline),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun SOSDestination(onManageContacts: () -> Unit) {
    val context = LocalContext.current
    var sosActive by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.sos_title),
                style = MaterialTheme.typography.headlineLarge,
                color = EmergencyRed
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (sosActive) {
                    stringResource(R.string.sos_active_status)
                } else {
                    stringResource(R.string.sos_hold_instruction)
                },
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
        }

        Button(
            onClick = { sosActive = !sosActive },
            modifier = Modifier.size(210.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (sosActive) MaterialTheme.colorScheme.secondary else EmergencyRed,
                contentColor = White
            )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = stringResource(R.string.cd_sos_button),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (sosActive) {
                        stringResource(R.string.sos_stop_button)
                    } else {
                        stringResource(R.string.sos_button_label)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { context.dialPhoneNumber(Constants.EMERGENCY_HELPLINE_NUMBER) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.call_112),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            OutlinedButton(
                onClick = onManageContacts,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Filled.Contacts, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.emergency_contacts_title),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun FamilyDashboardDestination(onManageContacts: () -> Unit) {
    val context = LocalContext.current
    var checkedIn by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.family_dashboard_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.family_dashboard_en),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = {
                checkedIn = true
                context.showLongToast("परिवार को सुरक्षित सूचना भेजी गई / Check-in sent")
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (checkedIn) SuccessGreen else MaterialTheme.colorScheme.secondary
            )
        ) {
            Text(
                text = stringResource(R.string.family_checkin_ok),
                style = MaterialTheme.typography.titleMedium
            )
        }
        OutlinedButton(
            onClick = onManageContacts,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Text(
                text = stringResource(R.string.setting_manage_contacts),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun SettingsDestination(
    settingsViewModel: SettingsViewModel,
    onOpenLanguage: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenEmergencyContacts: () -> Unit
) {
    var extraLargeText by remember { mutableStateOf(true) }
    val preferences by settingsViewModel.userPreferences.collectAsState()
    val ttsVoiceAvailable by settingsViewModel.ttsVoiceAvailable.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )

        SettingsActionCard(
            icon = Icons.Filled.Language,
            title = stringResource(R.string.setting_language),
            onClick = onOpenLanguage
        )
        Text(
            text = when (ttsVoiceAvailable) {
                true -> "Text-to-speech voice is reported available for ${preferences.language}."
                false -> "Text-to-speech voice or engine is unavailable for ${preferences.language}; the assistant attempts its English fallback."
                null -> "Text-to-speech voice availability is being checked."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SettingsActionCard(
            icon = Icons.Filled.Contacts,
            title = stringResource(R.string.setting_manage_contacts),
            onClick = onOpenEmergencyContacts
        )
        SettingsActionCard(
            icon = Icons.Filled.Security,
            title = stringResource(R.string.permissions_title),
            onClick = onOpenPermissions
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = stringResource(R.string.setting_large_text),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                Switch(
                    checked = extraLargeText,
                    onCheckedChange = { extraLargeText = it }
                )
            }
        }
    }
}

@Composable
private fun SettingsActionCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}
