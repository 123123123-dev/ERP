package com.example.data

import android.content.Context
import com.example.R
import com.example.lib.accounting.DoubleEntryEngine
import com.example.lib.math.InventoryScienceEngine
import com.example.lib.validators.ErpValidators
import com.example.types.AuditLog
import com.example.types.Booking
import com.example.types.Branch
import com.example.types.Customer
import com.example.types.Expense
import com.example.types.Invoice
import com.example.types.InvoiceLineItem
import com.example.types.LedgerEntry
import com.example.types.PayrollSlip
import com.example.types.PoLineItem
import com.example.types.Product
import com.example.types.PurchaseOrder
import com.example.types.StaffMember
import com.example.types.Supplier
import com.example.types.UserRole
import com.example.types.WorkspaceSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class ErpRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing ERP data.")

    private fun actorEmail(): String = auth.currentUser?.email ?: "operator@nexuscore.pk"

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeSubcollection(collectionName: String): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$collectionName"
        emitAll(
            userDoc(uid).collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(): Flow<WorkspaceSettings> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(WorkspaceSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: WorkspaceSettings(userId = uid)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeBranches(): Flow<List<Branch>> = observeSubcollection("branches")
    fun observeProducts(): Flow<List<Product>> = observeSubcollection("products")
    fun observeCustomers(): Flow<List<Customer>> = observeSubcollection("customers")
    fun observeSuppliers(): Flow<List<Supplier>> = observeSubcollection("suppliers")
    fun observeInvoices(): Flow<List<Invoice>> = observeSubcollection("invoices")
    fun observePurchaseOrders(): Flow<List<PurchaseOrder>> = observeSubcollection("purchaseOrders")
    fun observeBookings(): Flow<List<Booking>> = observeSubcollection("bookings")
    fun observeLedgerEntries(): Flow<List<LedgerEntry>> = observeSubcollection("ledgerEntries")
    fun observeExpenses(): Flow<List<Expense>> = observeSubcollection("expenses")
    fun observeStaff(): Flow<List<StaffMember>> = observeSubcollection("staff")
    fun observePayrollSlips(): Flow<List<PayrollSlip>> = observeSubcollection("payrollSlips")
    fun observeAuditLogs(): Flow<List<AuditLog>> = observeSubcollection("auditLogs")

    suspend fun ensureWorkspaceSeeded(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val snap = userDoc(uid).get().await()
            if (!snap.exists()) {
                DemoDataSeeder.seedWorkspace(db, uid, actorEmail())
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun reseedDemoData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            DemoDataSeeder.seedWorkspace(db, uid, actorEmail())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        companyName: String? = null,
        tagline: String? = null,
        currency: String? = null,
        defaultTaxRate: Double? = null,
        activeBranchId: String? = null,
        actorRole: UserRole
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            companyName?.let { updates["companyName"] = it.trim().take(100).ifBlank { "NexusCore Enterprise" } }
            tagline?.let { updates["tagline"] = it.trim().take(160) }
            currency?.let { updates["currency"] = it }
            defaultTaxRate?.let { updates["defaultTaxRate"] = it.coerceIn(0.0, 50.0) }
            activeBranchId?.let { updates["activeBranchId"] = it }

            userDoc(uid).update(updates).await()

            if (companyName != null || currency != null || defaultTaxRate != null) {
                logAudit(
                    uid = uid,
                    action = "SETTINGS_UPDATED",
                    entityType = "SETTINGS",
                    entityId = uid,
                    actorRole = actorRole,
                    branchId = activeBranchId ?: "ALL",
                    summary = "Updated workspace settings (${currency ?: "unchanged"}, tax=${defaultTaxRate ?: "unchanged"}%)",
                    deltaAmount = 0.0
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeSaleAndPostLedger(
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
        actorRole: UserRole
    ): Result<Invoice> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/invoices"
        return try {
            ErpValidators.validateSaleQuantities(cartQuantities, productsById).getOrThrow()

            val lineItems = cartQuantities.map { (productId, qty) ->
                val p = productsById.getValue(productId)
                val lineTotal = ((p.unitPrice * qty) * 100.0).roundToInt() / 100.0
                InvoiceLineItem(
                    productId = p.id,
                    sku = p.sku,
                    name = p.name,
                    quantity = qty,
                    unitPrice = p.unitPrice,
                    costPrice = p.costPrice,
                    lineTotal = lineTotal
                )
            }

            val subtotal = lineItems.sumOf { it.lineTotal }
            val safeDiscount = discountAmount.coerceIn(0.0, subtotal)
            val taxable = (subtotal - safeDiscount).coerceAtLeast(0.0)
            val taxAmount = ((taxable * (taxRate / 100.0)) * 100.0).roundToInt() / 100.0
            val totalAmount = ((taxable + taxAmount) * 100.0).roundToInt() / 100.0
            val totalCogs = lineItems.sumOf { it.costPrice * it.quantity }

            val paidAmount = when (paymentMethod) {
                "CREDIT" -> 0.0
                "CASH" -> if (cashAmount > 0.0) cashAmount.coerceAtMost(totalAmount) else totalAmount
                "CARD" -> if (cardAmount > 0.0) cardAmount.coerceAtMost(totalAmount) else totalAmount
                "BANK_TRANSFER" -> if (bankAmount > 0.0) bankAmount.coerceAtMost(totalAmount) else totalAmount
                "SPLIT" -> (cashAmount + cardAmount + bankAmount).coerceAtMost(totalAmount)
                else -> totalAmount
            }

            val finalCash = when (paymentMethod) {
                "CASH" -> paidAmount
                "SPLIT" -> cashAmount.coerceAtLeast(0.0)
                else -> 0.0
            }
            val finalCard = when (paymentMethod) {
                "CARD" -> paidAmount
                "SPLIT" -> cardAmount.coerceAtLeast(0.0)
                else -> 0.0
            }
            val finalBank = when (paymentMethod) {
                "BANK_TRANSFER" -> paidAmount
                "SPLIT" -> bankAmount.coerceAtLeast(0.0)
                else -> 0.0
            }

            val addedCredit = (totalAmount - paidAmount).coerceAtLeast(0.0)
            ErpValidators.validateCustomerCreditLimit(customer, addedCredit).getOrThrow()

            val status = when {
                paidAmount >= totalAmount - 0.01 -> "PAID"
                paidAmount > 0.0 -> "PARTIAL"
                else -> "UNPAID"
            }

            val invRef = userDoc(uid).collection("invoices").document()
            val invNum = "${if (invoiceType == "POS") "POS" else "INV"}-${(System.currentTimeMillis() % 100000)}"
            val now = System.currentTimeMillis()
            val invoice = Invoice(
                id = invRef.id,
                userId = uid,
                invoiceNumber = invNum,
                customerId = customer.id,
                customerName = customer.name,
                customerPhone = customer.phone,
                branchId = branchId,
                invoiceType = invoiceType,
                status = status,
                paymentMethod = paymentMethod,
                cashAmount = finalCash,
                cardAmount = finalCard,
                bankAmount = finalBank,
                subtotal = subtotal,
                discountAmount = safeDiscount,
                taxRate = taxRate,
                taxAmount = taxAmount,
                totalAmount = totalAmount,
                paidAmount = paidAmount,
                staffId = staffMember?.id ?: "",
                notes = notes.take(300),
                items = lineItems,
                dueEpochMs = now + if (status == "PAID") 0L else 14L * 86_400_000L
            )

            val journalEntries = DoubleEntryEngine.buildSaleJournalEntries(
                invoiceId = invRef.id,
                invoice = invoice,
                totalCogs = totalCogs,
                entryPrefix = "JE-${invNum}"
            )
            ErpValidators.validateBalancedJournal(journalEntries).getOrThrow()

            val batch = db.batch()
            batch.set(invRef, invoice.toCreateMap(uid))

            // Decrement stock
            cartQuantities.forEach { (productId, qty) ->
                val prod = productsById.getValue(productId)
                val nextQty = (prod.quantityOnHand - qty).coerceAtLeast(0L)
                batch.update(
                    userDoc(uid).collection("products").document(productId),
                    mapOf(
                        "quantityOnHand" to nextQty,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Update customer loyalty & balance
            val earnedPoints = (totalAmount / 100.0).toLong().coerceAtLeast(1L)
            batch.update(
                userDoc(uid).collection("customers").document(customer.id),
                mapOf(
                    "outstandingBalance" to (customer.outstandingBalance + addedCredit),
                    "loyaltyPoints" to (customer.loyaltyPoints + earnedPoints),
                    "totalSpent" to (customer.totalSpent + totalAmount),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Update staff sales generated
            if (staffMember != null) {
                batch.update(
                    userDoc(uid).collection("staff").document(staffMember.id),
                    mapOf(
                        "totalSalesGenerated" to (staffMember.totalSalesGenerated + totalAmount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Post Double-Entry Ledger
            journalEntries.forEach { entry ->
                val leRef = userDoc(uid).collection("ledgerEntries").document()
                batch.set(leRef, entry.toCreateMap(uid))
            }

            // Audit Log
            val auditRef = userDoc(uid).collection("auditLogs").document()
            val audit = AuditLog(
                action = if (invoiceType == "POS") "POS_SALE_COMPLETED" else "TAX_INVOICE_ISSUED",
                entityType = "INVOICE",
                entityId = invRef.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = branchId,
                summary = "$invNum issued to ${customer.name} ($status, $paymentMethod)",
                deltaAmount = totalAmount
            )
            batch.set(auditRef, audit.toCreateMap(uid))

            batch.commit().await()
            Result.success(invoice)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordInvoicePayment(
        invoice: Invoice,
        customer: Customer?,
        paymentAmount: Double,
        method: String,
        actorRole: UserRole
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/invoices/${invoice.id}"
        return try {
            require(invoice.status != "PAID") { "Invoice ${invoice.invoiceNumber} is already paid." }
            val remaining = (invoice.totalAmount - invoice.paidAmount).coerceAtLeast(0.0)
            require(paymentAmount > 0.0 && paymentAmount <= remaining + 0.01) {
                "Payment must be between 1 and ${remaining.toLong()}."
            }
            val applied = paymentAmount.coerceAtMost(remaining)
            val newPaid = invoice.paidAmount + applied
            val nextStatus = if (newPaid >= invoice.totalAmount - 0.01) "PAID" else "PARTIAL"
            val nextCash = invoice.cashAmount + if (method == "CASH") applied else 0.0
            val nextCard = invoice.cardAmount + if (method == "CARD") applied else 0.0
            val nextBank = invoice.bankAmount + if (method == "BANK_TRANSFER") applied else 0.0

            val journal = DoubleEntryEngine.buildInvoicePaymentEntries(
                invoiceId = invoice.id,
                invoiceNumber = invoice.invoiceNumber,
                branchId = invoice.branchId,
                amount = applied,
                method = method,
                entryPrefix = "JE-PAY-${System.currentTimeMillis() % 100000}"
            )
            ErpValidators.validateBalancedJournal(journal).getOrThrow()

            val batch = db.batch()
            batch.update(
                userDoc(uid).collection("invoices").document(invoice.id),
                mapOf(
                    "status" to nextStatus,
                    "paymentMethod" to if (invoice.paidAmount > 0.0) "SPLIT" else method,
                    "cashAmount" to nextCash,
                    "cardAmount" to nextCard,
                    "bankAmount" to nextBank,
                    "paidAmount" to newPaid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (customer != null) {
                batch.update(
                    userDoc(uid).collection("customers").document(customer.id),
                    mapOf(
                        "outstandingBalance" to (customer.outstandingBalance - applied).coerceAtLeast(0.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            journal.forEach { entry ->
                batch.set(userDoc(uid).collection("ledgerEntries").document(), entry.toCreateMap(uid))
            }
            val audit = AuditLog(
                action = "INVOICE_PAYMENT_RECORDED",
                entityType = "INVOICE",
                entityId = invoice.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = invoice.branchId,
                summary = "Recorded installment on ${invoice.invoiceNumber} ($method) -> $nextStatus",
                deltaAmount = applied
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteInvoice(invoice: Invoice, actorRole: UserRole): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/invoices/${invoice.id}"
        return try {
            val batch = db.batch()
            batch.delete(userDoc(uid).collection("invoices").document(invoice.id))
            val audit = AuditLog(
                action = "INVOICE_DELETED",
                entityType = "INVOICE",
                entityId = invoice.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = invoice.branchId,
                summary = "Deleted invoice ${invoice.invoiceNumber}",
                deltaAmount = -invoice.totalAmount
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addProduct(product: Product, actorRole: UserRole): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("products").document()
        return try {
            require(product.name.isNotBlank() && product.sku.isNotBlank()) { "Name and SKU required." }
            require(product.quantityOnHand >= 0L && product.costPrice >= 0.0 && product.unitPrice >= 0.0) {
                "Quantities and prices cannot be negative."
            }
            val batch = db.batch()
            batch.set(ref, product.toCreateMap(uid))
            val audit = AuditLog(
                action = "PRODUCT_CREATED",
                entityType = "PRODUCT",
                entityId = ref.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = product.branchId,
                summary = "Added SKU ${product.sku} (${product.name}) qty=${product.quantityOnHand}",
                deltaAmount = product.quantityOnHand * product.costPrice
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun adjustProductStock(
        product: Product,
        deltaQty: Long,
        newUnitPrice: Double?,
        reason: String,
        actorRole: UserRole
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("products").document(product.id)
        return try {
            val nextQty = ErpValidators.validateStockAdjustment(product, deltaQty).getOrThrow()
            val finalPrice = (newUnitPrice ?: product.unitPrice).coerceAtLeast(0.0)
            val batch = db.batch()
            batch.update(
                ref,
                mapOf(
                    "quantityOnHand" to nextQty,
                    "unitPrice" to finalPrice,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val audit = AuditLog(
                action = if (newUnitPrice != null && newUnitPrice != product.unitPrice) "STOCK_AND_PRICE_EDITED" else "STOCK_ADJUSTED",
                entityType = "PRODUCT",
                entityId = product.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = product.branchId,
                summary = "${product.sku}: qty ${product.quantityOnHand}->$nextQty ($reason)",
                deltaAmount = deltaQty * product.costPrice
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun addCustomer(customer: Customer, actorRole: UserRole): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("customers").document()
        return try {
            require(customer.name.isNotBlank()) { "Customer name is required." }
            val batch = db.batch()
            batch.set(ref, customer.toCreateMap(uid))
            val audit = AuditLog(
                action = "CUSTOMER_CREATED",
                entityType = "CUSTOMER",
                entityId = ref.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = customer.branchId,
                summary = "Created CRM account ${customer.name} (${customer.segment})",
                deltaAmount = 0.0
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun addSupplier(supplier: Supplier, actorRole: UserRole): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("suppliers").document()
        return try {
            require(supplier.name.isNotBlank()) { "Supplier name is required." }
            val batch = db.batch()
            batch.set(ref, supplier.toCreateMap(uid))
            val audit = AuditLog(
                action = "SUPPLIER_CREATED",
                entityType = "SUPPLIER",
                entityId = ref.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = "br_hq",
                summary = "Onboarded vendor ${supplier.name} (${supplier.category})",
                deltaAmount = 0.0
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun createPurchaseOrder(
        supplier: Supplier,
        branchId: String,
        items: List<PoLineItem>,
        actorRole: UserRole
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("purchaseOrders").document()
        return try {
            require(items.isNotEmpty()) { "Purchase order needs at least 1 line item." }
            val totalCost = items.sumOf { it.lineTotal }
            val poNum = "PO-2026-${System.currentTimeMillis() % 10000}"
            val po = PurchaseOrder(
                poNumber = poNum,
                supplierId = supplier.id,
                supplierName = supplier.name,
                branchId = branchId,
                status = "ORDERED",
                totalCost = totalCost,
                items = items,
                grnNumber = "",
                receivedEpochMs = 0L
            )
            val batch = db.batch()
            batch.set(ref, po.toCreateMap(uid))
            val audit = AuditLog(
                action = "PO_CREATED",
                entityType = "PURCHASE_ORDER",
                entityId = ref.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = branchId,
                summary = "Created $poNum to ${supplier.name}",
                deltaAmount = totalCost
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    /**
     * GRN Receiving Workflow:
     * 1. Marks PO as RECEIVED with generated GRN number
     * 2. Increments inventory quantityOnHand
     * 3. Recomputes Weighted Average Cost (WAC) on each received product
     * 4. Increments supplier balancePayable
     * 5. Posts balanced Inventory Asset Debit / Accounts Payable Credit ledger entries
     */
    suspend fun receivePurchaseOrderGrn(
        po: PurchaseOrder,
        supplier: Supplier?,
        productsById: Map<String, Product>,
        actorRole: UserRole
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val poRef = userDoc(uid).collection("purchaseOrders").document(po.id)
        return try {
            require(po.status == "ORDERED") { "PO ${po.poNumber} is already ${po.status}." }
            val grnNum = "GRN-2026-${System.currentTimeMillis() % 10000}"
            val journal = DoubleEntryEngine.buildGrnJournalEntries(
                poId = po.id,
                grnNumber = grnNum,
                supplierName = po.supplierName,
                branchId = po.branchId,
                totalCost = po.totalCost,
                entryPrefix = "JE-$grnNum"
            )
            ErpValidators.validateBalancedJournal(journal).getOrThrow()

            val batch = db.batch()
            batch.update(
                poRef,
                mapOf(
                    "status" to "RECEIVED",
                    "grnNumber" to grnNum,
                    "receivedEpochMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            po.items.forEach { item ->
                val prod = productsById[item.productId]
                if (prod != null) {
                    val newWac = InventoryScienceEngine.computeWeightedAverageCost(
                        existingQty = prod.quantityOnHand,
                        existingCost = prod.costPrice,
                        receivedQty = item.quantity,
                        receivedUnitCost = item.unitCost
                    )
                    batch.update(
                        userDoc(uid).collection("products").document(prod.id),
                        mapOf(
                            "quantityOnHand" to (prod.quantityOnHand + item.quantity),
                            "costPrice" to newWac,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            if (supplier != null) {
                batch.update(
                    userDoc(uid).collection("suppliers").document(supplier.id),
                    mapOf(
                        "balancePayable" to (supplier.balancePayable + po.totalCost),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            journal.forEach { entry ->
                batch.set(userDoc(uid).collection("ledgerEntries").document(), entry.toCreateMap(uid))
            }

            val audit = AuditLog(
                action = "GRN_RECEIVED",
                entityType = "PURCHASE_ORDER",
                entityId = po.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = po.branchId,
                summary = "Received $grnNum for ${po.poNumber} & updated Weighted Avg Cost",
                deltaAmount = po.totalCost
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))

            batch.commit().await()
            Result.success(grnNum)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, poRef.path)
            Result.failure(e)
        }
    }

    suspend fun addBooking(
        booking: Booking,
        existingBookings: List<Booking>,
        actorRole: UserRole
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("bookings").document()
        return try {
            val conflict = ErpValidators.findBookingConflict(
                existingBookings = existingBookings,
                branchId = booking.branchId,
                staffId = booking.staffId,
                resourceName = booking.resourceName,
                startEpochMs = booking.startEpochMs,
                durationMinutes = booking.durationMinutes
            )
            if (conflict != null) {
                return Result.failure(
                    IllegalStateException(
                        "Schedule conflict with ${conflict.customerName} (${conflict.resourceName} / ${conflict.staffName})"
                    )
                )
            }
            val batch = db.batch()
            batch.set(ref, booking.toCreateMap(uid))
            val audit = AuditLog(
                action = "BOOKING_CREATED",
                entityType = "BOOKING",
                entityId = ref.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = booking.branchId,
                summary = "Scheduled ${booking.serviceName} for ${booking.customerName}",
                deltaAmount = booking.fee
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateBookingStatus(
        booking: Booking,
        newStatus: String,
        actorRole: UserRole
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("bookings").document(booking.id)
        return try {
            val batch = db.batch()
            batch.update(
                ref,
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val audit = AuditLog(
                action = "BOOKING_STATUS_UPDATED",
                entityType = "BOOKING",
                entityId = booking.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = booking.branchId,
                summary = "${booking.customerName} booking transitioned ${booking.status} -> $newStatus",
                deltaAmount = if (newStatus == "COMPLETED") booking.fee else 0.0
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun recordExpenseVoucher(
        category: String,
        branchId: String,
        description: String,
        amount: Double,
        paymentAccount: String,
        actorRole: UserRole
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val expRef = userDoc(uid).collection("expenses").document()
        return try {
            require(description.isNotBlank() && amount > 0.0) { "Description and positive amount required." }
            val voucherNum = "EXP-2026-${System.currentTimeMillis() % 10000}"
            val expense = Expense(
                voucherNumber = voucherNum,
                category = category,
                branchId = branchId,
                description = description.trim().take(200),
                amount = amount,
                paymentAccount = paymentAccount,
                recordedByRole = actorRole.name
            )
            val journal = DoubleEntryEngine.buildExpenseJournalEntries(
                expenseId = expRef.id,
                voucherNumber = voucherNum,
                category = category,
                description = description,
                branchId = branchId,
                amount = amount,
                paymentAccount = paymentAccount,
                entryPrefix = "JE-$voucherNum"
            )
            ErpValidators.validateBalancedJournal(journal).getOrThrow()

            val batch = db.batch()
            batch.set(expRef, expense.toCreateMap(uid))
            journal.forEach { entry ->
                batch.set(userDoc(uid).collection("ledgerEntries").document(), entry.toCreateMap(uid))
            }
            val audit = AuditLog(
                action = "EXPENSE_POSTED",
                entityType = "EXPENSE",
                entityId = expRef.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = branchId,
                summary = "Posted $voucherNum ($category): $description",
                deltaAmount = -amount
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, expRef.path)
            Result.failure(e)
        }
    }

    suspend fun addStaffMember(staff: StaffMember, actorRole: UserRole): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("staff").document()
        return try {
            require(staff.fullName.isNotBlank()) { "Full name is required." }
            val batch = db.batch()
            batch.set(ref, staff.toCreateMap(uid))
            val audit = AuditLog(
                action = "STAFF_ADDED",
                entityType = "STAFF",
                entityId = ref.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = staff.branchId,
                summary = "Added staff ${staff.fullName} (${staff.role})",
                deltaAmount = staff.baseSalary
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun generateAndPayPayrollSlip(
        staff: StaffMember,
        periodLabel: String,
        deductions: Double,
        markAsPaidNow: Boolean,
        actorRole: UserRole
    ): Result<PayrollSlip> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val slipRef = userDoc(uid).collection("payrollSlips").document()
        return try {
            val commission = ((staff.totalSalesGenerated * (staff.commissionRate / 100.0)) * 100.0).roundToInt() / 100.0
            val safeDeductions = deductions.coerceAtLeast(0.0)
            val netPay = (staff.baseSalary + commission - safeDeductions).coerceAtLeast(0.0)
            val slipNum = "PAY-2026-${System.currentTimeMillis() % 10000}"
            val slip = PayrollSlip(
                id = slipRef.id,
                userId = uid,
                slipNumber = slipNum,
                staffId = staff.id,
                staffName = staff.fullName,
                staffRole = staff.role,
                branchId = staff.branchId,
                periodLabel = periodLabel.trim().take(40).ifBlank { "Dec 2026" },
                baseSalary = staff.baseSalary,
                salesVolume = staff.totalSalesGenerated,
                commissionAmount = commission,
                deductions = safeDeductions,
                netPay = netPay,
                status = if (markAsPaidNow) "PAID" else "GENERATED"
            )

            val batch = db.batch()
            batch.set(slipRef, slip.toCreateMap(uid))

            if (markAsPaidNow && netPay > 0.0) {
                val journal = DoubleEntryEngine.buildPayrollJournalEntries(
                    slipId = slipRef.id,
                    slipNumber = slipNum,
                    staffName = staff.fullName,
                    branchId = staff.branchId,
                    netPay = netPay,
                    entryPrefix = "JE-$slipNum"
                )
                ErpValidators.validateBalancedJournal(journal).getOrThrow()
                journal.forEach { entry ->
                    batch.set(userDoc(uid).collection("ledgerEntries").document(), entry.toCreateMap(uid))
                }
            }

            val audit = AuditLog(
                action = if (markAsPaidNow) "PAYROLL_DISBURSED" else "PAYROLL_GENERATED",
                entityType = "PAYROLL",
                entityId = slipRef.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = staff.branchId,
                summary = "$slipNum for ${staff.fullName} ($periodLabel) net=${netPay.toLong()}",
                deltaAmount = if (markAsPaidNow) -netPay else 0.0
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(slip)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, slipRef.path)
            Result.failure(e)
        }
    }

    suspend fun settlePayrollSlip(slip: PayrollSlip, actorRole: UserRole): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("payrollSlips").document(slip.id)
        return try {
            require(slip.status != "PAID") { "Payroll slip already paid." }
            val journal = DoubleEntryEngine.buildPayrollJournalEntries(
                slipId = slip.id,
                slipNumber = slip.slipNumber,
                staffName = slip.staffName,
                branchId = slip.branchId,
                netPay = slip.netPay,
                entryPrefix = "JE-${slip.slipNumber}"
            )
            ErpValidators.validateBalancedJournal(journal).getOrThrow()

            val batch = db.batch()
            batch.update(ref, mapOf("status" to "PAID", "updatedAt" to FieldValue.serverTimestamp()))
            journal.forEach { entry ->
                batch.set(userDoc(uid).collection("ledgerEntries").document(), entry.toCreateMap(uid))
            }
            val audit = AuditLog(
                action = "PAYROLL_DISBURSED",
                entityType = "PAYROLL",
                entityId = slip.id,
                actorRole = actorRole.name,
                actorEmail = actorEmail(),
                branchId = slip.branchId,
                summary = "Disbursed ${slip.slipNumber} to ${slip.staffName}",
                deltaAmount = -slip.netPay
            )
            batch.set(userDoc(uid).collection("auditLogs").document(), audit.toCreateMap(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    private suspend fun logAudit(
        uid: String,
        action: String,
        entityType: String,
        entityId: String,
        actorRole: UserRole,
        branchId: String,
        summary: String,
        deltaAmount: Double
    ) {
        val audit = AuditLog(
            action = action,
            entityType = entityType,
            entityId = entityId,
            actorRole = actorRole.name,
            actorEmail = actorEmail(),
            branchId = branchId,
            summary = summary.take(295),
            deltaAmount = deltaAmount
        )
        userDoc(uid).collection("auditLogs").document().set(audit.toCreateMap(uid)).await()
    }
}
