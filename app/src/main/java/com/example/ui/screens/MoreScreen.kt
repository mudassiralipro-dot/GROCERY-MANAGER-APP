package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppCurrency
import com.example.data.BackupSerializer
import com.example.data.Customer
import com.example.data.DateFilter
import com.example.data.Expense
import com.example.data.FormatUtils
import com.example.data.GroceryDefaults
import com.example.data.ParsedBackup
import com.example.data.Product
import com.example.data.ReceiptUtils
import com.example.data.Sale
import com.example.data.ShopProfile
import com.example.data.Supplier
import com.example.data.UiState
import com.example.ui.components.ChipFilterRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedTabBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.semanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun MoreScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    userEmail: String?,
    userDisplayName: String?,
    profile: ShopProfile,
    productsState: UiState<List<Product>>,
    salesState: UiState<List<Sale>>,
    expensesState: UiState<List<Expense>>,
    customersState: UiState<List<Customer>>,
    suppliersState: UiState<List<Supplier>>,
    isBusy: Boolean,
    onSaveShopProfile: (String, String, String?, String?, String, Long, Double, String?) -> Unit,
    onChangeCurrency: (String) -> Unit,
    onBuildBackupJson: () -> String,
    onBackupExported: () -> Unit,
    onRestoreBackup: (ParsedBackup) -> Unit,
    onNotify: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val sales = (salesState as? UiState.Success)?.data.orEmpty()
    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val suppliers = (suppliersState as? UiState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        SegmentedTabBar(
            tabs = listOf("Reports", "Backup & Security"),
            selectedIndex = selectedTab,
            onSelect = onSelectTab,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )

        if (selectedTab == 0) {
            ReportsTab(
                profile = profile,
                products = products,
                sales = sales,
                expenses = expenses,
                customers = customers,
                suppliers = suppliers,
            )
        } else {
            BackupSettingsTab(
                userEmail = userEmail,
                userDisplayName = userDisplayName,
                profile = profile,
                productCount = products.size,
                saleCount = sales.size,
                expenseCount = expenses.size,
                customerCount = customers.size,
                supplierCount = suppliers.size,
                isBusy = isBusy,
                onSaveShopProfile = onSaveShopProfile,
                onChangeCurrency = onChangeCurrency,
                onBuildBackupJson = onBuildBackupJson,
                onBackupExported = onBackupExported,
                onRestoreBackup = onRestoreBackup,
                onNotify = onNotify,
                onSignOut = onSignOut,
            )
        }
    }
}

