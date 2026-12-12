package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.IndustrialAiRepository
import com.example.data.IndustrialRepository
import com.example.data.authStateFlow
import com.example.data.signOutUser
import com.example.ui.AuthScreen
import com.example.ui.MainWorkspaceShell
import com.example.ui.theme.IndustrialGuardTheme
import com.example.ui.theme.IndustrialNavy
import com.example.viewmodel.IndustrialViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure Firebase App Check before Firebase.ai or Firestore calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            IndustrialGuardTheme {
                IndustrialGuardRoot()
            }
        }
    }
}

@Composable
private fun IndustrialGuardRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IndustrialNavy)
    ) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                onAuthSuccess = {
                    // Firebase.auth.authStateFlow() emits the signed-in user automatically.
                }
            )
        } else {
            val uid = user.uid
            key(uid) {
                val repository = remember(uid) { IndustrialRepository(context.applicationContext) }
                val aiRepository = remember(uid) { IndustrialAiRepository() }
                val vm: IndustrialViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            IndustrialViewModel(
                                repository = repository,
                                aiRepository = aiRepository,
                                currentUserId = uid,
                                userDisplayName = user.displayName ?: "Lead Reliability Engineer",
                                userEmail = user.email ?: ""
                            )
                        }
                    }
                )
                MainWorkspaceShell(
                    viewModel = vm,
                    onSignOut = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    }
                )
            }
        }
    }
}
