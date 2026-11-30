package com.apnasahara.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ReminderType(
    val label: String,
    val icon: ImageVector,
    val color: Color
) {
    DAWAI("Dawai", Icons.Filled.Medication, Color(0xFFD32F2F)),
    DOCTOR("Doctor", Icons.Filled.LocalHospital, Color(0xFF1565C0)),
    ROZANA("Rozana", Icons.Filled.Alarm, Color(0xFF388E3C)),
    CUSTOM("Custom", Icons.Filled.Event, Color(0xFFFF6B35))
}

data class ReminderItem(
    val id: String = "",
    val title: String,
    val description: String = "",
    val type: ReminderType = ReminderType.CUSTOM,
    val time: String = "",
    val date: String = "",
    val repeat: String = "Ek Baar",
    val isCompleted: Boolean = false,
    val kindLabel: String = "Reminder"
)

@Composable
fun ReminderCard(
    reminder: ReminderItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (reminder.isCompleted) Color(0xFFF5F5F5) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
                    .background(reminder.type.color)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Icon(
                imageVector = reminder.type.icon,
                contentDescription = reminder.type.label,
                tint = reminder.type.color,
                modifier = Modifier.size(42.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 16.dp, bottom = 16.dp, end = 16.dp)
            ) {
                Text(
                    text = reminder.title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (reminder.isCompleted) Color(0xFF757575) else Color(0xFF1A1A1A),
                    textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                Text(
                    text = reminder.kindLabel,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = reminder.type.color
                )
                if (reminder.description.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = reminder.description,
                        fontSize = 20.sp,
                        color = Color(0xFF424242),
                        maxLines = 2
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = reminder.time,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = reminder.type.color
                    )
                    if (reminder.date.isNotEmpty()) {
                        Text(
                            text = " • ${reminder.date}",
                            fontSize = 18.sp,
                            color = Color(0xFF616161)
                        )
                    }
                    if (reminder.repeat.isNotEmpty() && reminder.repeat != "Once" && reminder.repeat != "Ek Baar") {
                        Text(
                            text = " • ${reminder.repeat}",
                            fontSize = 18.sp,
                            color = Color(0xFF616161)
                        )
                    }
                }
            }
        }
    }
}
