package com.smartnotebook.student

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartnotebook.student.data.datastore.AppLanguage
import com.smartnotebook.student.ui.navigation.AppNavigation
import com.smartnotebook.student.ui.theme.SmartNotebookTheme
import com.smartnotebook.student.ui.viewmodel.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

// النشاط الرئيسي الداعم لـ Hilt و Edge-to-Edge و RTL/LTR وقفل البصمة/PIN
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            var isUnlocked by remember { mutableStateOf(false) }

            val direction = if (settings.language == AppLanguage.ARABIC) {
                LayoutDirection.Rtl
            } else {
                LayoutDirection.Ltr
            }

            SmartNotebookTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    if (settings.appLockEnabled && !isUnlocked) {
                        LockScreenGate(
                            expectedPin = settings.appPinCode,
                            onAuthenticateBiometric = {
                                showBiometricPrompt { isUnlocked = true }
                            },
                            onUnlocked = { isUnlocked = true }
                        )
                    } else {
                        AppNavigation()
                    }
                }
            }
        }
    }

    private fun showBiometricPrompt(onSuccess: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("فتح دفتر الطالب الذكي")
            .setSubtitle("استخدم البصمة أو قفل الشاشة للمتابعة")
            .setNegativeButtonText("استخدام رمز PIN")
            .build()
        prompt.authenticate(info)
    }
}

@Composable
private fun LockScreenGate(
    expectedPin: String,
    onAuthenticateBiometric: () -> Unit,
    onUnlocked: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { onAuthenticateBiometric() }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("دفتر الطالب الذكي مقفل", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = {
                    pin = it
                    if (expectedPin.isNotEmpty() && it == expectedPin) onUnlocked()
                },
                label = { Text("أدخل رمز PIN") }
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onAuthenticateBiometric) {
                Text("فتح بالبصمة")
            }
        }
    }
}
