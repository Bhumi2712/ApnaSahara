package com.apnasahara.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.apnasahara.app.ui.components.Cream
import com.apnasahara.app.ui.components.EmergencyRed
import com.apnasahara.app.ui.components.SOSButton
import com.apnasahara.app.ui.components.StatusIndicator
import com.apnasahara.app.ui.components.StatusLevel
import com.apnasahara.app.ui.components.SuccessGreen
import com.apnasahara.app.ui.components.Teal
import kotlinx.coroutines.delay

private enum class SosPhase {
    IDLE,
    COUNTDOWN,
    TRIGGERED
}

private data class ContactNotificationState(
    val name: String,
    val relationship: String,
    val status: StatusLevel,
    val statusText: String
)

@Composable
fun SOSScreen(
    navController: NavController,
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableStateOf(SosPhase.IDLE) }
    var countdown by remember { mutableIntStateOf(5) }

    val contactStatuses = remember {
        mutableStateListOf(
            ContactNotificationState("Neha Sharma", "Beti", StatusLevel.YELLOW, "Bheja ja raha hai..."),
            ContactNotificationState("Rahul Sharma", "Beta", StatusLevel.YELLOW, "Bheja ja raha hai..."),
            ContactNotificationState("Dr. Verma", "Doctor", StatusLevel.YELLOW, "Prateeksha mein...")
        )
    }

    LaunchedEffect(phase) {
        if (phase == SosPhase.COUNTDOWN) {
            countdown = 5
            while (countdown > 0 && phase == SosPhase.COUNTDOWN) {
                delay(1000L)
                countdown -= 1
            }
            if (phase == SosPhase.COUNTDOWN) {
                phase = SosPhase.TRIGGERED
            }
        } else if (phase == SosPhase.TRIGGERED) {
            contactStatuses[0] = contactStatuses[0].copy(
                status = StatusLevel.YELLOW,
                statusText = "SMS & Alert bheja ja raha..."
            )
            delay(800L)
            contactStatuses[0] = contactStatuses[0].copy(
                status = StatusLevel.GREEN,
                statusText = "Alert Bheja Gaya"
            )
            delay(600L)
            contactStatuses[1] = contactStatuses[1].copy(
                status = StatusLevel.GREEN,
                statusText = "Alert Bheja Gaya"
            )
            delay(600L)
            contactStatuses[2] = contactStatuses[2].copy(
                status = StatusLevel.GREEN,
                statusText = "SMS Bheja Gaya"
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "countdown_glow")
    val glowScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_scale"
    )

    Scaffold(
        containerColor = if (phase == SosPhase.IDLE) Cream else Color(0xFFFFEBEE),
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = { navController.popBackStack() },
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = "Peeche Jaayein",
                        tint = Color(0xFF1A1A1A),
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "Emergency SOS",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = EmergencyRed
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            when (phase) {
                SosPhase.IDLE -> {
                    Text(
                        text = "Kisi bhi mushkil mein neeche laal button dabayein.",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1A1A1A),
                        textAlign = TextAlign.Center,
                        lineHeight = 30.sp
                    )

                    Spacer(modifier = Modifier.height(36.dp))

                    SOSButton(
                        size = 250,
                        onClick = { phase = SosPhase.COUNTDOWN },
                        onLongPress = { phase = SosPhase.COUNTDOWN }
                    )

                    Spacer(modifier = Modifier.height(36.dp))

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "SOS dabane par kya hoga?",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmergencyRed
                            )
                            Text(
                                text = "• 5 second ki ginti shuru hogi (aap rok sakte hain)\n• Aapke parivaar ko turant alert aur location jayegi\n• Madad ke liye call aur SMS bheja jayega",
                                fontSize = 20.sp,
                                color = Color(0xFF333333),
                                lineHeight = 28.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    OutlinedButton(
                        onClick = { navController.navigate("emergency_contacts") },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, Teal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                    ) {
                        Text(
                            text = "Emergency Sampark Dekhein",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Teal
                        )
                    }
                }

                SosPhase.COUNTDOWN -> {
                    Text(
                        text = "Madad Bheji Ja Rahi Hai...",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = EmergencyRed,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(270.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(250.dp)
                                .scale(glowScale)
                                .clip(CircleShape)
                                .background(EmergencyRed.copy(alpha = 0.22f))
                        )
                        Surface(
                            shape = CircleShape,
                            color = EmergencyRed,
                            shadowElevation = 12.dp,
                            modifier = Modifier.size(210.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = countdown.coerceAtLeast(1).toString(),
                                    fontSize = 84.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Text(
                        text = "$countdown second mein parivaar ko alert jayega.",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF1A1A1A),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    Button(
                        onClick = {
                            phase = SosPhase.IDLE
                            countdown = 5
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF212121),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cancel,
                            contentDescription = null,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Rokein (Cancel)",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                SosPhase.TRIGGERED -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = EmergencyRed,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "SOS Alert Bhej Diya Gaya!",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Ghabrayein nahi, parivaar ko khabar mil rahi hai.",
                                    fontSize = 20.sp,
                                    color = Color.White.copy(alpha = 0.95f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = "Location",
                                tint = Teal,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Aapki live location parivaar ke saath share kar di gayi hai.",
                                fontSize = 20.sp,
                                color = Color(0xFF1A1A1A),
                                lineHeight = 26.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = "Sampark Notification Sthiti",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A1A1A),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        contactStatuses.forEach { item ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.name} (${item.relationship})",
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF1A1A1A)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        StatusIndicator(
                                            status = item.status,
                                            label = item.statusText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = {
                            phase = SosPhase.IDLE
                            countdown = 5
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SuccessGreen,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Main Theek Hoon (Reset)",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
