package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.ExpensePaymentMethod
import com.example.data.Sale
import com.example.data.ShopProfile
import com.example.data.Supplier
import com.example.data.SupplierTransaction
import com.example.data.SupplierTxType
import com.example.data.UiState
import com.example.ui.components.SegmentedTabBar

@Composable
fun RecordsScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    profile: ShopProfile,
    salesState: UiState<List<Sale>>,
    expensesState: UiState<List<Expense>>,
    customersState: UiState<List<Customer>>,
    suppliersState: UiState<List<Supplier>>,
    supplierTransactionsState: UiState<List<SupplierTransaction>>,
    isBusy: Boolean,
    onViewSale: (Sale) -> Unit,
    onDeleteSale: (Sale) -> Unit,
    onStartPos: () -> Unit,
    onSaveExpense: (String?, String, ExpenseCategory, Double, ExpensePaymentMethod, String?, String?, String?, Long, () -> Unit) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onSaveCustomer: (String?, String, String, String?, Double, String?, () -> Unit) -> Unit,
    onCollectCustomerPayment: (Customer, Double, () -> Unit) -> Unit,
    onDeleteCustomer: (Customer) -> Unit,
    onSaveSupplier: (String?, String, String?, String, String?, String?, () -> Unit) -> Unit,
    onRecordSupplierTx: (Supplier, SupplierTxType, Double, String?, Boolean, ExpensePaymentMethod, () -> Unit) -> Unit,
    onDeleteSupplier: (Supplier) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SegmentedTabBar(
            tabs = listOf("Sales", "Expenses", "Customers", "Suppliers"),
            selectedIndex = selectedTab,
            onSelect = onSelectTab,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )

        when (selectedTab) {
            0 -> SalesRecordsTab(
                profile = profile,
                salesState = salesState,
                onViewSale = onViewSale,
                onDeleteSale = onDeleteSale,
                onStartPos = onStartPos,
            )
            1 -> ExpensesRecordsTab(
                profile = profile,
                expensesState = expensesState,
                suppliersState = suppliersState,
                isBusy = isBusy,
                onSaveExpense = onSaveExpense,
                onDeleteExpense = onDeleteExpense,
            )
            2 -> CustomersRecordsTab(
                profile = profile,
                customersState = customersState,
                salesState = salesState,
                isBusy = isBusy,
                onSaveCustomer = onSaveCustomer,
                onCollectPayment = onCollectCustomerPayment,
                onDeleteCustomer = onDeleteCustomer,
                onViewSale = onViewSale,
            )
            else -> SuppliersRecordsTab(
                profile = profile,
                suppliersState = suppliersState,
                transactionsState = supplierTransactionsState,
                isBusy = isBusy,
                onSaveSupplier = onSaveSupplier,
                onRecordTx = onRecordSupplierTx,
                onDeleteSupplier = onDeleteSupplier,
            )
        }
    }
}
