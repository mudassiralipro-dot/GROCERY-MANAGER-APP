package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.FormatUtils
import com.example.data.Product
import com.example.data.Sale
import com.example.data.ShopProfile
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.KpiCard
import com.example.ui.components.LedgerCard
import com.example.ui.components.SaleSummaryIconBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.semanticColors

@Composable
fun DashboardScreen(
    profile: ShopProfile,
    productsState: UiState<List<Product>>,
    salesState: UiState<List<Sale>>,
    expensesState: UiState<List<Expense>>,
    customersState: UiState<List<Customer>>,
    onOpenPos: () -> Unit,
    onOpenProducts: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenSales: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenSuppliers: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenBackup: () -> Unit,
    onViewSale: (Sale) -> Unit,
) {
    val sym = profile.currencySymbol
    val semantic = MaterialTheme.semanticColors

    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val sales = (salesState as? UiState.Success)?.data.orEmpty()
    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()

    val isLoading = productsState is UiState.Loading || salesState is UiState.Loading || expensesState is UiState.Loading
    val firstError = listOfNotNull(
        (productsState as? UiState.Error)?.message,
        (salesState as? UiState.Error)?.message,
        (expensesState as? UiState.Error)?.message,
    ).firstOrNull()

    val todaySales = remember(sales) { sales.filter { FormatUtils.isToday(it.saleDateEpochMs) } }
    val todayExpenses = remember(expenses) { expenses.filter { FormatUtils.isToday(it.expenseDateEpochMs) } }

    val todayRevenue = remember(todaySales) { todaySales.sumOf { it.totalAmount } }
    val todayGrossProfit = remember(todaySales) { todaySales.sumOf { it.totalProfit } }
    val todayExpenseTotal = remember(todayExpenses) { todayExpenses.sumOf { it.amount } }
    val todayNetProfit = todayGrossProfit - todayExpenseTotal

    val totalUnitsInStock = remember(products) { products.sumOf { it.quantity } }
    val stockCostValue = remember(products) { products.sumOf { it.stockValue } }
    val lowStockCount = remember(products) { products.count { it.lowStock } }
    val outOfStockCount = remember(products) { products.count { it.outOfStock } }
    val customerDueTotal = remember(customers) { customers.sumOf { it.outstandingBalance } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (isLoading) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
        }

        if (firstError != null) {
            item { ErrorBanner(message = firstError) }
        }

        // Hero Banner Card with generated editorial grocery pattern
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_dashboard_banner),
                        contentDescription = stringResource(R.string.cd_dashboard_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.shopName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Today's Sales",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.78f),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.18f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = stringResource(R.string.cd_sync),
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Live",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = FormatUtils.money(todayRevenue, sym),
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "${todaySales.size} bill${if (todaySales.size == 1) "" else "s"} today · Gross profit ${FormatUtils.money(todayGrossProfit, sym)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = onOpenPos,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_new_bill_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PointOfSale,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "New POS Bill",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }

        // Low / Out of stock alert banner
        if (lowStockCount > 0 || outOfStockCount > 0) {
            item {
                Surface(
                    onClick = onOpenAlerts,
                    shape = RoundedCornerShape(18.dp),
                    color = if (outOfStockCount > 0) semantic.dangerContainer else semantic.warningContainer,
                    border = BorderStroke(
                        1.dp,
                        (if (outOfStockCount > 0) semantic.danger else semantic.warning).copy(alpha = 0.35f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_alert_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    (if (outOfStockCount > 0) semantic.danger else semantic.warning).copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (outOfStockCount > 0) semantic.danger else semantic.warning,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Inventory attention needed",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (outOfStockCount > 0) semantic.danger else semantic.warning,
                            )
                            val parts = buildList {
                                if (outOfStockCount > 0) add("$outOfStockCount out of stock")
                                if (lowStockCount > 0) add("$lowStockCount low stock")
                            }.joinToString(" · ")
                            Text(
                                text = "$parts. Tap to restock.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = if (outOfStockCount > 0) semantic.danger else semantic.warning,
                        )
                    }
                }
            }
        }

        // 2x2 KPI Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KpiCard(
                        title = "Net Profit (Today)",
                        value = FormatUtils.compactMoney(todayNetProfit, sym),
                        subtitle = if (todayNetProfit >= 0) "After expenses" else "Loss today",
                        icon = Icons.Rounded.TrendingUp,
                        tint = if (todayNetProfit >= 0) semantic.profit else semantic.danger,
                        containerTint = if (todayNetProfit >= 0) semantic.profitContainer else semantic.dangerContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenReports,
                    )
                    KpiCard(
                        title = "Expenses (Today)",
                        value = FormatUtils.compactMoney(todayExpenseTotal, sym),
                        subtitle = "${todayExpenses.size} recorded",
                        icon = Icons.Rounded.Payments,
                        tint = MaterialTheme.colorScheme.secondary,
                        containerTint = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenExpenses,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KpiCard(
                        title = "Available Stock",
                        value = "${products.size} items",
                        subtitle = "${FormatUtils.qty(totalUnitsInStock)} qty · ${FormatUtils.compactMoney(stockCostValue, sym)}",
                        icon = Icons.Rounded.Inventory2,
                        tint = MaterialTheme.colorScheme.primary,
                        containerTint = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenProducts,
                    )
                    KpiCard(
                        title = "Customer Credit",
                        value = FormatUtils.compactMoney(customerDueTotal, sym),
                        subtitle = "${customers.count { it.outstandingBalance > 0.01 }} pending",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        tint = semantic.info,
                        containerTint = semantic.infoContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenCustomers,
                    )
                }
            }
        }

        // Quick Actions Grid (every core feature 1 tap away)
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile("Products", Icons.Rounded.Inventory2, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f), onOpenProducts)
                    QuickActionTile("Expenses", Icons.Rounded.Payments, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f), onOpenExpenses)
                    QuickActionTile("Customers", Icons.Rounded.People, semantic.infoContainer, semantic.info, Modifier.weight(1f), onOpenCustomers)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile("Suppliers", Icons.Rounded.LocalShipping, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Modifier.weight(1f), onOpenSuppliers)
                    QuickActionTile("Reports", Icons.Rounded.Assessment, semantic.profitContainer, semantic.profit, Modifier.weight(1f), onOpenReports)
                    QuickActionTile("Backup", Icons.Rounded.CloudDone, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f), onOpenBackup)
                }
            }
        }

        // Today's Transactions
        item {
            SectionHeader(
                title = "Today's Transactions",
                actionLabel = if (sales.isNotEmpty()) "All Sales" else null,
                onAction = onOpenSales,
            )
        }

        if (todaySales.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No bills yet today",
                    subtitle = if (products.isEmpty()) {
                        "Add your grocery products first, then create fast POS bills with receipts."
                    } else {
                        "Tap New POS Bill to ring up your first sale of the day."
                    },
                    actionLabel = if (products.isEmpty()) "Add First Product" else "Start Billing",
                    onAction = if (products.isEmpty()) onOpenProducts else onOpenPos,
                )
            }
        } else {
            items(todaySales.take(10), key = { it.id }) { sale ->
                LedgerCard(onClick = { onViewSale(sale) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SaleSummaryIconBadge(sale.paymentMethodEnum.label)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sale.customerName?.takeIf { it.isNotBlank() } ?: "Walk-in Customer",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${sale.receiptNumber} · ${FormatUtils.time(sale.saleDateEpochMs)} · ${sale.paymentMethodEnum.label}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = FormatUtils.money(sale.totalAmount, sym),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${sale.items.size} item${if (sale.items.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .heightIn(min = 82.dp)
            .testTag("quick_action_${label.lowercase()}"),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
