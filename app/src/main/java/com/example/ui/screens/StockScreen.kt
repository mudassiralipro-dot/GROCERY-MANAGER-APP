package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.FormatUtils
import com.example.data.GroceryDefaults
import com.example.data.Product
import com.example.data.ShopProfile
import com.example.data.StockMovement
import com.example.data.StockReason
import com.example.data.Supplier
import com.example.data.UiState
import com.example.ui.components.ChipFilterRow
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LedgerCard
import com.example.ui.components.SearchBarField
import com.example.ui.components.SegmentedTabBar
import com.example.ui.components.StockStatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.semanticColors

@Composable
fun StockScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    openAddProductSignal: Int,
    onConsumeAddProductSignal: () -> Unit,
    profile: ShopProfile,
    productsState: UiState<List<Product>>,
    suppliersState: UiState<List<Supplier>>,
    stockMovementsState: UiState<List<StockMovement>>,
    isBusy: Boolean,
    onSaveProduct: (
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
        previousQty: Double,
        onSuccess: () -> Unit,
    ) -> Unit,
    onAdjustStock: (Product, Double, StockReason, String?, () -> Unit) -> Unit,
    onDeleteProduct: (Product) -> Unit,
) {
    val sym = profile.currencySymbol
    val semantic = MaterialTheme.semanticColors
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val suppliers = (suppliersState as? UiState.Success)?.data.orEmpty()
    val movements = (stockMovementsState as? UiState.Success)?.data.orEmpty()

    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    var alertFilter by remember { mutableStateOf("All Alerts") }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var adjustTarget by remember { mutableStateOf<Product?>(null) }
    var deleteTarget by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(openAddProductSignal) {
        if (openAddProductSignal > 0) {
            editingProduct = null
            showProductDialog = true
            onConsumeAddProductSignal()
        }
    }

    val categories = remember(products) {
        listOf("All") + products.map { it.category }.distinct().sorted()
    }

    val filteredProducts = remember(products, searchQuery, categoryFilter) {
        val q = searchQuery.trim().lowercase()
        products.filter { p ->
            val catOk = categoryFilter == "All" || p.category == categoryFilter
            val qOk = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.category.lowercase().contains(q) ||
                (p.barcode?.lowercase()?.contains(q) == true)
            catOk && qOk
        }
    }

    val outOfStock = remember(products) { products.filter { it.outOfStock } }
    val lowStock = remember(products) { products.filter { it.lowStock } }
    val alertList = remember(products, alertFilter) {
        when (alertFilter) {
            "Out of Stock" -> products.filter { it.outOfStock }
            "Low Stock" -> products.filter { it.lowStock }
            "History" -> emptyList()
            else -> products.filter { it.outOfStock || it.lowStock }.sortedBy { it.quantity }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SegmentedTabBar(
            tabs = listOf("Products", "Inventory Alerts"),
            selectedIndex = selectedTab,
            onSelect = onSelectTab,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )

        if (selectedTab == 0) {
            // Products tab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search products or barcode…",
                    modifier = Modifier.weight(1f),
                    testTag = "product_search_input",
                )
                Button(
                    onClick = {
                        editingProduct = null
                        showProductDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("add_product_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_add), modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            if (categories.size > 1) {
                ChipFilterRow(
                    options = categories,
                    selected = categoryFilter,
                    onSelect = { categoryFilter = it },
                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (productsState is UiState.Error) {
                ErrorBanner(
                    message = productsState.message,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (products.isEmpty() && productsState is UiState.Success) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Inventory2,
                            title = "No products added yet",
                            subtitle = "Add your grocery items with purchase price, selling price, stock quantity, and barcode.",
                            actionLabel = "Add First Product",
                            onAction = {
                                editingProduct = null
                                showProductDialog = true
                            },
                        )
                    }
                } else {
                    items(filteredProducts, key = { it.id }) { product ->
                        LedgerCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StockStatusBadge(product)
                                        Text(
                                            text = product.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Column {
                                            Text("Buy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                FormatUtils.money(product.purchasePrice, sym),
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold),
                                            )
                                        }
                                        Column {
                                            Text("Sell", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                FormatUtils.money(product.sellingPrice, sym),
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Column {
                                            Text("Margin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                FormatUtils.money(product.profitPerUnit, sym),
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold),
                                                color = if (product.profitPerUnit >= 0) semantic.profit else semantic.danger,
                                            )
                                        }
                                    }
                                    product.barcode?.takeIf { it.isNotBlank() }?.let { code ->
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = code,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { adjustTarget = product }) {
                                        Icon(Icons.Rounded.Tune, contentDescription = "Adjust stock", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = {
                                        editingProduct = product
                                        showProductDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit), modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = { deleteTarget = product }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Inventory Alerts & History tab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiniStatPill(
                    label = "Out of Stock",
                    count = outOfStock.size.toString(),
                    bg = semantic.dangerContainer,
                    fg = semantic.danger,
                    modifier = Modifier.weight(1f),
                )
                MiniStatPill(
                    label = "Low Stock",
                    count = lowStock.size.toString(),
                    bg = semantic.warningContainer,
                    fg = semantic.warning,
                    modifier = Modifier.weight(1f),
                )
                MiniStatPill(
                    label = "Total Items",
                    count = products.size.toString(),
                    bg = MaterialTheme.colorScheme.primaryContainer,
                    fg = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }

            ChipFilterRow(
                options = listOf("All Alerts", "Out of Stock", "Low Stock", "History"),
                selected = alertFilter,
                onSelect = { alertFilter = it },
                modifier = Modifier.padding(vertical = 10.dp),
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (alertFilter == "History") {
                    if (movements.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.History,
                                title = "No stock movements yet",
                                subtitle = "Sales, restocks, and manual stock adjustments will be tracked here automatically.",
                            )
                        }
                    } else {
                        items(movements, key = { it.id }) { mov ->
                            val isPositive = mov.changeQty > 0
                            LedgerCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mov.productName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${mov.reasonEnum.label} · ${FormatUtils.dateTime(mov.movementDateEpochMs)}" +
                                                (mov.reference?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${if (isPositive) "+" else ""}${FormatUtils.qty(mov.changeQty)}",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = if (isPositive) semantic.profit else semantic.danger,
                                        )
                                        Text(
                                            text = "${FormatUtils.qty(mov.previousQty)} → ${FormatUtils.qty(mov.newQty)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (alertList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.WarningAmber,
                                title = "All stock levels look healthy",
                                subtitle = "Products that hit zero or fall below their low-stock alert threshold will appear here.",
                            )
                        }
                    } else {
                        items(alertList, key = { it.id }) { product ->
                            LedgerCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(product.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        StockStatusBadge(product)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            "Alert threshold: ${FormatUtils.qty(product.lowStockThreshold)} ${product.unit}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Button(
                                        onClick = { adjustTarget = product },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Restock")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProductDialog) {
        ProductFormDialog(
            initial = editingProduct,
            defaultLowStock = profile.defaultLowStockThreshold.toDouble(),
            currencySymbol = sym,
            suppliers = suppliers,
            isBusy = isBusy,
            onSave = { name, cat, buy, sell, qty, unit, threshold, barcode, supId, supName ->
                onSaveProduct(
                    editingProduct?.id,
                    name, cat, buy, sell, qty, unit, threshold, barcode, supId, supName,
                    editingProduct?.quantity ?: 0.0,
                ) {
                    showProductDialog = false
                    editingProduct = null
                }
            },
            onDismiss = {
                showProductDialog = false
                editingProduct = null
            },
        )
    }

    adjustTarget?.let { product ->
        AdjustStockDialog(
            product = product,
            isBusy = isBusy,
            onConfirm = { newQty, reason, reference ->
                onAdjustStock(product, newQty, reason, reference) {
                    adjustTarget = null
                }
            },
            onDismiss = { adjustTarget = null },
        )
    }

    deleteTarget?.let { product ->
        ConfirmDeleteDialog(
            title = "Delete product?",
            message = "Remove \"${product.name}\" from your inventory catalog?",
            onConfirm = {
                onDeleteProduct(product)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun MiniStatPill(
    label: String,
    count: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = count,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = fg,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProductFormDialog(
    initial: Product?,
    defaultLowStock: Double,
    currencySymbol: String,
    suppliers: List<Supplier>,
    isBusy: Boolean,
    onSave: (
        name: String,
        category: String,
        buyPrice: Double,
        sellPrice: Double,
        qty: Double,
        unit: String,
        lowStock: Double,
        barcode: String?,
        supplierId: String?,
        supplierName: String?,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: GroceryDefaults.productCategories.first()) }
    var categoryMenu by remember { mutableStateOf(false) }
    var purchasePrice by remember { mutableStateOf(initial?.purchasePrice?.let { FormatUtils.qty(it) } ?: "") }
    var sellingPrice by remember { mutableStateOf(initial?.sellingPrice?.let { FormatUtils.qty(it) } ?: "") }
    var quantity by remember { mutableStateOf(initial?.quantity?.let { FormatUtils.qty(it) } ?: "") }
    var unit by remember { mutableStateOf(initial?.unit ?: "pcs") }
    var lowStock by remember { mutableStateOf((initial?.lowStockThreshold ?: defaultLowStock).let { FormatUtils.qty(it) }) }
    var barcode by remember { mutableStateOf(initial?.barcode ?: "") }
    var selectedSupplierId by remember { mutableStateOf(initial?.supplierId ?: "") }
    var selectedSupplierName by remember { mutableStateOf(initial?.supplierName ?: "") }
    var supplierMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (initial == null) "Add Product" else "Edit Product",
                    style = MaterialTheme.typography.headlineSmall,
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_name_input"),
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { categoryMenu = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                    ) {
                        Text("Category: $category")
                    }
                    DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                        GroceryDefaults.productCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    categoryMenu = false
                                },
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = purchasePrice,
                        onValueChange = { purchasePrice = it },
                        label = { Text("Buy ($currencySymbol) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_buy_input"),
                    )
                    OutlinedTextField(
                        value = sellingPrice,
                        onValueChange = { sellingPrice = it },
                        label = { Text("Sell ($currencySymbol) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_sell_input"),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it },
                        label = { Text("Stock Qty *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_qty_input"),
                    )
                    OutlinedTextField(
                        value = lowStock,
                        onValueChange = { lowStock = it },
                        label = { Text("Low Alert") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                }

                Text("Unit", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(GroceryDefaults.productUnits) { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = { unit = u },
                            label = { Text(u) },
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text("Barcode / SKU (optional)") },
                    leadingIcon = { Icon(Icons.Rounded.QrCode2, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (suppliers.isNotEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { supplierMenu = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text(
                                if (selectedSupplierName.isNotBlank()) "Supplier: $selectedSupplierName"
                                else "Link Supplier (optional)"
                            )
                        }
                        DropdownMenu(expanded = supplierMenu, onDismissRequest = { supplierMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("None") },
                                onClick = {
                                    selectedSupplierId = ""
                                    selectedSupplierName = ""
                                    supplierMenu = false
                                },
                            )
                            suppliers.forEach { sup ->
                                DropdownMenuItem(
                                    text = { Text(sup.name) },
                                    onClick = {
                                        selectedSupplierId = sup.id
                                        selectedSupplierName = sup.name
                                        supplierMenu = false
                                    },
                                )
                            }
                        }
                    }
                }

                if (error != null) ErrorBanner(message = error ?: "")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val buy = purchasePrice.toDoubleOrNull()
                            val sell = sellingPrice.toDoubleOrNull()
                            val qty = quantity.toDoubleOrNull()
                            val alert = lowStock.toDoubleOrNull() ?: defaultLowStock
                            when {
                                name.trim().isEmpty() -> error = "Please enter a product name."
                                buy == null || buy < 0.0 -> error = "Enter a valid purchase price."
                                sell == null || sell < 0.0 -> error = "Enter a valid selling price."
                                qty == null || qty < 0.0 -> error = "Enter a valid stock quantity."
                                else -> {
                                    error = null
                                    onSave(
                                        name.trim(),
                                        category,
                                        buy,
                                        sell,
                                        qty,
                                        unit,
                                        alert.coerceAtLeast(0.0),
                                        barcode.trim().takeIf { it.isNotEmpty() },
                                        selectedSupplierId.takeIf { it.isNotEmpty() },
                                        selectedSupplierName.takeIf { it.isNotEmpty() },
                                    )
                                }
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("save_product_button"),
                    ) {
                        Text(if (isBusy) "Saving…" else "Save Product")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdjustStockDialog(
    product: Product,
    isBusy: Boolean,
    onConfirm: (Double, StockReason, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableStateOf("Add Stock") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val inputQty = amountText.toDoubleOrNull() ?: 0.0
    val previewNew = when (mode) {
        "Add Stock" -> product.quantity + inputQty
        "Remove" -> (product.quantity - inputQty).coerceAtLeast(0.0)
        else -> inputQty.coerceAtLeast(0.0)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Update Stock", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${product.name} · Current: ${FormatUtils.qty(product.quantity)} ${product.unit}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Add Stock", "Remove", "Set Exact")) { option ->
                        FilterChip(
                            selected = mode == option,
                            onClick = { mode = option },
                            label = { Text(option) },
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Quantity (${product.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Reason / Note (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "New Stock: ${FormatUtils.qty(previewNew)} ${product.unit}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (error != null) ErrorBanner(error ?: "")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val v = amountText.toDoubleOrNull()
                            if (v == null || v < 0.0) {
                                error = "Enter a valid quantity."
                                return@Button
                            }
                            if (kotlin.math.abs(previewNew - product.quantity) < 0.0001) {
                                error = "New stock must differ from current stock."
                                return@Button
                            }
                            val reason = when (mode) {
                                "Add Stock" -> StockReason.RESTOCK
                                else -> StockReason.ADJUSTMENT
                            }
                            onConfirm(previewNew, reason, note.takeIf { it.isNotBlank() })
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.2f).heightIn(min = 48.dp),
                    ) {
                        Text("Update")
                    }
                }
            }
        }
    }
}
