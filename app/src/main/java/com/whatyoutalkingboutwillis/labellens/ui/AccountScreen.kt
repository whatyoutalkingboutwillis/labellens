package com.whatyoutalkingboutwillis.labellens.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Base64
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.whatyoutalkingboutwillis.labellens.data.DIET_OPTIONS
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Account screen. Sign-in uses Credential Manager against a Google OAuth **web** client ID
 * registered for this app's package name + signing certificate.
 *
 * Until that client ID exists the screen says so plainly — a "Continue with Google" button
 * that cannot work would be a lie, and this app does not ship those.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    profileName: String,
    profileDiets: Set<String>,
    scanCount: Int,
    clientId: String,
    signedInEmail: String?,
    onSignedIn: (email: String, sub: String?) -> Unit,
    onSignOut: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val configured = clientId.isNotBlank()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Account") },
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
            SectionCard(title = "Your profile") {
                Text(
                    profileName.takeIf { it.isNotBlank() } ?: "No name set",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (profileDiets.isEmpty()) {
                    Text(
                        "No diet preferences yet — scans show general verdicts only.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DIET_OPTIONS.filter { it.id in profileDiets }.forEach { opt ->
                            Text(
                                opt.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Text(
                    "$scanCount scans saved on this device",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = onOpenSettings) {
                    Text("Edit profile in Settings")
                }
            }

            SectionCard(title = "Google account") {
                when {
                    signedInEmail != null -> {
                        Text(
                            "Signed in as $signedInEmail",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Your identity is remembered on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onSignOut) { Text("Sign out") }
                    }

                    !configured -> {
                        Text(
                            "Google sign-in isn't configured yet.",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "It needs a Google Cloud OAuth client for this app. Create one, then " +
                                "paste the web client ID in Settings:\n\n" +
                                "1. console.cloud.google.com → new project\n" +
                                "2. APIs & Services → OAuth consent screen → External → fill it in\n" +
                                "3. Credentials → Create credentials → OAuth client ID\n" +
                                "   • Android: package com.whatyoutalkingboutwillis.labellens +\n" +
                                "     the debug signing SHA-1\n" +
                                "   • Web application: copy its client ID\n" +
                                "4. Paste that client ID in Settings → Google sign-in",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onOpenSettings) {
                            Text("Open Settings to paste it")
                        }
                    }

                    else -> {
                        Text(
                            "Sign in to keep your identity with you across reinstalls.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                busy = true
                                error = null
                                scope.launch {
                                    try {
                                        val activity = context.findActivity() ?: context
                                        val manager = CredentialManager.create(activity)
                                        val option = GetGoogleIdOption.Builder()
                                            .setServerClientId(clientId)
                                            .setFilterByAuthorizedAccounts(false)
                                            .setAutoSelectEnabled(false)
                                            .build()
                                        val request = GetCredentialRequest.Builder()
                                            .addCredentialOption(option)
                                            .build()
                                        val result = manager.getCredential(activity, request)
                                        val credential = result.credential
                                        if (credential is CustomCredential &&
                                            credential.type ==
                                            GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                                        ) {
                                            val google =
                                                GoogleIdTokenCredential.createFrom(credential.data)
                                            onSignedIn(google.id, subjectFrom(google.idToken))
                                        } else {
                                            error = "Unexpected credential type."
                                        }
                                    } catch (e: GetCredentialCancellationException) {
                                        error = "Sign-in cancelled."
                                    } catch (e: GetCredentialException) {
                                        error = "Google sign-in failed: ${e.message ?: e.type}"
                                    } catch (e: Exception) {
                                        error = "Google sign-in failed: ${e.message}"
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (busy) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.padding(2.dp))
                                    Text("Contacting Google…")
                                }
                            } else {
                                Text("Continue with Google")
                            }
                        }
                    }
                }
                error?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            SectionCard(title = "What this does today") {
                Text(
                    "Sign-in currently stores your identity on this device. Your scan history and " +
                        "profile still live only here — cloud sync is the next step, and it will " +
                        "build on exactly this account.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

/** `sub` claim from the ID token payload — the stable per-account id a backend would key on. */
private fun subjectFrom(idToken: String?): String? = runCatching {
    val payload = idToken?.split(".")?.getOrNull(1) ?: return null
    val json = String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING))
    JSONObject(json).optString("sub").takeIf { it.isNotBlank() }
}.getOrNull()

private fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
