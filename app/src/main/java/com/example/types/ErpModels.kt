package com.example.types

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String, val badgeCode: String) {
    OWNER("Owner", "OWN"),
    BRANCH_MANAGER("Branch Manager", "MGR"),
    ACCOUNTANT("Accountant", "ACC"),
    CASHIER("Cashier", "CSH");

    companion object {
        fun safeParse(raw: String): UserRole =
            entries.firstOrNull { it.name == raw } ?: OWNER
    }
}

data class RbacPermissions(
    val canViewMarginsAndCost: Boolean,
    val canViewAccountingLedger: Boolean,
    val canEditInventoryAndPrices: Boolean,
    val canDeleteInvoices: Boolean,
    val canManageStaffAndPayroll: Boolean,
    val canManageSuppliersAndGrn: Boolean,
    val canModifySettings: Boolean,
    val canApplyHighDiscount: Boolean
) {
    companion object {
        fun forRole(role: UserRole): RbacPermissions = when (role) {
            UserRole.OWNER -> RbacPermissions(
                canViewMarginsAndCost = true,
                canViewAccountingLedger = true,
                canEditInventoryAndPrices = true,
                canDeleteInvoices = true,
                canManageStaffAndPayroll = true,
                canManageSuppliersAndGrn = true,
                canModifySettings = true,
                canApplyHighDiscount = true
            )
            UserRole.BRANCH_MANAGER -> RbacPermissions(
                canViewMarginsAndCost = true,
                canViewAccountingLedger = false,
                canEditInventoryAndPrices = true,
                canDeleteInvoices = true,
                canManageStaffAndPayroll = true,
                canManageSuppliersAndGrn = true,
                canModifySettings = false,
                canApplyHighDiscount = true
            )
            UserRole.ACCOUNTANT -> RbacPermissions(
                canViewMarginsAndCost = true,
                canViewAccountingLedger = true,
                canEditInventoryAndPrices = false,
                canDeleteInvoices = false,
                canManageStaffAndPayroll = true,
                canManageSuppliersAndGrn = true,
                canModifySettings = false,
                canApplyHighDiscount = false
            )
            UserRole.CASHIER -> RbacPermissions(
                canViewMarginsAndCost = false,
                canViewAccountingLedger = false,
                canEditInventoryAndPrices = false,
                canDeleteInvoices = false,
                canManageStaffAndPayroll = false,
                canManageSuppliersAndGrn = false,
                canModifySettings = false,
                canApplyHighDiscount = false
            )
        }
    }
}

enum class CurrencyCode(val symbol: String, val rateFromPkr: Double, val displayLabel: String) {
    PKR("Rs", 1.0, "PKR (Rs)"),
    USD("$", 0.0036, "USD ($)"),
    AED("AED", 0.0132, "AED"),
    GBP("£", 0.0028, "GBP (£)"),
    EUR("€", 0.0033, "EUR (€)");

    companion object {
        fun safeParse(raw: String): CurrencyCode =
            entries.firstOrNull { it.name == raw } ?: PKR
    }
}

enum class StockStatus {
    OPTIMAL,
    REORDER_NOW,
    OUT_OF_STOCK
}

