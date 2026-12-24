package com.whatyoutalkingboutwillis.labellens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.whatyoutalkingboutwillis.labellens.data.ProfileStore
import com.whatyoutalkingboutwillis.labellens.ui.LabelLensApp
import com.whatyoutalkingboutwillis.labellens.ui.OnboardingScreen
import com.whatyoutalkingboutwillis.labellens.ui.theme.LabelLensTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val profileStore = ProfileStore(this)
        var onboarded by mutableStateOf(profileStore.isOnboarded)
        setContent {
            LabelLensTheme {
                if (onboarded) {
                    LabelLensApp()
                } else {
                    OnboardingScreen(onFinished = { name, diets ->
                        profileStore.save(name, diets)
                        onboarded = true
                    })
                }
            }
        }
    }
}
