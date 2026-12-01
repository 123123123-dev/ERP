package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.ErpRepository
import com.example.features.accounting.AccountingScreen
import com.example.features.audit.AuditLogsScreen
import com.example.features.bookings.BookingsScreen
import com.example.features.crm.CrmScreen
import com.example.features.dashboard.DashboardScreen
import com.example.features.hr.HrPayrollScreen
import com.example.features.inventory.InventoryScreen
import com.example.features.invoices.InvoicesScreen
import com.example.features.pos.PosScreen
import com.example.features.settings.SettingsScreen
import com.example.features.suppliers.SuppliersScreen
import com.example.types.ErpModule
import com.example.types.UiState
import com.example.types.UserRole
import com.example.ui.components.BranchSwitcherDialog
import com.example.ui.components.GlobalCommandPaletteDialog
import com.example.ui.components.RoleSwitcherDialog
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald900
import com.example.ui.theme.NexusCoreTheme
import com.example.ui.theme.Rose400
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate850
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import com.example.viewmodel.ErpViewModel
import com.example.viewmodel.ErpWorkspaceData
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            NexusCoreTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val viewModel: ErpViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        ErpViewModel(ErpRepository(db), user.uid)
                    }
                }
            )
            NexusCoreEnterpriseShell(
                viewModel = viewModel,
                userEmail = user.email ?: "operator@nexuscore.pk"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NexusCoreEnterpriseShell(
    viewModel: ErpViewModel,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val posCart by viewModel.posCart.collectAsStateWithLifecycle()
    val lastReceipt by viewModel.lastCompletedInvoice.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ErpModule.DASHBOARD.route
    val currentModule = ErpModule.entries.firstOrNull { it.route == currentRoute } ?: ErpModule.DASHBOARD

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var showBranchDialog by remember { mutableStateOf(false) }
    var showRoleDialog by remember { mutableStateOf(false) }
    var showSearchPalette by remember { mutableStateOf(false) }

    fun navigateTo(module: ErpModule) {
        navController.navigate(module.route) {
            popUpTo(ErpModule.DASHBOARD.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val primaryBottomModules = listOf(
        ErpModule.DASHBOARD,
        ErpModule.POS,
        ErpModule.INVENTORY,
        ErpModule.INVOICES,
        ErpModule.ACCOUNTING
    )

    val dataOrNull = (workspaceState as? UiState.Success<ErpWorkspaceData>)?.data

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Slate900,
                modifier = Modifier.width(290.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(12.dp)
                ) {
                    Text(
                        text = dataOrNull?.settings?.companyName ?: "NexusCore ERP",
                        style = MaterialTheme.typography.titleLarge,
                        color = Emerald400
                    )
                    Text(
                        text = "${activeRole.label} • ${dataOrNull?.settings?.currency ?: "PKR"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = Slate800)
                    Spacer(Modifier.height(8.dp))

                    ErpModule.entries.forEach { mod ->
                        NavigationDrawerItem(
                            selected = currentModule == mod,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navigateTo(mod)
                            },
                            icon = { Icon(moduleIcon(mod), contentDescription = mod.title) },
                            label = { Text(mod.title) },
                            modifier = Modifier.testTag("drawer_nav_${mod.route}")
                        )
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedScreen = maxWidth >= 840.dp

            Scaffold(
                containerColor = Slate950,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Slate900),
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("open_drawer_button")
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "Open ERP Modules")
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = currentModule.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (dataOrNull != null) {
                                    Text(
                                        text = dataOrNull.branchName(dataOrNull.settings.activeBranchId),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Emerald400,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        actions = {
                            if (dataOrNull != null) {
                                Surface(
                                    color = Slate850,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Slate700),
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .clickable { showBranchDialog = true }
                                        .testTag("branch_switcher_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.AccountTree, contentDescription = "Branch", tint = Cyan400, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (dataOrNull.settings.activeBranchId == "ALL") "ALL" else {
                                                dataOrNull.branches.firstOrNull { it.id == dataOrNull.settings.activeBranchId }?.code ?: "BR"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Cyan400
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = Emerald900.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Emerald400.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .clickable { showRoleDialog = true }
                                    .testTag("role_switcher_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = "Role", tint = Emerald400, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(activeRole.badgeCode, style = MaterialTheme.typography.labelSmall, color = Emerald400, fontWeight = FontWeight.Bold)
                                }
                            }

                            IconButton(
                                onClick = { showSearchPalette = true },
                                modifier = Modifier.testTag("global_search_button")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Command Palette Search")
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isExpandedScreen) {
                        NavigationBar(containerColor = Slate900) {
                            primaryBottomModules.forEach { mod ->
                                NavigationBarItem(
                                    selected = currentModule == mod,
                                    onClick = { navigateTo(mod) },
                                    icon = { Icon(moduleIcon(mod), contentDescription = mod.shortLabel) },
                                    label = { Text(mod.shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) }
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
                    if (isExpandedScreen) {
                        NavigationRail(containerColor = Slate900) {
                            primaryBottomModules.forEach { mod ->
                                NavigationRailItem(
                                    selected = currentModule == mod,
                                    onClick = { navigateTo(mod) },
                                    icon = { Icon(moduleIcon(mod), contentDescription = mod.shortLabel) },
                                    label = { Text(mod.shortLabel) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(Slate950)
                    ) {
                        when (val state = workspaceState) {
                            UiState.Loading -> {
                                Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(color = Emerald400)
                                    Spacer(Modifier.height(12.dp))
                                    Text("Syncing NexusCore Cloud Workspace…", style = MaterialTheme.typography.bodyMedium)
                                }
                            }

                            is UiState.Error -> {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("Sync Error", style = MaterialTheme.typography.titleLarge, color = Rose400)
                                    Spacer(Modifier.height(6.dp))
                                    Text(state.message, style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(14.dp))
                                    Button(onClick = { viewModel.reseedWorkspace() }) {
                                        Text("Retry Sync")
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val data = state.data
                                val productsById = remember(data.products) { data.products.associateBy { it.id } }

                                NavHost(
                                    navController = navController,
                                    startDestination = ErpModule.DASHBOARD.route
                                ) {
                                    composable(ErpModule.DASHBOARD.route) {
                                        DashboardScreen(
                                            data = data,
                                            role = activeRole,
                                            onNavigate = ::navigateTo
                                        )
                                    }
                                    composable(ErpModule.POS.route) {
                                        PosScreen(
                                            data = data,
                                            role = activeRole,
                                            cart = posCart,
                                            lastReceipt = lastReceipt,
                                            isBusy = isBusy,
                                            onAddToCart = viewModel::addToCart,
                                            onDecrementFromCart = viewModel::decrementFromCart,
                                            onClearCart = viewModel::clearCart,
                                            onClearReceipt = viewModel::clearLastReceipt,
                                            onCheckout = { branchId, customer, discount, method, cashAmt, cardAmt, bankAmt ->
                                                val staff = data.staff.firstOrNull { it.role == activeRole.name } ?: data.staff.firstOrNull()
                                                viewModel.checkoutPosOrInvoice(
                                                    branchId = branchId,
                                                    customer = customer,
                                                    cartQuantities = posCart,
                                                    productsById = productsById,
                                                    discountAmount = discount,
                                                    taxRate = data.settings.defaultTaxRate,
                                                    invoiceType = "POS",
                                                    paymentMethod = method,
                                                    cashAmount = cashAmt,
                                                    cardAmount = cardAmt,
                                                    bankAmount = bankAmt,
                                                    staffMember = staff,
                                                    notes = "POS Terminal Checkout",
                                                    clearPosCartAfter = true
                                                )
                                            }
                                        )
                                    }
                                    composable(ErpModule.INVENTORY.route) {
                                        InventoryScreen(
                                            data = data,
                                            role = activeRole,
                                            onAddProduct = viewModel::addProduct,
                                            onAdjustStock = viewModel::adjustStock
                                        )
                                    }
                                    composable(ErpModule.INVOICES.route) {
                                        InvoicesScreen(
                                            data = data,
                                            role = activeRole,
                                            onCreateB2bInvoice = { branchId, customer, items, method, paidNow, notes ->
                                                val staff = data.staff.firstOrNull { it.role == activeRole.name } ?: data.staff.firstOrNull()
                                                viewModel.checkoutPosOrInvoice(
                                                    branchId = branchId,
                                                    customer = customer,
                                                    cartQuantities = items,
                                                    productsById = productsById,
                                                    discountAmount = 0.0,
                                                    taxRate = data.settings.defaultTaxRate,
                                                    invoiceType = if (customer.segment == "RETAIL") "B2C" else "B2B",
                                                    paymentMethod = method,
                                                    cashAmount = if (method == "CASH") paidNow else 0.0,
                                                    cardAmount = 0.0,
                                                    bankAmount = if (method == "BANK_TRANSFER") paidNow else 0.0,
                                                    staffMember = staff,
                                                    notes = notes,
                                                    clearPosCartAfter = false
                                                )
                                            },
                                            onRecordPayment = viewModel::recordInvoicePayment,
                                            onDeleteInvoice = viewModel::deleteInvoice,
                                            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                        )
                                    }
                                    composable(ErpModule.BOOKINGS.route) {
                                        BookingsScreen(
                                            data = data,
                                            onAddBooking = { bk -> viewModel.addBooking(bk, data.bookings) },
                                            onUpdateStatus = viewModel::updateBookingStatus
                                        )
                                    }
                                    composable(ErpModule.CRM.route) {
                                        CrmScreen(
                                            data = data,
                                            onAddCustomer = viewModel::addCustomer
                                        )
                                    }
                                    composable(ErpModule.SUPPLIERS.route) {
                                        SuppliersScreen(
                                            data = data,
                                            role = activeRole,
                                            onAddSupplier = viewModel::addSupplier,
                                            onCreatePo = viewModel::createPurchaseOrder,
                                            onReceiveGrn = viewModel::receiveGrn
                                        )
                                    }
                                    composable(ErpModule.ACCOUNTING.route) {
                                        AccountingScreen(
                                            data = data,
                                            role = activeRole,
                                            onRecordExpense = viewModel::recordExpense,
                                            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                        )
                                    }
                                    composable(ErpModule.HR_PAYROLL.route) {
                                        HrPayrollScreen(
                                            data = data,
                                            role = activeRole,
                                            onAddStaff = viewModel::addStaff,
                                            onGeneratePayroll = viewModel::generatePayroll,
                                            onSettleSlip = viewModel::settlePayrollSlip
                                        )
                                    }
                                    composable(ErpModule.AUDIT_LOGS.route) {
                                        AuditLogsScreen(data = data)
                                    }
                                    composable(ErpModule.SETTINGS.route) {
                                        SettingsScreen(
                                            data = data,
                                            role = activeRole,
                                            userEmail = userEmail,
                                            onSaveSettings = viewModel::updateCompanySettings,
                                            onRestoreBackupJson = viewModel::restoreBackupJson,
                                            onReseedDemoData = viewModel::reseedWorkspace,
                                            onSignOut = {
                                                signOut(credentialManager, scope)
                                            },
                                            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBranchDialog && dataOrNull != null) {
        BranchSwitcherDialog(
            branches = dataOrNull.branches,
            activeBranchId = dataOrNull.settings.activeBranchId,
            onSelect = viewModel::switchBranch,
            onDismiss = { showBranchDialog = false }
        )
    }

    if (showRoleDialog) {
        RoleSwitcherDialog(
            activeRole = activeRole,
            onSelect = viewModel::switchRole,
            onDismiss = { showRoleDialog = false }
        )
    }

    if (showSearchPalette && dataOrNull != null) {
        GlobalCommandPaletteDialog(
            data = dataOrNull,
            currency = dataOrNull.currencyCode,
            onNavigate = ::navigateTo,
            onDismiss = { showSearchPalette = false }
        )
    }
}

private fun moduleIcon(module: ErpModule): ImageVector = when (module) {
    ErpModule.DASHBOARD -> Icons.Default.Dashboard
    ErpModule.POS -> Icons.Default.PointOfSale
    ErpModule.INVENTORY -> Icons.Default.Inventory2
    ErpModule.INVOICES -> Icons.AutoMirrored.Filled.ReceiptLong
    ErpModule.BOOKINGS -> Icons.Default.CalendarMonth
    ErpModule.CRM -> Icons.Default.Groups
    ErpModule.SUPPLIERS -> Icons.Default.LocalShipping
    ErpModule.ACCOUNTING -> Icons.Default.AccountBalance
    ErpModule.HR_PAYROLL -> Icons.Default.Badge
    ErpModule.AUDIT_LOGS -> Icons.Default.Security
    ErpModule.SETTINGS -> Icons.Default.Settings
}
