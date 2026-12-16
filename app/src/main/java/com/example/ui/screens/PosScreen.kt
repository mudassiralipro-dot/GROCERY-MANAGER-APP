package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CartLine
import com.example.data.Customer
import com.example.data.FormatUtils
import com.example.data.PaymentMethod
import com.example.data.Product
import com.example.data.ShopProfile
import com.example.data.UiState
import com.example.ui.components.ChipFilterRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LedgerCard
import com.example.ui.components.QuantityStepper
import com.example.ui.components.SearchBarField
import com.example.ui.components.StockStatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.semanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    profile: ShopProfile,
    productsState: UiState<List<Product>>,
    customersState: UiState<List<Customer>>,
    cart: List<CartLine>,
    isBusy: Boolean,
    onAddToCart: (Product) -> Unit,
    onUpdateCartQty: (String, Double) -> Unit,
    onRemoveFromCart: (String) -> Unit,
    onClearCart: () -> Unit,
    onCheckout: (
        discountAmount: Double,
        taxRatePercent: Double,
        amountPaid: Double,
        paymentMethod: PaymentMethod,
        customer: Customer?,
        notes: String?,
        onDone: () -> Unit,
    ) -> Unit,
    onGoToAddProduct: () -> Unit,
) {
    val sym = profile.currencySymbol
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCartSheet by remember { mutableStateOf(false) }

    val categories = remember(products) {
        listOf("All") + products.map { it.category }.distinct().sorted()
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        products.filter { product ->
            val catMatch = selectedCategory == "All" || product.category == selectedCategory
            val queryMatch = q.isEmpty() ||
                product.name.lowercase().contains(q) ||
                product.category.lowercase().contains(q) ||
                (product.barcode?.lowercase()?.contains(q) == true)
            catMatch && queryMatch
        }
    }

    val cartSubtotal = remember(cart) { FormatUtils.round2(cart.sumOf { it.lineTotal }) }
    val cartCount = remember(cart) { cart.sumOf { it.quantity } }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SearchBarField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search product name or barcode…",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                testTag = "pos_search_input",
            )

            if (categories.size > 1) {
                ChipFilterRow(
                    options = categories,
                    selected = selectedCategory,
                    onSelect = { selectedCategory = it },
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            if (productsState is UiState.Error) {
                ErrorBanner(
                    message = productsState.message,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = if (cart.isNotEmpty()) 104.dp else 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (products.isEmpty() && productsState is UiState.Success) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.AddShoppingCart,
                            title = "Your catalog is empty",
                            subtitle = "Add products with prices and stock quantities to start fast POS billing.",
                            actionLabel = "Add Product",
                            onAction = onGoToAddProduct,
                        )
                    }
                } else if (filteredProducts.isEmpty() && productsState is UiState.Success) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.PointOfSale,
                            title = "No matching products",
                            subtitle = "Try clearing your search or selecting another category.",
                        )
                    }
                } else {
                    items(filteredProducts, key = { it.id }) { product ->
                        val inCartLine = cart.firstOrNull { it.product.id == product.id }
                        PosProductCard(
                            product = product,
                            symbol = sym,
                            inCartQty = inCartLine?.quantity ?: 0.0,
                            onAdd = { onAddToCart(product) },
                            onDecrease = {
                                if (inCartLine != null) onUpdateCartQty(product.id, inCartLine.quantity - 1.0)
                            },
                        )
                    }
                }
            }
        }

        // Persistent floating Cart Summary Bar
        AnimatedVisibility(
            visible = cart.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Surface(
                onClick = { showCartSheet = true },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .testTag("pos_view_cart_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingCart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "${FormatUtils.qty(cartCount)} qty · ${cart.size} line${if (cart.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            )
                            Text(
                                text = FormatUtils.money(cartSubtotal, sym),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Text(
                            text = "Checkout",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }

    if (showCartSheet && cart.isNotEmpty()) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            CheckoutSheetContent(
                profile = profile,
                cart = cart,
                customers = customers,
                isBusy = isBusy,
                onUpdateQty = onUpdateCartQty,
                onRemove = onRemoveFromCart,
                onClear = {
                    onClearCart()
                    showCartSheet = false
                },
                onCompleteSale = { discount, taxRate, paid, method, customer, notes ->
                    onCheckout(discount, taxRate, paid, method, customer, notes) {
                        showCartSheet = false
                    }
                },
            )
        }
    }
}

@Composable
private fun PosProductCard(
    product: Product,
    symbol: String,
    inCartQty: Double,
    onAdd: () -> Unit,
    onDecrease: () -> Unit,
) {
    LedgerCard(onClick = if (product.outOfStock) null else onAdd) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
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
                        maxLines = 1,
                    )
                }
                product.barcode?.takeIf { it.isNotBlank() }?.let { code ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = code,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FormatUtils.money(product.sellingPrice, symbol),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "per ${product.unit}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (inCartQty > 0.0) {
                    QuantityStepper(
                        quantity = inCartQty,
                        onDecrease = onDecrease,
                        onIncrease = onAdd,
                    )
                } else {
                    Button(
                        onClick = onAdd,
                        enabled = !product.outOfStock,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("pos_add_${product.id}"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckoutSheetContent(
    profile: ShopProfile,
    cart: List<CartLine>,
    customers: List<Customer>,
    isBusy: Boolean,
    onUpdateQty: (String, Double) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    onCompleteSale: (
        discountAmount: Double,
        taxRatePercent: Double,
        amountPaid: Double,
        paymentMethod: PaymentMethod,
        customer: Customer?,
        notes: String?,
    ) -> Unit,
) {
    val sym = profile.currencySymbol
    val semantic = MaterialTheme.semanticColors

    var discountText by remember { mutableStateOf("") }
    var discountIsPercent by remember { mutableStateOf(false) }
    var taxText by remember(profile.taxRatePercent) {
        mutableStateOf(if (profile.taxRatePercent > 0.0) FormatUtils.qty(profile.taxRatePercent) else "")
    }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var customerMenuExpanded by remember { mutableStateOf(false) }
    var amountPaidText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val subtotal = FormatUtils.round2(cart.sumOf { it.lineTotal })
    val discountInput = discountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val discountAmount = FormatUtils.round2(
        if (discountIsPercent) (subtotal * (discountInput.coerceAtMost(100.0) / 100.0))
        else discountInput.coerceAtMost(subtotal)
    )
    val taxRate = taxText.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 0.0
    val afterDiscount = (subtotal - discountAmount).coerceAtLeast(0.0)
    val taxAmount = FormatUtils.round2(afterDiscount * (taxRate / 100.0))
    val grandTotal = FormatUtils.round2(afterDiscount + taxAmount)
    val totalProfit = FormatUtils.round2(afterDiscount - cart.sumOf { it.lineCost })

    val amountPaid = if (paymentMethod == PaymentMethod.CREDIT && amountPaidText.isBlank()) {
        0.0
    } else if (amountPaidText.isBlank()) {
        grandTotal
    } else {
        amountPaidText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    }
    val balanceDue = FormatUtils.round2((grandTotal - amountPaid).coerceAtLeast(0.0))
    val changeDue = FormatUtils.round2((amountPaid - grandTotal).coerceAtLeast(0.0))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Current Bill (${cart.size})",
                style = MaterialTheme.typography.headlineSmall,
            )
            TextButton(onClick = onClear) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear")
            }
        }

        // Line items
        cart.forEach { line ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = line.product.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${FormatUtils.money(line.product.sellingPrice, sym)} / ${line.product.unit} · Line ${FormatUtils.money(line.lineTotal, sym)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    QuantityStepper(
                        quantity = line.quantity,
                        onDecrease = { onUpdateQty(line.product.id, line.quantity - 1.0) },
                        onIncrease = { onUpdateQty(line.product.id, line.quantity + 1.0) },
                    )
                    IconButton(onClick = { onRemove(line.product.id) }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        HorizontalDivider()

        // Discount & Tax row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = discountText,
                onValueChange = { discountText = it },
                label = { Text(if (discountIsPercent) "Discount (%)" else "Discount ($sym)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                trailingIcon = {
                    TextButton(onClick = { discountIsPercent = !discountIsPercent }) {
                        Text(if (discountIsPercent) "%" else sym, fontWeight = FontWeight.Bold)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1.3f),
            )
            OutlinedTextField(
                value = taxText,
                onValueChange = { taxText = it },
                label = { Text("Tax %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.7f),
            )
        }

        // Payment Method chips
        Text(
            text = "Payment Method",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PaymentMethod.entries) { method ->
                FilterChip(
                    selected = paymentMethod == method,
                    onClick = {
                        paymentMethod = method
                        validationError = null
                    },
                    label = { Text(method.label) },
                    shape = RoundedCornerShape(12.dp),
                )
            }
        }

        // Optional Customer Picker
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { customerMenuExpanded = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = selectedCustomer?.let { "${it.name} (${it.phone})" } ?: "Walk-in Customer (Tap to select)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DropdownMenu(
                expanded = customerMenuExpanded,
                onDismissRequest = { customerMenuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Walk-in Customer") },
                    onClick = {
                        selectedCustomer = null
                        customerMenuExpanded = false
                    },
                )
                customers.forEach { customer ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                "${customer.name} · ${customer.phone}" +
                                    if (customer.outstandingBalance > 0.01) " (Due ${FormatUtils.money(customer.outstandingBalance, sym)})" else ""
                            )
                        },
                        onClick = {
                            selectedCustomer = customer
                            validationError = null
                            customerMenuExpanded = false
                        },
                    )
                }
            }
        }

        OutlinedTextField(
            value = amountPaidText,
            onValueChange = { amountPaidText = it },
            label = {
                Text(
                    if (paymentMethod == PaymentMethod.CREDIT) "Amount Paid Now ($sym, optional)"
                    else "Amount Received ($sym, default exact)"
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Bill Note (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        // Totals Summary Box
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SummaryLine("Subtotal", FormatUtils.money(subtotal, sym))
                if (discountAmount > 0.005) SummaryLine("Discount", "-${FormatUtils.money(discountAmount, sym)}")
                if (taxAmount > 0.005) SummaryLine("Tax (${FormatUtils.qty(taxRate)}%)", FormatUtils.money(taxAmount, sym))
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Grand Total",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = FormatUtils.money(grandTotal, sym),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                SummaryLine(
                    "Estimated Profit",
                    FormatUtils.money(totalProfit, sym),
                    color = if (totalProfit >= 0) semantic.profit else semantic.danger,
                )
                if (balanceDue > 0.01) {
                    SummaryLine("Balance Due (Credit)", FormatUtils.money(balanceDue, sym), color = semantic.danger)
                } else if (changeDue > 0.01) {
                    SummaryLine("Change to Return", FormatUtils.money(changeDue, sym), color = semantic.profit)
                }
            }
        }

        if (validationError != null) {
            ErrorBanner(message = validationError ?: "")
        }

        Button(
            onClick = {
                if ((paymentMethod == PaymentMethod.CREDIT || balanceDue > 0.01) && selectedCustomer == null) {
                    validationError = "Select a customer to record a credit or partial balance."
                    return@Button
                }
                validationError = null
                onCompleteSale(
                    discountAmount,
                    taxRate,
                    amountPaid,
                    paymentMethod,
                    selectedCustomer,
                    notes.takeIf { it.isNotBlank() },
                )
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("complete_sale_button"),
        ) {
            Text(
                text = if (isBusy) "Saving Bill…" else "Complete Sale · ${FormatUtils.money(grandTotal, sym)}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
            ),
            color = color,
        )
    }
}
