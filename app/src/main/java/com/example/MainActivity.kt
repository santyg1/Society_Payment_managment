package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.DuesRepository
import com.example.ui.screens.AccessRestrictedScreen
import com.example.ui.screens.AdminShellScreen
import com.example.ui.screens.MemberPortalScreen
import com.example.ui.theme.DuesLedgerTheme
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.MemberViewModel
import com.example.viewmodel.SessionRole
import com.example.viewmodel.SessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DuesLedgerTheme {
                DuesLedgerRoot()
            }
        }
    }
}

@Composable
fun DuesLedgerRoot() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedSessionHost(user = user)
        }
    }
}

@Composable
private fun AuthenticatedSessionHost(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val handleSignOut: () -> Unit = {
        signOut(credentialManager = credentialManager, scope = scope)
    }

    val sessionViewModel: SessionViewModel = viewModel(
        key = "session_${user.uid}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirebaseFirestore.getInstance(
                    app.getString(R.string.firestore_database_id)
                )
                SessionViewModel(
                    repository = DuesRepository(db),
                    uid = user.uid,
                    email = user.email,
                    emailVerified = user.isEmailVerified,
                )
            }
        }
    )

    val role by sessionViewModel.sessionRole.collectAsStateWithLifecycle()

    when (val currentRole = role) {
        is SessionRole.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Verifying membership…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        is SessionRole.Admin -> {
            val adminViewModel: AdminViewModel = viewModel(
                key = "admin_${user.uid}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val db = FirebaseFirestore.getInstance(
                            app.getString(R.string.firestore_database_id)
                        )
                        AdminViewModel(
                            repository = DuesRepository(db),
                            adminUid = user.uid,
                        )
                    }
                }
            )
            AdminShellScreen(
                viewModel = adminViewModel,
                adminEmail = user.email.orEmpty(),
                onSignOut = handleSignOut,
            )
        }

        is SessionRole.ActiveMember -> {
            val member = currentRole.member
            val memberViewModel: MemberViewModel = viewModel(
                key = "member_${user.uid}_${member.id}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val db = FirebaseFirestore.getInstance(
                            app.getString(R.string.firestore_database_id)
                        )
                        MemberViewModel(
                            repository = DuesRepository(db),
                            currentUserId = user.uid,
                            memberEmail = member.email,
                            initialMember = member,
                        )
                    }
                }
            )
            MemberPortalScreen(
                viewModel = memberViewModel,
                onSignOut = handleSignOut,
            )
        }

        is SessionRole.PausedMember -> {
            AccessRestrictedScreen(
                email = currentRole.member.email,
                isPaused = true,
                memberName = currentRole.member.fullName,
                onSignOut = handleSignOut,
            )
        }

        is SessionRole.Unregistered -> {
            AccessRestrictedScreen(
                email = currentRole.email,
                isPaused = false,
                onSignOut = handleSignOut,
            )
        }

        is SessionRole.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = currentRole.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = handleSignOut) {
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}
