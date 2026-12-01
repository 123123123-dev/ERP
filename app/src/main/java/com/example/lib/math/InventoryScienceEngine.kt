package com.example.lib.math

import com.example.types.CurrencyCode
import com.example.types.Product
import com.example.types.StockStatus
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class ProductAnalytics(
    val reorderPoint: Long,
    val eoq: Long,
    val daysRemaining: Double,
    val stockCostValue: Double,
    val retailValue: Double,
    val potentialProfit: Double,
    val marginPercent: Double,
    val forecast30Days: Long,
    val status: StockStatus,
    val expiryRisk: ExpiryRisk
)

enum class ExpiryRisk(val label: String) {
    NONE("No Expiry"),
    FRESH("Fresh"),
    EXPIRING_SOON("Expiring < 30d"),
    EXPIRED("Expired")
}

object InventoryScienceEngine {

    fun analyzeProduct(product: Product, nowMs: Long = System.currentTimeMillis()): ProductAnalytics {
        val rop = computeReorderPoint(product.avgDailySales, product.leadTimeDays, product.safetyStock)
        val eoq = computeEoq(product.avgDailySales, product.costPrice)
        val daysLeft = computeDaysRemaining(product.quantityOnHand, product.avgDailySales)
        val costVal = product.quantityOnHand * product.costPrice
        val retailVal = product.quantityOnHand * product.unitPrice
        val profit = retailVal - costVal
        val marginPct = if (product.unitPrice > 0.0) {
            ((product.unitPrice - product.costPrice) / product.unitPrice) * 100.0
        } else 0.0
        val forecast30 = ceil(product.avgDailySales * 30.0).toLong()
        val status = when {
            product.quantityOnHand <= 0L -> StockStatus.OUT_OF_STOCK
            product.quantityOnHand <= rop -> StockStatus.REORDER_NOW
            else -> StockStatus.OPTIMAL
        }
        val expiryRisk = classifyExpiry(product.expiryEpochMs, nowMs)
        return ProductAnalytics(
            reorderPoint = rop,
            eoq = eoq,
            daysRemaining = daysLeft,
            stockCostValue = costVal,
            retailValue = retailVal,
            potentialProfit = profit,
            marginPercent = marginPct,
            forecast30Days = forecast30,
            status = status,
            expiryRisk = expiryRisk
        )
    }

    fun computeReorderPoint(avgDailySales: Double, leadTimeDays: Long, safetyStock: Long): Long {
        val leadDemand = ceil(avgDailySales * leadTimeDays.coerceAtLeast(0L)).toLong()
        return max(0L, leadDemand + safetyStock.coerceAtLeast(0L))
    }

    fun computeEoq(
        avgDailySales: Double,
        unitCost: Double,
        orderingCost: Double = 1500.0,
        annualHoldingRate: Double = 0.20
    ): Long {
        val annualDemand = avgDailySales * 365.0
        val holdingCost = (unitCost * annualHoldingRate).coerceAtLeast(1.0)
        if (annualDemand <= 0.0) return 0L
        return ceil(sqrt((2.0 * annualDemand * orderingCost) / holdingCost)).toLong().coerceAtLeast(1L)
    }

    fun computeDaysRemaining(quantityOnHand: Long, avgDailySales: Double): Double {
        if (quantityOnHand <= 0L) return 0.0
        if (avgDailySales <= 0.0) return 999.0
        return quantityOnHand / avgDailySales
    }

    fun classifyExpiry(expiryEpochMs: Long, nowMs: Long = System.currentTimeMillis()): ExpiryRisk {
        if (expiryEpochMs <= 0L) return ExpiryRisk.NONE
        val daysUntilExpiry = (expiryEpochMs - nowMs) / 86_400_000.0
        return when {
            daysUntilExpiry <= 0.0 -> ExpiryRisk.EXPIRED
            daysUntilExpiry <= 30.0 -> ExpiryRisk.EXPIRING_SOON
            else -> ExpiryRisk.FRESH
        }
    }

    /**
     * Weighted Average Cost (WAC):
     * newWac = ((existingQty * existingCost) + (receivedQty * receivedUnitCost)) / (existingQty + receivedQty)
     */
    fun computeWeightedAverageCost(
        existingQty: Long,
        existingCost: Double,
        receivedQty: Long,
        receivedUnitCost: Double
    ): Double {
        val totalQty = existingQty.coerceAtLeast(0L) + receivedQty.coerceAtLeast(0L)
        if (totalQty <= 0L) return receivedUnitCost
        val totalVal = (existingQty.coerceAtLeast(0L) * existingCost) + (receivedQty.coerceAtLeast(0L) * receivedUnitCost)
        return ((totalVal / totalQty) * 100.0).roundToInt() / 100.0
    }

    fun formatMoney(amountInBasePkr: Double, currency: CurrencyCode): String {
        val converted = amountInBasePkr * currency.rateFromPkr
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = if (currency == CurrencyCode.PKR) 0 else 2
            maximumFractionDigits = if (currency == CurrencyCode.PKR) 0 else 2
        }
        val sign = if (converted < 0) "-" else ""
        return "$sign${currency.symbol} ${formatter.format(kotlin.math.abs(converted))}"
    }

    fun formatCompactMoney(amountInBasePkr: Double, currency: CurrencyCode): String {
        val converted = amountInBasePkr * currency.rateFromPkr
        val absVal = kotlin.math.abs(converted)
        val sign = if (converted < 0) "-" else ""
        return when {
            absVal >= 1_000_000.0 -> "$sign${currency.symbol} ${String.format(Locale.US, "%.2fM", absVal / 1_000_000.0)}"
            absVal >= 1_000.0 -> "$sign${currency.symbol} ${String.format(Locale.US, "%.1fK", absVal / 1_000.0)}"
            else -> formatMoney(amountInBasePkr, currency)
        }
    }
}
