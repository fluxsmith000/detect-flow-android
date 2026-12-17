package com.example.detectflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.detectflow.data.local.ProfileEntity
import com.example.detectflow.domain.model.BatteryMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateScriptScreen(
    profiles: List<ProfileEntity>,
    defaultProfileId: String?,
    defaultBatteryMode: BatteryMode,
    onSave: (name: String, description: String, profileId: String?, batteryMode: BatteryMode) -> Unit,
    onCancel: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedProfileId by remember { mutableStateOf(defaultProfileId) }
    var batteryMode by remember { mutableStateOf(defaultBatteryMode) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create New Script") },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cancel")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Save immediately with just a name, then tap Play to configure actions directly over any target app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (validationError != null && it.isNotBlank()) validationError = null
                },
                label = { Text("Script name *") },
                placeholder = { Text("e.g., Daily Check-In Flow") },
                isError = validationError != null,
                supportingText = validationError?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                placeholder = { Text("What does this script automate?") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Profile Assignment", style = MaterialTheme.typography.titleMedium)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selectedProfileId == null) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (selectedProfileId == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedProfileId = null }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedProfileId == null, onClick = { selectedProfileId = null })
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("No linked profile", fontWeight = FontWeight.Medium)
                            Text("Choose target app dynamically when playing", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                profiles.forEach { profile ->
                    val chosen = selectedProfileId == profile.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (chosen) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedProfileId = profile.id }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = chosen, onClick = { selectedProfileId = profile.id })
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(profile.name, fontWeight = FontWeight.Medium)
                                Text(
                                    profile.targetAppName.ifBlank { "Manual App" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Text("Battery & Polling Mode", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                BatteryMode.entries.forEach { mode ->
                    FilterChip(
                        selected = batteryMode == mode,
                        onClick = { batteryMode = mode },
                        label = { Text(mode.name.replace("_", " ")) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isEmpty()) {
                            validationError = "Script name cannot be empty."
                        } else {
                            onSave(trimmed, description.trim(), selectedProfileId, batteryMode)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Script")
                }
            }
        }
    }
}
