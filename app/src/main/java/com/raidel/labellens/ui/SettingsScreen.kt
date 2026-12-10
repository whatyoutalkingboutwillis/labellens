@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.raidel.labellens.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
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

@Composable
fun SettingsScreen(
    apiKey: String,
    model: String,
    baseUrl: String,
    relaySecret: String,
    onSave: (apiKey: String, model: String, baseUrl: String, relaySecret: String) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
) {
    var key by remember { mutableStateOf(apiKey) }
    var mdl by remember { mutableStateOf(model) }
    var url by remember { mutableStateOf(baseUrl) }
    var sec by remember { mutableStateOf(relaySecret) }
    var saved by remember { mutableStateOf(false) }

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

            Button(
                onClick = {
                    onSave(key, mdl, url, sec)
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
