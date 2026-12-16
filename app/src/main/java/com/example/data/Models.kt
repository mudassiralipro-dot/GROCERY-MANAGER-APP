package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    CARD("Card"),
    UPI("UPI / Wallet"),
    CREDIT("Store Credit");

    companion object {
        fun safeValueOf(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class ExpenseCategory(val label: String) {
    SUPPLIER("Supplier Payment"),
    RENT("Shop Rent"),
    UTILITIES("Utilities"),
    SALARY("Staff Salary"),
    TRANSPORT("Transport"),
    MAINTENANCE("Maintenance"),
    OTHER("Other");

    companion object {
        fun safeValueOf(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class ExpensePaymentMethod(val label: String) {
    CASH("Cash"),
    CARD("Card"),
    UPI("UPI / Wallet"),
    BANK("Bank Transfer");

    companion object {
        fun safeValueOf(raw: String?): ExpensePaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class SupplierTxType(val label: String) {
    PURCHASE("Purchase"),
    PAYMENT("Payment");

    companion object {
        fun safeValueOf(raw: String?): SupplierTxType =
            entries.firstOrNull { it.name == raw } ?: PURCHASE
    }
}

enum class StockReason(val label: String) {
    INITIAL("Initial Stock"),
    RESTOCK("Restock"),
    SALE("POS Sale"),
    ADJUSTMENT("Adjustment"),
    RETURN("Return");

    companion object {
        fun safeValueOf(raw: String?): StockReason =
            entries.firstOrNull { it.name == raw } ?: ADJUSTMENT
    }
}

enum class DateFilter(val label: String) {
    DAILY("Today"),
    WEEKLY("7 Days"),
    MONTHLY("This Month"),
    ALL("All Time"),
}

data class AppCurrency(
    val code: String,
    val symbol: String,
    val name: String,
)

object GroceryDefaults {
    const val DEFAULT_CURRENCY_SYMBOL = "Rs."

    val productCategories = listOf(
        "Grains & Rice",
        "Dairy & Eggs",
        "Fruits & Veg",
        "Beverages",
        "Snacks",
        "Oils & Spices",
        "Bakery",
        "Personal Care",
        "Household",
        "Other",
    )

    val productUnits = listOf("pcs", "kg", "g", "L", "ml", "pack", "box", "dozen", "bottle")

    val currencies = listOf(
        AppCurrency("PKR", "Rs.", "Pakistani Rupee"),
        AppCurrency("USD", "$", "US Dollar"),
        AppCurrency("SAR", "SAR", "Saudi Riyal"),
        AppCurrency("AED", "AED", "UAE Dirham"),
        AppCurrency("GBP", "£", "British Pound"),
        AppCurrency("EUR", "€", "Euro"),
        AppCurrency("INR", "₹", "Indian Rupee"),
        AppCurrency("CAD", "C$", "Canadian Dollar"),
        AppCurrency("AUD", "A$", "Australian Dollar"),
        AppCurrency("QAR", "QAR", "Qatari Riyal"),
        AppCurrency("KWD", "KWD", "Kuwaiti Dinar"),
        AppCurrency("OMR", "OMR", "Omani Rial"),
        AppCurrency("BHD", "BHD", "Bahraini Dinar"),
        AppCurrency("JOD", "JOD", "Jordanian Dinar"),
        AppCurrency("IQD", "IQD", "Iraqi Dinar"),
        AppCurrency("EGP", "EGP", "Egyptian Pound"),
        AppCurrency("MAD", "MAD", "Moroccan Dirham"),
        AppCurrency("TRY", "₺", "Turkish Lira"),
        AppCurrency("JPY", "¥", "Japanese Yen"),
        AppCurrency("CNY", "CN¥", "Chinese Yuan"),
        AppCurrency("CHF", "CHF", "Swiss Franc"),
        AppCurrency("MYR", "RM", "Malaysian Ringgit"),
        AppCurrency("SGD", "S$", "Singapore Dollar"),
        AppCurrency("NZD", "NZ$", "New Zealand Dollar"),
        AppCurrency("HKD", "HK$", "Hong Kong Dollar"),
        AppCurrency("KRW", "₩", "South Korean Won"),
        AppCurrency("THB", "฿", "Thai Baht"),
        AppCurrency("IDR", "Rp", "Indonesian Rupiah"),
        AppCurrency("PHP", "₱", "Philippine Peso"),
        AppCurrency("VND", "₫", "Vietnamese Dong"),
        AppCurrency("BDT", "৳", "Bangladeshi Taka"),
        AppCurrency("LKR", "LKR", "Sri Lankan Rupee"),
        AppCurrency("NPR", "NPR", "Nepalese Rupee"),
        AppCurrency("AFN", "AFN", "Afghan Afghani"),
        AppCurrency("NGN", "₦", "Nigerian Naira"),
        AppCurrency("ZAR", "R", "South African Rand"),
        AppCurrency("KES", "KES", "Kenyan Shilling"),
        AppCurrency("BRL", "R$", "Brazilian Real"),
        AppCurrency("MXN", "MX$", "Mexican Peso"),
        AppCurrency("RUB", "₽", "Russian Ruble"),
        AppCurrency("PLN", "zł", "Polish Zloty"),
        AppCurrency("SEK", "kr", "Swedish Krona"),
        AppCurrency("NOK", "NOK", "Norwegian Krone"),
        AppCurrency("DKK", "DKK", "Danish Krone"),
    )

    val currencySymbols: List<String> = currencies.map { it.symbol }

    fun findCurrencyBySymbol(symbol: String): AppCurrency {
        val clean = symbol.trim()
        if (clean.isEmpty() || clean.equals("Rs", ignoreCase = true) || clean.equals("PKR", ignoreCase = true)) {
            return currencies.first()
        }
        return currencies.firstOrNull { it.symbol == clean }
            ?: currencies.firstOrNull {
                it.symbol.equals(clean, ignoreCase = true) || it.code.equals(clean, ignoreCase = true)
            }
            ?: AppCurrency(code = clean.uppercase(), symbol = clean.take(6), name = clean)
    }
}

@Keep
@IgnoreExtraProperties
data class ShopProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shopName: String = "My Grocery Shop",
    val ownerName: String = "",
    val phone: String? = null,
    val address: String? = null,
    val currencySymbol: String = GroceryDefaults.DEFAULT_CURRENCY_SYMBOL,
    val defaultLowStockThreshold: Long = 5L,
    val taxRatePercent: Double = 0.0,
    val receiptFooter: String? = "Thank you for shopping with us!",
    val lastBackupAt: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "Other",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val quantity: Double = 0.0,
    val unit: String = "pcs",
    val lowStockThreshold: Double = 5.0,
    val barcode: String? = null,
    val supplierId: String? = null,
    val supplierName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val profitPerUnit: Double get() = sellingPrice - purchasePrice
    val stockValue: Double get() = quantity * purchasePrice
    val retailValue: Double get() = quantity * sellingPrice
    val outOfStock: Boolean get() = quantity <= 0.0
    val lowStock: Boolean get() = quantity > 0.0 && quantity <= lowStockThreshold
}

@Keep
@IgnoreExtraProperties
data class SaleItem(
    val productId: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val quantity: Double = 0.0,
    val unitPrice: Double = 0.0,
    val costPrice: Double = 0.0,
    val lineTotal: Double = 0.0,
    val lineProfit: Double = 0.0,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "unit" to unit,
        "quantity" to quantity,
        "unitPrice" to unitPrice,
        "costPrice" to costPrice,
        "lineTotal" to lineTotal,
        "lineProfit" to lineProfit,
    )
}

@Keep
@IgnoreExtraProperties
data class Sale(
    @DocumentId val id: String = "",
    val userId: String = "",
    val receiptNumber: String = "",
    val items: List<SaleItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val totalCost: Double = 0.0,
    val totalProfit: Double = 0.0,
    val amountPaid: Double = 0.0,
    val balanceDue: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val customerId: String? = null,
    val customerName: String? = null,
    val customerPhone: String? = null,
    val notes: String? = null,
    val saleDateEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val paymentMethodEnum: PaymentMethod get() = PaymentMethod.safeValueOf(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = ExpenseCategory.OTHER.name,
    val amount: Double = 0.0,
    val paymentMethod: String = ExpensePaymentMethod.CASH.name,
    val supplierId: String? = null,
    val supplierName: String? = null,
    val notes: String? = null,
    val expenseDateEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: ExpenseCategory get() = ExpenseCategory.safeValueOf(category)
    val paymentMethodEnum: ExpensePaymentMethod get() = ExpensePaymentMethod.safeValueOf(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String? = null,
    val totalPurchases: Double = 0.0,
    val purchaseCount: Long = 0L,
    val outstandingBalance: Double = 0.0,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val contactPerson: String? = null,
    val phone: String = "",
    val address: String? = null,
    val totalPurchased: Double = 0.0,
    val totalPaid: Double = 0.0,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val balanceDue: Double get() = (totalPurchased - totalPaid).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class SupplierTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val txType: String = SupplierTxType.PURCHASE.name,
    val amount: Double = 0.0,
    val description: String? = null,
    val txDateEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val txTypeEnum: SupplierTxType get() = SupplierTxType.safeValueOf(txType)
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val changeQty: Double = 0.0,
    val previousQty: Double = 0.0,
    val newQty: Double = 0.0,
    val reason: String = StockReason.ADJUSTMENT.name,
    val reference: String? = null,
    val movementDateEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val reasonEnum: StockReason get() = StockReason.safeValueOf(reason)
}

data class CartLine(
    val product: Product,
    val quantity: Double,
) {
    val lineTotal: Double get() = product.sellingPrice * quantity
    val lineCost: Double get() = product.purchasePrice * quantity
    val lineProfit: Double get() = lineTotal - lineCost
}

data class BackupSummary(
    val exportedAtEpochMs: Long,
    val shopName: String,
    val productCount: Int,
    val saleCount: Int,
    val expenseCount: Int,
    val customerCount: Int,
    val supplierCount: Int,
    val supplierTxCount: Int,
    val stockMovementCount: Int,
)

data class ParsedBackup(
    val summary: BackupSummary,
    val profile: ShopProfile?,
    val products: List<Product>,
    val sales: List<Sale>,
    val expenses: List<Expense>,
    val customers: List<Customer>,
    val suppliers: List<Supplier>,
    val supplierTransactions: List<SupplierTransaction>,
    val stockMovements: List<StockMovement>,
)
