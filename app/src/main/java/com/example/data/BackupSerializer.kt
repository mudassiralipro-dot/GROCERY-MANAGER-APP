package com.example.data

import org.json.JSONArray
import org.json.JSONObject

object BackupSerializer {
    fun exportJson(
        profile: ShopProfile,
        products: List<Product>,
        sales: List<Sale>,
        expenses: List<Expense>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        supplierTransactions: List<SupplierTransaction>,
        stockMovements: List<StockMovement>,
    ): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAtEpochMs", System.currentTimeMillis())

        root.put("profile", JSONObject().apply {
            put("shopName", profile.shopName)
            put("ownerName", profile.ownerName)
            put("phone", profile.phone ?: "")
            put("address", profile.address ?: "")
            put("currencySymbol", profile.currencySymbol)
            put("defaultLowStockThreshold", profile.defaultLowStockThreshold)
            put("taxRatePercent", profile.taxRatePercent)
            put("receiptFooter", profile.receiptFooter ?: "")
        })

        root.put("products", JSONArray().apply {
            products.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("category", p.category)
                    put("purchasePrice", p.purchasePrice)
                    put("sellingPrice", p.sellingPrice)
                    put("quantity", p.quantity)
                    put("unit", p.unit)
                    put("lowStockThreshold", p.lowStockThreshold)
                    put("barcode", p.barcode ?: "")
                    put("supplierId", p.supplierId ?: "")
                    put("supplierName", p.supplierName ?: "")
                })
            }
        })

        root.put("sales", JSONArray().apply {
            sales.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("receiptNumber", s.receiptNumber)
                    put("items", JSONArray().apply {
                        s.items.forEach { item ->
                            put(JSONObject().apply {
                                put("productId", item.productId)
                                put("productName", item.productName)
                                put("unit", item.unit)
                                put("quantity", item.quantity)
                                put("unitPrice", item.unitPrice)
                                put("costPrice", item.costPrice)
                                put("lineTotal", item.lineTotal)
                                put("lineProfit", item.lineProfit)
                            })
                        }
                    })
                    put("subtotal", s.subtotal)
                    put("discountAmount", s.discountAmount)
                    put("taxAmount", s.taxAmount)
                    put("totalAmount", s.totalAmount)
                    put("totalCost", s.totalCost)
                    put("totalProfit", s.totalProfit)
                    put("amountPaid", s.amountPaid)
                    put("balanceDue", s.balanceDue)
                    put("paymentMethod", s.paymentMethod)
                    put("customerId", s.customerId ?: "")
                    put("customerName", s.customerName ?: "")
                    put("customerPhone", s.customerPhone ?: "")
                    put("notes", s.notes ?: "")
                    put("saleDateEpochMs", s.saleDateEpochMs)
                })
            }
        })

        root.put("expenses", JSONArray().apply {
            expenses.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("category", e.category)
                    put("amount", e.amount)
                    put("paymentMethod", e.paymentMethod)
                    put("supplierId", e.supplierId ?: "")
                    put("supplierName", e.supplierName ?: "")
                    put("notes", e.notes ?: "")
                    put("expenseDateEpochMs", e.expenseDateEpochMs)
                })
            }
        })

        root.put("customers", JSONArray().apply {
            customers.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("phone", c.phone)
                    put("address", c.address ?: "")
                    put("totalPurchases", c.totalPurchases)
                    put("purchaseCount", c.purchaseCount)
                    put("outstandingBalance", c.outstandingBalance)
                    put("notes", c.notes ?: "")
                })
            }
        })

        root.put("suppliers", JSONArray().apply {
            suppliers.forEach { sp ->
                put(JSONObject().apply {
                    put("id", sp.id)
                    put("name", sp.name)
                    put("contactPerson", sp.contactPerson ?: "")
                    put("phone", sp.phone)
                    put("address", sp.address ?: "")
                    put("totalPurchased", sp.totalPurchased)
                    put("totalPaid", sp.totalPaid)
                    put("notes", sp.notes ?: "")
                })
            }
        })

        root.put("supplierTransactions", JSONArray().apply {
            supplierTransactions.forEach { tx ->
                put(JSONObject().apply {
                    put("id", tx.id)
                    put("supplierId", tx.supplierId)
                    put("supplierName", tx.supplierName)
                    put("txType", tx.txType)
                    put("amount", tx.amount)
                    put("description", tx.description ?: "")
                    put("txDateEpochMs", tx.txDateEpochMs)
                })
            }
        })

        root.put("stockMovements", JSONArray().apply {
            stockMovements.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("productId", m.productId)
                    put("productName", m.productName)
                    put("changeQty", m.changeQty)
                    put("previousQty", m.previousQty)
                    put("newQty", m.newQty)
                    put("reason", m.reason)
                    put("reference", m.reference ?: "")
                    put("movementDateEpochMs", m.movementDateEpochMs)
                })
            }
        })

        return root.toString(2)
    }

    fun parseJson(jsonText: String): Result<ParsedBackup> = runCatching {
        val root = JSONObject(jsonText)
        val exportedAt = root.optLong("exportedAtEpochMs", 0L)
        val profileObj = root.optJSONObject("profile")
        val profile = profileObj?.let { o ->
            ShopProfile(
                shopName = o.optString("shopName", "My Grocery Shop").ifBlank { "My Grocery Shop" },
                ownerName = o.optString("ownerName", ""),
                phone = o.optString("phone", "").ifBlank { null },
                address = o.optString("address", "").ifBlank { null },
                currencySymbol = o.optString("currencySymbol", GroceryDefaults.DEFAULT_CURRENCY_SYMBOL)
                    .ifBlank { GroceryDefaults.DEFAULT_CURRENCY_SYMBOL },
                defaultLowStockThreshold = o.optLong("defaultLowStockThreshold", 5L).coerceAtLeast(0L),
                taxRatePercent = o.optDouble("taxRatePercent", 0.0).coerceIn(0.0, 50.0),
                receiptFooter = o.optString("receiptFooter", "").ifBlank { null },
            )
        }

        val products = mutableListOf<Product>()
        root.optJSONArray("products")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val name = o.optString("name", "").trim()
                if (name.isEmpty()) continue
                products.add(
                    Product(
                        id = sanitizeId(o.optString("id", "")),
                        name = name.take(100),
                        category = o.optString("category", "Other").ifBlank { "Other" }.take(60),
                        purchasePrice = o.optDouble("purchasePrice", 0.0).coerceAtLeast(0.0),
                        sellingPrice = o.optDouble("sellingPrice", 0.0).coerceAtLeast(0.0),
                        quantity = o.optDouble("quantity", 0.0).coerceAtLeast(0.0),
                        unit = o.optString("unit", "pcs").ifBlank { "pcs" }.take(20),
                        lowStockThreshold = o.optDouble("lowStockThreshold", 5.0).coerceAtLeast(0.0),
                        barcode = o.optString("barcode", "").ifBlank { null }?.take(64),
                        supplierId = o.optString("supplierId", "").ifBlank { null }?.take(128),
                        supplierName = o.optString("supplierName", "").ifBlank { null }?.take(100),
                    )
                )
            }
        }

        val sales = mutableListOf<Sale>()
        root.optJSONArray("sales")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val items = mutableListOf<SaleItem>()
                val itemsArr = o.optJSONArray("items") ?: JSONArray()
                for (j in 0 until itemsArr.length().coerceAtMost(100)) {
                    val io = itemsArr.getJSONObject(j)
                    items.add(
                        SaleItem(
                            productId = io.optString("productId", ""),
                            productName = io.optString("productName", "Item"),
                            unit = io.optString("unit", "pcs"),
                            quantity = io.optDouble("quantity", 1.0).coerceAtLeast(0.0),
                            unitPrice = io.optDouble("unitPrice", 0.0).coerceAtLeast(0.0),
                            costPrice = io.optDouble("costPrice", 0.0).coerceAtLeast(0.0),
                            lineTotal = io.optDouble("lineTotal", 0.0).coerceAtLeast(0.0),
                            lineProfit = io.optDouble("lineProfit", 0.0),
                        )
                    )
                }
                if (items.isEmpty()) continue
                sales.add(
                    Sale(
                        id = sanitizeId(o.optString("id", "")),
                        receiptNumber = o.optString("receiptNumber", "INV-${i + 1}").ifBlank { "INV-${i + 1}" }.take(40),
                        items = items,
                        subtotal = o.optDouble("subtotal", 0.0).coerceAtLeast(0.0),
                        discountAmount = o.optDouble("discountAmount", 0.0).coerceAtLeast(0.0),
                        taxAmount = o.optDouble("taxAmount", 0.0).coerceAtLeast(0.0),
                        totalAmount = o.optDouble("totalAmount", 0.0).coerceAtLeast(0.0),
                        totalCost = o.optDouble("totalCost", 0.0).coerceAtLeast(0.0),
                        totalProfit = o.optDouble("totalProfit", 0.0),
                        amountPaid = o.optDouble("amountPaid", 0.0).coerceAtLeast(0.0),
                        balanceDue = o.optDouble("balanceDue", 0.0).coerceAtLeast(0.0),
                        paymentMethod = PaymentMethod.safeValueOf(o.optString("paymentMethod")).name,
                        customerId = o.optString("customerId", "").ifBlank { null }?.take(128),
                        customerName = o.optString("customerName", "").ifBlank { null }?.take(100),
                        customerPhone = o.optString("customerPhone", "").ifBlank { null }?.take(30),
                        notes = o.optString("notes", "").ifBlank { null }?.take(300),
                        saleDateEpochMs = o.optLong("saleDateEpochMs", System.currentTimeMillis()).coerceAtLeast(0L),
                    )
                )
            }
        }

        val expenses = mutableListOf<Expense>()
        root.optJSONArray("expenses")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val amount = o.optDouble("amount", 0.0)
                if (amount <= 0.0) continue
                expenses.add(
                    Expense(
                        id = sanitizeId(o.optString("id", "")),
                        title = o.optString("title", "Expense").ifBlank { "Expense" }.take(120),
                        category = ExpenseCategory.safeValueOf(o.optString("category")).name,
                        amount = amount,
                        paymentMethod = ExpensePaymentMethod.safeValueOf(o.optString("paymentMethod")).name,
                        supplierId = o.optString("supplierId", "").ifBlank { null }?.take(128),
                        supplierName = o.optString("supplierName", "").ifBlank { null }?.take(100),
                        notes = o.optString("notes", "").ifBlank { null }?.take(300),
                        expenseDateEpochMs = o.optLong("expenseDateEpochMs", System.currentTimeMillis()).coerceAtLeast(0L),
                    )
                )
            }
        }

        val customers = mutableListOf<Customer>()
        root.optJSONArray("customers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val name = o.optString("name", "").trim()
                if (name.isEmpty()) continue
                customers.add(
                    Customer(
                        id = sanitizeId(o.optString("id", "")),
                        name = name.take(100),
                        phone = o.optString("phone", "").take(30),
                        address = o.optString("address", "").ifBlank { null }?.take(200),
                        totalPurchases = o.optDouble("totalPurchases", 0.0).coerceAtLeast(0.0),
                        purchaseCount = o.optLong("purchaseCount", 0L).coerceAtLeast(0L),
                        outstandingBalance = o.optDouble("outstandingBalance", 0.0).coerceAtLeast(0.0),
                        notes = o.optString("notes", "").ifBlank { null }?.take(300),
                    )
                )
            }
        }

        val suppliers = mutableListOf<Supplier>()
        root.optJSONArray("suppliers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val name = o.optString("name", "").trim()
                if (name.isEmpty()) continue
                suppliers.add(
                    Supplier(
                        id = sanitizeId(o.optString("id", "")),
                        name = name.take(100),
                        contactPerson = o.optString("contactPerson", "").ifBlank { null }?.take(100),
                        phone = o.optString("phone", "").take(30),
                        address = o.optString("address", "").ifBlank { null }?.take(200),
                        totalPurchased = o.optDouble("totalPurchased", 0.0).coerceAtLeast(0.0),
                        totalPaid = o.optDouble("totalPaid", 0.0).coerceAtLeast(0.0),
                        notes = o.optString("notes", "").ifBlank { null }?.take(300),
                    )
                )
            }
        }

        val supplierTransactions = mutableListOf<SupplierTransaction>()
        root.optJSONArray("supplierTransactions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val amount = o.optDouble("amount", 0.0)
                if (amount <= 0.0) continue
                val sid = o.optString("supplierId", "").trim()
                if (sid.isEmpty()) continue
                supplierTransactions.add(
                    SupplierTransaction(
                        id = sanitizeId(o.optString("id", "")),
                        supplierId = sid.take(128),
                        supplierName = o.optString("supplierName", "Supplier").ifBlank { "Supplier" }.take(100),
                        txType = SupplierTxType.safeValueOf(o.optString("txType")).name,
                        amount = amount,
                        description = o.optString("description", "").ifBlank { null }?.take(200),
                        txDateEpochMs = o.optLong("txDateEpochMs", System.currentTimeMillis()).coerceAtLeast(0L),
                    )
                )
            }
        }

        val stockMovements = mutableListOf<StockMovement>()
        root.optJSONArray("stockMovements")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val change = o.optDouble("changeQty", 0.0)
                if (change == 0.0) continue
                val pid = o.optString("productId", "").trim()
                if (pid.isEmpty()) continue
                stockMovements.add(
                    StockMovement(
                        id = sanitizeId(o.optString("id", "")),
                        productId = pid.take(128),
                        productName = o.optString("productName", "Product").ifBlank { "Product" }.take(100),
                        changeQty = change,
                        previousQty = o.optDouble("previousQty", 0.0).coerceAtLeast(0.0),
                        newQty = o.optDouble("newQty", 0.0).coerceAtLeast(0.0),
                        reason = StockReason.safeValueOf(o.optString("reason")).name,
                        reference = o.optString("reference", "").ifBlank { null }?.take(100),
                        movementDateEpochMs = o.optLong("movementDateEpochMs", System.currentTimeMillis()).coerceAtLeast(0L),
                    )
                )
            }
        }

        val summary = BackupSummary(
            exportedAtEpochMs = exportedAt,
            shopName = profile?.shopName ?: "Grocery Manager Backup",
            productCount = products.size,
            saleCount = sales.size,
            expenseCount = expenses.size,
            customerCount = customers.size,
            supplierCount = suppliers.size,
            supplierTxCount = supplierTransactions.size,
            stockMovementCount = stockMovements.size,
        )

        ParsedBackup(
            summary = summary,
            profile = profile,
            products = products,
            sales = sales,
            expenses = expenses,
            customers = customers,
            suppliers = suppliers,
            supplierTransactions = supplierTransactions,
            stockMovements = stockMovements,
        )
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(120)
}
