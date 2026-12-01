package com.example.data

import com.example.lib.accounting.DoubleEntryEngine
import com.example.types.AuditLog
import com.example.types.Booking
import com.example.types.Branch
import com.example.types.Customer
import com.example.types.Expense
import com.example.types.Invoice
import com.example.types.InvoiceLineItem
import com.example.types.PayrollSlip
import com.example.types.PoLineItem
import com.example.types.Product
import com.example.types.PurchaseOrder
import com.example.types.StaffMember
import com.example.types.Supplier
import com.example.types.WorkspaceSettings
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

object DemoDataSeeder {

    suspend fun seedWorkspace(db: FirebaseFirestore, uid: String, actorEmail: String) {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val hourMs = 3_600_000L

        val userRef = db.collection("users").document(uid)
        val userExists = userRef.get().await().exists()

        suspend fun existingIds(collection: String): Set<String> =
            if (!userExists) emptySet()
            else userRef.collection(collection).get().await().documents.map { it.id }.toSet()

        val existingBranches = existingIds("branches")
        val existingProducts = existingIds("products")
        val existingCustomers = existingIds("customers")
        val existingSuppliers = existingIds("suppliers")
        val existingStaff = existingIds("staff")
        val existingInvoices = existingIds("invoices")
        val existingPos = existingIds("purchaseOrders")
        val existingBookings = existingIds("bookings")
        val existingExpenses = existingIds("expenses")
        val existingSlips = existingIds("payrollSlips")
        val existingLedger = existingIds("ledgerEntries")
        val existingAudits = existingIds("auditLogs")

        val batch1 = db.batch()
        var batch1Ops = 0

        val settings = WorkspaceSettings(
            companyName = "NexusCore Enterprise",
            tagline = "Multi-Branch Retail, Distribution & Finance",
            currency = "PKR",
            defaultTaxRate = 17.0,
            activeBranchId = "ALL",
            seeded = true
        )
        if (!userExists) {
            batch1.set(userRef, settings.toCreateMap(uid))
            batch1Ops++
        } else {
            batch1.update(userRef, mapOf("seeded" to true, "updatedAt" to FieldValue.serverTimestamp()))
            batch1Ops++
        }

        // Branches
        val branches = listOf(
            "br_hq" to Branch(
                name = "Head Office & Flagship",
                code = "HQ-LHE",
                city = "Lahore",
                address = "42-C MM Alam Road, Gulberg III",
                phone = "+92-42-35759011",
                active = true
            ),
            "br_whb" to Branch(
                name = "Warehouse B Logistics Hub",
                code = "WHB-KHI",
                city = "Karachi",
                address = "Plot 18, Korangi Industrial Area",
                phone = "+92-21-35061144",
                active = true
            ),
            "br_rtl" to Branch(
                name = "Retail Outlet Blue Area",
                code = "RTL-ISB",
                city = "Islamabad",
                address = "Suite 7, Jinnah Avenue",
                phone = "+92-51-2804422",
                active = true
            )
        )
        branches.forEach { (id, branch) ->
            if (id !in existingBranches) {
                batch1.set(userRef.collection("branches").document(id), branch.toCreateMap(uid))
                batch1Ops++
            }
        }

        // Products (varied OPTIMAL, REORDER_NOW, OUT_OF_STOCK, and expiry dates)
        val products = listOf(
            "prod_pos_01" to Product(
                sku = "NC-POS-101",
                barcode = "896100100101",
                name = "Sunmi T2 Dual-Screen POS Terminal",
                category = "POS Hardware",
                branchId = "br_hq",
                batchNumber = "LOT-26-A1",
                expiryEpochMs = 0L,
                quantityOnHand = 18L,
                costPrice = 62000.0,
                unitPrice = 89500.0,
                avgDailySales = 0.8,
                leadTimeDays = 10L,
                safetyStock = 4L
            ),
            "prod_scn_02" to Product(
                sku = "NC-SCN-204",
                barcode = "896100100204",
                name = "2D Wireless Omnidirectional Barcode Scanner",
                category = "POS Hardware",
                branchId = "br_hq",
                batchNumber = "LOT-26-B2",
                expiryEpochMs = 0L,
                quantityOnHand = 6L,
                costPrice = 9200.0,
                unitPrice = 14500.0,
                avgDailySales = 1.5,
                leadTimeDays = 7L,
                safetyStock = 5L
            ),
            "prod_prt_03" to Product(
                sku = "NC-PRT-308",
                barcode = "896100100308",
                name = "80mm Auto-Cutter Thermal Printer",
                category = "POS Hardware",
                branchId = "br_rtl",
                batchNumber = "LOT-26-C1",
                expiryEpochMs = 0L,
                quantityOnHand = 24L,
                costPrice = 14800.0,
                unitPrice = 22000.0,
                avgDailySales = 1.1,
                leadTimeDays = 6L,
                safetyStock = 5L
            ),
            "prod_ppr_04" to Product(
                sku = "NC-CON-410",
                barcode = "896100100410",
                name = "80x80mm BPA-Free Thermal Rolls (Box 50)",
                category = "Consumables",
                branchId = "br_hq",
                batchNumber = "LOT-26-P4",
                expiryEpochMs = now + 22L * dayMs, // Expiring soon thermal coating
                quantityOnHand = 12L,
                costPrice = 4200.0,
                unitPrice = 6500.0,
                avgDailySales = 2.5,
                leadTimeDays = 5L,
                safetyStock = 8L
            ),
            "prod_rfid_05" to Product(
                sku = "NC-SEC-512",
                barcode = "896100100512",
                name = "UHF RFID Warehouse Asset Tags (Pack 200)",
                category = "Warehouse IoT",
                branchId = "br_whb",
                batchNumber = "LOT-26-R5",
                expiryEpochMs = 0L,
                quantityOnHand = 0L, // OUT_OF_STOCK
                costPrice = 11000.0,
                unitPrice = 17500.0,
                avgDailySales = 1.2,
                leadTimeDays = 8L,
                safetyStock = 4L
            ),
            "prod_srv_06" to Product(
                sku = "NC-NET-615",
                barcode = "896100100615",
                name = "MikroTik Enterprise Branch Router RB5009",
                category = "Networking",
                branchId = "br_whb",
                batchNumber = "LOT-26-N6",
                expiryEpochMs = 0L,
                quantityOnHand = 14L,
                costPrice = 48000.0,
                unitPrice = 66000.0,
                avgDailySales = 0.4,
                leadTimeDays = 12L,
                safetyStock = 3L
            ),
            "prod_ups_07" to Product(
                sku = "NC-PWR-720",
                barcode = "896100100720",
                name = "APC Smart-UPS 1500VA Rackmount",
                category = "Power Backup",
                branchId = "br_whb",
                batchNumber = "LOT-25-U7",
                expiryEpochMs = now + 180L * dayMs,
                quantityOnHand = 5L,
                costPrice = 54000.0,
                unitPrice = 74000.0,
                avgDailySales = 0.6,
                leadTimeDays = 10L,
                safetyStock = 3L
            ),
            "prod_ksk_08" to Product(
                sku = "NC-RTL-825",
                barcode = "896100100825",
                name = "Cash Drawer Heavy-Duty 5-Bill RJ11",
                category = "POS Hardware",
                branchId = "br_rtl",
                batchNumber = "LOT-26-D8",
                expiryEpochMs = 0L,
                quantityOnHand = 9L,
                costPrice = 7800.0,
                unitPrice = 12000.0,
                avgDailySales = 0.9,
                leadTimeDays = 5L,
                safetyStock = 4L
            )
        )
        products.forEach { (id, prod) ->
            if (id !in existingProducts) {
                batch1.set(userRef.collection("products").document(id), prod.toCreateMap(uid))
                batch1Ops++
            }
        }

        // Customers
        val customers = listOf(
            "cust_walkin" to Customer(
                name = "Walk-In Retail Customer",
                phone = "+92-300-0000000",
                email = "retail@nexuscore.local",
                segment = "RETAIL",
                branchId = "br_hq",
                creditLimit = 0.0,
                outstandingBalance = 0.0,
                loyaltyPoints = 120L,
                totalSpent = 48500.0
            ),
            "cust_apex" to Customer(
                name = "Apex Supermarkets Pvt Ltd",
                phone = "+92-321-4455667",
                email = "procurement@apexmart.pk",
                segment = "CORPORATE",
                branchId = "br_hq",
                creditLimit = 1500000.0,
                outstandingBalance = 140400.0,
                loyaltyPoints = 4820L,
                totalSpent = 865000.0
            ),
            "cust_crescent" to Customer(
                name = "Crescent Pharmacy Chain",
                phone = "+92-333-9988776",
                email = "ops@crescentpharma.pk",
                segment = "VIP",
                branchId = "br_rtl",
                creditLimit = 800000.0,
                outstandingBalance = 64350.0,
                loyaltyPoints = 2950L,
                totalSpent = 520000.0
            ),
            "cust_indigo" to Customer(
                name = "Indigo Logistics & Cold Chain",
                phone = "+92-301-7766554",
                email = "finance@indigologistics.pk",
                segment = "WHOLESALE",
                branchId = "br_whb",
                creditLimit = 1000000.0,
                outstandingBalance = 0.0,
                loyaltyPoints = 1900L,
                totalSpent = 412000.0
            )
        )
        customers.forEach { (id, cust) ->
            if (id !in existingCustomers) {
                batch1.set(userRef.collection("customers").document(id), cust.toCreateMap(uid))
                batch1Ops++
            }
        }

        // Suppliers
        val suppliers = listOf(
            "sup_sunmi" to Supplier(
                name = "TechBridge Distribution FZCO",
                contactPerson = "Tariq Mahmood",
                phone = "+971-50-4419820",
                email = "orders@techbridge.ae",
                category = "POS Hardware",
                leadTimeDays = 8L,
                balancePayable = 310000.0
            ),
            "sup_paper" to Supplier(
                name = "Century Paper & Packaging Mills",
                contactPerson = "Sanaullah Khan",
                phone = "+92-300-8223344",
                email = "supply@centurypack.pk",
                category = "Consumables",
                leadTimeDays = 5L,
                balancePayable = 42000.0
            ),
            "sup_net" to Supplier(
                name = "CloudNet Systems Pakistan",
                contactPerson = "Bilal Ahmed",
                phone = "+92-322-9110022",
                email = "b2b@cloudnetsys.pk",
                category = "Networking",
                leadTimeDays = 10L,
                balancePayable = 0.0
            )
        )
        suppliers.forEach { (id, sup) ->
            if (id !in existingSuppliers) {
                batch1.set(userRef.collection("suppliers").document(id), sup.toCreateMap(uid))
                batch1Ops++
            }
        }

        // Staff
        val staffList = listOf(
            "staff_owner" to StaffMember(
                fullName = "Zainab Qureshi",
                role = "OWNER",
                branchId = "br_hq",
                phone = "+92-300-8451100",
                email = actorEmail.ifBlank { "zainab@nexuscore.pk" },
                baseSalary = 280000.0,
                commissionRate = 2.0,
                totalSalesGenerated = 520000.0,
                active = true
            ),
            "staff_mgr" to StaffMember(
                fullName = "Hamza Tariq",
                role = "BRANCH_MANAGER",
                branchId = "br_whb",
                phone = "+92-321-5522091",
                email = "hamza@nexuscore.pk",
                baseSalary = 145000.0,
                commissionRate = 3.5,
                totalSalesGenerated = 385000.0,
                active = true
            ),
            "staff_acc" to StaffMember(
                fullName = "Ayesha Siddiqui",
                role = "ACCOUNTANT",
                branchId = "br_hq",
                phone = "+92-333-4119908",
                email = "ayesha@nexuscore.pk",
                baseSalary = 125000.0,
                commissionRate = 0.0,
                totalSalesGenerated = 0.0,
                active = true
            ),
            "staff_csh" to StaffMember(
                fullName = "Usman Raza",
                role = "CASHIER",
                branchId = "br_rtl",
                phone = "+92-302-6677881",
                email = "usman@nexuscore.pk",
                baseSalary = 65000.0,
                commissionRate = 4.0,
                totalSalesGenerated = 248000.0,
                active = true
            )
        )
        staffList.forEach { (id, s) ->
            if (id !in existingStaff) {
                batch1.set(userRef.collection("staff").document(id), s.toCreateMap(uid))
                batch1Ops++
            }
        }

        if (batch1Ops > 0) {
            batch1.commit().await()
        }

        // Batch 2: Invoices, POs, Bookings, Expenses, Payroll, Ledger, Audit Logs
        val batch2 = db.batch()
        var batch2Ops = 0

        val inv1 = Invoice(
            invoiceNumber = "POS-2026-1001",
            customerId = "cust_walkin",
            customerName = "Walk-In Retail Customer",
            customerPhone = "+92-300-0000000",
            branchId = "br_hq",
            invoiceType = "POS",
            status = "PAID",
            paymentMethod = "SPLIT",
            cashAmount = 50000.0,
            cardAmount = 71680.0,
            bankAmount = 0.0,
            subtotal = 104000.0,
            discountAmount = 0.0,
            taxRate = 17.0,
            taxAmount = 17680.0,
            totalAmount = 121680.0,
            paidAmount = 121680.0,
            staffId = "staff_owner",
            notes = "Flagship terminal setup",
            items = listOf(
                InvoiceLineItem("prod_pos_01", "NC-POS-101", "Sunmi T2 Dual-Screen POS Terminal", 1, 89500.0, 62000.0, 89500.0),
                InvoiceLineItem("prod_scn_02", "NC-SCN-204", "2D Wireless Omnidirectional Barcode Scanner", 1, 14500.0, 9200.0, 14500.0)
            ),
            dueEpochMs = now
        )
        if ("inv_1001" !in existingInvoices) {
            batch2.set(userRef.collection("invoices").document("inv_1001"), inv1.toCreateMap(uid))
            batch2Ops++
        }

        val inv2 = Invoice(
            invoiceNumber = "INV-2026-2001",
            customerId = "cust_apex",
            customerName = "Apex Supermarkets Pvt Ltd",
            customerPhone = "+92-321-4455667",
            branchId = "br_hq",
            invoiceType = "B2B",
            status = "PARTIAL",
            paymentMethod = "BANK_TRANSFER",
            cashAmount = 0.0,
            cardAmount = 0.0,
            bankAmount = 100000.0,
            subtotal = 205470.0,
            discountAmount = 0.0,
            taxRate = 17.0,
            taxAmount = 34930.0,
            totalAmount = 240400.0,
            paidAmount = 100000.0,
            staffId = "staff_mgr",
            notes = "Branch rollout phase 2 - Net 15 terms",
            items = listOf(
                InvoiceLineItem("prod_pos_01", "NC-POS-101", "Sunmi T2 Dual-Screen POS Terminal", 2, 89500.0, 62000.0, 179000.0),
                InvoiceLineItem("prod_ppr_04", "NC-CON-410", "80x80mm BPA-Free Thermal Rolls (Box 50)", 4, 6500.0, 4200.0, 26000.0)
            ),
            dueEpochMs = now + 7L * dayMs
        )
        if ("inv_2001" !in existingInvoices) {
            batch2.set(userRef.collection("invoices").document("inv_2001"), inv2.toCreateMap(uid))
            batch2Ops++
        }

        val inv3 = Invoice(
            invoiceNumber = "INV-2026-2002",
            customerId = "cust_crescent",
            customerName = "Crescent Pharmacy Chain",
            customerPhone = "+92-333-9988776",
            branchId = "br_rtl",
            invoiceType = "B2B",
            status = "OVERDUE",
            paymentMethod = "CREDIT",
            cashAmount = 0.0,
            cardAmount = 0.0,
            bankAmount = 0.0,
            subtotal = 55000.0,
            discountAmount = 0.0,
            taxRate = 17.0,
            taxAmount = 9350.0,
            totalAmount = 64350.0,
            paidAmount = 0.0,
            staffId = "staff_csh",
            notes = "Islamabad branch printer & drawer bundle",
            items = listOf(
                InvoiceLineItem("prod_prt_03", "NC-PRT-308", "80mm Auto-Cutter Thermal Printer", 2, 22000.0, 14800.0, 44000.0),
                InvoiceLineItem("prod_ksk_08", "NC-RTL-825", "Cash Drawer Heavy-Duty 5-Bill RJ11", 1, 11000.0, 7800.0, 11000.0)
            ),
            dueEpochMs = now - 4L * dayMs
        )
        if ("inv_2002" !in existingInvoices) {
            batch2.set(userRef.collection("invoices").document("inv_2002"), inv3.toCreateMap(uid))
            batch2Ops++
        }

        // Purchase Orders (1 ORDERED ready for GRN demo, 1 RECEIVED)
        val po1 = PurchaseOrder(
            poNumber = "PO-2026-301",
            supplierId = "sup_sunmi",
            supplierName = "TechBridge Distribution FZCO",
            branchId = "br_hq",
            status = "ORDERED",
            totalCost = 188000.0,
            items = listOf(
                PoLineItem("prod_scn_02", "NC-SCN-204", "2D Wireless Omnidirectional Barcode Scanner", 10, 9400.0, 94000.0),
                PoLineItem("prod_rfid_05", "NC-SEC-512", "UHF RFID Warehouse Asset Tags (Pack 200)", 8, 11750.0, 94000.0)
            ),
            grnNumber = "",
            receivedEpochMs = 0L
        )
        if ("po_301" !in existingPos) {
            batch2.set(userRef.collection("purchaseOrders").document("po_301"), po1.toCreateMap(uid))
            batch2Ops++
        }

        val po2 = PurchaseOrder(
            poNumber = "PO-2026-298",
            supplierId = "sup_paper",
            supplierName = "Century Paper & Packaging Mills",
            branchId = "br_hq",
            status = "RECEIVED",
            totalCost = 42000.0,
            items = listOf(
                PoLineItem("prod_ppr_04", "NC-CON-410", "80x80mm BPA-Free Thermal Rolls (Box 50)", 10, 4200.0, 42000.0)
            ),
            grnNumber = "GRN-2026-088",
            receivedEpochMs = now - 2L * dayMs
        )
        if ("po_298" !in existingPos) {
            batch2.set(userRef.collection("purchaseOrders").document("po_298"), po2.toCreateMap(uid))
            batch2Ops++
        }

        // Bookings
        val bookings = listOf(
            "bk_01" to Booking(
                customerId = "cust_apex",
                customerName = "Apex Supermarkets Pvt Ltd",
                serviceName = "POS Terminal Calibration & FBR Integration",
                resourceName = "Implementation Lab A",
                staffId = "staff_mgr",
                staffName = "Hamza Tariq",
                branchId = "br_hq",
                startEpochMs = now + 2L * hourMs,
                durationMinutes = 90L,
                fee = 15000.0,
                status = "CONFIRMED",
                notes = "Bring fiscal dongle & LAN router"
            ),
            "bk_02" to Booking(
                customerId = "cust_crescent",
                customerName = "Crescent Pharmacy Chain",
                serviceName = "Barcode Inventory Audit Onboarding",
                resourceName = "Boardroom Suite 2",
                staffId = "staff_owner",
                staffName = "Zainab Qureshi",
                branchId = "br_rtl",
                startEpochMs = now + 5L * hourMs,
                durationMinutes = 60L,
                fee = 12000.0,
                status = "SCHEDULED",
                notes = "Batch expiry workflow training"
            ),
            "bk_03" to Booking(
                customerId = "cust_indigo",
                customerName = "Indigo Logistics & Cold Chain",
                serviceName = "Warehouse RFID Gate Commissioning",
                resourceName = "Loading Bay 3",
                staffId = "staff_mgr",
                staffName = "Hamza Tariq",
                branchId = "br_whb",
                startEpochMs = now + 26L * hourMs,
                durationMinutes = 120L,
                fee = 35000.0,
                status = "CONFIRMED",
                notes = "Korangi Hub Gate #3"
            )
        )
        bookings.forEach { (id, bk) ->
            if (id !in existingBookings) {
                batch2.set(userRef.collection("bookings").document(id), bk.toCreateMap(uid))
                batch2Ops++
            }
        }

        // Expenses
        val exp1 = Expense(
            voucherNumber = "EXP-2026-401",
            category = "RENT",
            branchId = "br_hq",
            description = "Gulberg Flagship Office Monthly Lease",
            amount = 95000.0,
            paymentAccount = "BANK",
            recordedByRole = "ACCOUNTANT"
        )
        val exp2 = Expense(
            voucherNumber = "EXP-2026-402",
            category = "UTILITIES",
            branchId = "br_whb",
            description = "Korangi Warehouse Electricity & Fiber WAN",
            amount = 28500.0,
            paymentAccount = "CASH",
            recordedByRole = "BRANCH_MANAGER"
        )
        if ("exp_401" !in existingExpenses) {
            batch2.set(userRef.collection("expenses").document("exp_401"), exp1.toCreateMap(uid))
            batch2Ops++
        }
        if ("exp_402" !in existingExpenses) {
            batch2.set(userRef.collection("expenses").document("exp_402"), exp2.toCreateMap(uid))
            batch2Ops++
        }

        // Payroll Slip
        val slip1 = PayrollSlip(
            slipNumber = "PAY-2026-01",
            staffId = "staff_csh",
            staffName = "Usman Raza",
            staffRole = "CASHIER",
            branchId = "br_rtl",
            periodLabel = "Nov 2026",
            baseSalary = 65000.0,
            salesVolume = 248000.0,
            commissionAmount = 9920.0,
            deductions = 1500.0,
            netPay = 73420.0,
            status = "PAID"
        )
        if ("pay_01" !in existingSlips) {
            batch2.set(userRef.collection("payrollSlips").document("pay_01"), slip1.toCreateMap(uid))
            batch2Ops++
        }

        // Balanced Double-Entry Ledger Entries matching seeded transactions
        val allLedger = buildList {
            addAll(DoubleEntryEngine.buildSaleJournalEntries("inv_1001", inv1, 71200.0, "JE-1001"))
            addAll(DoubleEntryEngine.buildSaleJournalEntries("inv_2001", inv2, 140800.0, "JE-2001"))
            addAll(DoubleEntryEngine.buildSaleJournalEntries("inv_2002", inv3, 37400.0, "JE-2002"))
            addAll(DoubleEntryEngine.buildGrnJournalEntries("po_298", "GRN-2026-088", "Century Paper", "br_hq", 42000.0, "JE-GRN-298"))
            addAll(DoubleEntryEngine.buildExpenseJournalEntries("exp_401", exp1.voucherNumber, exp1.category, exp1.description, exp1.branchId, exp1.amount, exp1.paymentAccount, "JE-EXP-401"))
            addAll(DoubleEntryEngine.buildExpenseJournalEntries("exp_402", exp2.voucherNumber, exp2.category, exp2.description, exp2.branchId, exp2.amount, exp2.paymentAccount, "JE-EXP-402"))
            addAll(DoubleEntryEngine.buildPayrollJournalEntries("pay_01", slip1.slipNumber, slip1.staffName, slip1.branchId, slip1.netPay, "JE-PAY-01"))
        }
        allLedger.forEachIndexed { idx, entry ->
            val docId = "le_seed_$idx"
            if (docId !in existingLedger) {
                batch2.set(userRef.collection("ledgerEntries").document(docId), entry.toCreateMap(uid))
                batch2Ops++
            }
        }

        // Audit Logs
        val audits = listOf(
            "aud_01" to AuditLog(
                action = "WORKSPACE_INITIALIZED",
                entityType = "SYSTEM",
                entityId = uid,
                actorRole = "OWNER",
                actorEmail = actorEmail.ifBlank { "owner@nexuscore.pk" },
                branchId = "br_hq",
                summary = "Initialized NexusCore multi-branch ERP with 3 branches & double-entry ledger",
                deltaAmount = 0.0
            ),
            "aud_02" to AuditLog(
                action = "POS_SALE_COMPLETED",
                entityType = "INVOICE",
                entityId = "inv_1001",
                actorRole = "OWNER",
                actorEmail = actorEmail.ifBlank { "owner@nexuscore.pk" },
                branchId = "br_hq",
                summary = "Completed split POS sale POS-2026-1001 for Walk-In Retail Customer",
                deltaAmount = 121680.0
            ),
            "aud_03" to AuditLog(
                action = "GRN_RECEIVED",
                entityType = "PURCHASE_ORDER",
                entityId = "po_298",
                actorRole = "BRANCH_MANAGER",
                actorEmail = "hamza@nexuscore.pk",
                branchId = "br_hq",
                summary = "Received GRN-2026-088 (10x Thermal Rolls Box 50) & updated WAC",
                deltaAmount = 42000.0
            )
        )
        audits.forEach { (id, log) ->
            if (id !in existingAudits) {
                batch2.set(userRef.collection("auditLogs").document(id), log.toCreateMap(uid))
                batch2Ops++
            }
        }

        if (userExists) {
            val reseedAudit = AuditLog(
                action = "DEMO_DATA_REFRESHED",
                entityType = "SYSTEM",
                entityId = uid,
                actorRole = "OWNER",
                actorEmail = actorEmail.ifBlank { "owner@nexuscore.pk" },
                branchId = "ALL",
                summary = "Verified and restored missing NexusCore demo records",
                deltaAmount = 0.0
            )
            batch2.set(userRef.collection("auditLogs").document(), reseedAudit.toCreateMap(uid))
            batch2Ops++
        }

        if (batch2Ops > 0) {
            batch2.commit().await()
        }
    }
}
