package com.example.detectflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.detectflow.data.local.ProfileEntity
import com.example.detectflow.domain.model.AutomationScript
import com.example.detectflow.domain.model.BatteryMode
import com.example.detectflow.service.LaunchableApp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(
    profiles: List<ProfileEntity>,
    scripts: List<AutomationScript>,
    installedApps: List<LaunchableApp>,
    activeProfileId: String?,
    confirmDelete: Boolean,
    onBack: () -> Unit,
    onSelectActive: (String?) -> Unit,
    onSaveProfile: (ProfileEntity) -> Unit,
    onDuplicateProfile: (ProfileEntity) -> Unit,
    onDeleteProfile: (String) -> Unit
) {
    var editingProfile by remember { mutableStateOf<ProfileEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<ProfileEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("App Profiles") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val now = System.currentTimeMillis()
                        editingProfile = ProfileEntity(
                            id = "prof_$now",
                            name = "",
                            targetPackageName = "",
                            targetAppName = "Manual Target Switch",
                            defaultScriptId = scripts.firstOrNull()?.id,
                            orientation = "portrait",
                            batteryMode = BatteryMode.BALANCED.name,
                            safeModeJson = "{}",
                            panelPrefsJson = "{}",
                            createdAt = now,
                            updatedAt = now
                        )
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "New Profile")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "Link scripts to target apps, orientation, and per-app overlay defaults.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(profiles, key = { it.id }) { profile ->
                val isActive = profile.id == activeProfileId
                val linkedScript = scripts.firstOrNull { it.id == profile.defaultScriptId }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        if (isActive) 2.dp else 1.dp,
                        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth().clickable { onSelectActive(profile.id) }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Target: ${profile.targetAppName.ifBlank { "Manual App" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Default Script: ${linkedScript?.name ?: "None"} · ${profile.orientation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (isActive) {
                                Text("ACTIVE", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            } else {
                                TextButton(onClick = { onSelectActive(profile.id) }) { Text("Select") }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { editingProfile = profile }) { Text("Edit / Rename") }
                            OutlinedButton(onClick = { onDuplicateProfile(profile) }) { Text("Duplicate") }
                            IconButton(
                                onClick = {
                                    if (confirmDelete) deleteCandidate = profile else onDeleteProfile(profile.id)
                                }
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    editingProfile?.let { draft ->
        var name by remember(draft.id) { mutableStateOf(draft.name) }
        var targetPkg by remember(draft.id) { mutableStateOf(draft.targetPackageName) }
        var targetName by remember(draft.id) { mutableStateOf(draft.targetAppName) }
        var defaultScriptId by remember(draft.id) { mutableStateOf(draft.defaultScriptId) }
        var nameErr by remember(draft.id) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editingProfile = null },
            title = { Text(if (draft.name.isBlank()) "Create Profile" else "Edit Profile") },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; nameErr = null },
                            label = { Text("Profile Name *") },
                            isError = nameErr != null,
                            supportingText = nameErr?.let { { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Text("Assign Target App:", fontWeight = FontWeight.SemiBold)
                    }
                    items(installedApps.take(25)) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    targetPkg = app.packageName
                                    targetName = app.label
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = targetPkg == app.packageName, onClick = {
                                targetPkg = app.packageName
                                targetName = app.label
                            })
                            Spacer(Modifier.width(6.dp))
                            Text(app.label)
                        }
                    }
                    item {
                        Text("Default Script:", fontWeight = FontWeight.SemiBold)
                    }
                    items(scripts) { script ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { defaultScriptId = script.id }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = defaultScriptId == script.id, onClick = { defaultScriptId = script.id })
                            Spacer(Modifier.width(6.dp))
                            Text(script.name)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        nameErr = "Profile name cannot be empty."
                    } else {
                        onSaveProfile(
                            draft.copy(
                                name = trimmed,
                                targetPackageName = targetPkg,
                                targetAppName = targetName,
                                defaultScriptId = defaultScriptId,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        editingProfile = null
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingProfile = null }) { Text("Cancel") }
            }
        )
    }

    deleteCandidate?.let { prof ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete Profile?") },
            text = { Text("Remove '${prof.name}'?") },
            confirmButton = {
                Button(
                    onClick = {
                        deleteCandidate = null
                        onDeleteProfile(prof.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }
}
