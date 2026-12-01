package com.example.lib.accounting

import com.example.types.Invoice
import com.example.types.LedgerEntry
import kotlin.math.abs
import kotlin.math.roundToInt

data class TrialBalanceRow(
    val accountCode: String,
    val accountName: String,
    val accountType: String,
    val totalDebit: Double,
    val totalCredit: Double,
    val netBalance: Double
)

data class ProfitAndLossSummary(
    val salesRevenue: Double,
    val cogs: Double,
    val grossProfit: Double,
    val operatingExpenses: Double,
    val payrollExpenses: Double,
    val netProfit: Double,
    val grossMarginPercent: Double
)

data class BalanceSheetSummary(
    val cashAndBank: Double,
    val accountsReceivable: Double,
    val inventoryAsset: Double,
    val totalAssets: Double,
    val accountsPayable: Double,
    val taxPayable: Double,
    val totalLiabilities: Double,
    val impliedEquity: Double
)

object DoubleEntryEngine {

    const val ACC_CASH = "1010"
    const val ACC_BANK = "1020"
    const val ACC_AR = "1100"
    const val ACC_INVENTORY = "1200"
    const val ACC_AP = "2010"
    const val ACC_TAX_PAYABLE = "2100"
    const val ACC_EQUITY = "3000"
    const val ACC_REVENUE = "4000"
    const val ACC_COGS = "5000"
    const val ACC_OPEX = "6010"
    const val ACC_PAYROLL_EXP = "6020"

    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    fun buildSaleJournalEntries(
        invoiceId: String,
        invoice: Invoice,
        totalCogs: Double,
        entryPrefix: String
    ): List<LedgerEntry> {
        val entries = mutableListOf<LedgerEntry>()
        var seq = 1
        fun nextNum() = "$entryPrefix-${seq++}"

        // 1. Debits for tender received & Accounts Receivable
        if (invoice.cashAmount > 0.0) {
            entries += LedgerEntry(
                entryNumber = nextNum(),
                referenceId = invoiceId,
                referenceType = if (invoice.invoiceType == "POS") "POS_SALE" else "INVOICE",
                branchId = invoice.branchId,
                accountCode = ACC_CASH,
                accountName = "Cash on Hand",
                accountType = "ASSET",
                debit = round2(invoice.cashAmount),
                credit = 0.0,
                memo = "${invoice.invoiceNumber} cash receipt (${invoice.customerName})"
            )
        }
        val bankTotal = invoice.cardAmount + invoice.bankAmount
        if (bankTotal > 0.0) {
            entries += LedgerEntry(
                entryNumber = nextNum(),
                referenceId = invoiceId,
                referenceType = if (invoice.invoiceType == "POS") "POS_SALE" else "INVOICE",
                branchId = invoice.branchId,
                accountCode = ACC_BANK,
                accountName = "Bank & Card Settlement",
                accountType = "ASSET",
                debit = round2(bankTotal),
                credit = 0.0,
                memo = "${invoice.invoiceNumber} card/bank receipt"
            )
        }
        val unpaidReceivable = (invoice.totalAmount - invoice.paidAmount).coerceAtLeast(0.0)
        if (unpaidReceivable > 0.01) {
            entries += LedgerEntry(
                entryNumber = nextNum(),
                referenceId = invoiceId,
                referenceType = "INVOICE",
                branchId = invoice.branchId,
                accountCode = ACC_AR,
                accountName = "Accounts Receivable",
                accountType = "ASSET",
                debit = round2(unpaidReceivable),
                credit = 0.0,
                memo = "${invoice.invoiceNumber} credit receivable (${invoice.customerName})"
            )
        }

        // 2. Credits for Net Revenue and Tax Payable
        val netRevenue = (invoice.subtotal - invoice.discountAmount).coerceAtLeast(0.0)
        if (netRevenue > 0.0) {
            entries += LedgerEntry(
                entryNumber = nextNum(),
                referenceId = invoiceId,
                referenceType = if (invoice.invoiceType == "POS") "POS_SALE" else "INVOICE",
                branchId = invoice.branchId,
                accountCode = ACC_REVENUE,
                accountName = "Sales Revenue",
                accountType = "REVENUE",
                debit = 0.0,
                credit = round2(netRevenue),
                memo = "${invoice.invoiceNumber} net sales"
            )
        }
        if (invoice.taxAmount > 0.0) {
            entries += LedgerEntry(
                entryNumber = nextNum(),
                referenceId = invoiceId,
                referenceType = if (invoice.invoiceType == "POS") "POS_SALE" else "INVOICE",
                branchId = invoice.branchId,
                accountCode = ACC_TAX_PAYABLE,
                accountName = "FBR/GST Tax Payable",
                accountType = "LIABILITY",
                debit = 0.0,
                credit = round2(invoice.taxAmount),
                memo = "${invoice.invoiceNumber} tax @ ${invoice.taxRate}%"
            )
        }

        // 3. COGS Debit & Inventory Asset Credit
        if (totalCogs > 0.0) {
            val roundedCogs = round2(totalCogs)
            entries += LedgerEntry(
                entryNumber = nextNum(),
                referenceId = invoiceId,
                referenceType = if (invoice.invoiceType == "POS") "POS_SALE" else "INVOICE",
                branchId = invoice.branchId,
                accountCode = ACC_COGS,
                accountName = "Cost of Goods Sold",
                accountType = "EXPENSE",
                debit = roundedCogs,
                credit = 0.0,
                memo = "${invoice.invoiceNumber} COGS recognition"
            )
            entries += LedgerEntry(
                entryNumber = nextNum(),
                referenceId = invoiceId,
                referenceType = if (invoice.invoiceType == "POS") "POS_SALE" else "INVOICE",
                branchId = invoice.branchId,
                accountCode = ACC_INVENTORY,
                accountName = "Inventory Asset",
                accountType = "ASSET",
                debit = 0.0,
                credit = roundedCogs,
                memo = "${invoice.invoiceNumber} inventory reduction"
            )
        }
        return entries
    }