@Composable
private fun ReportsTab(
    profile: ShopProfile,
    products: List<Product>,
    sales: List<Sale>,
    expenses: List<Expense>,
    customers: List<Customer>,
    suppliers: List<Supplier>,
) {
    val context = LocalContext.current
    val sym = profile.currencySymbol
    val semantic = MaterialTheme.semanticColors
    var dateFilter by remember { mutableStateOf(DateFilter.MONTHLY) }

    val startEpoch = remember(dateFilter) { FormatUtils.filterStartEpochMs(dateFilter) }
    val filteredSales = remember(sales, startEpoch) { sales.filter { it.saleDateEpochMs >= startEpoch } }
    val filteredExpenses = remember(expenses, startEpoch) { expenses.filter { it.expenseDateEpochMs >= startEpoch } }

    val revenue = remember(filteredSales) { filteredSales.sumOf { it.totalAmount } }
    val costOfGoods = remember(filteredSales) { filteredSales.sumOf { it.totalCost } }
    val grossProfit = remember(filteredSales) { filteredSales.sumOf { it.totalProfit } }
    val expenseTotal = remember(filteredExpenses) { filteredExpenses.sumOf { it.amount } }
    val netProfit = grossProfit - expenseTotal
    val marginPct = if (revenue > 0.01) (netProfit / revenue) * 100.0 else 0.0

    val stockCostValue = remember(products) { products.sumOf { it.stockValue } }
    val stockRetailValue = remember(products) { products.sumOf { it.retailValue } }
    val potentialStockProfit = stockRetailValue - stockCostValue

    val topProducts = remember(filteredSales) {
        filteredSales.flatMap { it.items }
            .groupBy { it.productName }
            .map { (name, lines) ->
                Triple(name, lines.sumOf { it.quantity }, lines.sumOf { it.lineTotal })
            }
            .sortedByDescending { it.third }
            .take(5)
    }

    val categoryValues = remember(products) {
        products.groupBy { it.category }
            .map { (cat, list) -> cat to list.sumOf { it.stockValue } }
            .sortedByDescending { it.second }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ChipFilterRow(
                options = DateFilter.entries.map { it.label },
                selected = dateFilter.label,
                onSelect = { label ->
                    dateFilter = DateFilter.entries.firstOrNull { it.label == label } ?: DateFilter.MONTHLY
                },
            )
        }

        // Profit & Loss Summary Card
        item {
            LedgerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Profit & Loss (${dateFilter.label})", style = MaterialTheme.typography.titleLarge)
                    OutlinedButton(
                        onClick = {
                            val reportText = buildString {
                                appendLine("${profile.shopName} — Report (${dateFilter.label})")
                                appendLine("Generated: ${FormatUtils.dateTime(System.currentTimeMillis())}")
                                appendLine("--------------------------------")
                                appendLine("Bills: ${filteredSales.size}")
                                appendLine("Sales Revenue: ${FormatUtils.money(revenue, sym)}")
                                appendLine("Cost of Goods: ${FormatUtils.money(costOfGoods, sym)}")
                                appendLine("Gross Profit:  ${FormatUtils.money(grossProfit, sym)}")
                                appendLine("Expenses:      ${FormatUtils.money(expenseTotal, sym)}")
                                appendLine("Net Profit:    ${FormatUtils.money(netProfit, sym)} (${FormatUtils.qty(marginPct)}%)")
                                appendLine("--------------------------------")
                                appendLine("Inventory Cost Value:   ${FormatUtils.money(stockCostValue, sym)}")
                                appendLine("Inventory Retail Value: ${FormatUtils.money(stockRetailValue, sym)}")
                                appendLine("Customer Credit Due:    ${FormatUtils.money(customers.sumOf { it.outstandingBalance }, sym)}")
                                appendLine("Supplier Payable Due:   ${FormatUtils.money(suppliers.sumOf { it.balanceDue }, sym)}")
                            }
                            ReceiptUtils.shareText(context, "Shop Report (${dateFilter.label})", reportText)
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("share_report_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Custom Canvas Bar Chart
                FinancialBarChart(
                    revenue = revenue,
                    cost = costOfGoods,
                    expenses = expenseTotal,
                    netProfit = netProfit,
                    revenueColor = MaterialTheme.colorScheme.primary,
                    costColor = MaterialTheme.colorScheme.tertiary,
                    expenseColor = MaterialTheme.colorScheme.secondary,
                    profitColor = if (netProfit >= 0) semantic.profit else semantic.danger,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    symbol = sym,
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                ReportMetricRow("Sales Revenue (${filteredSales.size} bills)", FormatUtils.money(revenue, sym), MaterialTheme.colorScheme.primary)
                ReportMetricRow("Cost of Goods Sold", FormatUtils.money(costOfGoods, sym), MaterialTheme.colorScheme.onSurface)
                ReportMetricRow("Gross Profit", FormatUtils.money(grossProfit, sym), if (grossProfit >= 0) semantic.profit else semantic.danger)
                ReportMetricRow("Shop Expenses (${filteredExpenses.size})", "-${FormatUtils.money(expenseTotal, sym)}", MaterialTheme.colorScheme.secondary)
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Net Profit / Loss", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(
                        text = "${FormatUtils.money(netProfit, sym)} (${FormatUtils.qty(marginPct)}%)",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (netProfit >= 0) semantic.profit else semantic.danger,
                    )
                }
            }
        }

        // Top Selling Products
        item {
            LedgerCard {
                SectionHeader("Top Selling Products")
                Spacer(modifier = Modifier.height(8.dp))
                if (topProducts.isEmpty()) {
                    Text(
                        "Complete POS sales in this period to see your top performers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    topProducts.forEachIndexed { idx, (name, qty, salesTotal) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("${idx + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${FormatUtils.qty(qty)} sold", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                FormatUtils.money(salesTotal, sym),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // Inventory Valuation Report
        item {
            LedgerCard {
                SectionHeader("Inventory Report")
                Spacer(modifier = Modifier.height(8.dp))
                ReportMetricRow("Total Products", "${products.size} SKUs", MaterialTheme.colorScheme.onSurface)
                ReportMetricRow("Low Stock Alerts", "${products.count { it.lowStock }} items", semantic.warning)
                ReportMetricRow("Out of Stock", "${products.count { it.outOfStock }} items", semantic.danger)
                ReportMetricRow("Stock Cost Value", FormatUtils.money(stockCostValue, sym), MaterialTheme.colorScheme.onSurface)
                ReportMetricRow("Retail Value", FormatUtils.money(stockRetailValue, sym), MaterialTheme.colorScheme.primary)
                ReportMetricRow("Potential Gross Profit", FormatUtils.money(potentialStockProfit, sym), semantic.profit)

                if (categoryValues.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    Text("Stock Value by Category", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    val maxCatVal = categoryValues.maxOf { it.second }.coerceAtLeast(1.0)
                    categoryValues.take(6).forEach { (cat, value) ->
                        val ratio = (value / maxCatVal).toFloat().coerceIn(0f, 1f)
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(cat, style = MaterialTheme.typography.bodySmall)
                                Text(FormatUtils.money(value, sym), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio)
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinancialBarChart(
    revenue: Double,
    cost: Double,
    expenses: Double,
    netProfit: Double,
    revenueColor: Color,
    costColor: Color,
    expenseColor: Color,
    profitColor: Color,
    trackColor: Color,
    symbol: String,
) {
    val maxVal = listOf(revenue, cost, expenses, abs(netProfit)).maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
    val bars = listOf(
        Triple("Sales", revenue, revenueColor),
        Triple("Cost", cost, costColor),
        Triple("Expense", expenses, expenseColor),
        Triple("Profit", netProfit, profitColor),
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
        ) {
            val slotW = size.width / bars.size
            val barW = (slotW * 0.48f).coerceAtMost(72f)
            val maxBarH = size.height - 12f
            bars.forEachIndexed { idx, (_, value, color) ->
                val x = idx * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 6f),
                    size = Size(barW, maxBarH),
                    cornerRadius = CornerRadius(12f, 12f),
                )
                val ratio = (abs(value) / maxVal).toFloat().coerceIn(0f, 1f)
                val h = (maxBarH * ratio).coerceAtLeast(if (abs(value) > 0) 6f else 0f)
                if (h > 0f) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, 6f + (maxBarH - h)),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            bars.forEach { (label, value, _) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        FormatUtils.compactMoney(value, symbol),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportMetricRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold),
            color = valueColor,
        )
    }
}

@Composable
private fun BackupSettingsTab(
    userEmail: String?,
    userDisplayName: String?,
    profile: ShopProfile,
    productCount: Int,
    saleCount: Int,
    expenseCount: Int,
    customerCount: Int,
    supplierCount: Int,
    isBusy: Boolean,
    onSaveShopProfile: (String, String, String?, String?, String, Long, Double, String?) -> Unit,
    onChangeCurrency: (String) -> Unit,
    onBuildBackupJson: () -> String,
    onBackupExported: () -> Unit,
    onRestoreBackup: (ParsedBackup) -> Unit,
    onNotify: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.semanticColors

    var shopName by remember(profile.shopName) { mutableStateOf(profile.shopName) }
    var ownerName by remember(profile.ownerName) { mutableStateOf(profile.ownerName) }
    var phone by remember(profile.phone) { mutableStateOf(profile.phone ?: "") }
    var address by remember(profile.address) { mutableStateOf(profile.address ?: "") }
    var currency by remember(profile.currencySymbol) { mutableStateOf(profile.currencySymbol) }
    var lowStockDefault by remember(profile.defaultLowStockThreshold) { mutableStateOf(profile.defaultLowStockThreshold.toString()) }
    var taxRate by remember(profile.taxRatePercent) { mutableStateOf(FormatUtils.qty(profile.taxRatePercent)) }
    var receiptFooter by remember(profile.receiptFooter) { mutableStateOf(profile.receiptFooter ?: "") }
    var profileError by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<ParsedBackup?>(null) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    val selectedCurrency = remember(currency) { GroceryDefaults.findCurrencyBySymbol(currency) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            try {
                val json = onBuildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onBackupExported()
            } catch (e: Exception) {
                onNotify("Failed to save backup: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                }.orEmpty()
                BackupSerializer.parseJson(content).fold(
                    onSuccess = { parsed -> pendingRestore = parsed },
                    onFailure = { onNotify("Invalid backup file format.") },
                )
            } catch (e: Exception) {
                onNotify("Failed to read backup: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Account & Cloud Security Card
        LedgerCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(28.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(userDisplayName?.takeIf { it.isNotBlank() } ?: "Shop Owner", style = MaterialTheme.typography.titleMedium)
                    Text(userEmail ?: "Signed in with Google", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Surface(shape = RoundedCornerShape(10.dp), color = semantic.profitContainer) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = semantic.profit, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Synced", style = MaterialTheme.typography.labelSmall, color = semantic.profit)
                    }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            Text(
                "Cloud Database Records: $productCount products · $saleCount sales · $expenseCount expenses · $customerCount customers · $supplierCount suppliers",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            profile.lastBackupAt?.let { ts ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Last JSON Backup: ${FormatUtils.dateTime(ts)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Export & Restore Backup Card
        LedgerCard {
            SectionHeader("Data Backup & Restore")
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Your data saves automatically to Firebase Cloud. You can also download a local JSON backup file or restore from a saved file anytime.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                        exportLauncher.launch("grocery_backup_$stamp.json")
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_backup_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export")
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("restore_backup_button"),
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore")
                }
            }
        }

        // Shop Profile Settings Card
        LedgerCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Shop Profile & Receipt Settings", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Shop Name *") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner Name") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Shop Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Shop Address (for receipts)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())

                Text("Currency", style = MaterialTheme.typography.labelMedium)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showCurrencyPicker = true }
                        .testTag("currency_selector_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 48.dp, height = 36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = selectedCurrency.symbol,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedCurrency.code} – ${selectedCurrency.symbol}",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${selectedCurrency.name} · e.g. ${FormatUtils.money(1250.0, selectedCurrency.symbol)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Choose currency",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = "Saves instantly to your account. Changing currency updates display symbols only; existing amounts stay unchanged.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = taxRate,
                        onValueChange = { taxRate = it },
                        label = { Text("Default Tax %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = lowStockDefault,
                        onValueChange = { lowStockDefault = it },
                        label = { Text("Low Alert Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                }

                OutlinedTextField(value = receiptFooter, onValueChange = { receiptFooter = it }, label = { Text("Receipt Footer Message") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())

                if (profileError != null) ErrorBanner(profileError ?: "")

                Button(
                    onClick = {
                        if (shopName.trim().isEmpty()) {
                            profileError = "Shop name cannot be empty."
                            return@Button
                        }
                        profileError = null
                        onSaveShopProfile(
                            shopName.trim(),
                            ownerName.trim(),
                            phone.takeIf { it.isNotBlank() },
                            address.takeIf { it.isNotBlank() },
                            currency,
                            lowStockDefault.toLongOrNull()?.coerceIn(0L, 10000L) ?: 5L,
                            taxRate.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 0.0,
                            receiptFooter.takeIf { it.isNotBlank() },
                        )
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_shop_profile_button"),
                ) {
                    Text(if (isBusy) "Saving…" else "Save Shop Settings")
                }
            }
        }

        // Sign Out Button
        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sign_out_button"),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sign Out")
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            selectedSymbol = currency,
            onSelect = { chosen ->
                currency = chosen.symbol
                showCurrencyPicker = false
                if (chosen.symbol != profile.currencySymbol) {
                    onChangeCurrency(chosen.symbol)
                }
            },
            onDismiss = { showCurrencyPicker = false },
        )
    }

    pendingRestore?.let { backup ->
        val s = backup.summary
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restore Backup?") },
            text = {
                Text(
                    "Backup from ${s.shopName}\n" +
                        "Exported: ${FormatUtils.dateTime(s.exportedAtEpochMs)}\n\n" +
                        "• ${s.productCount} products\n" +
                        "• ${s.saleCount} sales\n" +
                        "• ${s.expenseCount} expenses\n" +
                        "• ${s.customerCount} customers\n" +
                        "• ${s.supplierCount} suppliers\n\n" +
                        "Records will be merged safely into your cloud database."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRestoreBackup(backup)
                        pendingRestore = null
                    },
                    enabled = !isBusy,
                ) { Text("Restore Now") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CurrencyPickerDialog(
    selectedSymbol: String,
    onSelect: (AppCurrency) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val selectedCurrency = remember(selectedSymbol) {
        GroceryDefaults.findCurrencyBySymbol(selectedSymbol)
    }
    val filtered = remember(query) {
        val q = query.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) {
            GroceryDefaults.currencies
        } else {
            GroceryDefaults.currencies.filter { item ->
                item.code.lowercase(Locale.getDefault()).contains(q) ||
                    item.name.lowercase(Locale.getDefault()).contains(q) ||
                    item.symbol.lowercase(Locale.getDefault()).contains(q)
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Select Currency", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Changes display symbols only",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_currency_dialog_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close currency selector")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search PKR, USD, Riyal, Euro…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("currency_search_input"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No matching currency found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(filtered, key = { it.code }) { item ->
                            val isSelected = item.code == selectedCurrency.code
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    Color.Transparent
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelect(item) }
                                    .testTag("currency_option_${item.code}"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 48.dp, height = 34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = item.symbol,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.code} – ${item.symbol}",
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

