package com.example

import android.content.Context
import android.graphics.Color as AndroidColor
import android.net.ConnectivityManager
import android.net.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiAiViewModel
import com.example.ai.configureAppCheck
import com.example.data.LogisticsRepository
import com.example.data.SecurityUtils
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signInWithGoogle
import com.example.ui.auth.signOutCompletely
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.CourierDashboardScreen
import com.example.ui.screens.RoleLoginScreen
import com.example.ui.theme.SafaMarwaTheme
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.RoleSession
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.WHITE,
                AndroidColor.WHITE
            )
        )
        setContent {
            SafaMarwaTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var authBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var pendingCourierLogin by remember { mutableStateOf<Pair<String, String>?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    // Attempt silent Google sign-in once on launch so returning phones sync automatically.
    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(context)
        }
    }

    val connectGoogle: (onSuccess: (() -> Unit)?) -> Unit = { onSuccess ->
        authError = null
        authBusy = true
        scope.launch {
            val result = signInWithGoogle(context)
            authBusy = false
            result.onSuccess {
                onSuccess?.invoke()
            }.onFailure { error ->
                pendingCourierLogin = null
                authError = error.localizedMessage ?: "Google Cloud Sync connection failed."
            }
        }
    }

    val user = currentUser
    if (user == null) {
        // Show the exact Courier & Admin Portal immediately. Zero Firestore calls run while signed out.
        RoleLoginScreen(
            isLoading = authBusy,
            errorMessage = authError,
            cloudSyncEmail = null,
            onConnectCloudSync = { connectGoogle(null) },
            onSwitchCloudAccount = null,
            onClearError = { authError = null },
            onCourierLogin = { courierId, password ->
                if (courierId.trim().isEmpty()) {
                    authError = "Please enter your Courier ID number."
                    return@RoleLoginScreen
                }
                if (password.isEmpty()) {
                    authError = "Please enter your password."
                    return@RoleLoginScreen
                }
                pendingCourierLogin = courierId to password
                connectGoogle(null)
            },
            onAdminLogin = { email, password ->
                val cleanEmail = email.trim()
                if (cleanEmail.isEmpty()) {
                    authError = "Please enter your admin ID."
                    return@RoleLoginScreen
                }
                if (password.isEmpty()) {
                    authError = "Please enter your admin password."
                    return@RoleLoginScreen
                }
                if (!SecurityUtils.verifyAdminCredentials(cleanEmail, password)) {
                    authError = "Invalid admin ID or password."
                    return@RoleLoginScreen
                }
                pendingCourierLogin = null
                connectGoogle(null)
            },
        )
        return
    }

    val aiViewModel: GeminiAiViewModel = viewModel()
    val aiMessages by aiViewModel.messages.collectAsStateWithLifecycle()
    val aiResponseState by aiViewModel.responseState.collectAsStateWithLifecycle()

    val performAccountSignOut: () -> Unit = {
        aiViewModel.clearConversation()
        pendingCourierLogin = null
        authError = null
        scope.launch {
            signOutCompletely(context)
        }
    }

    key(user.uid) {
        val viewModel: AppViewModel = viewModel(
            key = user.uid,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val firestore = FirebaseFirestore.getInstance(databaseId)
                    AppViewModel(
                        repository = LogisticsRepository(db = firestore),
                        userUid = user.uid,
                        userEmail = user.email,
                        emailVerified = user.isEmailVerified,
                    )
                }
            }
        )

        val session by viewModel.session.collectAsStateWithLifecycle()
        val loginLoading by viewModel.loginLoading.collectAsStateWithLifecycle()
        val loginError by viewModel.loginError.collectAsStateWithLifecycle()
        val actionLoading by viewModel.actionLoading.collectAsStateWithLifecycle()
        val actionFeedback by viewModel.actionFeedback.collectAsStateWithLifecycle()
        val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
        val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, viewModel) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.ensureOnline()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)

            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val networkCallback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    viewModel.ensureOnline()
                }
            }
            runCatching { cm?.registerDefaultNetworkCallback(networkCallback) }

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                runCatching { cm?.unregisterNetworkCallback(networkCallback) }
            }
        }

        // If user entered Courier ID + Password before connecting Google, complete login automatically.
        LaunchedEffect(user.uid, session, pendingCourierLogin) {
            val pending = pendingCourierLogin ?: return@LaunchedEffect
            if (session is RoleSession.LoggedOut) {
                pendingCourierLogin = null
                viewModel.loginAsCourier(pending.first, pending.second)
            } else if (session is RoleSession.CourierSession || session is RoleSession.Admin) {
                pendingCourierLogin = null
            }
        }

        when (val activeSession = session) {
            is RoleSession.Initializing -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is RoleSession.LoggedOut -> {
                RoleLoginScreen(
                    isLoading = loginLoading || authBusy,
                    errorMessage = loginError ?: authError,
                    cloudSyncEmail = user.email,
                    onConnectCloudSync = null,
                    onSwitchCloudAccount = performAccountSignOut,
                    onClearError = {
                        viewModel.clearLoginError()
                        authError = null
                    },
                    onCourierLogin = viewModel::loginAsCourier,
                    onAdminLogin = viewModel::loginAsAdmin,
                )
            }

            is RoleSession.Admin -> {
                val adminState by viewModel.adminDashboardState.collectAsStateWithLifecycle()
                AdminDashboardScreen(
                    adminEmail = activeSession.email,
                    dashboardState = adminState,
                    actionLoading = actionLoading,
                    actionFeedback = actionFeedback,
                    isRefreshing = isRefreshing,
                    isOnline = isOnline,
                    onRefresh = viewModel::refreshNow,
                    onClearFeedback = viewModel::clearActionFeedback,
                    onRegisterCourier = viewModel::registerCourier,
                    onEditCourier = viewModel::updateCourier,
                    onCancelCourier = viewModel::cancelCourierRegistration,
                    onReactivateCourier = viewModel::reactivateCourierRegistration,
                    onAddDailyRecord = viewModel::addDailyRecord,
                    onAddSalaryAdvance = viewModel::addSalaryAdvance,
                    onEditDailyRecord = viewModel::updateDailyRecord,
                    onCancelRecord = viewModel::cancelDailyRecord,
                    onRestoreRecord = viewModel::restoreDailyRecord,
                    aiMessages = aiMessages,
                    aiResponseState = aiResponseState,
                    onSendAiPrompt = aiViewModel::sendMessage,
                    onClearAiChat = aiViewModel::clearConversation,
                    onDismissAiError = aiViewModel::dismissError,
                    onLogout = performAccountSignOut,
                )
            }

            is RoleSession.CourierSession -> {
                val courierState by viewModel.courierDashboardState.collectAsStateWithLifecycle()
                CourierDashboardScreen(
                    courierId = activeSession.courierId,
                    courierName = activeSession.courierName,
                    dashboardState = courierState,
                    isRefreshing = isRefreshing,
                    isOnline = isOnline,
                    onRefresh = viewModel::refreshNow,
                    aiMessages = aiMessages,
                    aiResponseState = aiResponseState,
                    onSendAiPrompt = aiViewModel::sendMessage,
                    onClearAiChat = aiViewModel::clearConversation,
                    onDismissAiError = aiViewModel::dismissError,
                    onLogout = performAccountSignOut,
                )
            }
        }
    }
}