    fun buildInvoicePaymentEntries(
        invoiceId: String,
        invoiceNumber: String,
        branchId: String,
        amount: Double,
        method: String,
        entryPrefix: String
    ): List<LedgerEntry> {
        val rounded = round2(amount)
        val isCash = method == "CASH"
        return listOf(
            LedgerEntry(
                entryNumber = "$entryPrefix-1",
                referenceId = invoiceId,
                referenceType = "PAYMENT",
                branchId = branchId,
                accountCode = if (isCash) ACC_CASH else ACC_BANK,
                accountName = if (isCash) "Cash on Hand" else "Bank & Card Settlement",
                accountType = "ASSET",
                debit = rounded,
                credit = 0.0,
                memo = "$invoiceNumber payment ($method)"
            ),
            LedgerEntry(
                entryNumber = "$entryPrefix-2",
                referenceId = invoiceId,
                referenceType = "PAYMENT",
                branchId = branchId,
                accountCode = ACC_AR,
                accountName = "Accounts Receivable",
                accountType = "ASSET",
                debit = 0.0,
                credit = rounded,
                memo = "$invoiceNumber AR settlement"
            )
        )
    }

    fun buildGrnJournalEntries(
        poId: String,
        grnNumber: String,
        supplierName: String,
        branchId: String,
        totalCost: Double,
        entryPrefix: String
    ): List<LedgerEntry> {
        val rounded = round2(totalCost)
        return listOf(
            LedgerEntry(
                entryNumber = "$entryPrefix-1",
                referenceId = poId,
                referenceType = "GRN",
                branchId = branchId,
                accountCode = ACC_INVENTORY,
                accountName = "Inventory Asset",
                accountType = "ASSET",
                debit = rounded,
                credit = 0.0,
                memo = "$grnNumber stock received ($supplierName)"
            ),
            LedgerEntry(
                entryNumber = "$entryPrefix-2",
                referenceId = poId,
                referenceType = "GRN",
                branchId = branchId,
                accountCode = ACC_AP,
                accountName = "Accounts Payable",
                accountType = "LIABILITY",
                debit = 0.0,
                credit = rounded,
                memo = "$grnNumber payable ($supplierName)"
            )
        )
    }

    fun buildExpenseJournalEntries(
        expenseId: String,
        voucherNumber: String,
        category: String,
        description: String,
        branchId: String,
        amount: Double,
        paymentAccount: String,
        entryPrefix: String
    ): List<LedgerEntry> {
        val rounded = round2(amount)
        val isCash = paymentAccount == "CASH"
        return listOf(
            LedgerEntry(
                entryNumber = "$entryPrefix-1",
                referenceId = expenseId,
                referenceType = "EXPENSE",
                branchId = branchId,
                accountCode = ACC_OPEX,
                accountName = "Operating Expenses",
                accountType = "EXPENSE",
                debit = rounded,
                credit = 0.0,
                memo = "$voucherNumber [$category] $description".take(190)
            ),
            LedgerEntry(
                entryNumber = "$entryPrefix-2",
                referenceId = expenseId,
                referenceType = "EXPENSE",
                branchId = branchId,
                accountCode = if (isCash) ACC_CASH else ACC_BANK,
                accountName = if (isCash) "Cash on Hand" else "Bank & Card Settlement",
                accountType = "ASSET",
                debit = 0.0,
                credit = rounded,
                memo = "$voucherNumber paid via $paymentAccount"
            )
        )
    }

