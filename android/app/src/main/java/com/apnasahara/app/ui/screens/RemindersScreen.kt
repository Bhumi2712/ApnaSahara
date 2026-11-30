package com.apnasahara.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.apnasahara.app.ui.components.Cream
import com.apnasahara.app.ui.components.EmergencyRed
import com.apnasahara.app.ui.components.ReminderCard
import com.apnasahara.app.ui.components.ReminderItem
import com.apnasahara.app.ui.components.ReminderType
import com.apnasahara.app.ui.components.Saffron
import com.apnasahara.app.ui.components.SuccessGreen
import com.apnasahara.app.ui.components.Teal
import com.apnasahara.app.domain.model.Reminder
import com.apnasahara.app.domain.model.ReminderType as DomainReminderType
import com.apnasahara.app.domain.model.RepeatType
import com.apnasahara.app.domain.model.ReminderKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RemindersScreen(
    navController: NavController,
    viewModel: RemindersViewModel,
    modifier: Modifier = Modifier
) {
    val storedReminders by viewModel.reminders.collectAsState()
    val reminders = storedReminders.map { reminder ->
        ReminderItem(
            id = reminder.id.toString(),
            title = reminder.title,
            description = reminder.description,
            type = when (reminder.type) {
                DomainReminderType.MEDICINE -> ReminderType.DAWAI
                DomainReminderType.APPOINTMENT -> ReminderType.DOCTOR
                DomainReminderType.DAILY_TASK -> ReminderType.ROZANA
                DomainReminderType.CUSTOM -> ReminderType.CUSTOM
            },
            time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(reminder.dateTime)),
            date = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(reminder.dateTime)),
            repeat = when (reminder.repeatType) {
                RepeatType.ONCE -> "Ek Baar"
                RepeatType.DAILY -> "Rozana"
                RepeatType.WEEKLY -> "Har Hafte"
            },
            isCompleted = reminder.isCompleted,
            kindLabel = if (reminder.kind == ReminderKind.ALARM) "Alarm" else "Normal Reminder"
        )
    }

    var selectedReminder by remember { mutableStateOf<ReminderItem?>(null) }

    Scaffold(
        containerColor = Cream,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navController.navigate("add_reminder") },
                containerColor = Saffron,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.height(60.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Nayi Yaad-daasht",
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Naya Jodein",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 18.dp, vertical = 14.dp)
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
                    text = "Yaad-daasht",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF1A1A1A)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (reminders.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Saffron.copy(alpha = 0.14f),
                        modifier = Modifier.size(112.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsNone,
                            contentDescription = null,
                            tint = Saffron,
                            modifier = Modifier.padding(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "Koi Yaad-daasht Nahi Hai",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A1A1A),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Dawai, doctor ya rozana ke kaam jodne ke liye neeche 'Naya Jodein' button dabayein.",
                        fontSize = 20.sp,
                        color = Color(0xFF424242),
                        textAlign = TextAlign.Center,
                        lineHeight = 28.sp
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(reminders, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            onClick = { selectedReminder = reminder }
                        )
                    }
                }
            }
        }
    }

    selectedReminder?.let { reminder ->
        AlertDialog(
            onDismissRequest = { selectedReminder = null },
            containerColor = Color.White,
            title = {
                Text(
                    text = reminder.title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1A1A)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (reminder.description.isNotEmpty()) {
                        Text(
                            text = reminder.description,
                            fontSize = 20.sp,
                            color = Color(0xFF333333)
                        )
                    }
                    Text(
                        text = "Samay: ${reminder.time} (${reminder.date})",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = Teal
                    )
                    Text(
                        text = "Dohraav: ${reminder.repeat}",
                        fontSize = 20.sp,
                        color = Color(0xFF424242)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        storedReminders.firstOrNull { it.id.toString() == reminder.id }?.let(viewModel::toggleCompleted)
                        selectedReminder = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SuccessGreen,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.height(50.dp)
                ) {
                    Text(
                        text = if (reminder.isCompleted) "Phir Chalu Karein" else "Poora Hua",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        storedReminders.firstOrNull { it.id.toString() == reminder.id }?.let(viewModel::deleteReminder)
                        selectedReminder = null
                    },
                    modifier = Modifier.height(50.dp)
                ) {
                    Text(
                        text = "Hatayein",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmergencyRed
                    )
                }
            }
        )
    }
}
