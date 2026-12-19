package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.model.ResolvedSession
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.remote.InstructorMessagingService
import com.example.data.remote.PostcodesRepository
import com.example.data.repository.DispatchAllocationRepository
import com.example.data.repository.DispatchRepository
import com.example.service.LocationTrackingService
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FullScreenLoading
import com.example.ui.components.KudosSplashOverlay
import com.example.ui.screens.AdminHomeScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EmployeeDashboardScreen
import com.example.ui.theme.DriveDispatchTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.EmployeeViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Text

import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DriveDispatchTheme {
                var showSplash by remember { mutableStateOf(true) }
                Box(modifier = Modifier.fillMaxSize()) {
                    DriveDispatchRoot()
                    if (showSplash) {
                        KudosSplashOverlay(onFinished = { showSplash = false })
                    }
                }
            }
        }
    }
}

@Composable
private fun DriveDispatchRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        CredentialManager.create(context.applicationContext)
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val performSignOut: () -> Unit = {
        LocationTrackingService.stop(context)
        signOut(credentialManager, scope) {
            currentUser = null
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedShell(
                uid = user.uid,
                user = user,
                onSignOut = performSignOut
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    uid: String,
    user: com.google.firebase.auth.FirebaseUser,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val db = remember(context) {
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
    }
    val repository = remember(db) { DispatchRepository(db) }
    var sessionState by remember { mutableStateOf<UiState<ResolvedSession>>(UiState.Loading) }
    var retryToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(uid, retryToken) {
        sessionState = UiState.Loading
        repository.resolveSession(user)
            .onSuccess { sessionState = UiState.Success(it) }
            .onFailure { err ->
                sessionState = UiState.Error(err.message ?: "Failed to verify account role.")
            }
    }

    when (val state = sessionState) {
        is UiState.Loading -> FullScreenLoading("Verifying account permissions…")
        is UiState.Error -> EmptyStatePanel(
            icon = Icons.Filled.ErrorOutline,
            title = "Sign-in verification error",
            description = state.message,
            action = {
                Button(onClick = { retryToken++ }) { Text("Retry") }
            }
        )
        is UiState.Success -> {
            val session = state.data
            if (session.role == UserRole.ADMIN) {
                val adminVm: AdminViewModel = viewModel(
                    key = "admin_$uid",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val appDb = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                            val repo = DispatchRepository(appDb)
                            AdminViewModel(
                                repository = repo,
                                allocationRepo = DispatchAllocationRepository(repo),
                                postcodesRepo = PostcodesRepository(),
                                messagingService = InstructorMessagingService(
                                    context = app.applicationContext,
                                    adminEmail = session.email
                                ),
                                adminUid = uid,
                                adminEmail = session.email
                            )
                        }
                    }
                )
                AdminHomeScreen(
                    viewModel = adminVm,
                    adminName = session.displayName,
                    onSignOut = onSignOut
                )
            } else {
                val empVm: EmployeeViewModel = viewModel(
                    key = "emp_$uid",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val appDb = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                            val repo = DispatchRepository(appDb)
                            EmployeeViewModel(
                                repository = repo,
                                allocationRepo = DispatchAllocationRepository(repo),
                                currentUserId = uid
                            )
                        }
                    }
                )
                EmployeeDashboardScreen(
                    viewModel = empVm,
                    fallbackEmail = session.email,
                    onRetryActivation = { retryToken++ },
                    onSignOut = onSignOut
                )
            }
        }
    }
}
