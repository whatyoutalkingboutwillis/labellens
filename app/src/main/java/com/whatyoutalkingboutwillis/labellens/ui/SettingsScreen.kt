@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.whatyoutalkingboutwillis.labellens.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.whatyoutalkingboutwillis.labellens.data.DIET_OPTIONS

@Composable
fun SettingsScreen(
    profileName: String,
    profileDiets: Set<String>,
    apiKey: String,
    model: String,
    baseUrl: String,
    relaySecret: String,
    googleClientId: String,
    onSave: (apiKey: String, model: String, baseUrl: String, relaySecret: String, googleClientId: String) -> Unit,
    onSaveProfile: (name: String, diets: Set<String>) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
) {
    var key by remember { mutableStateOf(apiKey) }
    var mdl by remember { mutableStateOf(model) }
    var url by remember { mutableStateOf(baseUrl) }
    var sec by remember { mutableStateOf(relaySecret) }
    var cid by remember { mutableStateOf(googleClientId) }
    var saved by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(profileName) }
    var diets by remember { mutableStateOf(profileDiets) }
    var profileSaved by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Your profile — stored on this device. These power the personal flags on every scan.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(30); profileSaved = false },
                label = { Text("Your name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "What should LabelLens watch for?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DIET_OPTIONS.forEach { opt ->
                    FilterChip(
                        selected = opt.id in diets,
                        onClick = {
                            diets = if (opt.id in diets) diets - opt.id else diets + opt.id
                            profileSaved = false
                        },
                        label = { Text(opt.label) }
                    )
                }
            }
            Button(
                onClick = {
                    onSaveProfile(name, diets)
                    profileSaved = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save profile")
            }
            if (profileSaved) {
                Text(
                    "Profile saved ✓ — applies from your next scan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                "AI configuration — used on the next scan. Leave blank to fall back to the baked-in defaults.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = key,
                onValueChange = { key = it.trim(); saved = false },
                label = { Text("Gemini API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = mdl,
                onValueChange = { mdl = it; saved = false },
                label = { Text("AI model") },
                singleLine = true,
                supportingText = { Text("e.g. gemini-3.5-flash-lite") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = url,
                onValueChange = { url = it; saved = false },
                label = { Text("Relay / base URL") },
                singleLine = true,
                supportingText = { Text("Blank = call Google directly") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = sec,
                onValueChange = { sec = it; saved = false },
                label = { Text("Relay secret") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                "Google sign-in — paste the OAuth *web* client ID from your Google Cloud project. " +
                    "Leave blank to keep sign-in switched off.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = cid,
                onValueChange = { cid = it.trim(); saved = false },
                label = { Text("Google web client ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSave(key, mdl, url, sec, cid)
                    saved = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save settings")
            }
            if (saved) {
                Text(
                    "Saved ✓ — applies from your next scan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedButton(
                onClick = onClearHistory,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Clear scan history")
            }
        }
    }
}
