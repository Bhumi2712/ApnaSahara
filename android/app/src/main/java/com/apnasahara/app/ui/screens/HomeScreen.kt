package com.apnasahara.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.apnasahara.app.domain.model.ChatMessage as DomainChatMessage
import com.apnasahara.app.ui.components.ChatBubble
import com.apnasahara.app.ui.components.ChatMessage as UiChatMessage
import com.apnasahara.app.ui.components.Cream
import com.apnasahara.app.ui.components.EmergencyRed
import com.apnasahara.app.ui.components.MicState
import com.apnasahara.app.ui.components.Orange
import com.apnasahara.app.ui.components.QuickActionCard
import com.apnasahara.app.ui.components.Saffron
import com.apnasahara.app.ui.components.SuccessGreen
import com.apnasahara.app.ui.components.Teal
import com.apnasahara.app.ui.components.VoiceMicButton
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    navController: NavController,
    autoStartListening: Boolean = false,
    onListeningStarted: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel()
) {
    val context = LocalContext.current

    val calendar = remember { Calendar.getInstance() }
    val hour = calendar.get(Calendar.HOUR_OF_DAY)
    val greeting = when {
        hour < 12 -> "Namaste! Shubh Subah"
        hour < 17 -> "Namaste! Shubh Dopahar"
        else -> "Namaste! Shubh Shaam"
    }

    val currentDate = remember {
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date())
    }

    val timeFormatter = remember {
        SimpleDateFormat("hh:mm a", Locale.getDefault())
    }

    val isListening by viewModel.isListening.collectAsState()
    val status by viewModel.status.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val partialTranscript by viewModel.partialTranscript.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val pendingAction by viewModel.pendingAction.collectAsState()
    val voiceSessionActive by viewModel.voiceSessionActive.collectAsState()
    val languageNotice by viewModel.languageNotice.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.onHostStopped()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onHostStopped()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.startListening()
            onListeningStarted()
        }
    }

    fun startListeningWithPermission() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            viewModel.startListening()
            onListeningStarted()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(autoStartListening) {
        if (autoStartListening) {
            startListeningWithPermission()
        }
    }

    val micState = when (status) {
        AssistantStatus.LISTENING -> MicState.LISTENING
        AssistantStatus.PROCESSING -> MicState.PROCESSING
        AssistantStatus.AWAITING_CONFIRMATION -> MicState.PROCESSING
        AssistantStatus.SPEAKING -> MicState.PROCESSING
        else -> MicState.IDLE
    }

    val uiMessages = remember(messages) {
        if (messages.isEmpty()) {
            listOf(
                UiChatMessage(
                    text = "Namaste! Main aapka ApnaSahara hoon. Mic dabakar apni baat bolein.",
                    isUser = false,
                    timestamp = timeFormatter.format(Date())
                )
            )
        } else {
            messages.map { domainMsg: DomainChatMessage ->
                UiChatMessage(
                    text = domainMsg.text,
                    isUser = domainMsg.isUser,
                    timestamp = timeFormatter.format(Date(domainMsg.timestamp))
                )
            }
        }
    }

    val listState = rememberLazyListState()

    LaunchedEffect(uiMessages.size) {
        if (uiMessages.isNotEmpty()) {
            listState.animateScrollToItem(uiMessages.lastIndex)
        }
    }

    Scaffold(
        containerColor = Cream,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // Top Greeting & Action Icons
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF1A1A1A),
                        lineHeight = 34.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = currentDate,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = Teal
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = Teal.copy(alpha = 0.12f),
                        modifier = Modifier.size(52.dp)
                    ) {
                        IconButton(
                            onClick = { navController.navigate("family_dashboard") },
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FamilyRestroom,
                                contentDescription = "Parivaar Dashboard",
                                tint = Teal,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = CircleShape,
                        color = Saffron.copy(alpha = 0.14f),
                        modifier = Modifier.size(52.dp)
                    ) {
                        IconButton(
                            onClick = { navController.navigate("settings") },
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Settingein",
                                tint = Saffron,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Chat Conversation List
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiMessages) { message ->
                        ChatBubble(message = message)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Confirmation Bar if waiting for voice confirmation
            if (status == AssistantStatus.AWAITING_CONFIRMATION || pendingAction != null) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Saffron.copy(alpha = 0.15f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Bolein 'Haan' ya 'Nahi'",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBF360C)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { viewModel.confirmAction() },
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = "Haan")
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Haan (Yes)", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { viewModel.denyAction() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Nahi", tint = EmergencyRed)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Nahi (No)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = EmergencyRed)
                            }
                        }
                    }
                }
            }

            // Central Large Voice Mic Button + Status Text
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                VoiceMicButton(
                    state = micState,
                    onClick = {
                        if (voiceSessionActive) viewModel.stopListening() else startListeningWithPermission()
                    }
                )

                if (voiceSessionActive) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { viewModel.stopListening() },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Stop conversation / Baat rokhein", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val displayText = when {
                    isListening && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                    isListening -> "Sun raha hoon... Bolein!"
                    status == AssistantStatus.PROCESSING -> "Samajh raha hoon..."
                    status == AssistantStatus.SPEAKING -> "Bol raha hoon..."
                    else -> statusMessage.ifBlank { "Mujhse Bolein..." }
                }

                Box(
                    modifier = Modifier
                        .background(
                            color = when (micState) {
                                MicState.IDLE -> Orange.copy(alpha = 0.16f)
                                MicState.LISTENING -> EmergencyRed.copy(alpha = 0.14f)
                                MicState.PROCESSING -> Color(0xFF1976D2).copy(alpha = 0.14f)
                            },
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = displayText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (micState) {
                            MicState.IDLE -> Color(0xFFBF360C)
                            MicState.LISTENING -> EmergencyRed
                            MicState.PROCESSING -> Color(0xFF0D47A1)
                        },
                        textAlign = TextAlign.Center
                    )
                }
                languageNotice?.let { notice ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = notice,
                        fontSize = 14.sp,
                        color = Color(0xFF6D4C41),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2x2 Quick Action Cards Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickActionCard(
                        icon = Icons.Filled.Call,
                        label = "Call Karein",
                        onClick = {
                            viewModel.processVoiceResult("Papa ko phone lagao")
                        },
                        backgroundColor = Color.White,
                        iconTint = SuccessGreen,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionCard(
                        icon = Icons.Filled.Message,
                        label = "Message Bhejein",
                        onClick = {
                            startListeningWithPermission()
                        },
                        backgroundColor = Color.White,
                        iconTint = Teal,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickActionCard(
                        icon = Icons.Filled.Alarm,
                        label = "Yaad Dilaayein",
                        onClick = { navController.navigate("reminders") },
                        backgroundColor = Color.White,
                        iconTint = Saffron,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionCard(
                        icon = Icons.Filled.Warning,
                        label = "Madad!",
                        onClick = { navController.navigate("sos") },
                        backgroundColor = EmergencyRed.copy(alpha = 0.12f),
                        iconTint = EmergencyRed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
