package com.apnasahara.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class StatusLevel(val color: Color, val label: String) {
    GREEN(Color(0xFF388E3C), "Active"),
    YELLOW(Color(0xFFFFA000), "Warning"),
    RED(Color(0xFFD32F2F), "Alert")
}

@Composable
fun StatusIndicator(
    status: StatusLevel,
    label: String? = null,
    modifier: Modifier = Modifier
) {
    val semanticLabel = label ?: status.label

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
        modifier = modifier
            .padding(4.dp)
            .semantics {
                contentDescription = "Status: $semanticLabel"
            }
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(status.color)
        )
        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF212121)
            )
        }
    }
}
