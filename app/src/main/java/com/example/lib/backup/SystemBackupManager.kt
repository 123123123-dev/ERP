package com.example.lib.backup

import com.example.types.Branch
import com.example.types.Customer
import com.example.types.LedgerEntry
import com.example.types.Product
import com.example.types.Supplier
import com.example.types.WorkspaceSettings
import org.json.JSONArray
import org.json.JSONObject

data class ParsedBackupPayload(
    val companyName: String,
    val tagline: String,
    val currency: String,
    val defaultTaxRate: Double,
    val productsCount: Int,
    val settingsUpdate: Map<String, Any>
)

object SystemBackupManager {

    fun exportWorkspaceJson(
        settings: WorkspaceSettings,
        branches: List<Branch>,
        products: List<Product>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        ledgerEntries: List<LedgerEntry>
    ): String {
        val root = JSONObject().apply {
            put("version", "1.0")
            put("exportedAtEpochMs", System.currentTimeMillis())
            put("settings", JSONObject().apply {
                put("companyName", settings.companyName)
                put("tagline", settings.tagline)
                put("currency", settings.currency)
                put("defaultTaxRate", settings.defaultTaxRate)
                put("activeBranchId", settings.activeBranchId)
            })
            put("branches", JSONArray().apply {
                branches.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("name", b.name)
                        put("code", b.code)
                        put("city", b.city)
                    })
                }
            })
            put("products", JSONArray().apply {
                products.forEach { p ->
                    put(JSONObject().apply {
                        put("sku", p.sku)
                        put("barcode", p.barcode)
                        put("name", p.name)
                        put("category", p.category)
                        put("branchId", p.branchId)
                        put("quantityOnHand", p.quantityOnHand)
                        put("costPrice", p.costPrice)
                        put("unitPrice", p.unitPrice)
                    })
                }
            })
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.name)
                        put("segment", c.segment)
                        put("outstandingBalance", c.outstandingBalance)
                        put("loyaltyPoints", c.loyaltyPoints)
                    })
                }
            })
            put("suppliers", JSONArray().apply {
                suppliers.forEach { s ->
                    put(JSONObject().apply {
                        put("name", s.name)
                        put("category", s.category)
                        put("balancePayable", s.balancePayable)
                    })
                }
            })
            put("ledgerEntryCount", ledgerEntries.size)
        }
        return root.toString(2)
    }

    fun parseSettingsFromBackupJson(rawJson: String): Result<ParsedBackupPayload> {
        return try {
            val root = JSONObject(rawJson)
            val s = root.getJSONObject("settings")
            val companyName = s.optString("companyName", "NexusCore Enterprise").take(100)
            val tagline = s.optString("tagline", "Precision Multi-Branch Operations").take(160)
            val currency = s.optString("currency", "PKR").let {
                if (it in listOf("PKR", "USD", "AED", "GBP", "EUR")) it else "PKR"
            }
            val taxRate = s.optDouble("defaultTaxRate", 17.0).coerceIn(0.0, 50.0)
            val productsCount = root.optJSONArray("products")?.length() ?: 0
            Result.success(
                ParsedBackupPayload(
                    companyName = companyName,
                    tagline = tagline,
                    currency = currency,
                    defaultTaxRate = taxRate,
                    productsCount = productsCount,
                    settingsUpdate = mapOf(
                        "companyName" to companyName,
                        "tagline" to tagline,
                        "currency" to currency,
                        "defaultTaxRate" to taxRate
                    )
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid NexusCore backup JSON: ${e.message}"))
        }
    }

    fun exportLedgerCsv(entries: List<LedgerEntry>): String {
        val sb = StringBuilder("EntryNumber,RefType,AccountCode,AccountName,AccountType,Debit,Credit,Memo\n")
        entries.forEach { e ->
            val safeMemo = e.memo.replace("\"", "\"\"")
            sb.append("${e.entryNumber},${e.referenceType},${e.accountCode},\"${e.accountName}\",${e.accountType},${e.debit},${e.credit},\"$safeMemo\"\n")
        }
        return sb.toString()
    }
}