    fun buildPayrollJournalEntries(
        slipId: String,
        slipNumber: String,
        staffName: String,
        branchId: String,
        netPay: Double,
        entryPrefix: String
    ): List<LedgerEntry> {
        val rounded = round2(netPay)
        return listOf(
            LedgerEntry(
                entryNumber = "$entryPrefix-1",
                referenceId = slipId,
                referenceType = "PAYROLL",
                branchId = branchId,
                accountCode = ACC_PAYROLL_EXP,
                accountName = "Payroll & Commissions Expense",
                accountType = "EXPENSE",
                debit = rounded,
                credit = 0.0,
                memo = "$slipNumber salary & commission ($staffName)"
            ),
            LedgerEntry(
                entryNumber = "$entryPrefix-2",
                referenceId = slipId,
                referenceType = "PAYROLL",
                branchId = branchId,
                accountCode = ACC_BANK,
                accountName = "Bank & Card Settlement",
                accountType = "ASSET",
                debit = 0.0,
                credit = rounded,
                memo = "$slipNumber payroll disbursement"
            )
        )
    }

    fun isBalanced(entries: List<LedgerEntry>): Boolean {
        val totalDebit = entries.sumOf { it.debit }
        val totalCredit = entries.sumOf { it.credit }
        return abs(totalDebit - totalCredit) < 0.05
    }

    fun computeTrialBalance(entries: List<LedgerEntry>): List<TrialBalanceRow> {
        return entries
            .groupBy { it.accountCode }
            .map { (code, group) ->
                val first = group.first()
                val debits = group.sumOf { it.debit }
                val credits = group.sumOf { it.credit }
                val net = when (first.accountType) {
                    "ASSET", "EXPENSE" -> debits - credits
                    else -> credits - debits
                }
                TrialBalanceRow(
                    accountCode = code,
                    accountName = first.accountName,
                    accountType = first.accountType,
                    totalDebit = debits,
                    totalCredit = credits,
                    netBalance = net
                )
            }
            .sortedBy { it.accountCode }
    }

    fun computeProfitAndLoss(entries: List<LedgerEntry>): ProfitAndLossSummary {
        val revenue = entries.filter { it.accountCode == ACC_REVENUE }.sumOf { it.credit - it.debit }
        val cogs = entries.filter { it.accountCode == ACC_COGS }.sumOf { it.debit - it.credit }
        val opex = entries.filter { it.accountCode == ACC_OPEX }.sumOf { it.debit - it.credit }
        val payroll = entries.filter { it.accountCode == ACC_PAYROLL_EXP }.sumOf { it.debit - it.credit }
        val grossProfit = revenue - cogs
        val netProfit = grossProfit - opex - payroll
        val margin = if (revenue > 0.0) (grossProfit / revenue) * 100.0 else 0.0
        return ProfitAndLossSummary(
            salesRevenue = revenue,
            cogs = cogs,
            grossProfit = grossProfit,
            operatingExpenses = opex,
            payrollExpenses = payroll,
            netProfit = netProfit,
            grossMarginPercent = margin
        )
    }

    fun computeBalanceSheet(entries: List<LedgerEntry>): BalanceSheetSummary {
        val tb = computeTrialBalance(entries).associateBy { it.accountCode }
        val cashBank = (tb[ACC_CASH]?.netBalance ?: 0.0) + (tb[ACC_BANK]?.netBalance ?: 0.0)
        val ar = tb[ACC_AR]?.netBalance ?: 0.0
        val inventory = tb[ACC_INVENTORY]?.netBalance ?: 0.0
        val totalAssets = cashBank + ar + inventory
        val ap = tb[ACC_AP]?.netBalance ?: 0.0
        val taxPayable = tb[ACC_TAX_PAYABLE]?.netBalance ?: 0.0
        val totalLiabilities = ap + taxPayable
        val equity = totalAssets - totalLiabilities
        return BalanceSheetSummary(
            cashAndBank = cashBank,
            accountsReceivable = ar,
            inventoryAsset = inventory,
            totalAssets = totalAssets,
            accountsPayable = ap,
            taxPayable = taxPayable,
            totalLiabilities = totalLiabilities,
            impliedEquity = equity
        )
    }
}
