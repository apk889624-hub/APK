package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AdminAccessResult
import com.example.data.AdminRepository
import com.example.model.AdminUser
import com.example.model.TaskStatus
import com.example.service.RpBoyMessagingService
import com.example.ui.AdminViewModel
import com.example.ui.AiInsightsViewModel
import com.example.ui.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOut
import com.example.ui.screens.AiAssistantSheetContent
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.OperationsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.RetailersScreen
import com.example.ui.theme.RPBoyAdminTheme
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AdminNavDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", R.string.nav_dashboard, Icons.Filled.Dashboard),
    EMPLOYEES("employees", R.string.nav_employees, Icons.Filled.Groups),
    RETAILERS("retailers", R.string.nav_retailers, Icons.Filled.Storefront),
    OPERATIONS("operations", R.string.nav_operations, Icons.Filled.WorkHistory),
    REPORTS("reports", R.string.nav_reports, Icons.Filled.Assessment)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        RpBoyMessagingService.ensureNotificationChannel(applicationContext)
        enableEdgeToEdge()
        setContent {
            RPBoyAdminTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        key(uid) {
            AdminAuthorizedGate(
                user = user,
                onSignOut = {
                    signOut(credentialManager = credentialManager, scope = scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun AdminAuthorizedGate(
    user: FirebaseUser,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember(context) {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        AdminRepository(FirebaseFirestore.getInstance(dbId))
    }

    var accessState by remember(user.uid) { mutableStateOf<AdminAccessResult?>(null) }
    var verifyError by remember(user.uid) { mutableStateOf<String?>(null) }

    LaunchedEffect(user.uid) {
        repository.verifyAndBootstrapAdmin(user)
            .onSuccess { accessState = it }
            .onFailure { verifyError = it.localizedMessage ?: "Failed to verify administrator status." }
    }

    when (val result = accessState) {
        null -> {
            AuthScreen(
                onAuthSuccess = {},
                isVerifyingAdmin = verifyError == null,
                deniedEmail = user.email,
                deniedReason = verifyError,
                onSignOutDenied = onSignOut
            )
        }
        is AdminAccessResult.Denied -> {
            AuthScreen(
                onAuthSuccess = {},
                deniedEmail = result.email,
                deniedReason = result.reason,
                onSignOutDenied = onSignOut
            )
        }
        is AdminAccessResult.Authorized -> {
            AdminShell(
                currentUserId = user.uid,
                adminUser = result.adminUser,
                onSignOut = onSignOut
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminShell(
    currentUserId: String,
    adminUser: AdminUser,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: AdminViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                AdminViewModel(AdminRepository(db), currentUserId)
            }
        }
    )

    val aiViewModel: AiInsightsViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer { AiInsightsViewModel() }
        }
    )

    // Request POST_NOTIFICATIONS runtime permission on Android 13+
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val employeesState by viewModel.employeesState.collectAsStateWithLifecycle()
    val retailersState by viewModel.retailersState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val aiBriefingState by aiViewModel.briefingState.collectAsStateWithLifecycle()
    val aiChatMessages by aiViewModel.chatMessages.collectAsStateWithLifecycle()
    val aiChatState by aiViewModel.chatState.collectAsStateWithLifecycle()

    val employees = (employeesState as? UiState.Success)?.data.orEmpty()
    val retailers = (retailersState as? UiState.Success)?.data.orEmpty()
    val attendance = (attendanceState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()

    var currentDestination by rememberSaveable { mutableStateOf(AdminNavDestination.DASHBOARD) }
    var operationsTab by rememberSaveable { mutableIntStateOf(0) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showAiAssistant by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    // Back handler for non-home destinations
    BackHandler(enabled = currentDestination != AdminNavDestination.DASHBOARD) {
        currentDestination = AdminNavDestination.DASHBOARD
    }

    val performanceList = remember(employees, retailers, transactions, attendance, tasks) {
        viewModel.computePerformanceSummaries()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(currentDestination.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    actions = {
                        IconButton(
                            onClick = { showAiAssistant = true },
                            modifier = Modifier.testTag("open_ai_assistant_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Gemini AI Operations Assistant",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.sign_out)
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        AdminNavDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = currentDestination == dest,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.height(8.dp))
                        AdminNavDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentDestination == dest,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 960.dp)
                            .fillMaxSize()
                    ) {
                        val firstStreamError = listOf(
                            employeesState,
                            retailersState,
                            attendanceState,
                            transactionsState,
                            tasksState,
                            notificationsState
                        ).filterIsInstance<UiState.Error>().firstOrNull()

                        if (firstStreamError != null && employees.isEmpty() && retailers.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = firstStreamError.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        } else if (employeesState is UiState.Loading && retailersState is UiState.Loading) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        } else {
                            when (currentDestination) {
                                AdminNavDestination.DASHBOARD -> {
                                    DashboardScreen(
                                        adminUser = adminUser,
                                        metrics = metrics,
                                        recentTransactions = transactions,
                                        pendingTasks = tasks.filter { it.statusEnum != TaskStatus.COMPLETED },
                                        onNavigateEmployees = { currentDestination = AdminNavDestination.EMPLOYEES },
                                        onNavigateRetailers = { currentDestination = AdminNavDestination.RETAILERS },
                                        onNavigateOperations = { tabIdx ->
                                            operationsTab = tabIdx
                                            currentDestination = AdminNavDestination.OPERATIONS
                                        },
                                        onNavigateReports = { currentDestination = AdminNavDestination.REPORTS }
                                    )
                                }

                                AdminNavDestination.EMPLOYEES -> {
                                    EmployeesScreen(
                                        employees = employees,
                                        performanceList = performanceList,
                                        isBusy = isBusy,
                                        generateNextCode = { viewModel.nextEmployeeCode() },
                                        onSaveEmployee = { existing, code, name, email, phone, territory, role, active, consent, salesTarget, rechargeTarget, linkedUid, photoUri, onDone ->
                                            viewModel.saveEmployee(
                                                existing,
                                                code,
                                                name,
                                                email,
                                                phone,
                                                territory,
                                                role,
                                                active,
                                                consent,
                                                salesTarget,
                                                rechargeTarget,
                                                linkedUid,
                                                photoUri,
                                                onDone
                                            )
                                        },
                                        onToggleActive = { viewModel.toggleEmployeeActive(it) },
                                        onResetPassword = { viewModel.resetEmployeePassword(it) }
                                    )
                                }

                                AdminNavDestination.RETAILERS -> {
                                    RetailersScreen(
                                        retailers = retailers,
                                        employees = employees,
                                        transactions = transactions,
                                        isBusy = isBusy,
                                        onSaveRetailer = { existing, name, mobile, address, outletCode, assignedEmp, active, onDone ->
                                            viewModel.saveRetailer(
                                                existing,
                                                name,
                                                mobile,
                                                address,
                                                outletCode,
                                                assignedEmp,
                                                active,
                                                onDone
                                            )
                                        },
                                        onDeleteRetailer = { viewModel.deleteRetailer(it) }
                                    )
                                }

                                AdminNavDestination.OPERATIONS -> {
                                    OperationsScreen(
                                        selectedTab = operationsTab,
                                        onSelectTab = { operationsTab = it },
                                        employees = employees,
                                        retailers = retailers,
                                        attendance = attendance,
                                        transactions = transactions,
                                        tasks = tasks,
                                        notifications = notifications,
                                        isBusy = isBusy,
                                        onRecordAttendance = { emp, dateKey, status, addr, lat, lng, checkOut, notes, onDone ->
                                            viewModel.recordAttendance(emp, dateKey, status, addr, lat, lng, checkOut, notes, onDone)
                                        },
                                        onRecordTransaction = { type, category, amount, comm, emp, ret, ref, dateKey, uri, onDone ->
                                            viewModel.recordTransaction(type, category, amount, comm, emp, ret, ref, dateKey, uri, onDone)
                                        },
                                        onSaveTask = { existing, title, desc, emp, ret, prio, status, due, onDone ->
                                            viewModel.saveTask(existing, title, desc, emp, ret, prio, status, due, onDone)
                                        },
                                        onUpdateTaskStatus = { task, status -> viewModel.updateTaskStatus(task, status) },
                                        onSendNotification = { title, msg, targetType, targetEmp, taskId, onDone ->
                                            viewModel.sendNotification(context, title, msg, targetType, targetEmp, taskId, onDone)
                                        }
                                    )
                                }

                                AdminNavDestination.REPORTS -> {
                                    ReportsScreen(
                                        buildReportBundle = { period -> viewModel.buildReportBundle(period) },
                                        onExportPdfCache = { period -> viewModel.exportPdfToCache(context, period) },
                                        onExportExcelCache = { period -> viewModel.exportExcelToCache(context, period) },
                                        onSavePdfUri = { uri, period -> viewModel.savePdfToUri(context, uri, period) },
                                        onSaveExcelUri = { uri, period -> viewModel.saveExcelToUri(context, uri, period) },
                                        onShowMessage = { viewModel.showMessage(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAiAssistant) {
        ModalBottomSheet(onDismissRequest = { showAiAssistant = false }) {
            AiAssistantSheetContent(
                briefingState = aiBriefingState,
                chatMessages = aiChatMessages,
                chatState = aiChatState,
                onGenerateBriefing = {
                    aiViewModel.generateExecutiveBriefing(
                        metrics = metrics,
                        summaries = performanceList,
                        pendingTasks = tasks.filter { it.statusEnum != TaskStatus.COMPLETED },
                        recentTransactions = transactions
                    )
                },
                onSendPrompt = { prompt ->
                    aiViewModel.sendChatMessage(
                        userPrompt = prompt,
                        metrics = metrics,
                        summaries = performanceList,
                        pendingTasks = tasks.filter { it.statusEnum != TaskStatus.COMPLETED },
                        recentTransactions = transactions
                    )
                },
                onClearChat = { aiViewModel.clearChat() },
                onClose = { showAiAssistant = false }
            )
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.sign_out)) },
            text = { Text("Sign out of ${adminUser.email}?") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    }
                ) {
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("Cancel") }
            }
        )
    }
}
