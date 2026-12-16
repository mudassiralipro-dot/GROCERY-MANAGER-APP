package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.FirebaseSafety
import com.example.data.GroceryRepository
import com.example.data.Sale
import com.example.data.ShopProfile
import com.example.data.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.ReceiptDialog
import com.example.ui.components.StartupErrorScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.screens.StockScreen
import com.google.firebase.auth.FirebaseAuth

private enum class MainDest(
    val labelRes: Int,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    HOME(R.string.nav_home, "Dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    POS(R.string.nav_pos, "POS Billing", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale, "nav_pos"),
    STOCK(R.string.nav_stock, "Stock & Products", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_stock"),
    RECORDS(R.string.nav_records, "Records", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_records"),
    MORE(R.string.nav_more, "Reports & Backup", Icons.Rounded.Assessment, Icons.Outlined.Assessment, "nav_more"),
}

@Composable
fun GroceryApp(retryToken: Int = 0) {
    val context = LocalContext.current
    var initRetryCount by remember(retryToken) { mutableIntStateOf(0) }
    val auth = remember(context, retryToken, initRetryCount) {
        FirebaseSafety.safeAuth(context)
    }

    if (auth == null) {
        StartupErrorScreen(
            title = "Cloud service unavailable",
            message = FirebaseSafety.lastInitError
                ?: "Firebase Authentication could not be initialized on this device.",
            hints = listOf(
                "Ensure app/google-services.json is included when building this APK.",
                "Verify Google Play services is enabled and up to date.",
                "Tap Try Again to re-check initialization.",
            ),
            onRetry = { initRetryCount++ },
        )
        return
    }

    var currentUser by remember(auth) {
        mutableStateOf(
            try {
                auth.currentUser
            } catch (_: Exception) {
                null
            }
        )
    }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = try {
                firebaseAuth.currentUser
            } catch (_: Exception) {
                null
            }
        }
        try {
            auth.addAuthStateListener(listener)
        } catch (_: Exception) {
            // Keep running with current user snapshot if listener registration fails
        }
        onDispose {
            try {
                auth.removeAuthStateListener(listener)
            } catch (_: Exception) {
                // Ignore cleanup failure during teardown
            }
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = try {
                    auth.currentUser
                } catch (_: Exception) {
                    null
                }
            }
        )
    } else {
        key(user.uid) {
            AuthenticatedShopShell(
                auth = auth,
                currentUserId = user.uid,
                userEmail = user.email,
                userDisplayName = user.displayName,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShopShell(
    auth: FirebaseAuth,
    currentUserId: String,
    userEmail: String?,
    userDisplayName: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { FirebaseSafety.safeCredentialManager(context) }
    var dbRetryCount by remember { mutableIntStateOf(0) }

    val firestoreResult = remember(context, currentUserId, dbRetryCount) {
        val databaseId = FirebaseSafety.resolveDatabaseId(context)
        FirebaseSafety.safeFirestore(context, databaseId)
    }

    val db = firestoreResult.getOrNull()
    if (db == null) {
        val err = firestoreResult.exceptionOrNull()
        StartupErrorScreen(
            title = "Database unavailable",
            message = "Could not connect to your shop database. Your saved cloud data is safe.",
            details = err?.localizedMessage ?: err?.javaClass?.simpleName,
            hints = listOf(
                "Check your internet connection and Google Play services.",
                "Ensure this APK was built with the matching google-services.json file.",
                "Tap Try Again or sign out and sign back in.",
            ),
            onRetry = { dbRetryCount++ },
            secondaryActionLabel = "Sign Out",
            onSecondaryAction = {
                signOutUser(credentialManager = credentialManager, scope = scope, context = context)
            },
        )
        return
    }

    val vm: GroceryViewModel = viewModel(
        key = "${currentUserId}_$dbRetryCount",
        factory = viewModelFactory {
            initializer {
                GroceryViewModel(
                    repository = GroceryRepository(db = db, auth = auth),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName ?: "",
                )
            }
        },
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val productsState by vm.productsState.collectAsStateWithLifecycle()
    val salesState by vm.salesState.collectAsStateWithLifecycle()
    val expensesState by vm.expensesState.collectAsStateWithLifecycle()
    val customersState by vm.customersState.collectAsStateWithLifecycle()
    val suppliersState by vm.suppliersState.collectAsStateWithLifecycle()
    val supplierTxState by vm.supplierTransactionsState.collectAsStateWithLifecycle()
    val movementsState by vm.stockMovementsState.collectAsStateWithLifecycle()
    val cart by vm.cart.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val completedSale by vm.lastCompletedSale.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: ShopProfile(userId = currentUserId)
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val alertCount = remember(products) { products.count { it.outOfStock || it.lowStock } }

    var currentDest by remember { mutableStateOf(MainDest.HOME) }
    var stockTab by remember { mutableIntStateOf(0) }
    var recordsTab by remember { mutableIntStateOf(0) }
    var moreTab by remember { mutableIntStateOf(0) }
    var addProductSignal by remember { mutableIntStateOf(0) }
    var viewingSale by remember { mutableStateOf<Sale?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back press on secondary tabs returns to Home Dashboard
    BackHandler(enabled = currentDest != MainDest.HOME) {
        currentDest = MainDest.HOME
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_grocery_logo),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    MainDest.entries.forEach { dest ->
                        val selected = currentDest == dest
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentDest = dest },
                            icon = {
                                NavIconWithBadge(
                                    dest = dest,
                                    selected = selected,
                                    cartCount = cart.size,
                                    alertCount = alertCount,
                                )
                            },
                            label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                            modifier = Modifier.testTag(dest.tag),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!useRail) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_grocery_logo),
                                        contentDescription = stringResource(R.string.cd_app_logo),
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(9.dp)),
                                        contentScale = ContentScale.Crop,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                }
                                Text(
                                    text = if (currentDest == MainDest.HOME) profile.shopName else currentDest.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            tonalElevation = 3.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            MainDest.entries.forEach { dest ->
                                val selected = currentDest == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentDest = dest },
                                    icon = {
                                        NavIconWithBadge(
                                            dest = dest,
                                            selected = selected,
                                            cartCount = cart.size,
                                            alertCount = alertCount,
                                        )
                                    },
                                    label = {
                                        Text(
                                            stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                    modifier = Modifier.testTag(dest.tag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    when (currentDest) {
                        MainDest.HOME -> DashboardScreen(
                            profile = profile,
                            productsState = productsState,
                            salesState = salesState,
                            expensesState = expensesState,
                            customersState = customersState,
                            onOpenPos = { currentDest = MainDest.POS },
                            onOpenProducts = {
                                stockTab = 0
                                currentDest = MainDest.STOCK
                            },
                            onOpenAlerts = {
                                stockTab = 1
                                currentDest = MainDest.STOCK
                            },
                            onOpenSales = {
                                recordsTab = 0
                                currentDest = MainDest.RECORDS
                            },
                            onOpenExpenses = {
                                recordsTab = 1
                                currentDest = MainDest.RECORDS
                            },
                            onOpenCustomers = {
                                recordsTab = 2
                                currentDest = MainDest.RECORDS
                            },
                            onOpenSuppliers = {
                                recordsTab = 3
                                currentDest = MainDest.RECORDS
                            },
                            onOpenReports = {
                                moreTab = 0
                                currentDest = MainDest.MORE
                            },
                            onOpenBackup = {
                                moreTab = 1
                                currentDest = MainDest.MORE
                            },
                            onViewSale = { viewingSale = it },
                        )

                        MainDest.POS -> PosScreen(
                            profile = profile,
                            productsState = productsState,
                            customersState = customersState,
                            cart = cart,
                            isBusy = isBusy,
                            onAddToCart = { vm.addToCart(it) },
                            onUpdateCartQty = { id, qty -> vm.updateCartQuantity(id, qty) },
                            onRemoveFromCart = { vm.removeFromCart(it) },
                            onClearCart = { vm.clearCart() },
                            onCheckout = { discount, taxRate, paid, method, customer, notes, onDone ->
                                vm.completeSale(discount, taxRate, paid, method, customer, notes, onDone)
                            },
                            onGoToAddProduct = {
                                stockTab = 0
                                currentDest = MainDest.STOCK
                                addProductSignal++
                            },
                        )

                        MainDest.STOCK -> StockScreen(
                            selectedTab = stockTab,
                            onSelectTab = { stockTab = it },
                            openAddProductSignal = addProductSignal,
                            onConsumeAddProductSignal = { addProductSignal = 0 },
                            profile = profile,
                            productsState = productsState,
                            suppliersState = suppliersState,
                            stockMovementsState = movementsState,
                            isBusy = isBusy,
                            onSaveProduct = { id, name, cat, buy, sell, qty, unit, alert, code, sid, sname, prevQty, ok ->
                                vm.saveProduct(id, name, cat, buy, sell, qty, unit, alert, code, sid, sname, prevQty, ok)
                            },
                            onAdjustStock = { product, newQty, reason, ref, ok ->
                                vm.adjustStock(product, newQty, reason, ref, ok)
                            },
                            onDeleteProduct = { vm.deleteProduct(it) },
                        )

                        MainDest.RECORDS -> RecordsScreen(
                            selectedTab = recordsTab,
                            onSelectTab = { recordsTab = it },
                            profile = profile,
                            salesState = salesState,
                            expensesState = expensesState,
                            customersState = customersState,
                            suppliersState = suppliersState,
                            supplierTransactionsState = supplierTxState,
                            isBusy = isBusy,
                            onViewSale = { viewingSale = it },
                            onDeleteSale = { vm.deleteSale(it) },
                            onStartPos = { currentDest = MainDest.POS },
                            onSaveExpense = { id, t, cat, amt, m, sid, sname, n, dt, ok ->
                                vm.saveExpense(id, t, cat, amt, m, sid, sname, n, dt, ok)
                            },
                            onDeleteExpense = { vm.deleteExpense(it) },
                            onSaveCustomer = { id, name, phone, addr, due, n, ok ->
                                vm.saveCustomer(id, name, phone, addr, due, n, ok)
                            },
                            onCollectCustomerPayment = { c, amt, ok -> vm.collectCustomerPayment(c, amt, ok) },
                            onDeleteCustomer = { vm.deleteCustomer(it) },
                            onSaveSupplier = { id, name, contact, phone, addr, n, ok ->
                                vm.saveSupplier(id, name, contact, phone, addr, n, ok)
                            },
                            onRecordSupplierTx = { s, type, amt, desc, also, m, ok ->
                                vm.recordSupplierTransaction(s, type, amt, desc, also, m, ok)
                            },
                            onDeleteSupplier = { vm.deleteSupplier(it) },
                        )

                        MainDest.MORE -> MoreScreen(
                            selectedTab = moreTab,
                            onSelectTab = { moreTab = it },
                            userEmail = userEmail,
                            userDisplayName = userDisplayName,
                            profile = profile,
                            productsState = productsState,
                            salesState = salesState,
                            expensesState = expensesState,
                            customersState = customersState,
                            suppliersState = suppliersState,
                            isBusy = isBusy,
                            onSaveShopProfile = { sName, owner, ph, addr, cur, low, tax, foot ->
                                vm.saveShopProfile(sName, owner, ph, addr, cur, low, tax, foot)
                            },
                            onChangeCurrency = { vm.updateCurrency(it) },
                            onBuildBackupJson = { vm.buildBackupJson() },
                            onBackupExported = { vm.onBackupExported() },
                            onRestoreBackup = { vm.restoreBackup(it) },
                            onNotify = { vm.notifyMessage(it) },
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    context = context,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    // Completed POS Receipt Dialog
    completedSale?.let { sale ->
        ReceiptDialog(
            sale = sale,
            profile = profile,
            onDismiss = { vm.dismissCompletedSale() },
        )
    }

    // Viewing past Receipt Dialog
    viewingSale?.let { sale ->
        ReceiptDialog(
            sale = sale,
            profile = profile,
            onDismiss = { viewingSale = null },
        )
    }
}

@Composable
private fun NavIconWithBadge(
    dest: MainDest,
    selected: Boolean,
    cartCount: Int,
    alertCount: Int,
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    val badgeCount = when (dest) {
        MainDest.POS -> cartCount
        MainDest.STOCK -> alertCount
        else -> 0
    }
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (badgeCount > 99) "99+" else badgeCount.toString())
                }
            },
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
    }
}
