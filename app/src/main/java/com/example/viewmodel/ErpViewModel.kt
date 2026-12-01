package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ErpRepository
import com.example.lib.backup.SystemBackupManager
import com.example.types.AuditLog
import com.example.types.Booking
import com.example.types.Branch
import com.example.types.CurrencyCode
import com.example.types.Customer
import com.example.types.Expense
import com.example.types.Invoice
import com.example.types.LedgerEntry
import com.example.types.PayrollSlip
import com.example.types.PoLineItem
import com.example.types.Product
import com.example.types.PurchaseOrder
import com.example.types.RbacPermissions
import com.example.types.StaffMember
import com.example.types.Supplier
import com.example.types.UiState
import com.example.types.UserRole
import com.example.types.WorkspaceSettings
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ErpWorkspaceData(
    val settings: WorkspaceSettings = WorkspaceSettings(),
    val branches: List<Branch> = emptyList(),
    val products: List<Product> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val invoices: List<Invoice> = emptyList(),
    val purchaseOrders: List<PurchaseOrder> = emptyList(),
    val bookings: List<Booking> = emptyList(),
    val ledgerEntries: List<LedgerEntry> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    val payrollSlips: List<PayrollSlip> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList()
) {
    val currencyCode: CurrencyCode
        get() = CurrencyCode.safeParse(settings.currency)

    fun branchName(branchId: String): String =
        if (branchId == "ALL") "All Branches"
        else branches.firstOrNull { it.id == branchId }?.name ?: branchId
}

