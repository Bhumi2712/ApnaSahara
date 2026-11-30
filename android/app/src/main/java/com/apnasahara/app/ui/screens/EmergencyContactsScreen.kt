package com.apnasahara.app.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.apnasahara.app.ui.components.Cream
import com.apnasahara.app.ui.components.EmergencyContact
import com.apnasahara.app.ui.components.EmergencyContactCard
import com.apnasahara.app.ui.components.EmergencyRed
import com.apnasahara.app.ui.components.Saffron
import com.apnasahara.app.ui.components.Teal

@Composable
fun EmergencyContactsScreen(
    navController: NavController,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val maxContacts = 5

    val contacts = remember {
        mutableStateListOf(
            EmergencyContact(
                id = "1",
                name = "Neha Sharma",
                phone = "+91 98765 43210",
                relationship = "Beti",
                priority = 5
            ),
            EmergencyContact(
                id = "2",
                name = "Rahul Sharma",
                phone = "+91 98111 22334",
                relationship = "Beta",
                priority = 4
            ),
            EmergencyContact(
                id = "3",
                name = "Dr. Verma",
                phone = "+91 98222 55667",
                relationship = "Family Doctor",
                priority = 3
            )
        )
    }

    var showEditDialog by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<EmergencyContact?>(null) }
    var contactToDelete by remember { mutableStateOf<EmergencyContact?>(null) }

    Scaffold(
        containerColor = Cream,
        floatingActionButton = {
            if (contacts.size < maxContacts) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingContact = null
                        showEditDialog = true
                    },
                    containerColor = Saffron,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.height(60.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Sampark Jodein",
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sampark Jodein",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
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

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Emergency Sampark",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF1A1A1A)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Teal.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${contacts.size} / $maxContacts",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Teal,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Mushkil ke samay in 5 logon tak sabse pehle madad ki khabar jaayegi.",
                fontSize = 20.sp,
                color = Color(0xFF424242),
                lineHeight = 26.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                contentPadding = PaddingValues(bottom = 88.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(contacts, key = { it.id }) { contact ->
                    EmergencyContactCard(
                        contact = contact,
                        onCall = {
                            val dialIntent = Intent(
                                Intent.ACTION_DIAL,
                                Uri.parse("tel:${contact.phone}")
                            )
                            context.startActivity(dialIntent)
                        },
                        onEdit = {
                            editingContact = contact
                            showEditDialog = true
                        },
                        onDelete = {
                            contactToDelete = contact
                        }
                    )
                }
            }
        }
    }

    if (showEditDialog) {
        ContactEditDialog(
            existing = editingContact,
            onDismiss = { showEditDialog = false },
            onSave = { name, phone, relationship, priority ->
                val current = editingContact
                if (current == null) {
                    if (contacts.size < maxContacts) {
                        contacts.add(
                            EmergencyContact(
                                id = System.currentTimeMillis().toString(),
                                name = name,
                                phone = phone,
                                relationship = relationship,
                                priority = priority
                            )
                        )
                    }
                } else {
                    val idx = contacts.indexOfFirst { it.id == current.id }
                    if (idx >= 0) {
                        contacts[idx] = current.copy(
                            name = name,
                            phone = phone,
                            relationship = relationship,
                            priority = priority
                        )
                    }
                }
                showEditDialog = false
            }
        )
    }

    contactToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { contactToDelete = null },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Sampark Hatayein?",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1A1A)
                )
            },
            text = {
                Text(
                    text = "Kya aap ${target.name} ko emergency list se hatana chahte hain?",
                    fontSize = 20.sp,
                    color = Color(0xFF333333)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        contacts.removeAll { it.id == target.id }
                        contactToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmergencyRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.height(50.dp)
                ) {
                    Text(
                        text = "Haan, Hatayein",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { contactToDelete = null },
                    modifier = Modifier.height(50.dp)
                ) {
                    Text(
                        text = "Nahi",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A1A1A)
                    )
                }
            }
        )
    }
}

@Composable
private fun ContactEditDialog(
    existing: EmergencyContact?,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, relationship: String, priority: Int) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var relationship by remember { mutableStateOf(existing?.relationship ?: "") }
    var priority by remember { mutableIntStateOf(existing?.priority ?: 5) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = if (existing == null) "Naya Sampark Jodein" else "Sampark Badlein",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1A1A1A)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        showError = false
                    },
                    label = { Text("Naam", fontSize = 18.sp) },
                    textStyle = TextStyle(fontSize = 20.sp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        showError = false
                    },
                    label = { Text("Phone Number", fontSize = 18.sp) },
                    textStyle = TextStyle(fontSize = 20.sp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = relationship,
                    onValueChange = { relationship = it },
                    label = { Text("Rishta (jaise: Beti, Beta)", fontSize = 18.sp) },
                    textStyle = TextStyle(fontSize = 20.sp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Prathmikta (Priority):",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1A1A1A)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (star in 1..5) {
                        IconButton(
                            onClick = { priority = star },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (star <= priority) {
                                    Icons.Filled.Star
                                } else {
                                    Icons.Outlined.StarOutline
                                },
                                contentDescription = "Priority $star",
                                tint = if (star <= priority) Saffron else Color(0xFFBDBDBD),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }

                if (showError) {
                    Text(
                        text = "Kripya naam aur phone number bharein.",
                        fontSize = 18.sp,
                        color = EmergencyRed,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank() || phone.isBlank()) {
                        showError = true
                    } else {
                        onSave(
                            name.trim(),
                            phone.trim(),
                            relationship.ifBlank { "Parivaar" }.trim(),
                            priority
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Teal,
                    contentColor = Color.White
                ),
                modifier = Modifier.height(50.dp)
            ) {
                Text(
                    text = "Mahfooz Karein",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.height(50.dp)
            ) {
                Text(
                    text = "Radd Karein",
                    fontSize = 18.sp,
                    color = Color(0xFF1A1A1A)
                )
            }
        }
    )
}
