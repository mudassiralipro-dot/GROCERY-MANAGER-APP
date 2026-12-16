package com.example.data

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
import kotlin.math.abs

class GroceryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.guardFirestore(uid: String, path: String): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, OperationType.LIST, path)
            }
            throw error
        }

    // ---- Real-time Observation Streams ----

    fun observeProfile(userId: String): Flow<ShopProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(ShopProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .guardFirestore(userId, path)
        )
    }

    fun observeProducts(userId: String): Flow<List<Product>> = flow {
        val path = "users/$userId/products"
        emitAll(
            userDoc(userId).collection("products").snapshots()
                .map { snap ->
                    snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .guardFirestore(userId, path)
        )
    }

    fun observeSales(userId: String): Flow<List<Sale>> = flow {
        val path = "users/$userId/sales"
        emitAll(
            userDoc(userId).collection("sales").snapshots()
                .map { snap ->
                    snap.toObjects(Sale::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.saleDateEpochMs }
                }
                .guardFirestore(userId, path)
        )
    }

    fun observeExpenses(userId: String): Flow<List<Expense>> = flow {
        val path = "users/$userId/expenses"
        emitAll(
            userDoc(userId).collection("expenses").snapshots()
                .map { snap ->
                    snap.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.expenseDateEpochMs }
                }
                .guardFirestore(userId, path)
        )
    }

    fun observeCustomers(userId: String): Flow<List<Customer>> = flow {
        val path = "users/$userId/customers"
        emitAll(
            userDoc(userId).collection("customers").snapshots()
                .map { snap ->
                    snap.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .guardFirestore(userId, path)
        )
    }

    fun observeSuppliers(userId: String): Flow<List<Supplier>> = flow {
        val path = "users/$userId/suppliers"
        emitAll(
            userDoc(userId).collection("suppliers").snapshots()
                .map { snap ->
                    snap.toObjects(Supplier::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .guardFirestore(userId, path)
        )
    }

    fun observeSupplierTransactions(userId: String): Flow<List<SupplierTransaction>> = flow {
        val path = "users/$userId/supplierTransactions"
        emitAll(
            userDoc(userId).collection("supplierTransactions").snapshots()
                .map { snap ->
                    snap.toObjects(SupplierTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.txDateEpochMs }
                }
                .guardFirestore(userId, path)
        )
    }

    fun observeStockMovements(userId: String): Flow<List<StockMovement>> = flow {
        val path = "users/$userId/stockMovements"
        emitAll(
            userDoc(userId).collection("stockMovements").snapshots()
                .map { snap ->
                    snap.toObjects(StockMovement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.movementDateEpochMs }
                        .take(200)
                }
                .guardFirestore(userId, path)
        )
    }

    // ---- Shop Profile ----

    suspend fun saveShopProfile(
        shopName: String,
        ownerName: String,
        phone: String?,
        address: String?,
        currencySymbol: String,
        defaultLowStockThreshold: Long,
        taxRatePercent: Double,
        receiptFooter: String?,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val cleanName = shopName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Shop name is required." }
            val cleanCurrency = currencySymbol.trim().ifBlank { GroceryDefaults.DEFAULT_CURRENCY_SYMBOL }.take(6)
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "shopName" to cleanName,
                    "ownerName" to ownerName.trim().take(80),
                    "phone" to phone?.trim()?.takeIf { it.isNotEmpty() }?.take(30),
                    "address" to address?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
                    "currencySymbol" to cleanCurrency,
                    "defaultLowStockThreshold" to defaultLowStockThreshold.coerceIn(0L, 10000L),
                    "taxRatePercent" to FormatUtils.round2(taxRatePercent.coerceIn(0.0, 50.0)),
                    "receiptFooter" to receiptFooter?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "shopName" to cleanName,
                    "ownerName" to ownerName.trim().take(80),
                    "currencySymbol" to cleanCurrency,
                    "defaultLowStockThreshold" to defaultLowStockThreshold.coerceIn(0L, 10000L),
                    "taxRatePercent" to FormatUtils.round2(taxRatePercent.coerceIn(0.0, 50.0)),
                    "phone" to (phone?.trim()?.take(30) ?: ""),
                    "address" to (address?.trim()?.take(200) ?: ""),
                    "receiptFooter" to (receiptFooter?.trim()?.take(200) ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureInitialProfile(displayName: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "shopName" to "My Grocery Shop",
                    "ownerName" to displayName.trim().take(80),
                    "currencySymbol" to GroceryDefaults.DEFAULT_CURRENCY_SYMBOL,
                    "defaultLowStockThreshold" to 5L,
                    "taxRatePercent" to 0.0,
                    "receiptFooter" to "Thank you for shopping with us!",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCurrency(currencySymbol: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val cleanCurrency = currencySymbol.trim().ifBlank { GroceryDefaults.DEFAULT_CURRENCY_SYMBOL }.take(6)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "currencySymbol" to cleanCurrency,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "shopName" to "My Grocery Shop",
                    "ownerName" to (auth.currentUser?.displayName?.trim()?.take(80) ?: ""),
                    "currencySymbol" to cleanCurrency,
                    "defaultLowStockThreshold" to 5L,
                    "taxRatePercent" to 0.0,
                    "receiptFooter" to "Thank you for shopping with us!",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markBackupTimestamp(epochMs: Long): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "lastBackupAt" to epochMs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Products & Inventory ----

    suspend fun saveProduct(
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
    ): Result<Unit> {
        var path = "users/products"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Product name is required." }
            val cleanCategory = category.trim().ifBlank { "Other" }.take(60)
            val cleanUnit = unit.trim().ifBlank { "pcs" }.take(20)
            require(purchasePrice >= 0.0) { "Purchase price cannot be negative." }
            require(sellingPrice >= 0.0) { "Selling price cannot be negative." }
            require(quantity >= 0.0) { "Quantity cannot be negative." }

            val col = userDoc(uid).collection("products")
            val batch = db.batch()
            val nowMs = System.currentTimeMillis()

            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "category" to cleanCategory,
                    "purchasePrice" to FormatUtils.round2(purchasePrice),
                    "sellingPrice" to FormatUtils.round2(sellingPrice),
                    "quantity" to FormatUtils.round2(quantity),
                    "unit" to cleanUnit,
                    "lowStockThreshold" to FormatUtils.round2(lowStockThreshold.coerceAtLeast(0.0)),
                    "barcode" to barcode?.trim()?.takeIf { it.isNotEmpty() }?.take(64),
                    "supplierId" to supplierId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
                    "supplierName" to supplierName?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                batch.set(docRef, payload)

                if (quantity > 0.0) {
                    val movRef = userDoc(uid).collection("stockMovements").document()
                    batch.set(
                        movRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to docRef.id,
                            "productName" to cleanName,
                            "changeQty" to FormatUtils.round2(quantity),
                            "previousQty" to 0.0,
                            "newQty" to FormatUtils.round2(quantity),
                            "reason" to StockReason.INITIAL.name,
                            "reference" to "Added to catalog",
                            "movementDateEpochMs" to nowMs,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            } else {
                val docRef = col.document(existingId)
                path = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "category" to cleanCategory,
                    "purchasePrice" to FormatUtils.round2(purchasePrice),
                    "sellingPrice" to FormatUtils.round2(sellingPrice),
                    "quantity" to FormatUtils.round2(quantity),
                    "unit" to cleanUnit,
                    "lowStockThreshold" to FormatUtils.round2(lowStockThreshold.coerceAtLeast(0.0)),
                    "barcode" to (barcode?.trim()?.take(64) ?: ""),
                    "supplierId" to (supplierId?.trim()?.take(128) ?: ""),
                    "supplierName" to (supplierName?.trim()?.take(100) ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.update(docRef, updates)

                val diff = FormatUtils.round2(quantity - previousQty)
                if (abs(diff) > 0.001) {
                    val movRef = userDoc(uid).collection("stockMovements").document()
                    batch.set(
                        movRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to existingId,
                            "productName" to cleanName,
                            "changeQty" to diff,
                            "previousQty" to FormatUtils.round2(previousQty.coerceAtLeast(0.0)),
                            "newQty" to FormatUtils.round2(quantity),
                            "reason" to if (diff > 0) StockReason.RESTOCK.name else StockReason.ADJUSTMENT.name,
                            "reference" to "Manual edit",
                            "movementDateEpochMs" to nowMs,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustProductStock(
        product: Product,
        newQuantity: Double,
        reason: StockReason,
        reference: String?,
    ): Result<Unit> {
        var path = "users/products/${product.id}"
        return try {
            val uid = requireUserId()
            require(product.id.isNotBlank()) { "Product ID is missing." }
            val clampedNew = FormatUtils.round2(newQuantity.coerceAtLeast(0.0))
            val prev = FormatUtils.round2(product.quantity.coerceAtLeast(0.0))
            val delta = FormatUtils.round2(clampedNew - prev)
            require(abs(delta) > 0.0001) { "Enter a quantity different from current stock." }

            val batch = db.batch()
            val prodRef = userDoc(uid).collection("products").document(product.id)
            path = prodRef.path
            batch.update(
                prodRef,
                mapOf(
                    "quantity" to clampedNew,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val movRef = userDoc(uid).collection("stockMovements").document()
            val movMap = mapOf(
                "userId" to uid,
                "productId" to product.id,
                "productName" to product.name.take(100),
                "changeQty" to delta,
                "previousQty" to prev,
                "newQty" to clampedNew,
                "reason" to reason.name,
                "reference" to reference?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                "movementDateEpochMs" to System.currentTimeMillis(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            batch.set(movRef, movMap)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        var path = "users/products/$productId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("products").document(productId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- POS Sales (Atomic Batch: Sale + Stock Deduction + Stock Movements + Customer Update) ----

    suspend fun completeSale(
        cartLines: List<CartLine>,
        receiptNumber: String,
        discountAmount: Double,
        taxRatePercent: Double,
        amountPaidInput: Double,
        paymentMethod: PaymentMethod,
        customer: Customer?,
        notes: String?,
    ): Result<Sale> {
        var path = "users/sales"
        return try {
            val uid = requireUserId()
            require(cartLines.isNotEmpty()) { "Cart is empty." }
            require(cartLines.size <= 100) { "Maximum 100 items per receipt." }
            if (paymentMethod == PaymentMethod.CREDIT && customer == null) {
                throw IllegalArgumentException("Please select a customer for Store Credit sales.")
            }

            val subtotal = FormatUtils.round2(cartLines.sumOf { it.lineTotal })
            val clampedDiscount = FormatUtils.round2(discountAmount.coerceIn(0.0, subtotal))
            val afterDiscount = (subtotal - clampedDiscount).coerceAtLeast(0.0)
            val taxAmount = FormatUtils.round2(afterDiscount * (taxRatePercent.coerceIn(0.0, 50.0) / 100.0))
            val totalAmount = FormatUtils.round2(afterDiscount + taxAmount)
            val totalCost = FormatUtils.round2(cartLines.sumOf { it.lineCost })
            val totalProfit = FormatUtils.round2((afterDiscount - totalCost))
            val amountPaid = FormatUtils.round2(amountPaidInput.coerceAtLeast(0.0))
            val balanceDue = FormatUtils.round2((totalAmount - amountPaid).coerceAtLeast(0.0))

            if (balanceDue > 0.01 && customer == null) {
                throw IllegalArgumentException("Select a customer to track an unpaid balance.")
            }

            val saleItems = cartLines.map { line ->
                SaleItem(
                    productId = line.product.id,
                    productName = line.product.name.take(100),
                    unit = line.product.unit.take(20),
                    quantity = FormatUtils.round2(line.quantity),
                    unitPrice = FormatUtils.round2(line.product.sellingPrice),
                    costPrice = FormatUtils.round2(line.product.purchasePrice),
                    lineTotal = FormatUtils.round2(line.lineTotal),
                    lineProfit = FormatUtils.round2(line.lineProfit),
                )
            }

            val nowMs = System.currentTimeMillis()
            val saleRef = userDoc(uid).collection("sales").document()
            path = saleRef.path
            val batch = db.batch()

            val salePayload = mapOf(
                "userId" to uid,
                "receiptNumber" to receiptNumber.trim().take(40),
                "items" to saleItems.map { it.toMap() },
                "subtotal" to subtotal,
                "discountAmount" to clampedDiscount,
                "taxAmount" to taxAmount,
                "totalAmount" to totalAmount,
                "totalCost" to totalCost,
                "totalProfit" to totalProfit,
                "amountPaid" to amountPaid,
                "balanceDue" to balanceDue,
                "paymentMethod" to paymentMethod.name,
                "customerId" to customer?.id?.takeIf { it.isNotBlank() },
                "customerName" to customer?.name?.takeIf { it.isNotBlank() }?.take(100),
                "customerPhone" to customer?.phone?.takeIf { it.isNotBlank() }?.take(30),
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                "saleDateEpochMs" to nowMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            batch.set(saleRef, salePayload)

            cartLines.forEach { line ->
                val prodRef = userDoc(uid).collection("products").document(line.product.id)
                val prevQty = FormatUtils.round2(line.product.quantity.coerceAtLeast(0.0))
                val newQty = FormatUtils.round2((prevQty - line.quantity).coerceAtLeast(0.0))
                val actualDelta = FormatUtils.round2(newQty - prevQty)
                batch.update(
                    prodRef,
                    mapOf(
                        "quantity" to newQty,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (abs(actualDelta) > 0.0001) {
                    val movRef = userDoc(uid).collection("stockMovements").document()
                    batch.set(
                        movRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to line.product.id,
                            "productName" to line.product.name.take(100),
                            "changeQty" to actualDelta,
                            "previousQty" to prevQty,
                            "newQty" to newQty,
                            "reason" to StockReason.SALE.name,
                            "reference" to receiptNumber.take(100),
                            "movementDateEpochMs" to nowMs,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            if (customer != null && customer.id.isNotBlank()) {
                val custRef = userDoc(uid).collection("customers").document(customer.id)
                batch.update(
                    custRef,
                    mapOf(
                        "totalPurchases" to FormatUtils.round2(customer.totalPurchases + totalAmount),
                        "purchaseCount" to customer.purchaseCount + 1L,
                        "outstandingBalance" to FormatUtils.round2(customer.outstandingBalance + balanceDue),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            batch.commit().await()

            val createdSale = Sale(
                id = saleRef.id,
                userId = uid,
                receiptNumber = receiptNumber,
                items = saleItems,
                subtotal = subtotal,
                discountAmount = clampedDiscount,
                taxAmount = taxAmount,
                totalAmount = totalAmount,
                totalCost = totalCost,
                totalProfit = totalProfit,
                amountPaid = amountPaid,
                balanceDue = balanceDue,
                paymentMethod = paymentMethod.name,
                customerId = customer?.id,
                customerName = customer?.name,
                customerPhone = customer?.phone,
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                saleDateEpochMs = nowMs,
            )
            Result.success(createdSale)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSale(saleId: String): Result<Unit> {
        var path = "users/sales/$saleId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("sales").document(saleId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Expenses ----

    suspend fun saveExpense(
        existingId: String?,
        title: String,
        category: ExpenseCategory,
        amount: Double,
        paymentMethod: ExpensePaymentMethod,
        supplierId: String?,
        supplierName: String?,
        notes: String?,
        expenseDateEpochMs: Long,
    ): Result<Unit> {
        var path = "users/expenses"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Expense title is required." }
            require(amount > 0.0) { "Expense amount must be greater than zero." }
            val col = userDoc(uid).collection("expenses")
            if (existingId.isNullOrBlank()) {
                val ref = col.document()
                path = ref.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "category" to category.name,
                    "amount" to FormatUtils.round2(amount),
                    "paymentMethod" to paymentMethod.name,
                    "supplierId" to supplierId?.takeIf { it.isNotBlank() }?.take(128),
                    "supplierName" to supplierName?.takeIf { it.isNotBlank() }?.take(100),
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                    "expenseDateEpochMs" to expenseDateEpochMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val ref = col.document(existingId)
                path = ref.path
                val updates = mapOf(
                    "title" to cleanTitle,
                    "category" to category.name,
                    "amount" to FormatUtils.round2(amount),
                    "paymentMethod" to paymentMethod.name,
                    "supplierId" to (supplierId?.take(128) ?: ""),
                    "supplierName" to (supplierName?.take(100) ?: ""),
                    "notes" to (notes?.trim()?.take(300) ?: ""),
                    "expenseDateEpochMs" to expenseDateEpochMs,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        var path = "users/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("expenses").document(expenseId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Customers ----

    suspend fun saveCustomer(
        existingId: String?,
        name: String,
        phone: String,
        address: String?,
        outstandingBalance: Double,
        notes: String?,
    ): Result<Unit> {
        var path = "users/customers"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Customer name is required." }
            val cleanPhone = phone.trim().take(30)
            val cleanBalance = FormatUtils.round2(outstandingBalance.coerceAtLeast(0.0))
            val col = userDoc(uid).collection("customers")
            if (existingId.isNullOrBlank()) {
                val ref = col.document()
                path = ref.path
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "address" to address?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
                    "totalPurchases" to 0.0,
                    "purchaseCount" to 0L,
                    "outstandingBalance" to cleanBalance,
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val ref = col.document(existingId)
                path = ref.path
                ref.update(
                    mapOf(
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "address" to (address?.trim()?.take(200) ?: ""),
                        "outstandingBalance" to cleanBalance,
                        "notes" to (notes?.trim()?.take(300) ?: ""),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun collectCustomerPayment(customer: Customer, amount: Double): Result<Unit> {
        var path = "users/customers/${customer.id}"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "Payment amount must be greater than zero." }
            val newBalance = FormatUtils.round2((customer.outstandingBalance - amount).coerceAtLeast(0.0))
            val ref = userDoc(uid).collection("customers").document(customer.id)
            path = ref.path
            ref.update(
                mapOf(
                    "outstandingBalance" to newBalance,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(customerId: String): Result<Unit> {
        var path = "users/customers/$customerId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("customers").document(customerId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Suppliers ----

    suspend fun saveSupplier(
        existingId: String?,
        name: String,
        contactPerson: String?,
        phone: String,
        address: String?,
        notes: String?,
    ): Result<Unit> {
        var path = "users/suppliers"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Supplier name is required." }
            val col = userDoc(uid).collection("suppliers")
            if (existingId.isNullOrBlank()) {
                val ref = col.document()
                path = ref.path
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "contactPerson" to contactPerson?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                    "phone" to phone.trim().take(30),
                    "address" to address?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
                    "totalPurchased" to 0.0,
                    "totalPaid" to 0.0,
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val ref = col.document(existingId)
                path = ref.path
                ref.update(
                    mapOf(
                        "name" to cleanName,
                        "contactPerson" to (contactPerson?.trim()?.take(100) ?: ""),
                        "phone" to phone.trim().take(30),
                        "address" to (address?.trim()?.take(200) ?: ""),
                        "notes" to (notes?.trim()?.take(300) ?: ""),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordSupplierTransaction(
        supplier: Supplier,
        txType: SupplierTxType,
        amount: Double,
        description: String?,
        alsoRecordExpense: Boolean,
        expensePaymentMethod: ExpensePaymentMethod,
    ): Result<Unit> {
        var path = "users/supplierTransactions"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "Amount must be greater than zero." }
            val cleanAmount = FormatUtils.round2(amount)
            val nowMs = System.currentTimeMillis()
            val batch = db.batch()

            val txRef = userDoc(uid).collection("supplierTransactions").document()
            path = txRef.path
            val txPayload = mapOf(
                "userId" to uid,
                "supplierId" to supplier.id,
                "supplierName" to supplier.name.take(100),
                "txType" to txType.name,
                "amount" to cleanAmount,
                "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
                "txDateEpochMs" to nowMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            batch.set(txRef, txPayload)

            val supRef = userDoc(uid).collection("suppliers").document(supplier.id)
            if (txType == SupplierTxType.PURCHASE) {
                batch.update(
                    supRef,
                    mapOf(
                        "totalPurchased" to FormatUtils.round2(supplier.totalPurchased + cleanAmount),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.update(
                    supRef,
                    mapOf(
                        "totalPaid" to FormatUtils.round2(supplier.totalPaid + cleanAmount),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (alsoRecordExpense) {
                    val expRef = userDoc(uid).collection("expenses").document()
                    val expPayload = mapOf(
                        "userId" to uid,
                        "title" to "Paid ${supplier.name}".take(120),
                        "category" to ExpenseCategory.SUPPLIER.name,
                        "amount" to cleanAmount,
                        "paymentMethod" to expensePaymentMethod.name,
                        "supplierId" to supplier.id,
                        "supplierName" to supplier.name.take(100),
                        "notes" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                        "expenseDateEpochMs" to nowMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    batch.set(expRef, expPayload)
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSupplier(supplierId: String): Result<Unit> {
        var path = "users/suppliers/$supplierId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("suppliers").document(supplierId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Restore Full JSON Backup (Chunked Safe Batches) ----

    suspend fun restoreBackup(backup: ParsedBackup): Result<Int> {
        var path = "users/backup"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            var opsInBatch = 0
            var restoredCount = 0
            var batch = db.batch()

            suspend fun flushIfNeeded(force: Boolean = false) {
                if (opsInBatch >= 350 || (force && opsInBatch > 0)) {
                    batch.commit().await()
                    batch = db.batch()
                    opsInBatch = 0
                }
            }

            // Profile
            backup.profile?.let { p ->
                val ref = userDoc(uid)
                val snap = ref.get().await()
                if (!snap.exists()) {
                    val payload = mapOf(
                        "userId" to uid,
                        "shopName" to p.shopName.take(100),
                        "ownerName" to p.ownerName.take(80),
                        "phone" to p.phone?.take(30),
                        "address" to p.address?.take(200),
                        "currencySymbol" to p.currencySymbol.take(6),
                        "defaultLowStockThreshold" to p.defaultLowStockThreshold.coerceIn(0L, 10000L),
                        "taxRatePercent" to p.taxRatePercent.coerceIn(0.0, 50.0),
                        "receiptFooter" to p.receiptFooter?.take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    batch.set(ref, payload)
                } else {
                    batch.update(
                        ref,
                        mapOf(
                            "shopName" to p.shopName.take(100),
                            "ownerName" to p.ownerName.take(80),
                            "phone" to (p.phone?.take(30) ?: ""),
                            "address" to (p.address?.take(200) ?: ""),
                            "currencySymbol" to p.currencySymbol.take(6),
                            "defaultLowStockThreshold" to p.defaultLowStockThreshold.coerceIn(0L, 10000L),
                            "taxRatePercent" to p.taxRatePercent.coerceIn(0.0, 50.0),
                            "receiptFooter" to (p.receiptFooter?.take(200) ?: ""),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                opsInBatch++
                restoredCount++
                flushIfNeeded()
            }

            suspend fun existingIds(collectionName: String): Set<String> =
                userDoc(uid).collection(collectionName).get().await().documents.map { it.id }.toSet()

            val existingProdIds = existingIds("products")
            backup.products.forEach { p ->
                val col = userDoc(uid).collection("products")
                val ref = if (p.id.isNotBlank()) col.document(p.id) else col.document()
                if (existingProdIds.contains(ref.id)) {
                    batch.update(
                        ref,
                        mapOf(
                            "name" to p.name.take(100),
                            "category" to p.category.take(60),
                            "purchasePrice" to p.purchasePrice.coerceAtLeast(0.0),
                            "sellingPrice" to p.sellingPrice.coerceAtLeast(0.0),
                            "quantity" to p.quantity.coerceAtLeast(0.0),
                            "unit" to p.unit.take(20),
                            "lowStockThreshold" to p.lowStockThreshold.coerceAtLeast(0.0),
                            "barcode" to (p.barcode?.take(64) ?: ""),
                            "supplierId" to (p.supplierId?.take(128) ?: ""),
                            "supplierName" to (p.supplierName?.take(100) ?: ""),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    val payload = mapOf(
                        "userId" to uid,
                        "name" to p.name.take(100),
                        "category" to p.category.take(60),
                        "purchasePrice" to p.purchasePrice.coerceAtLeast(0.0),
                        "sellingPrice" to p.sellingPrice.coerceAtLeast(0.0),
                        "quantity" to p.quantity.coerceAtLeast(0.0),
                        "unit" to p.unit.take(20),
                        "lowStockThreshold" to p.lowStockThreshold.coerceAtLeast(0.0),
                        "barcode" to p.barcode?.takeIf { it.isNotBlank() }?.take(64),
                        "supplierId" to p.supplierId?.takeIf { it.isNotBlank() }?.take(128),
                        "supplierName" to p.supplierName?.takeIf { it.isNotBlank() }?.take(100),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    batch.set(ref, payload)
                }
                opsInBatch++
                restoredCount++
                flushIfNeeded()
            }

            val existingCustIds = existingIds("customers")
            backup.customers.forEach { c ->
                val col = userDoc(uid).collection("customers")
                val ref = if (c.id.isNotBlank()) col.document(c.id) else col.document()
                if (existingCustIds.contains(ref.id)) {
                    batch.update(
                        ref,
                        mapOf(
                            "name" to c.name.take(100),
                            "phone" to c.phone.take(30),
                            "address" to (c.address?.take(200) ?: ""),
                            "totalPurchases" to c.totalPurchases.coerceAtLeast(0.0),
                            "purchaseCount" to c.purchaseCount.coerceAtLeast(0L),
                            "outstandingBalance" to c.outstandingBalance.coerceAtLeast(0.0),
                            "notes" to (c.notes?.take(300) ?: ""),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    val payload = mapOf(
                        "userId" to uid,
                        "name" to c.name.take(100),
                        "phone" to c.phone.take(30),
                        "address" to c.address?.takeIf { it.isNotBlank() }?.take(200),
                        "totalPurchases" to c.totalPurchases.coerceAtLeast(0.0),
                        "purchaseCount" to c.purchaseCount.coerceAtLeast(0L),
                        "outstandingBalance" to c.outstandingBalance.coerceAtLeast(0.0),
                        "notes" to c.notes?.takeIf { it.isNotBlank() }?.take(300),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    batch.set(ref, payload)
                }
                opsInBatch++
                restoredCount++
                flushIfNeeded()
            }

            val existingSupIds = existingIds("suppliers")
            backup.suppliers.forEach { sp ->
                val col = userDoc(uid).collection("suppliers")
                val ref = if (sp.id.isNotBlank()) col.document(sp.id) else col.document()
                if (existingSupIds.contains(ref.id)) {
                    batch.update(
                        ref,
                        mapOf(
                            "name" to sp.name.take(100),
                            "contactPerson" to (sp.contactPerson?.take(100) ?: ""),
                            "phone" to sp.phone.take(30),
                            "address" to (sp.address?.take(200) ?: ""),
                            "totalPurchased" to sp.totalPurchased.coerceAtLeast(0.0),
                            "totalPaid" to sp.totalPaid.coerceAtLeast(0.0),
                            "notes" to (sp.notes?.take(300) ?: ""),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    val payload = mapOf(
                        "userId" to uid,
                        "name" to sp.name.take(100),
                        "contactPerson" to sp.contactPerson?.takeIf { it.isNotBlank() }?.take(100),
                        "phone" to sp.phone.take(30),
                        "address" to sp.address?.takeIf { it.isNotBlank() }?.take(200),
                        "totalPurchased" to sp.totalPurchased.coerceAtLeast(0.0),
                        "totalPaid" to sp.totalPaid.coerceAtLeast(0.0),
                        "notes" to sp.notes?.takeIf { it.isNotBlank() }?.take(300),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    batch.set(ref, payload)
                }
                opsInBatch++
                restoredCount++
                flushIfNeeded()
            }

            val existingSaleIds = existingIds("sales")
            backup.sales.forEach { s ->
                val col = userDoc(uid).collection("sales")
                val ref = if (s.id.isNotBlank()) col.document(s.id) else col.document()
                if (!existingSaleIds.contains(ref.id)) {
                    val payload = mapOf(
                        "userId" to uid,
                        "receiptNumber" to s.receiptNumber.take(40),
                        "items" to s.items.take(100).map { it.toMap() },
                        "subtotal" to s.subtotal.coerceAtLeast(0.0),
                        "discountAmount" to s.discountAmount.coerceAtLeast(0.0),
                        "taxAmount" to s.taxAmount.coerceAtLeast(0.0),
                        "totalAmount" to s.totalAmount.coerceAtLeast(0.0),
                        "totalCost" to s.totalCost.coerceAtLeast(0.0),
                        "totalProfit" to s.totalProfit,
                        "amountPaid" to s.amountPaid.coerceAtLeast(0.0),
                        "balanceDue" to s.balanceDue.coerceAtLeast(0.0),
                        "paymentMethod" to s.paymentMethod,
                        "customerId" to s.customerId?.takeIf { it.isNotBlank() },
                        "customerName" to s.customerName?.takeIf { it.isNotBlank() }?.take(100),
                        "customerPhone" to s.customerPhone?.takeIf { it.isNotBlank() }?.take(30),
                        "notes" to s.notes?.takeIf { it.isNotBlank() }?.take(300),
                        "saleDateEpochMs" to s.saleDateEpochMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    batch.set(ref, payload)
                    opsInBatch++
                    restoredCount++
                    flushIfNeeded()
                }
            }

            val existingExpIds = existingIds("expenses")
            backup.expenses.forEach { e ->
                val col = userDoc(uid).collection("expenses")
                val ref = if (e.id.isNotBlank()) col.document(e.id) else col.document()
                if (!existingExpIds.contains(ref.id)) {
                    val payload = mapOf(
                        "userId" to uid,
                        "title" to e.title.take(120),
                        "category" to e.category,
                        "amount" to e.amount.coerceAtLeast(0.01),
                        "paymentMethod" to e.paymentMethod,
                        "supplierId" to e.supplierId?.takeIf { it.isNotBlank() },
                        "supplierName" to e.supplierName?.takeIf { it.isNotBlank() }?.take(100),
                        "notes" to e.notes?.takeIf { it.isNotBlank() }?.take(300),
                        "expenseDateEpochMs" to e.expenseDateEpochMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    batch.set(ref, payload)
                    opsInBatch++
                    restoredCount++
                    flushIfNeeded()
                }
            }

            val existingTxIds = existingIds("supplierTransactions")
            backup.supplierTransactions.forEach { tx ->
                val col = userDoc(uid).collection("supplierTransactions")
                val ref = if (tx.id.isNotBlank()) col.document(tx.id) else col.document()
                if (!existingTxIds.contains(ref.id)) {
                    val payload = mapOf(
                        "userId" to uid,
                        "supplierId" to tx.supplierId.take(128),
                        "supplierName" to tx.supplierName.take(100),
                        "txType" to tx.txType,
                        "amount" to tx.amount.coerceAtLeast(0.01),
                        "description" to tx.description?.takeIf { it.isNotBlank() }?.take(200),
                        "txDateEpochMs" to tx.txDateEpochMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    batch.set(ref, payload)
                    opsInBatch++
                    restoredCount++
                    flushIfNeeded()
                }
            }

            val existingMovIds = existingIds("stockMovements")
            backup.stockMovements.forEach { m ->
                val col = userDoc(uid).collection("stockMovements")
                val ref = if (m.id.isNotBlank()) col.document(m.id) else col.document()
                if (!existingMovIds.contains(ref.id) && m.changeQty != 0.0) {
                    val payload = mapOf(
                        "userId" to uid,
                        "productId" to m.productId.take(128),
                        "productName" to m.productName.take(100),
                        "changeQty" to m.changeQty,
                        "previousQty" to m.previousQty.coerceAtLeast(0.0),
                        "newQty" to m.newQty.coerceAtLeast(0.0),
                        "reason" to m.reason,
                        "reference" to m.reference?.takeIf { it.isNotBlank() }?.take(100),
                        "movementDateEpochMs" to m.movementDateEpochMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    batch.set(ref, payload)
                    opsInBatch++
                    restoredCount++
                    flushIfNeeded()
                }
            }

            flushIfNeeded(force = true)
            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
