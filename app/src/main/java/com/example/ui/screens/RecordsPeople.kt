package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.data.Customer
import com.example.data.ExpensePaymentMethod
import com.example.data.FormatUtils
import com.example.data.Sale
import com.example.data.ShopProfile
import com.example.data.Supplier
import com.example.data.SupplierTransaction
import com.example.data.SupplierTxType
import com.example.data.UiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LedgerCard
import com.example.ui.components.SearchBarField
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.semanticColors

@Composable
fun CustomersRecordsTab(
    profile: ShopProfile,
    customersState: UiState<List<Customer>>,
    salesState: UiState<List<Sale>>,
    isBusy: Boolean,
    onSaveCustomer: (String?, String, String, String?, Double, String?, () -> Unit) -> Unit,
    onCollectPayment: (Customer, Double, () -> Unit) -> Unit,
    onDeleteCustomer: (Customer) -> Unit,
    onViewSale: (Sale) -> Unit,
) {
    val sym = profile.currencySymbol
    val semantic = MaterialTheme.semanticColors
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val sales = (salesState as? UiState.Success)?.data.orEmpty()

    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Customer?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var historyTarget by remember { mutableStateOf<Customer?>(null) }
    var paymentTarget by remember { mutableStateOf<Customer?>(null) }
    var deleteTarget by remember { mutableStateOf<Customer?>(null) }

    val filtered = remember(customers, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) customers
        else customers.filter { it.name.lowercase().contains(q) || it.phone.lowercase().contains(q) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchBarField(
                query = search,
                onQueryChange = { search = it },
                placeholder = "Search customer or phone…",
                modifier = Modifier.weight(1f),
                testTag = "customer_search_input",
            )
            Button(
                onClick = { editing = null; showDialog = true },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.heightIn(min = 52.dp).testTag("add_customer_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add")
            }
        }

        if (customersState is UiState.Error) {
            ErrorBanner(customersState.message, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (filtered.isEmpty() && customersState is UiState.Success) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.People,
                        title = "No customers saved",
                        subtitle = "Save regular customer contacts, track purchase history, and manage credit balances.",
                        actionLabel = "Add Customer",
                        onAction = { editing = null; showDialog = true },
                    )
                }
            } else {
                items(filtered, key = { it.id }) { customer ->
                    LedgerCard(onClick = { historyTarget = customer }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(customer.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (customer.phone.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(customer.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Purchases: ${FormatUtils.money(customer.totalPurchases, sym)} (${customer.purchaseCount} bills)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (customer.outstandingBalance > 0.01) {
                                    Text(
                                        "Balance Due: ${FormatUtils.money(customer.outstandingBalance, sym)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                        color = semantic.danger,
                                    )
                                } else {
                                    Text(
                                        "No balance due",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.profit,
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = { editing = customer; showDialog = true }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit), modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deleteTarget = customer }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (customer.outstandingBalance > 0.01) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { paymentTarget = customer },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Collect Balance Payment")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        CustomerFormDialog(
            initial = editing,
            symbol = sym,
            isBusy = isBusy,
            onSave = { name, phone, address, due, notes ->
                onSaveCustomer(editing?.id, name, phone, address, due, notes) {
                    showDialog = false
                    editing = null
                }
            },
            onDismiss = { showDialog = false; editing = null },
        )
    }

    paymentTarget?.let { cust ->
        CollectPaymentDialog(
            customer = cust,
            symbol = sym,
            isBusy = isBusy,
            onConfirm = { amount ->
                onCollectPayment(cust, amount) { paymentTarget = null }
            },
            onDismiss = { paymentTarget = null },
        )
    }

    historyTarget?.let { cust ->
        val custSales = sales.filter { it.customerId == cust.id }
        Dialog(
            onDismissRequest = { historyTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp),
            ) {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                    Text(cust.name, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${cust.phone} · Due ${FormatUtils.money(cust.outstandingBalance, sym)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Text("Purchase History (${custSales.size})", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (custSales.isEmpty()) {
                        Text("No bills linked to this customer yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        custSales.forEach { s ->
                            Surface(
                                onClick = {
                                    historyTarget = null
                                    onViewSale(s)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            ) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(s.receiptNumber, style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily))
                                        Text(FormatUtils.dateTime(s.saleDateEpochMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        FormatUtils.money(s.totalAmount, sym),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { historyTarget = null }, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) {
                        Text("Close")
                    }
                }
            }
        }
    }

    deleteTarget?.let { cust ->
        ConfirmDeleteDialog(
            title = "Delete customer?",
            message = "Remove \"${cust.name}\" from your customer directory?",
            onConfirm = { onDeleteCustomer(cust); deleteTarget = null },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
fun SuppliersRecordsTab(
    profile: ShopProfile,
    suppliersState: UiState<List<Supplier>>,
    transactionsState: UiState<List<SupplierTransaction>>,
    isBusy: Boolean,
    onSaveSupplier: (String?, String, String?, String, String?, String?, () -> Unit) -> Unit,
    onRecordTx: (Supplier, SupplierTxType, Double, String?, Boolean, ExpensePaymentMethod, () -> Unit) -> Unit,
    onDeleteSupplier: (Supplier) -> Unit,
) {
    val sym = profile.currencySymbol
    val semantic = MaterialTheme.semanticColors
    val suppliers = (suppliersState as? UiState.Success)?.data.orEmpty()
    val allTxs = (transactionsState as? UiState.Success)?.data.orEmpty()

    var editing by remember { mutableStateOf<Supplier?>(null) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var txTarget by remember { mutableStateOf<Pair<Supplier, SupplierTxType>?>(null) }
    var historyTarget by remember { mutableStateOf<Supplier?>(null) }
    var deleteTarget by remember { mutableStateOf<Supplier?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Payable to Suppliers", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    FormatUtils.money(suppliers.sumOf { it.balanceDue }, sym),
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Button(
                onClick = { editing = null; showSupplierDialog = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("add_supplier_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add")
            }
        }

        if (suppliersState is UiState.Error) {
            ErrorBanner(suppliersState.message, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (suppliers.isEmpty() && suppliersState is UiState.Success) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.LocalShipping,
                        title = "No suppliers saved",
                        subtitle = "Store wholesale supplier contacts, record stock purchases, and log supplier payments.",
                        actionLabel = "Add Supplier",
                        onAction = { editing = null; showSupplierDialog = true },
                    )
                }
            } else {
                items(suppliers, key = { it.id }) { supplier ->
                    LedgerCard(onClick = { historyTarget = supplier }) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(supplier.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val contactLine = listOfNotNull(
                                    supplier.contactPerson?.takeIf { it.isNotBlank() },
                                    supplier.phone.takeIf { it.isNotBlank() },
                                ).joinToString(" · ")
                                if (contactLine.isNotEmpty()) {
                                    Text(contactLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Purchased: ${FormatUtils.money(supplier.totalPurchased, sym)} · Paid: ${FormatUtils.money(supplier.totalPaid, sym)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    if (supplier.balanceDue > 0.01) "Balance Payable: ${FormatUtils.money(supplier.balanceDue, sym)}" else "Settled",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = if (supplier.balanceDue > 0.01) semantic.warning else semantic.profit,
                                )
                            }
                            Row {
                                IconButton(onClick = { editing = supplier; showSupplierDialog = true }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit), modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deleteTarget = supplier }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { txTarget = supplier to SupplierTxType.PURCHASE },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text("Log Purchase", maxLines = 1)
                            }
                            Button(
                                onClick = { txTarget = supplier to SupplierTxType.PAYMENT },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text("Pay Supplier", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSupplierDialog) {
        SupplierFormDialog(
            initial = editing,
            isBusy = isBusy,
            onSave = { name, contact, phone, address, notes ->
                onSaveSupplier(editing?.id, name, contact, phone, address, notes) {
                    showSupplierDialog = false
                    editing = null
                }
            },
            onDismiss = { showSupplierDialog = false; editing = null },
        )
    }

    txTarget?.let { (sup, type) ->
        SupplierTxDialog(
            supplier = sup,
            txType = type,
            symbol = sym,
            isBusy = isBusy,
            onConfirm = { amount, desc, alsoExpense, method ->
                onRecordTx(sup, type, amount, desc, alsoExpense, method) {
                    txTarget = null
                }
            },
            onDismiss = { txTarget = null },
        )
    }

    historyTarget?.let { sup ->
        val txs = allTxs.filter { it.supplierId == sup.id }
        Dialog(
            onDismissRequest = { historyTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp),
            ) {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                    Text(sup.name, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Purchased ${FormatUtils.money(sup.totalPurchased, sym)} · Paid ${FormatUtils.money(sup.totalPaid, sym)} · Due ${FormatUtils.money(sup.balanceDue, sym)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Text("Transaction History (${txs.size})", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (txs.isEmpty()) {
                        Text("No purchases or payments recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        txs.forEach { tx ->
                            val isPayment = tx.txTypeEnum == SupplierTxType.PAYMENT
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            ) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.txTypeEnum.label, style = MaterialTheme.typography.labelLarge)
                                        tx.description?.takeIf { it.isNotBlank() }?.let {
                                            Text(it, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(FormatUtils.dateTime(tx.txDateEpochMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        FormatUtils.money(tx.amount, sym),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                        color = if (isPayment) semantic.profit else MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                    }
                    TextButton(onClick = { historyTarget = null }, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) { Text("Close") }
                }
            }
        }
    }

    deleteTarget?.let { sup ->
        ConfirmDeleteDialog(
            title = "Delete supplier?",
            message = "Remove \"${sup.name}\" from your supplier list?",
            onConfirm = { onDeleteSupplier(sup); deleteTarget = null },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun CustomerFormDialog(
    initial: Customer?,
    symbol: String,
    isBusy: Boolean,
    onSave: (String, String, String?, Double, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var balanceText by remember { mutableStateOf(initial?.outstandingBalance?.let { FormatUtils.qty(it) } ?: "0") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (initial == null) "Add Customer" else "Edit Customer", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("customer_name_input"))
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address (optional)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = balanceText, onValueChange = { balanceText = it }, label = { Text("Outstanding Balance ($symbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                if (error != null) ErrorBanner(error ?: "")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Cancel") }
                    Button(
                        onClick = {
                            val bal = balanceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            if (name.trim().isEmpty()) error = "Enter customer name."
                            else onSave(name.trim(), phone.trim(), address.takeIf { it.isNotBlank() }, bal, notes.takeIf { it.isNotBlank() })
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f).heightIn(min = 48.dp).testTag("save_customer_button"),
                    ) { Text("Save") }
                }
            }
        }
    }
}

@Composable
private fun CollectPaymentDialog(
    customer: Customer,
    symbol: String,
    isBusy: Boolean,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var amountText by remember { mutableStateOf(FormatUtils.qty(customer.outstandingBalance)) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Collect Payment", style = MaterialTheme.typography.headlineSmall)
                Text("${customer.name} owes ${FormatUtils.money(customer.outstandingBalance, symbol)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount Received ($symbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) ErrorBanner(error ?: "")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Cancel") }
                    Button(
                        onClick = {
                            val amt = amountText.toDoubleOrNull()
                            if (amt == null || amt <= 0.0) error = "Enter an amount greater than 0."
                            else onConfirm(amt)
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f).heightIn(min = 48.dp),
                    ) { Text("Record") }
                }
            }
        }
    }
}

@Composable
private fun SupplierFormDialog(
    initial: Supplier?,
    isBusy: Boolean,
    onSave: (String, String?, String, String?, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var contact by remember { mutableStateOf(initial?.contactPerson ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (initial == null) "Add Supplier" else "Edit Supplier", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier / Company Name *") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("supplier_name_input"))
                OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact Person (optional)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address (optional)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                if (error != null) ErrorBanner(error ?: "")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Cancel") }
                    Button(
                        onClick = {
                            if (name.trim().isEmpty()) error = "Enter supplier name."
                            else onSave(name.trim(), contact.takeIf { it.isNotBlank() }, phone.trim(), address.takeIf { it.isNotBlank() }, notes.takeIf { it.isNotBlank() })
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f).heightIn(min = 48.dp).testTag("save_supplier_button"),
                    ) { Text("Save") }
                }
            }
        }
    }
}

@Composable
private fun SupplierTxDialog(
    supplier: Supplier,
    txType: SupplierTxType,
    symbol: String,
    isBusy: Boolean,
    onConfirm: (Double, String?, Boolean, ExpensePaymentMethod) -> Unit,
    onDismiss: () -> Unit,
) {
    val isPayment = txType == SupplierTxType.PAYMENT
    var amountText by remember { mutableStateOf(if (isPayment && supplier.balanceDue > 0) FormatUtils.qty(supplier.balanceDue) else "") }
    var desc by remember { mutableStateOf("") }
    var alsoExpense by remember { mutableStateOf(isPayment) }
    var payMethod by remember { mutableStateOf(ExpensePaymentMethod.CASH) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (isPayment) "Pay ${supplier.name}" else "Purchase from ${supplier.name}", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($symbol) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text(if (isPayment) "Reference / Note" else "Items / Invoice #") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isPayment) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoExpense, onCheckedChange = { alsoExpense = it })
                        Text("Also record in Shop Expenses", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (alsoExpense) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ExpensePaymentMethod.entries) { m ->
                                FilterChip(selected = payMethod == m, onClick = { payMethod = m }, label = { Text(m.label) })
                            }
                        }
                    }
                }
                if (error != null) ErrorBanner(error ?: "")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Cancel") }
                    Button(
                        onClick = {
                            val amt = amountText.toDoubleOrNull()
                            if (amt == null || amt <= 0.0) error = "Enter an amount greater than 0."
                            else onConfirm(amt, desc.takeIf { it.isNotBlank() }, alsoExpense, payMethod)
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f).heightIn(min = 48.dp),
                    ) { Text("Save") }
                }
            }
        }
    }
}
