package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.ClipFrameRepository
import com.example.ui.AuthScreen
import com.example.ui.ProfileScreen
import com.example.ui.components.TextureEngine
import com.example.ui.theme.ClipFrameTheme
import com.example.viewmodel.ProfileViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.memoryCacheSettings

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CapCut-style background GPU texture warm-up (zero lag on first frame)
        TextureEngine.warmUp(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            val auth = remember { Firebase.auth }
            val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(
                initialValue = auth.currentUser,
            )
            val user = currentUser

            if (user == null) {
                ClipFrameTheme(darkTheme = true) {
                    AuthScreen(
                        isDarkTheme = true,
                        onAuthSuccess = { /* authStateFlow updates automatically */ },
                    )
                }
            } else {
                // Key composition AND ViewModel by UID so account switches cleanly reset listeners
                key(user.uid) {
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()
                    val credentialManager = remember(context) { CredentialManager.create(context) }

                    val viewModel: ProfileViewModel = viewModel(
                        key = user.uid,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY]) {
                                    "APPLICATION_KEY missing from CreationExtras"
                                }
                                val dbId = app.getString(R.string.firestore_database_id)
                                val db = FirebaseFirestore.getInstance(dbId).apply {
                                    runCatching {
                                        firestoreSettings = firestoreSettings {
                                            setLocalCacheSettings(memoryCacheSettings {})
                                        }
                                    }
                                }
                                val repo = ClipFrameRepository(db)
                                ProfileViewModel(
                                    repository = repo,
                                    currentUserId = user.uid,
                                    userDisplayName = user.displayName ?: "Viewer",
                                    userEmail = user.email ?: "",
                                )
                            }
                        },
                    )
                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                    LaunchedEffect(uiState.isDarkTheme) {
                        val barStyle = if (uiState.isDarkTheme) {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        }
                        enableEdgeToEdge(
                            statusBarStyle = barStyle,
                            navigationBarStyle = barStyle,
                        )
                    }

                    DisposableEffect(Unit) {
                        onDispose { /* Listeners auto-cancel with viewModelScope */ }
                    }

                    ClipFrameTheme(darkTheme = uiState.isDarkTheme) {
                        ProfileScreen(
                            viewModel = viewModel,
                            onSignOutClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
