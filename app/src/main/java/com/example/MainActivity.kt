package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOutUser
import com.example.data.CoachingRepository
import com.example.data.InquiryStatus
import com.example.data.StudentFeeSummary
import com.example.data.UiState
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.BatchesScreen
import com.example.ui.screens.CollectFeeSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.FeesScreen
import com.example.ui.screens.InquiriesScreen
import com.example.ui.screens.MoreDestination
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudentsScreen
import com.example.ui.theme.ClassDeskTheme
import com.example.util.ReceiptPdfGenerator
import com.example.viewmodel.CoachingViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ClassDeskTheme {
                AppContent()
            }
        }
    }
}

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    NavTab("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    NavTab("Students", Icons.Rounded.Groups, Icons.Outlined.Groups),
    NavTab("Fees", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    NavTab("Attendance", Icons.Rounded.FactCheck, Icons.Outlined.FactCheck),
    NavTab("More", Icons.Rounded.GridView, Icons.Outlined.GridView)
)

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val viewModel: CoachingViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        CoachingViewModel(
                            repository = CoachingRepository(db),
                            currentUserId = user.uid,
                            userEmail = user.email.orEmpty(),
                            userDisplayName = user.displayName.orEmpty()
                        )
                    }
                }
            )
            ClassDeskAppScaffold(viewModel = viewModel)
        }
    }
}

