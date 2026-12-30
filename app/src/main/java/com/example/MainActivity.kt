package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.AuctionRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSignOut
import com.example.ui.lobby.LobbyScreen
import com.example.ui.lobby.LobbyViewModel
import com.example.ui.room.AuctionRoomScreen
import com.example.ui.room.AuctionRoomViewModel
import com.example.ui.theme.BidArenaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_LOBBY = "lobby"
private const val ROUTE_ROOM = "room/{roomCode}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BidArenaTheme {
                BidArenaApp()
            }
        }
    }
}

@Composable
private fun BidArenaApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
    } else {
        key(user.uid) {
            AuthenticatedNavHost(
                currentUserId = user.uid,
                displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Player",
            )
        }
    }
}

@Composable
private fun AuthenticatedNavHost(
    currentUserId: String,
    displayName: String,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    NavHost(
        navController = navController,
        startDestination = ROUTE_LOBBY,
    ) {
        composable(ROUTE_LOBBY) {
            val lobbyViewModel: LobbyViewModel = viewModel(
                key = "lobby_$currentUserId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        LobbyViewModel(
                            repository = AuctionRepository(db),
                            currentUserId = currentUserId,
                            defaultDisplayName = displayName,
                        )
                    }
                },
            )
            LobbyScreen(
                viewModel = lobbyViewModel,
                userDisplayName = displayName,
                onOpenRoom = { roomCode ->
                    navController.navigate("room/$roomCode") {
                        launchSingleTop = true
                    }
                },
                onSignOut = {
                    performSignOut(
                        credentialManager = credentialManager,
                        scope = scope,
                    )
                },
            )
        }

        composable(
            route = ROUTE_ROOM,
            arguments = listOf(navArgument("roomCode") { type = NavType.StringType }),
        ) { backStackEntry ->
            val roomCode = backStackEntry.arguments?.getString("roomCode")?.uppercase() ?: return@composable
            val roomViewModel: AuctionRoomViewModel = viewModel(
                key = "room_${currentUserId}_$roomCode",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        AuctionRoomViewModel(
                            repository = AuctionRepository(db),
                            roomCode = roomCode,
                            currentUserId = currentUserId,
                        )
                    }
                },
            )
            AuctionRoomScreen(
                viewModel = roomViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
            )
        }
    }
}
