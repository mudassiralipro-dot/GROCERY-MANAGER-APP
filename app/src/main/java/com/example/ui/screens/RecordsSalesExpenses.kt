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
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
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
import com.example.data.DateFilter
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.ExpensePaymentMethod
import com.example.data.FormatUtils
import com.example.data.Sale
import com.example.data.ShopProfile
import com.example.data.Supplier
import com.example.data.UiState
import com.example.ui.components.ChipFilterRow
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LedgerCard
import com.example.ui.components.SaleSummaryIconBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.semanticColors

@Composable
fun SalesRecordsTab(
    profile: ShopProfile,
    salesState: UiState<List<Sale>>,
    onViewSale: (Sale) -> Unit,
    onDeleteSale: (Sale) -> Unit,
    onStartPos: () -> Unit,
) {
    val sym = profile.currencySymbol
    val semantic = MaterialTheme.semanticColors
    val allSales = (salesState as? UiState.Success)?.data.orEmpty()
    var dateFilter by remember { mutableStateOf(DateFilter.DAILY) }
    var deleteTarget by remember { mutableStateOf<Sale?>(null) }

    val filtered = remember(allSales, dateFilter) {
        val start = FormatUtils.filterStartEpochMs(dateFilter)
        allSales.filter { it.saleDateEpochMs >= start }
    }
    val totalRevenue = remember(filtered) { filtered.sumOf { it.totalAmount } }
    val totalProfit = remember(filtered) { filtered.sumOf { it.totalProfit } }

    Column(modifier = Modifier.fillMaxSize()) {
        ChipFilterRow(
            options = DateFilter.entries.map { it.label },
            selected = dateFilter.label,
            onSelect = { label ->
                dateFilter = DateFilter.entries.firstOrNull { it.label == label } ?: DateFilter.DAILY
            },
            modifier = Modifier.padding(bottom = 10.dp),
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("${filtered.size} Bills", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        FormatUtils.money(totalRevenue, sym),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Gross Profit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        FormatUtils.money(totalProfit, sym),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                        color = if (totalProfit >= 0) semantic.profit else semantic.danger,
                    )
                }
            }
        }

        if (salesState is UiState.Error) {
            ErrorBanner(salesState.message, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (filtered.isEmpty() && salesState is UiState.Success) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No sales for ${dateFilter.label.lowercase()}",
                        subtitle = "Completed POS bills will appear here with printable and shareable receipts.",
                        actionLabel = "New POS Bill",
                        onAction = onStartPos,
                    )
                }
            } else {
                items(filtered, key = { it.id }) { sale ->
                    LedgerCard(onClick = { onViewSale(sale) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SaleSummaryIconBadge(sale.paymentMethodEnum.label)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    sale.customerName?.takeIf { it.isNotBlank() } ?: "Walk-in Customer",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${sale.receiptNumber} · ${FormatUtils.dateTime(sale.saleDateEpochMs)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${sale.paymentMethodEnum.label} · Profit ${FormatUtils.money(sale.totalProfit, sym)}" +
                                        if (sale.balanceDue > 0.01) " · Due ${FormatUtils.money(sale.balanceDue, sym)}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sale.balanceDue > 0.01) semantic.danger else semantic.profit,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    FormatUtils.money(sale.totalAmount, sym),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                IconButton(onClick = { deleteTarget = sale }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { sale ->
        ConfirmDeleteDialog(
            title = "Delete sale record?",
            message = "Delete receipt ${sale.receiptNumber}? Stock levels will not be automatically reverted.",
            onConfirm = {
                onDeleteSale(sale)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
fun ExpensesRecordsTab(
    profile: ShopProfile,
    expensesState: UiState<List<Expense>>,
    suppliersState: UiState<List<Supplier>>,
    isBusy: Boolean,
    onSaveExpense: (
        existingId: String?,
        title: String,
        category: ExpenseCategory,
        amount: Double,
        paymentMethod: ExpensePaymentMethod,
        supplierId: String?,
        supplierName: String?,
        notes: String?,
        dateEpochMs: Long,
        onSuccess: () -> Unit,
    ) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
) {
    val sym = profile.currencySymbol
    val allExpenses = (expensesState as? UiState.Success)?.data.orEmpty()
    val suppliers = (suppliersState as? UiState.Success)?.data.orEmpty()

    var categoryFilter by remember { mutableStateOf("All") }
    var editing by remember { mutableStateOf<Expense?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Expense?>(null) }

    val filtered = remember(allExpenses, categoryFilter) {
        if (categoryFilter == "All") allExpenses
        else allExpenses.filter { it.categoryEnum.label == categoryFilter }
    }
    val totalFiltered = remember(filtered) { filtered.sumOf { it.amount } }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Total Expenses", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    FormatUtils.money(totalFiltered, sym),
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Button(
                onClick = {
                    editing = null
                    showDialog = true
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("add_expense_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Record")
            }
        }

        ChipFilterRow(
            options = listOf("All") + ExpenseCategory.entries.map { it.label },
            selected = categoryFilter,
            onSelect = { categoryFilter = it },
            modifier = Modifier.padding(vertical = 8.dp),
        )

        if (expensesState is UiState.Error) {
            ErrorBanner(expensesState.message, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (filtered.isEmpty() && expensesState is UiState.Success) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Payments,
                        title = "No expenses recorded",
                        subtitle = "Track shop rent, electricity, staff salaries, supplier payments, and transport costs.",
                        actionLabel = "Record Expense",
                        onAction = {
                            editing = null
                            showDialog = true
                        },
                    )
                }
            } else {
                items(filtered, key = { it.id }) { exp ->
                    LedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${exp.categoryEnum.label} · ${exp.paymentMethodEnum.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    FormatUtils.date(exp.expenseDateEpochMs) +
                                        (exp.supplierName?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                "-${FormatUtils.money(exp.amount, sym)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            IconButton(onClick = {
                                editing = exp
                                showDialog = true
                            }) {
                                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit), modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deleteTarget = exp }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        ExpenseFormDialog(
            initial = editing,
            symbol = sym,
            suppliers = suppliers,
            isBusy = isBusy,
            onSave = { title, cat, amount, method, supId, supName, notes ->
                onSaveExpense(
                    editing?.id,
                    title, cat, amount, method, supId, supName, notes,
                    editing?.expenseDateEpochMs ?: System.currentTimeMillis(),
                ) {
                    showDialog = false
                    editing = null
                }
            },
            onDismiss = {
                showDialog = false
                editing = null
            },
        )
    }

    deleteTarget?.let { exp ->
        ConfirmDeleteDialog(
            title = "Delete expense?",
            message = "Delete \"${exp.title}\" (${FormatUtils.money(exp.amount, sym)})?",
            onConfirm = {
                onDeleteExpense(exp)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun ExpenseFormDialog(
    initial: Expense?,
    symbol: String,
    suppliers: List<Supplier>,
    isBusy: Boolean,
    onSave: (String, ExpenseCategory, Double, ExpensePaymentMethod, String?, String?, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var amountText by remember { mutableStateOf(initial?.amount?.let { FormatUtils.qty(it) } ?: "") }
    var category by remember { mutableStateOf(initial?.categoryEnum ?: ExpenseCategory.OTHER) }
    var payMethod by remember { mutableStateOf(initial?.paymentMethodEnum ?: ExpensePaymentMethod.CASH) }
    var supplierId by remember { mutableStateOf(initial?.supplierId ?: "") }
    var supplierName by remember { mutableStateOf(initial?.supplierName ?: "") }
    var supplierMenu by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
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
                .padding(horizontal = 20.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(if (initial == null) "Record Expense" else "Edit Expense", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title / Description *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input"),
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($symbol) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input"),
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ExpenseCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                        )
                    }
                }
                Text("Payment Method", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ExpensePaymentMethod.entries) { m ->
                        FilterChip(
                            selected = payMethod == m,
                            onClick = { payMethod = m },
                            label = { Text(m.label) },
                        )
                    }
                }
                if (category == ExpenseCategory.SUPPLIER && suppliers.isNotEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { supplierMenu = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(if (supplierName.isNotBlank()) "Supplier: $supplierName" else "Select Supplier (optional)")
                        }
                        DropdownMenu(expanded = supplierMenu, onDismissRequest = { supplierMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("None") },
                                onClick = { supplierId = ""; supplierName = ""; supplierMenu = false },
                            )
                            suppliers.forEach { sup ->
                                DropdownMenuItem(
                                    text = { Text(sup.name) },
                                    onClick = { supplierId = sup.id; supplierName = sup.name; supplierMenu = false },
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) ErrorBanner(error ?: "")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Cancel") }
                    Button(
                        onClick = {
                            val amt = amountText.toDoubleOrNull()
                            when {
                                title.trim().isEmpty() -> error = "Please enter an expense title."
                                amt == null || amt <= 0.0 -> error = "Enter an amount greater than 0."
                                else -> onSave(
                                    title.trim(), category, amt, payMethod,
                                    supplierId.takeIf { it.isNotEmpty() },
                                    supplierName.takeIf { it.isNotEmpty() },
                                    notes.takeIf { it.isNotBlank() },
                                )
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f).heightIn(min = 48.dp).testTag("save_expense_button"),
                    ) { Text("Save") }
                }
            }
        }
    }
}
