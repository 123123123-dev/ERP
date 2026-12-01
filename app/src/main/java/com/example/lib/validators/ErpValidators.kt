package com.example.lib.validators

import com.example.types.Booking
import com.example.types.Customer
import com.example.types.LedgerEntry
import com.example.types.Product
import kotlin.math.abs

object ErpValidators {

    fun validateStockAdjustment(product: Product, deltaQty: Long): Result<Long> {
        val nextQty = product.quantityOnHand + deltaQty
        return if (nextQty < 0L) {
            Result.failure(
                IllegalArgumentException(
                    "Stock cannot go negative for ${product.sku} (Current: ${product.quantityOnHand}, Change: $deltaQty)"
                )
            )
        } else {
            Result.success(nextQty)
        }
    }

    fun validateSaleQuantities(cartItems: Map<String, Long>, productsById: Map<String, Product>): Result<Unit> {
        if (cartItems.isEmpty()) {
            return Result.failure(IllegalArgumentException("Cart cannot be empty."))
        }
        for ((productId, qty) in cartItems) {
            if (qty <= 0L) {
                return Result.failure(IllegalArgumentException("Quantity must be greater than zero."))
            }
            val product = productsById[productId]
                ?: return Result.failure(IllegalArgumentException("Product not found: $productId"))
            if (product.quantityOnHand < qty) {
                return Result.failure(
                    IllegalArgumentException(
                        "Insufficient stock for ${product.name} (Available: ${product.quantityOnHand}, Requested: $qty)"
                    )
                )
            }
        }
        return Result.success(Unit)
    }

    fun validateBalancedJournal(entries: List<LedgerEntry>): Result<Unit> {
        if (entries.isEmpty()) {
            return Result.failure(IllegalArgumentException("Journal cannot be empty."))
        }
        val debits = entries.sumOf { it.debit }
        val credits = entries.sumOf { it.credit }
        return if (abs(debits - credits) >= 0.05) {
            Result.failure(
                IllegalArgumentException("Unbalanced journal entry: Debits=$debits vs Credits=$credits")
            )
        } else {
            Result.success(Unit)
        }
    }

    fun validateCustomerCreditLimit(customer: Customer, addedCredit: Double): Result<Unit> {
        if (addedCredit <= 0.0) return Result.success(Unit)
        val projected = customer.outstandingBalance + addedCredit
        return if (customer.creditLimit > 0.0 && projected > customer.creditLimit) {
            Result.failure(
                IllegalArgumentException(
                    "Credit limit exceeded for ${customer.name} (Limit: ${customer.creditLimit.toLong()}, Projected: ${projected.toLong()})"
                )
            )
        } else {
            Result.success(Unit)
        }
    }

    fun findBookingConflict(
        existingBookings: List<Booking>,
        branchId: String,
        staffId: String,
        resourceName: String,
        startEpochMs: Long,
        durationMinutes: Long,
        excludeBookingId: String? = null
    ): Booking? {
        val endEpochMs = startEpochMs + durationMinutes * 60_000L
        return existingBookings.firstOrNull { existing ->
            if (existing.id == excludeBookingId) return@firstOrNull false
            if (existing.status == "CANCELLED") return@firstOrNull false
            if (existing.branchId != branchId) return@firstOrNull false
            val existingEnd = existing.startEpochMs + existing.durationMinutes * 60_000L
            val overlaps = startEpochMs < existingEnd && endEpochMs > existing.startEpochMs
            val sameStaffOrResource = existing.staffId == staffId ||
                existing.resourceName.equals(resourceName, ignoreCase = true)
            overlaps && sameStaffOrResource
        }
    }
}