class ErpViewModel(
    private val repository: ErpRepository,
    val currentUserId: String
) : ViewModel() {

    private val _activeRole = MutableStateFlow(UserRole.OWNER)
    val activeRole: StateFlow<UserRole> = _activeRole.asStateFlow()

    private val _selectedBranchOverride = MutableStateFlow<String?>(null)

    private val _posCart = MutableStateFlow<Map<String, Long>>(emptyMap())
    val posCart: StateFlow<Map<String, Long>> = _posCart.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()

    private val _lastCompletedInvoice = MutableStateFlow<Invoice?>(null)
    val lastCompletedInvoice: StateFlow<Invoice?> = _lastCompletedInvoice.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureWorkspaceSeeded().onFailure { err ->
                _messages.tryEmit(err.message ?: "Failed to initialize ERP workspace")
            }
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(label: String): Flow<T> = this.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Error observing $label", root)
        throw root
    }

    private val coreStreams: Flow<ErpWorkspaceData> = combine(
        repository.observeSettings().unwrapFirestoreErrors("settings"),
        repository.observeBranches().unwrapFirestoreErrors("branches"),
        repository.observeProducts().unwrapFirestoreErrors("products"),
        repository.observeCustomers().unwrapFirestoreErrors("customers"),
        repository.observeSuppliers().unwrapFirestoreErrors("suppliers")
    ) { settings, branches, products, customers, suppliers ->
        ErpWorkspaceData(
            settings = settings,
            branches = branches.sortedBy { it.code },
            products = products.sortedBy { it.sku },
            customers = customers.sortedByDescending { it.totalSpent },
            suppliers = suppliers.sortedBy { it.name }
        )
    }

    private val transactionStreams = combine(
        repository.observeInvoices().unwrapFirestoreErrors("invoices"),
        repository.observePurchaseOrders().unwrapFirestoreErrors("purchaseOrders"),
        repository.observeBookings().unwrapFirestoreErrors("bookings"),
        repository.observeLedgerEntries().unwrapFirestoreErrors("ledgerEntries"),
        repository.observeExpenses().unwrapFirestoreErrors("expenses")
    ) { invoices, pos, bookings, ledger, expenses ->
        FiveTuple(
            invoices.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
            pos.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
            bookings.sortedBy { it.startEpochMs },
            ledger.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
            expenses.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        )
    }

    private val adminStreams = combine(
        repository.observeStaff().unwrapFirestoreErrors("staff"),
        repository.observePayrollSlips().unwrapFirestoreErrors("payrollSlips"),
        repository.observeAuditLogs().unwrapFirestoreErrors("auditLogs")
    ) { staff, slips, logs ->
        Triple(
            staff.sortedBy { it.fullName },
            slips.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
            logs.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        )
    }

    val workspaceState: StateFlow<UiState<ErpWorkspaceData>> = combine(
        coreStreams,
        transactionStreams,
        adminStreams,
        _selectedBranchOverride
    ) { core, tx, admin, branchOverride ->
        val effectiveSettings = if (branchOverride != null) {
            core.settings.copy(activeBranchId = branchOverride)
        } else {
            core.settings
        }
        UiState.Success(
            core.copy(
                settings = effectiveSettings,
                invoices = tx.first,
                purchaseOrders = tx.second,
                bookings = tx.third,
                ledgerEntries = tx.fourth,
                expenses = tx.fifth,
                staff = admin.first,
                payrollSlips = admin.second,
                auditLogs = admin.third
            )
        ) as UiState<ErpWorkspaceData>
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        emit(UiState.Error(root.message ?: "Failed to sync ERP workspace"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    fun switchRole(role: UserRole) {
        _activeRole.value = role
        _messages.tryEmit("Role switched to ${role.label}")
    }

    fun switchBranch(branchId: String) {
        _selectedBranchOverride.value = branchId
        viewModelScope.launch {
            repository.updateSettings(
                activeBranchId = branchId,
                actorRole = _activeRole.value
            )
        }
    }

    // POS Cart operations
    fun addToCart(product: Product) {
        val currentQty = _posCart.value[product.id] ?: 0L
        if (currentQty + 1L > product.quantityOnHand) {
            _messages.tryEmit("Insufficient stock for ${product.sku} (Max ${product.quantityOnHand})")
            return
        }
        _posCart.value = _posCart.value + (product.id to (currentQty + 1L))
    }

    fun decrementFromCart(productId: String) {
        val currentQty = _posCart.value[productId] ?: return
        _posCart.value = if (currentQty <= 1L) {
            _posCart.value - productId
        } else {
            _posCart.value + (productId to (currentQty - 1L))
        }
    }

    fun clearCart() {
        _posCart.value = emptyMap()
    }

    fun clearLastReceipt() {
        _lastCompletedInvoice.value = null
    }

    fun checkoutPosOrInvoice(
        branchId: String,
        customer: Customer,
        cartQuantities: Map<String, Long>,
        productsById: Map<String, Product>,
        discountAmount: Double,
        taxRate: Double,
        invoiceType: String,
        paymentMethod: String,
        cashAmount: Double,
        cardAmount: Double,
        bankAmount: Double,
        staffMember: StaffMember?,
        notes: String,
        clearPosCartAfter: Boolean = true
    ) {
        val perms = RbacPermissions.forRole(_activeRole.value)
        if (!perms.canApplyHighDiscount && discountAmount > 0.0) {
            val subtotal = cartQuantities.entries.sumOf { (id, qty) -> (productsById[id]?.unitPrice ?: 0.0) * qty }
            if (subtotal > 0.0 && discountAmount > subtotal * 0.10) {
                _messages.tryEmit("Cashier role cannot apply >10% discount.")
                return
            }
        }
        runAction("Sale completed") {
            val res = repository.completeSaleAndPostLedger(
                branchId = branchId,
                customer = customer,
                cartQuantities = cartQuantities,
                productsById = productsById,
                discountAmount = discountAmount,
                taxRate = taxRate,
                invoiceType = invoiceType,
                paymentMethod = paymentMethod,
                cashAmount = cashAmount,
                cardAmount = cardAmount,
                bankAmount = bankAmount,
                staffMember = staffMember,
                notes = notes,
                actorRole = _activeRole.value
            )
            res.onSuccess { inv ->
                if (clearPosCartAfter) _posCart.value = emptyMap()
                _lastCompletedInvoice.value = inv
            }
            res.map { }
        }
    }

    fun recordInvoicePayment(invoice: Invoice, customer: Customer?, amount: Double, method: String) {
        runAction("Payment recorded & posted to ledger") {
            repository.recordInvoicePayment(invoice, customer, amount, method, _activeRole.value)
        }
    }

    fun deleteInvoice(invoice: Invoice) {
        if (!RbacPermissions.forRole(_activeRole.value).canDeleteInvoices) {
            _messages.tryEmit("Permission denied: ${_activeRole.value.label} cannot delete invoices.")
            return
        }
        runAction("Invoice deleted") {
            repository.deleteInvoice(invoice, _activeRole.value)
        }
    }

    fun addProduct(product: Product) {
        if (!RbacPermissions.forRole(_activeRole.value).canEditInventoryAndPrices) {
            _messages.tryEmit("Permission denied: ${_activeRole.value.label} cannot create SKUs.")
            return
        }
        runAction("SKU added to inventory") {
            repository.addProduct(product, _activeRole.value)
        }
    }

    fun adjustStock(product: Product, deltaQty: Long, newPrice: Double?, reason: String) {
        if (!RbacPermissions.forRole(_activeRole.value).canEditInventoryAndPrices) {
            _messages.tryEmit("Permission denied: ${_activeRole.value.label} cannot adjust stock or prices.")
            return
        }
        runAction("Inventory adjusted & audited") {
            repository.adjustProductStock(product, deltaQty, newPrice, reason, _activeRole.value)
        }
    }

    fun addCustomer(customer: Customer) {
        runAction("Customer onboarded") {
            repository.addCustomer(customer, _activeRole.value)
        }
    }

    fun addSupplier(supplier: Supplier) {
        if (!RbacPermissions.forRole(_activeRole.value).canManageSuppliersAndGrn) {
            _messages.tryEmit("Permission denied for ${_activeRole.value.label}.")
            return
        }
        runAction("Supplier added") {
            repository.addSupplier(supplier, _activeRole.value)
        }
    }

    fun createPurchaseOrder(supplier: Supplier, branchId: String, items: List<PoLineItem>) {
        if (!RbacPermissions.forRole(_activeRole.value).canManageSuppliersAndGrn) {
            _messages.tryEmit("Permission denied for ${_activeRole.value.label}.")
            return
        }
        runAction("Purchase Order issued") {
            repository.createPurchaseOrder(supplier, branchId, items, _activeRole.value)
        }
    }

    fun receiveGrn(po: PurchaseOrder, supplier: Supplier?, productsById: Map<String, Product>) {
        if (!RbacPermissions.forRole(_activeRole.value).canManageSuppliersAndGrn) {
            _messages.tryEmit("Permission denied for ${_activeRole.value.label}.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.receivePurchaseOrderGrn(po, supplier, productsById, _activeRole.value)
            _isBusy.value = false
            res.onSuccess { grn ->
                _messages.tryEmit("$grn received! Stock & WAC updated + Ledger posted.")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "GRN receiving failed")
            }
        }
    }

    fun addBooking(booking: Booking, existing: List<Booking>) {
        runAction("Booking confirmed") {
            repository.addBooking(booking, existing, _activeRole.value)
        }
    }

    fun updateBookingStatus(booking: Booking, newStatus: String) {
        runAction("Booking marked $newStatus") {
            repository.updateBookingStatus(booking, newStatus, _activeRole.value)
        }
    }

    fun recordExpense(category: String, branchId: String, description: String, amount: Double, account: String) {
        if (!RbacPermissions.forRole(_activeRole.value).canViewAccountingLedger) {
            _messages.tryEmit("Permission denied: only Owner or Accountant can post expense vouchers.")
            return
        }
        runAction("Expense voucher posted to ledger") {
            repository.recordExpenseVoucher(category, branchId, description, amount, account, _activeRole.value)
        }
    }

    fun addStaff(staff: StaffMember) {
        if (!RbacPermissions.forRole(_activeRole.value).canManageStaffAndPayroll) {
            _messages.tryEmit("Permission denied for ${_activeRole.value.label}.")
            return
        }
        runAction("Staff member added") {
            repository.addStaffMember(staff, _activeRole.value)
        }
    }

    fun generatePayroll(staff: StaffMember, periodLabel: String, deductions: Double, markPaidNow: Boolean) {
        if (!RbacPermissions.forRole(_activeRole.value).canManageStaffAndPayroll) {
            _messages.tryEmit("Permission denied for ${_activeRole.value.label}.")
            return
        }
        runAction("Payroll slip generated") {
            repository.generateAndPayPayrollSlip(staff, periodLabel, deductions, markPaidNow, _activeRole.value).map { }
        }
    }

    fun settlePayrollSlip(slip: PayrollSlip) {
        if (!RbacPermissions.forRole(_activeRole.value).canManageStaffAndPayroll) {
            _messages.tryEmit("Permission denied for ${_activeRole.value.label}.")
            return
        }
        runAction("Payroll disbursed & posted to ledger") {
            repository.settlePayrollSlip(slip, _activeRole.value)
        }
    }

    fun updateCompanySettings(companyName: String, tagline: String, currency: String, taxRate: Double) {
        if (!RbacPermissions.forRole(_activeRole.value).canModifySettings) {
            _messages.tryEmit("Permission denied: only Owner can modify system settings.")
            return
        }
        runAction("System settings saved") {
            repository.updateSettings(
                companyName = companyName,
                tagline = tagline,
                currency = currency,
                defaultTaxRate = taxRate,
                actorRole = _activeRole.value
            )
        }
    }

    fun restoreBackupJson(rawJson: String) {
        if (!RbacPermissions.forRole(_activeRole.value).canModifySettings) {
            _messages.tryEmit("Permission denied: only Owner can restore system backups.")
            return
        }
        val parsed = SystemBackupManager.parseSettingsFromBackupJson(rawJson)
        parsed.onFailure {
            _messages.tryEmit(it.message ?: "Invalid JSON")
        }.onSuccess { payload ->
            runAction("Backup restored (${payload.companyName}, ${payload.currency})") {
                repository.updateSettings(
                    companyName = payload.companyName,
                    tagline = payload.tagline,
                    currency = payload.currency,
                    defaultTaxRate = payload.defaultTaxRate,
                    actorRole = _activeRole.value
                )
            }
        }
    }

    fun reseedWorkspace() {
        runAction("Realistic demo dataset refreshed") {
            repository.reseedDemoData()
        }
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit(successMessage)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Operation failed")
            }
        }
    }

    private data class FiveTuple<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )

    private companion object {
        const val TAG = "ErpViewModel"
    }
}