enum class ErpModule(val route: String, val title: String, val shortLabel: String) {
    DASHBOARD("dashboard", "Executive Dashboard", "Dashboard"),
    POS("pos", "POS Terminal", "POS"),
    INVENTORY("inventory", "Predictive Inventory", "Inventory"),
    INVOICES("invoices", "Tax Invoices", "Invoices"),
    BOOKINGS("bookings", "Bookings & Resources", "Bookings"),
    CRM("crm", "CRM & Loyalty", "CRM"),
    SUPPLIERS("suppliers", "Suppliers & GRN", "Suppliers"),
    ACCOUNTING("accounting", "Double-Entry Accounting", "Ledger"),
    HR_PAYROLL("hr_payroll", "HR & Payroll", "Payroll"),
    AUDIT_LOGS("audit_logs", "Tamper-Proof Audit", "Audit"),
    SETTINGS("settings", "System Settings", "Settings")
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class WorkspaceSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companyName: String = "NexusCore Enterprise",
    val tagline: String = "Precision Multi-Branch Operations",
    val currency: String = "PKR",
    val defaultTaxRate: Double = 17.0,
    val activeBranchId: String = "ALL",
    val seeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "companyName" to companyName,
        "tagline" to tagline,
        "currency" to currency,
        "defaultTaxRate" to defaultTaxRate,
        "activeBranchId" to activeBranchId,
        "seeded" to seeded,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Branch(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val code: String = "",
    val city: String = "",
    val address: String = "",
    val phone: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name,
        "code" to code,
        "city" to city,
        "address" to address,
        "phone" to phone,
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sku: String = "",
    val barcode: String = "",
    val name: String = "",
    val category: String = "",
    val branchId: String = "",
    val batchNumber: String = "",
    val expiryEpochMs: Long = 0L,
    val quantityOnHand: Long = 0L,
    val costPrice: Double = 0.0,
    val unitPrice: Double = 0.0,
    val avgDailySales: Double = 0.0,
    val leadTimeDays: Long = 0L,
    val safetyStock: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "sku" to sku,
        "barcode" to barcode,
        "name" to name,
        "category" to category,
        "branchId" to branchId,
        "batchNumber" to batchNumber,
        "expiryEpochMs" to expiryEpochMs,
        "quantityOnHand" to quantityOnHand,
        "costPrice" to costPrice,
        "unitPrice" to unitPrice,
        "avgDailySales" to avgDailySales,
        "leadTimeDays" to leadTimeDays,
        "safetyStock" to safetyStock,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val segment: String = "RETAIL",
    val branchId: String = "",
    val creditLimit: Double = 0.0,
    val outstandingBalance: Double = 0.0,
    val loyaltyPoints: Long = 0L,
    val totalSpent: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name,
        "phone" to phone,
        "email" to email,
        "segment" to segment,
        "branchId" to branchId,
        "creditLimit" to creditLimit,
        "outstandingBalance" to outstandingBalance,
        "loyaltyPoints" to loyaltyPoints,
        "totalSpent" to totalSpent,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val contactPerson: String = "",
    val phone: String = "",
    val email: String = "",
    val category: String = "",
    val leadTimeDays: Long = 7L,
    val balancePayable: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name,
        "contactPerson" to contactPerson,
        "phone" to phone,
        "email" to email,
        "category" to category,
        "leadTimeDays" to leadTimeDays,
        "balancePayable" to balancePayable,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class InvoiceLineItem(
    val productId: String = "",
    val sku: String = "",
    val name: String = "",
    val quantity: Long = 1L,
    val unitPrice: Double = 0.0,
    val costPrice: Double = 0.0,
    val lineTotal: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "sku" to sku,
        "name" to name,
        "quantity" to quantity,
        "unitPrice" to unitPrice,
        "costPrice" to costPrice,
        "lineTotal" to lineTotal
    )
}

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val branchId: String = "",
    val invoiceType: String = "POS",
    val status: String = "PAID",
    val paymentMethod: String = "CASH",
    val cashAmount: Double = 0.0,
    val cardAmount: Double = 0.0,
    val bankAmount: Double = 0.0,
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val taxRate: Double = 17.0,
    val taxAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val staffId: String = "",
    val notes: String = "",
    val items: List<InvoiceLineItem> = emptyList(),
    val dueEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "invoiceNumber" to invoiceNumber,
        "customerId" to customerId,
        "customerName" to customerName,
        "customerPhone" to customerPhone,
        "branchId" to branchId,
        "invoiceType" to invoiceType,
        "status" to status,
        "paymentMethod" to paymentMethod,
        "cashAmount" to cashAmount,
        "cardAmount" to cardAmount,
        "bankAmount" to bankAmount,
        "subtotal" to subtotal,
        "discountAmount" to discountAmount,
        "taxRate" to taxRate,
        "taxAmount" to taxAmount,
        "totalAmount" to totalAmount,
        "paidAmount" to paidAmount,
        "staffId" to staffId,
        "notes" to notes,
        "items" to items.map { it.toMap() },
        "dueEpochMs" to dueEpochMs,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PoLineItem(
    val productId: String = "",
    val sku: String = "",
    val name: String = "",
    val quantity: Long = 1L,
    val unitCost: Double = 0.0,
    val lineTotal: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "sku" to sku,
        "name" to name,
        "quantity" to quantity,
        "unitCost" to unitCost,
        "lineTotal" to lineTotal
    )
}