@Composable
private fun ClassDeskAppScaffold(viewModel: CoachingViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.effectiveSettings.collectAsStateWithLifecycle()
    val batchesState by viewModel.batchesState.collectAsStateWithLifecycle()
    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val inquiriesState by viewModel.inquiriesState.collectAsStateWithLifecycle()
    val billingMonth by viewModel.selectedBillingMonth.collectAsStateWithLifecycle()
    val attendanceDate by viewModel.selectedAttendanceDate.collectAsStateWithLifecycle()
    val feeSummaries by viewModel.selectedMonthFeeSummaries.collectAsStateWithLifecycle()
    val dashboardSummary by viewModel.dashboardSummary.collectAsStateWithLifecycle()

    val batches = (batchesState as? UiState.Success)?.data.orEmpty()
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val attendance = (attendanceState as? UiState.Success)?.data.orEmpty()
    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()
    val inquiries = (inquiriesState as? UiState.Success)?.data.orEmpty()

    var selectedTab by remember { mutableIntStateOf(0) }
    var moreDestination by remember { mutableStateOf(MoreDestination.HUB) }
    var openAddStudentTrigger by remember { mutableStateOf(false) }
    var openAddInquiryTrigger by remember { mutableStateOf(false) }
    var collectFeeTarget by remember { mutableStateOf<StudentFeeSummary?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val openSubScreen: (MoreDestination) -> Unit = { dest ->
        moreDestination = dest
        selectedTab = 4
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp
        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    mainTabs.forEachIndexed { index, tab ->
                        val isSelected = selectedTab == index
                        NavigationRailItem(
                            selected = isSelected,
                            onClick = {
                                if (index == 4 && selectedTab == 4) moreDestination = MoreDestination.HUB
                                selectedTab = index
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar {
                            mainTabs.forEachIndexed { index, tab ->
                                val isSelected = selectedTab == index
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = {
                                        if (index == 4 && selectedTab == 4) moreDestination = MoreDestination.HUB
                                        selectedTab = index
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (selectedTab) {
                        0 -> DashboardScreen(
                            settings = settings,
                            summary = dashboardSummary,
                            onAddStudentClick = {
                                openAddStudentTrigger = true
                                selectedTab = 1
                            },
                            onCollectFeeClick = { selectedTab = 2 },
                            onAttendanceClick = { selectedTab = 3 },
                            onAddInquiryClick = {
                                openAddInquiryTrigger = true
                                openSubScreen(MoreDestination.INQUIRIES)
                            },
                            onOpenBatchesClick = { openSubScreen(MoreDestination.BATCHES) },
                            onOpenFeesClick = { selectedTab = 2 },
                            onOpenSettingsClick = { openSubScreen(MoreDestination.SETTINGS) },
                            onQuickCollectStudent = { collectFeeTarget = it }
                        )
                        1 -> StudentsScreen(
                            settings = settings,
                            batches = batches,
                            studentsState = studentsState,
                            feeSummaries = feeSummaries,
                            payments = payments,
                            onSaveStudent = viewModel::saveStudent,
                            onToggleStatus = viewModel::toggleStudentStatus,
                            onDeleteStudent = viewModel::deleteStudent,
                            onQuickCollectFee = { collectFeeTarget = it },
                            onNavigateToBatches = { openSubScreen(MoreDestination.BATCHES) },
                            openAddSheetInitially = openAddStudentTrigger,
                            onAddSheetConsumed = { openAddStudentTrigger = false }
                        )
                        2 -> FeesScreen(
                            settings = settings,
                            billingMonth = billingMonth,
                            feeSummaries = feeSummaries,
                            paymentsState = paymentsState,
                            students = students,
                            onShiftMonth = viewModel::shiftBillingMonth,
                            onCollectFeeClick = { collectFeeTarget = it },
                            onDeletePayment = viewModel::deletePayment
                        )
                        3 -> AttendanceScreen(
                            batches = batches,
                            students = students,
                            attendanceRecords = attendance,
                            selectedDate = attendanceDate,
                            onShiftDate = viewModel::shiftAttendanceDate,
                            onPickDate = viewModel::setAttendanceDate,
                            onSaveAttendance = { batch, date, p, a, l ->
                                viewModel.saveAttendance(batch, date, p, a, l)
                            },
                            onGoToBatches = { openSubScreen(MoreDestination.BATCHES) }
                        )
                        4 -> when (moreDestination) {
                            MoreDestination.HUB -> MoreHubScreen(
                                settings = settings,
                                userEmail = viewModel.userEmail,
                                batchCount = batches.size,
                                inquiryCount = inquiries.count {
                                    it.status == InquiryStatus.NEW.name || it.status == InquiryStatus.FOLLOW_UP.name
                                },
                                expenseCount = expenses.size,
                                onNavigate = { moreDestination = it }
                            )
                            MoreDestination.BATCHES -> BatchesScreen(
                                settings = settings,
                                batches = batches,
                                students = students,
                                onSaveBatch = viewModel::saveBatch,
                                onDeleteBatch = viewModel::deleteBatch,
                                onBack = { moreDestination = MoreDestination.HUB }
                            )
                            MoreDestination.EXPENSES -> ExpensesScreen(
                                settings = settings,
                                expenses = expenses,
                                onSaveExpense = viewModel::saveExpense,
                                onDeleteExpense = viewModel::deleteExpense,
                                onBack = { moreDestination = MoreDestination.HUB }
                            )
                            MoreDestination.INQUIRIES -> InquiriesScreen(
                                settings = settings,
                                inquiries = inquiries,
                                batches = batches,
                                onSaveInquiry = viewModel::saveInquiry,
                                onConvertToStudent = viewModel::convertInquiryToStudent,
                                onDeleteInquiry = viewModel::deleteInquiry,
                                onBack = { moreDestination = MoreDestination.HUB },
                                openAddInitially = openAddInquiryTrigger,
                                onAddConsumed = { openAddInquiryTrigger = false }
                            )
                            MoreDestination.REPORTS -> ReportsScreen(
                                settings = settings,
                                billingMonth = billingMonth,
                                payments = payments,
                                expenses = expenses,
                                feeSummaries = feeSummaries,
                                batchMetrics = dashboardSummary.batchMetrics,
                                onShiftMonth = viewModel::shiftBillingMonth,
                                onBack = { moreDestination = MoreDestination.HUB }
                            )
                            MoreDestination.SETTINGS -> SettingsScreen(
                                settings = settings,
                                userEmail = viewModel.userEmail,
                                onSaveSettings = { viewModel.saveSettings(it) },
                                onSignOut = { signOutUser(credentialManager, scope) },
                                onBack = { moreDestination = MoreDestination.HUB }
                            )
                        }
                    }
                }
            }
        }
    }

    collectFeeTarget?.let { target ->
        CollectFeeSheet(
            summary = target,
            settings = settings,
            onDismiss = { collectFeeTarget = null },
            onSubmit = { amountPaid, extraDiscount, mode, paidDate, note, sharePdf ->
                viewModel.collectFee(
                    student = target.student,
                    billingMonth = target.billingMonth,
                    amountPaid = amountPaid,
                    extraDiscount = extraDiscount,
                    paymentMode = mode,
                    paidDate = paidDate,
                    note = note,
                    existingPaidForMonth = target.paidThisMonth,
                    onSaved = { savedPayment ->
                        collectFeeTarget = null
                        if (sharePdf) {
                            val phone = target.student.parentPhone.ifBlank { target.student.phone }
                            ReceiptPdfGenerator.generateAndShareReceipt(context, settings, savedPayment, phone)
                        }
                    }
                )
            }
        )
    }
}
