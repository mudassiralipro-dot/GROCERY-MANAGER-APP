package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupSerializer
import com.example.data.CartLine
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.ExpensePaymentMethod
import com.example.data.FormatUtils
import com.example.data.GroceryDefaults
import com.example.data.GroceryRepository
import com.example.data.ParsedBackup
import com.example.data.PaymentMethod
import com.example.data.Product
import com.example.data.Sale
import com.example.data.ShopProfile
import com.example.data.StockMovement
import com.example.data.StockReason
import com.example.data.Supplier
import com.example.data.SupplierTransaction
import com.example.data.SupplierTxType
import com.example.data.UiState
import com.example.data.friendlyErrorMessage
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GroceryViewModel(
    private val repository: GroceryRepository,
    val currentUserId: String,
    userDisplayName: String,
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _cart = MutableStateFlow<List<CartLine>>(emptyList())
    val cart: StateFlow<List<CartLine>> = _cart.asStateFlow()

    private val _lastCompletedSale = MutableStateFlow<Sale?>(null)
    val lastCompletedSale: StateFlow<Sale?> = _lastCompletedSale.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialProfile(userDisplayName)
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val rootError = fsError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(friendlyErrorMessage(rootError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val profileState: StateFlow<UiState<ShopProfile?>> =
        repository.observeProfile(currentUserId).toUiStateFlow("profile")

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeProducts(currentUserId).toUiStateFlow("products")

    val salesState: StateFlow<UiState<List<Sale>>> =
        repository.observeSales(currentUserId).toUiStateFlow("sales")

    val expensesState: StateFlow<UiState<List<Expense>>> =
        repository.observeExpenses(currentUserId).toUiStateFlow("expenses")

    val customersState: StateFlow<UiState<List<Customer>>> =
        repository.observeCustomers(currentUserId).toUiStateFlow("customers")

    val suppliersState: StateFlow<UiState<List<Supplier>>> =
        repository.observeSuppliers(currentUserId).toUiStateFlow("suppliers")

    val supplierTransactionsState: StateFlow<UiState<List<SupplierTransaction>>> =
        repository.observeSupplierTransactions(currentUserId).toUiStateFlow("supplierTransactions")

    val stockMovementsState: StateFlow<UiState<List<StockMovement>>> =
        repository.observeStockMovements(currentUserId).toUiStateFlow("stockMovements")

    val currentProfile: ShopProfile
        get() = (profileState.value as? UiState.Success)?.data ?: ShopProfile(userId = currentUserId)

    val currentProducts: List<Product>
        get() = (productsState.value as? UiState.Success)?.data.orEmpty()

    val currentSales: List<Sale>
        get() = (salesState.value as? UiState.Success)?.data.orEmpty()

    val currentExpenses: List<Expense>
        get() = (expensesState.value as? UiState.Success)?.data.orEmpty()

    val currentCustomers: List<Customer>
        get() = (customersState.value as? UiState.Success)?.data.orEmpty()

    val currentSuppliers: List<Supplier>
        get() = (suppliersState.value as? UiState.Success)?.data.orEmpty()

    val currentSupplierTransactions: List<SupplierTransaction>
        get() = (supplierTransactionsState.value as? UiState.Success)?.data.orEmpty()

    val currentStockMovements: List<StockMovement>
        get() = (stockMovementsState.value as? UiState.Success)?.data.orEmpty()

    // ---- Cart / POS Actions ----

    fun addToCart(product: Product, addQty: Double = 1.0) {
        if (product.quantity <= 0.0) {
            emitMessage("${product.name} is out of stock.")
            return
        }
        val list = _cart.value.toMutableList()
        val idx = list.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            val nextQty = FormatUtils.round2(list[idx].quantity + addQty)
            if (nextQty > product.quantity) {
                emitMessage("Only ${FormatUtils.qty(product.quantity)} ${product.unit} available in stock.")
                return
            }
            list[idx] = list[idx].copy(product = product, quantity = nextQty)
        } else {
            val initialQty = addQty.coerceAtMost(product.quantity)
            list.add(CartLine(product = product, quantity = FormatUtils.round2(initialQty)))
        }
        _cart.value = list
    }

    fun updateCartQuantity(productId: String, newQty: Double) {
        val list = _cart.value.toMutableList()
        val idx = list.indexOfFirst { it.product.id == productId }
        if (idx < 0) return
        if (newQty <= 0.0) {
            list.removeAt(idx)
        } else {
            val available = list[idx].product.quantity
            if (newQty > available) {
                emitMessage("Max available stock is ${FormatUtils.qty(available)} ${list[idx].product.unit}.")
                list[idx] = list[idx].copy(quantity = FormatUtils.round2(available))
            } else {
                list[idx] = list[idx].copy(quantity = FormatUtils.round2(newQty))
            }
        }
        _cart.value = list
    }

    fun removeFromCart(productId: String) {
        _cart.value = _cart.value.filterNot { it.product.id == productId }
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    fun dismissCompletedSale() {
        _lastCompletedSale.value = null
    }

    fun completeSale(
        discountAmount: Double,
        taxRatePercent: Double,
        amountPaid: Double,
        paymentMethod: PaymentMethod,
        customer: Customer?,
        notes: String?,
        onDone: () -> Unit = {},
    ) {
        val lines = _cart.value
        if (lines.isEmpty()) {
            emitMessage("Add items to the bill first.")
            return
        }
        val receiptNo = FormatUtils.generateReceiptNumber(currentSales.size)
        runBusy(
            block = {
                repository.completeSale(
                    cartLines = lines,
                    receiptNumber = receiptNo,
                    discountAmount = discountAmount,
                    taxRatePercent = taxRatePercent,
                    amountPaidInput = amountPaid,
                    paymentMethod = paymentMethod,
                    customer = customer,
                    notes = notes,
                )
            },
            onSuccess = { sale ->
                _cart.value = emptyList()
                _lastCompletedSale.value = sale
                emitMessage("Sale ${sale.receiptNumber} saved.")
                onDone()
            },
        )
    }

    // ---- Product & Inventory Actions ----

    fun saveProduct(
        existingId: String?,
        name: String,
        category: String,
        purchasePrice: Double,
        sellingPrice: Double,
        quantity: Double,
        unit: String,
        lowStockThreshold: Double,
        barcode: String?,
        supplierId: String?,
        supplierName: String?,
        previousQty: Double = 0.0,
        onSuccess: () -> Unit = {},
    ) {
        runBusy(
            block = {
                repository.saveProduct(
                    existingId = existingId,
                    name = name,
                    category = category,
                    purchasePrice = purchasePrice,
                    sellingPrice = sellingPrice,
                    quantity = quantity,
                    unit = unit,
                    lowStockThreshold = lowStockThreshold,
                    barcode = barcode,
                    supplierId = supplierId,
                    supplierName = supplierName,
                    previousQty = previousQty,
                )
            },
            onSuccess = {
                emitMessage(if (existingId.isNullOrBlank()) "Product added." else "Product updated.")
                onSuccess()
            },
        )
    }

    fun adjustStock(
        product: Product,
        newQuantity: Double,
        reason: StockReason,
        reference: String?,
        onSuccess: () -> Unit = {},
    ) {
        runBusy(
            block = { repository.adjustProductStock(product, newQuantity, reason, reference) },
            onSuccess = {
                emitMessage("Stock updated for ${product.name}.")
                onSuccess()
            },
        )
    }

    fun deleteProduct(product: Product) {
        runBusy(
            block = { repository.deleteProduct(product.id) },
            onSuccess = {
                _cart.value = _cart.value.filterNot { it.product.id == product.id }
                emitMessage("Deleted ${product.name}.")
            },
        )
    }

    // ---- Sales Actions ----

    fun deleteSale(sale: Sale) {
        runBusy(
            block = { repository.deleteSale(sale.id) },
            onSuccess = { emitMessage("Sale ${sale.receiptNumber} removed.") },
        )
    }

    // ---- Expense Actions ----

    fun saveExpense(
        existingId: String?,
        title: String,
        category: ExpenseCategory,
        amount: Double,
        paymentMethod: ExpensePaymentMethod,
        supplierId: String?,
        supplierName: String?,
        notes: String?,
        expenseDateEpochMs: Long,
        onSuccess: () -> Unit = {},
    ) {
        runBusy(
            block = {
                repository.saveExpense(
                    existingId = existingId,
                    title = title,
                    category = category,
                    amount = amount,
                    paymentMethod = paymentMethod,
                    supplierId = supplierId,
                    supplierName = supplierName,
                    notes = notes,
                    expenseDateEpochMs = expenseDateEpochMs,
                )
            },
            onSuccess = {
                emitMessage(if (existingId.isNullOrBlank()) "Expense recorded." else "Expense updated.")
                onSuccess()
            },
        )
    }

    fun deleteExpense(expense: Expense) {
        runBusy(
            block = { repository.deleteExpense(expense.id) },
            onSuccess = { emitMessage("Expense deleted.") },
        )
    }

    // ---- Customer Actions ----

    fun saveCustomer(
        existingId: String?,
        name: String,
        phone: String,
        address: String?,
        outstandingBalance: Double,
        notes: String?,
        onSuccess: () -> Unit = {},
    ) {
        runBusy(
            block = {
                repository.saveCustomer(
                    existingId = existingId,
                    name = name,
                    phone = phone,
                    address = address,
                    outstandingBalance = outstandingBalance,
                    notes = notes,
                )
            },
            onSuccess = {
                emitMessage(if (existingId.isNullOrBlank()) "Customer saved." else "Customer updated.")
                onSuccess()
            },
        )
    }

    fun collectCustomerPayment(customer: Customer, amount: Double, onSuccess: () -> Unit = {}) {
        runBusy(
            block = { repository.collectCustomerPayment(customer, amount) },
            onSuccess = {
                emitMessage("Payment recorded for ${customer.name}.")
                onSuccess()
            },
        )
    }

    fun deleteCustomer(customer: Customer) {
        runBusy(
            block = { repository.deleteCustomer(customer.id) },
            onSuccess = { emitMessage("Deleted customer ${customer.name}.") },
        )
    }

    // ---- Supplier Actions ----

    fun saveSupplier(
        existingId: String?,
        name: String,
        contactPerson: String?,
        phone: String,
        address: String?,
        notes: String?,
        onSuccess: () -> Unit = {},
    ) {
        runBusy(
            block = {
                repository.saveSupplier(
                    existingId = existingId,
                    name = name,
                    contactPerson = contactPerson,
                    phone = phone,
                    address = address,
                    notes = notes,
                )
            },
            onSuccess = {
                emitMessage(if (existingId.isNullOrBlank()) "Supplier saved." else "Supplier updated.")
                onSuccess()
            },
        )
    }

    fun recordSupplierTransaction(
        supplier: Supplier,
        txType: SupplierTxType,
        amount: Double,
        description: String?,
        alsoRecordExpense: Boolean,
        expensePaymentMethod: ExpensePaymentMethod,
        onSuccess: () -> Unit = {},
    ) {
        runBusy(
            block = {
                repository.recordSupplierTransaction(
                    supplier = supplier,
                    txType = txType,
                    amount = amount,
                    description = description,
                    alsoRecordExpense = alsoRecordExpense,
                    expensePaymentMethod = expensePaymentMethod,
                )
            },
            onSuccess = {
                val verb = if (txType == SupplierTxType.PURCHASE) "Purchase" else "Payment"
                emitMessage("$verb saved for ${supplier.name}.")
                onSuccess()
            },
        )
    }

    fun deleteSupplier(supplier: Supplier) {
        runBusy(
            block = { repository.deleteSupplier(supplier.id) },
            onSuccess = { emitMessage("Deleted supplier ${supplier.name}.") },
        )
    }

    // ---- Profile & Backup ----

    fun saveShopProfile(
        shopName: String,
        ownerName: String,
        phone: String?,
        address: String?,
        currencySymbol: String,
        defaultLowStockThreshold: Long,
        taxRatePercent: Double,
        receiptFooter: String?,
        onSuccess: () -> Unit = {},
    ) {
        runBusy(
            block = {
                repository.saveShopProfile(
                    shopName = shopName,
                    ownerName = ownerName,
                    phone = phone,
                    address = address,
                    currencySymbol = currencySymbol,
                    defaultLowStockThreshold = defaultLowStockThreshold,
                    taxRatePercent = taxRatePercent,
                    receiptFooter = receiptFooter,
                )
            },
            onSuccess = {
                emitMessage("Shop settings saved.")
                onSuccess()
            },
        )
    }

    fun updateCurrency(currencySymbol: String) {
        val currency = GroceryDefaults.findCurrencyBySymbol(currencySymbol)
        runBusy(
            block = { repository.updateCurrency(currency.symbol) },
            onSuccess = {
                emitMessage("Currency updated to ${currency.code} (${currency.symbol}).")
            },
        )
    }

    fun buildBackupJson(): String = BackupSerializer.exportJson(
        profile = currentProfile,
        products = currentProducts,
        sales = currentSales,
        expenses = currentExpenses,
        customers = currentCustomers,
        suppliers = currentSuppliers,
        supplierTransactions = currentSupplierTransactions,
        stockMovements = currentStockMovements,
    )

    fun onBackupExported() {
        viewModelScope.launch {
            repository.markBackupTimestamp(System.currentTimeMillis())
            emitMessage("Backup file saved successfully.")
        }
    }

    fun restoreBackup(backup: ParsedBackup, onSuccess: () -> Unit = {}) {
        runBusy(
            block = { repository.restoreBackup(backup) },
            onSuccess = { count ->
                emitMessage("Restored $count records to cloud.")
                onSuccess()
            },
        )
    }

    fun notifyMessage(message: String) {
        emitMessage(message)
    }

    private fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    private fun <T> runBusy(
        block: suspend () -> Result<T>,
        onSuccess: (T) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = block()
                result.fold(
                    onSuccess = { onSuccess(it) },
                    onFailure = { err -> emitMessage(friendlyErrorMessage(err)) },
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    companion object {
        private const val TAG = "GroceryVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
