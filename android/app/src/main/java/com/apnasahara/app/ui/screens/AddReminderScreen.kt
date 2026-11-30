package com.apnasahara.app.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.apnasahara.app.domain.model.Reminder
import com.apnasahara.app.domain.model.ReminderType as DomainReminderType
import com.apnasahara.app.domain.model.RepeatType
import com.apnasahara.app.domain.model.ReminderKind
import com.apnasahara.app.ui.components.Cream
import com.apnasahara.app.ui.components.EmergencyRed
import com.apnasahara.app.ui.components.ReminderType
import com.apnasahara.app.ui.components.Saffron
import com.apnasahara.app.ui.components.Teal
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AddReminderScreen(
    navController: NavController,
    viewModel: RemindersViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isSaving by viewModel.isLoading.collectAsState()
    val initialCal = remember { Calendar.getInstance() }

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(ReminderType.DAWAI) }
    var reminderKind by remember { mutableStateOf(ReminderKind.REMINDER) }
    var alarmSoundUri by remember { mutableStateOf<String?>(null) }
    var selectedRepeat by remember { mutableStateOf("Ek Baar") }
    var showError by remember { mutableStateOf(false) }
    var dateTimeError by remember { mutableStateOf<String?>(null) }
    var dateSelected by remember { mutableStateOf(true) }
    var timeSelected by remember { mutableStateOf(true) }

    var year by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var day by remember { mutableIntStateOf(initialCal.get(Calendar.DAY_OF_MONTH)) }
    var hour by remember { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(initialCal.get(Calendar.MINUTE)) }

    val formattedDate = remember(year, month, day, dateSelected) {
        val cal = Calendar.getInstance().apply { set(year, month, day) }
        if (dateSelected) SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(cal.time) else "Tareekh chunein"
    }

    val formattedTime = remember(hour, minute, timeSelected) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        if (timeSelected) SimpleDateFormat("hh:mm a", Locale.getDefault()).format(cal.time) else "Samay chunein"
    }

    val repeatOptions = listOf("Ek Baar", "Rozana", "Har Hafte")
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        @Suppress("DEPRECATION")
        val picked = result.data?.getParcelableExtra<android.net.Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        if (picked != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    picked,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        alarmSoundUri = picked?.toString()
    }

    Scaffold(
        containerColor = Cream,
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 14.dp)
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
                    text = "Nayi Yaad-daasht",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF1A1A1A)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) showError = false
                    },
                    label = {
                        Text(
                            text = "Kya yaad dilana hai?",
                            fontSize = 20.sp
                        )
                    },
                    placeholder = {
                        Text(
                            text = "Jaise: Subah ki dawai",
                            fontSize = 20.sp
                        )
                    },
                    textStyle = TextStyle(fontSize = 22.sp, color = Color(0xFF1A1A1A)),
                    isError = showError,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = Teal,
                        unfocusedBorderColor = Color(0xFFBDBDBD)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (showError) {
                    Text(
                        text = "Kripya yaad-daasht ka naam likhein.",
                        fontSize = 20.sp,
                        color = EmergencyRed,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text("Reminder ka tareeka", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(ReminderKind.REMINDER to "Normal Reminder", ReminderKind.ALARM to "Alarm").forEach { (kind, label) ->
                        val selected = reminderKind == kind
                        androidx.compose.material3.OutlinedButton(
                            onClick = { reminderKind = kind },
                            modifier = Modifier.weight(1f).height(64.dp),
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Teal else Color.Gray)
                        ) {
                            Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(
                    "Dono ring karenge aur har 10 minute baad dobara bajenge jab tak aap DONE na dabayein.",
                    fontSize = 17.sp,
                    color = Color(0xFF424242)
                )
                if (reminderKind == ReminderKind.ALARM) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Choose alarm sound")
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                alarmSoundUri?.let { putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, android.net.Uri.parse(it)) }
                            }
                            soundPicker.launch(pickerIntent)
                        },
                        modifier = Modifier.fillMaxWidth().height(58.dp)
                    ) {
                        Text(if (alarmSoundUri == null) "Alarm ki awaaz chunein" else "Alarm ki awaaz badlein", fontSize = 18.sp)
                    }
                    Text("Awaaz ka volume phone ke Alarm volume se control hota hai.", fontSize = 16.sp)
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = {
                        Text(
                            text = "Aur jaankari (optional)",
                            fontSize = 20.sp
                        )
                    },
                    placeholder = {
                        Text(
                            text = "Jaise: Khane ke baad 1 goli",
                            fontSize = 20.sp
                        )
                    },
                    textStyle = TextStyle(fontSize = 20.sp, color = Color(0xFF1A1A1A)),
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = Teal,
                        unfocusedBorderColor = Color(0xFFBDBDBD)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Prakaar Chunein",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1A1A)
                )

                val types = ReminderType.entries
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    types.chunked(2).forEach { rowTypes ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowTypes.forEach { type ->
                                val isSelected = selectedType == type
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) {
                                            type.color.copy(alpha = 0.14f)
                                        } else {
                                            Color.White
                                        }
                                    ),
                                    border = BorderStroke(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) type.color else Color(0xFFD0D0D0)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 64.dp)
                                        .clickable { selectedType = type }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 16.dp)
                                    ) {
                                        Icon(
                                            imageVector = type.icon,
                                            contentDescription = type.label,
                                            tint = type.color,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = type.label,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF1A1A1A)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Tareekh aur Samay",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1A1A)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Aaj" to 0, "Kal" to 1).forEach { (label, days) ->
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                val selected = Calendar.getInstance().apply {
                                    add(Calendar.DAY_OF_YEAR, days)
                                }
                                year = selected.get(Calendar.YEAR)
                                month = selected.get(Calendar.MONTH)
                                day = selected.get(Calendar.DAY_OF_MONTH)
                                dateSelected = true
                                dateTimeError = null
                            },
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        dateSelected = false
                        timeSelected = false
                        dateTimeError = null
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Chuni hui tareekh aur samay saaf karein", fontSize = 17.sp)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.5.dp, Teal.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 64.dp)
                            .clickable {
                                val picker = DatePickerDialog(
                                    context,
                                    { _, selectedYear, selectedMonth, selectedDay ->
                                        year = selectedYear
                                        month = selectedMonth
                                        day = selectedDay
                                        dateSelected = true
                                        dateTimeError = null
                                    },
                                    year,
                                    month,
                                    day
                                )
                                picker.datePicker.minDate = Calendar.getInstance().apply {
                                    set(Calendar.HOUR_OF_DAY, 0)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }.timeInMillis
                                picker.show()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = "Tareekh Chunein",
                                tint = Teal,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = formattedDate,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1A1A1A)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.5.dp, Saffron.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 64.dp)
                            .clickable {
                                TimePickerDialog(
                                    context,
                                    { _, selectedHour, selectedMinute ->
                                        hour = selectedHour
                                        minute = selectedMinute
                                        timeSelected = true
                                        dateTimeError = null
                                    },
                                    hour,
                                    minute,
                                    false
                                ).show()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccessTime,
                                contentDescription = "Samay Chunein",
                                tint = Saffron,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = formattedTime,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1A1A1A)
                            )
                        }
                    }
                }

                dateTimeError?.let { message ->
                    Text(
                        text = message,
                        fontSize = 18.sp,
                        color = EmergencyRed,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = "Dohraav (Repeat)",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1A1A)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    repeatOptions.forEach { option ->
                        val isSelected = selectedRepeat == option
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) Teal else Color.White,
                            border = BorderStroke(
                                width = 1.5.dp,
                                color = if (isSelected) Teal else Color(0xFFD0D0D0)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable { selectedRepeat = option }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp)
                            ) {
                                Text(
                                    text = option,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else Color(0xFF1A1A1A)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    if (title.isBlank()) {
                        showError = true
                    } else {
                        val scheduledAt = Calendar.getInstance().apply {
                            clear()
                            set(year, month, day, hour, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                        if (!dateSelected || !timeSelected) {
                            dateTimeError = "Kripya tareekh aur samay dono chunein."
                        } else if (scheduledAt <= System.currentTimeMillis()) {
                            dateTimeError = "Yeh samay beet chuka hai. Kripya aage ka samay chunein."
                        } else {
                            val type = when (selectedType) {
                                ReminderType.DAWAI -> DomainReminderType.MEDICINE
                                ReminderType.DOCTOR -> DomainReminderType.APPOINTMENT
                                ReminderType.ROZANA -> DomainReminderType.DAILY_TASK
                                ReminderType.CUSTOM -> DomainReminderType.CUSTOM
                            }
                            val repeat = when (selectedRepeat) {
                                "Rozana" -> RepeatType.DAILY
                                "Har Hafte" -> RepeatType.WEEKLY
                                else -> RepeatType.ONCE
                            }
                            val reminder = Reminder(
                                title = title,
                                description = description,
                                type = type,
                                dateTime = scheduledAt,
                                repeatType = repeat,
                                createdAt = System.currentTimeMillis(),
                                kind = reminderKind,
                                alarmSoundUri = alarmSoundUri
                            )
                            scope.launch {
                                when (val result = viewModel.saveReminder(reminder)) {
                                    is RemindersViewModel.SaveResult.Saved -> {
                                        val message = when {
                                            !result.notificationScheduled -> "Yaad-daasht save ho gayi, lekin notification schedule nahi ho saka."
                                            !result.notificationsEnabled -> "Yaad-daasht save ho gayi. Notifications band hain; phone Settings mein unhe chalu karein."
                                            !result.exactAlarmAvailable -> "Yaad-daasht save ho gayi. Exact alarm access band hai; delivery der se ho sakti hai aur background ringing par pabandi ho sakti hai."
                                            !result.fullScreenAllowed -> "Ringing schedule ho gayi. Android alarm screen ki jagah notification dikha sakta hai; controls ke liye notification tap karein."
                                            else -> "Yaad-daasht save ho gayi aur ringing schedule ho gayi."
                                        }
                                        snackbarHostState.showSnackbar(message)
                                        navController.popBackStack()
                                    }
                                    RemindersViewModel.SaveResult.Duplicate ->
                                        dateTimeError = "Yahi yaad-daasht isi samay ke liye pehle se hai."
                                    RemindersViewModel.SaveResult.InvalidDateTime ->
                                        dateTimeError = "Kripya naam aur aage ka samay chunein."
                                    RemindersViewModel.SaveResult.AlreadySaving -> Unit
                                    is RemindersViewModel.SaveResult.Failed ->
                                        dateTimeError = "Save nahi hua: ${result.message}"
                                }
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Teal,
                    contentColor = Color.White
                ),
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isSaving) "Save ho raha hai…" else "Mahfooz Karein",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