@Keep
@IgnoreExtraProperties
data class PurchaseOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val poNumber: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val branchId: String = "",
    val status: String = "ORDERED",
    val totalCost: Double = 0.0,
    val items: List<PoLineItem> = emptyList(),
    val grnNumber: String = "",
    val receivedEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "poNumber" to poNumber,
        "supplierId" to supplierId,
        "supplierName" to supplierName,
        "branchId" to branchId,
        "status" to status,
        "totalCost" to totalCost,
        "items" to items.map { it.toMap() },
        "grnNumber" to grnNumber,
        "receivedEpochMs" to receivedEpochMs,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val serviceName: String = "",
    val resourceName: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val branchId: String = "",
    val startEpochMs: Long = 0L,
    val durationMinutes: Long = 60L,
    val fee: Double = 0.0,
    val status: String = "SCHEDULED",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "customerId" to customerId,
        "customerName" to customerName,
        "serviceName" to serviceName,
        "resourceName" to resourceName,
        "staffId" to staffId,
        "staffName" to staffName,
        "branchId" to branchId,
        "startEpochMs" to startEpochMs,
        "durationMinutes" to durationMinutes,
        "fee" to fee,
        "status" to status,
        "notes" to notes,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val entryNumber: String = "",
    val referenceId: String = "",
    val referenceType: String = "POS_SALE",
    val branchId: String = "",
    val accountCode: String = "",
    val accountName: String = "",
    val accountType: String = "ASSET",
    val debit: Double = 0.0,
    val credit: Double = 0.0,
    val memo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "entryNumber" to entryNumber,
        "referenceId" to referenceId,
        "referenceType" to referenceType,
        "branchId" to branchId,
        "accountCode" to accountCode,
        "accountName" to accountName,
        "accountType" to accountType,
        "debit" to debit,
        "credit" to credit,
        "memo" to memo,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val voucherNumber: String = "",
    val category: String = "UTILITIES",
    val branchId: String = "",
    val description: String = "",
    val amount: Double = 0.0,
    val paymentAccount: String = "BANK",
    val recordedByRole: String = "OWNER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "voucherNumber" to voucherNumber,
        "category" to category,
        "branchId" to branchId,
        "description" to description,
        "amount" to amount,
        "paymentAccount" to paymentAccount,
        "recordedByRole" to recordedByRole,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val role: String = "CASHIER",
    val branchId: String = "",
    val phone: String = "",
    val email: String = "",
    val baseSalary: Double = 0.0,
    val commissionRate: Double = 0.0,
    val totalSalesGenerated: Double = 0.0,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "fullName" to fullName,
        "role" to role,
        "branchId" to branchId,
        "phone" to phone,
        "email" to email,
        "baseSalary" to baseSalary,
        "commissionRate" to commissionRate,
        "totalSalesGenerated" to totalSalesGenerated,
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PayrollSlip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slipNumber: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val staffRole: String = "CASHIER",
    val branchId: String = "",
    val periodLabel: String = "",
    val baseSalary: Double = 0.0,
    val salesVolume: Double = 0.0,
    val commissionAmount: Double = 0.0,
    val deductions: Double = 0.0,
    val netPay: Double = 0.0,
    val status: String = "GENERATED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "slipNumber" to slipNumber,
        "staffId" to staffId,
        "staffName" to staffName,
        "staffRole" to staffRole,
        "branchId" to branchId,
        "periodLabel" to periodLabel,
        "baseSalary" to baseSalary,
        "salesVolume" to salesVolume,
        "commissionAmount" to commissionAmount,
        "deductions" to deductions,
        "netPay" to netPay,
        "status" to status,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val actorRole: String = "OWNER",
    val actorEmail: String = "",
    val branchId: String = "",
    val summary: String = "",
    val deltaAmount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "action" to action,
        "entityType" to entityType,
        "entityId" to entityId,
        "actorRole" to actorRole,
        "actorEmail" to actorEmail,
        "branchId" to branchId,
        "summary" to summary,
        "deltaAmount" to deltaAmount,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
