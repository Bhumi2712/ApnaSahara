package com.apnasahara.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.apnasahara.app.ui.components.Cream
import com.apnasahara.app.ui.components.Language
import com.apnasahara.app.ui.components.LanguageCard
import com.apnasahara.app.ui.components.Saffron
import com.apnasahara.app.ui.components.Teal

@Composable
fun LanguageSelectScreen(
    navController: NavController,
    modifier: Modifier = Modifier
) {
    val languages = remember {
        listOf(
            Language(
                code = "hi",
                name = "Hindi",
                nativeScript = "हिन्दी",
                subtitle = "Aapki apni saral bhasha"
            ),
            Language(
                code = "en",
                name = "English",
                nativeScript = "English",
                subtitle = "Clear & simple English"
            ),
            Language(
                code = "hi-en",
                name = "Hinglish",
                nativeScript = "हिंग्लिश / Hinglish",
                subtitle = "Hindi aur English dono saath"
            )
        )
    }

    var selectedCode by remember { mutableStateOf("hi") }

    Scaffold(
        containerColor = Cream,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = null,
                    tint = Saffron,
                    modifier = Modifier
                        .size(56.dp)
                        .align(Alignment.Start)
                )

                Text(
                    text = "Apni Bhasha Chunein",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF1A1A1A),
                    lineHeight = 38.sp
                )

                Text(
                    text = "ApnaSahara isi bhasha mein aapse baat karega.",
                    fontSize = 20.sp,
                    color = Color(0xFF424242),
                    lineHeight = 28.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                languages.forEach { language ->
                    LanguageCard(
                        language = language,
                        isSelected = selectedCode == language.code,
                        onSelect = { selectedCode = language.code }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { navController.navigate("permission_setup") },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Teal,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                Text(
                    text = "Aage Badhein",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}
