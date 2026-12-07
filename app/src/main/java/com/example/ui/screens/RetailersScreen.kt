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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Employee
import com.example.model.Retailer
import com.example.model.SalesTransaction
import com.example.model.TransactionType
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.MonoFontFamily
import com.example.util.ReportExporter

private enum class RetailerFilter(val label: String) {
    ALL("All"),
    ASSIGNED("Assigned"),
    UNASSIGNED("Unassigned")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetailersScreen(
    retailers: List<Retailer>,
    employees: List<Employee>,
    transactions: List<SalesTransaction>,
    isBusy: Boolean,
    onSaveRetailer: (
        existing: Retailer?,
        name: String,
        mobile: String,
        address: String,
        outletCode: String?,
        assignedEmployee: Employee?,
        active: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteRetailer: (Retailer) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(RetailerFilter.ALL) }
    var editingRetailer by remember { mutableStateOf<Retailer?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Retailer?>(null) }
    var historyTarget by remember { mutableStateOf<Retailer?>(null) }

    val filtered = remember(retailers, searchQuery, selectedFilter) {
        retailers.filter { ret ->
            val matchesFilter = when (selectedFilter) {
                RetailerFilter.ALL -> true
                RetailerFilter.ASSIGNED -> !ret.assignedEmployeeId.isNullOrBlank()
                RetailerFilter.UNASSIGNED -> ret.assignedEmployeeId.isNullOrBlank()
            }
            val q = searchQuery.trim()
            val matchesSearch = q.isBlank() ||
                ret.name.contains(q, ignoreCase = true) ||
                ret.mobileNumber.contains(q, ignoreCase = true) ||
                ret.address.contains(q, ignoreCase = true) ||
                (ret.assignedEmployeeName?.contains(q, ignoreCase = true) == true)
            matchesFilter && matchesSearch
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingRetailer = null
                    showFormDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_retailer_fab")
            ) {
                Icon(Icons.Filled.AddBusiness, contentDescription = "Add Retailer")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text("Search retailer, mobile, address, or employee…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("retailer_search_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RetailerFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        RetailerFilter.ALL -> retailers.size
                        RetailerFilter.ASSIGNED -> retailers.count { !it.assignedEmployeeId.isNullOrBlank() }
                        RetailerFilter.UNASSIGNED -> retailers.count { it.assignedEmployeeId.isNullOrBlank() }
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text("${filter.label} ($count)") }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (retailers.isEmpty()) "No Airtel retailers registered" else "No matching retailers",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap + to add a POS retailer and assign them to a field executive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { retailer ->
                        RetailerCard(
                            retailer = retailer,
                            onEdit = {
                                editingRetailer = retailer
                                showFormDialog = true
                            },
                            onDelete = { deleteTarget = retailer },
                            onHistory = { historyTarget = retailer }
                        )
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        RetailerFormDialog(
            existing = editingRetailer,
            employees = employees,
            isBusy = isBusy,
            onDismiss = { showFormDialog = false },
            onSave = { name, mobile, address, outletCode, assignedEmp, active ->
                onSaveRetailer(
                    editingRetailer,
                    name,
                    mobile,
                    address,
                    outletCode,
                    assignedEmp,
                    active
                ) {
                    showFormDialog = false
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Retailer") },
            text = { Text("Remove ${target.name} (${target.mobileNumber}) from the retailer directory?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRetailer(target)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    historyTarget?.let { target ->
        val retailerTxns = transactions.filter { it.retailerId == target.id }
        ModalBottomSheet(onDismissRequest = { historyTarget = null }) {
            RetailerHistorySheet(retailer = target, transactions = retailerTxns)
        }
    }
}

@Composable
private fun RetailerCard(
    retailer: Retailer,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onHistory: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = retailer.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!retailer.outletCode.isNullOrBlank()) {
                        Text(
                            text = "Code: ${retailer.outletCode}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = if (retailer.active) EmeraldContainer else AmberContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (retailer.active) "Active" else "Inactive",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (retailer.active) EmeraldTertiary else AmberWarning,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Phone, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(retailer.mobileNumber, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.LocationOn, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(
                    retailer.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Person, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = retailer.assignedEmployeeName?.let { "Assigned to $it" } ?: "Unassigned",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (retailer.assignedEmployeeName != null) MaterialTheme.colorScheme.primary else AmberWarning
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Sales: ${ReportExporter.formatCurrency(retailer.totalSalesAmount)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                )
                Text(
                    text = "Recharge: ${ReportExporter.formatCurrency(retailer.totalRechargeAmount)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = EmeraldTertiary
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Edit, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onHistory,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.History, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("History", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun RetailerHistorySheet(
    retailer: Retailer,
    transactions: List<SalesTransaction>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(text = retailer.name, style = MaterialTheme.typography.titleLarge)
        Text(
            text = "${retailer.mobileNumber} • ${retailer.address}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PerfStatCard("Lifetime Sales", ReportExporter.formatCurrency(retailer.totalSalesAmount), Modifier.weight(1f))
            PerfStatCard("Lifetime Recharge", ReportExporter.formatCurrency(retailer.totalRechargeAmount), Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text("Transaction Ledger (${transactions.size})", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        if (transactions.isEmpty()) {
            Text(
                text = "No sales or recharge transactions recorded for this retailer yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                modifier = Modifier.height(260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(transactions, key = { it.id }) { txn ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${txn.typeEnum.label} • ${txn.category}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${txn.employeeName} • ${txn.dateKey} • ${txn.referenceNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                ReportExporter.formatCurrency(txn.amount),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                color = if (txn.typeEnum == TransactionType.SALE) MaterialTheme.colorScheme.primary else EmeraldTertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PerfStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RetailerFormDialog(
    existing: Retailer?,
    employees: List<Employee>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        mobile: String,
        address: String,
        outletCode: String?,
        assignedEmployee: Employee?,
        active: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var mobile by remember { mutableStateOf(existing?.mobileNumber ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var outletCode by remember { mutableStateOf(existing?.outletCode ?: "") }
    var selectedEmployee by remember {
        mutableStateOf(employees.firstOrNull { it.id == existing?.assignedEmployeeId })
    }
    var empExpanded by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(existing?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Retailer" else "Edit Retailer") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Retailer / Shop Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Shop Address *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = outletCode,
                    onValueChange = { outletCode = it },
                    label = { Text("Airtel Outlet / LAPU Code (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(
                    expanded = empExpanded,
                    onExpandedChange = { empExpanded = !empExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedEmployee?.let { "${it.name} (${it.employeeCode})" } ?: "Unassigned",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Assign to Field Employee") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = empExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = empExpanded,
                        onDismissRequest = { empExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Unassigned") },
                            onClick = {
                                selectedEmployee = null
                                empExpanded = false
                            }
                        )
                        employees.forEach { emp ->
                            DropdownMenuItem(
                                text = { Text("${emp.name} (${emp.employeeCode})") },
                                onClick = {
                                    selectedEmployee = emp
                                    empExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Retailer Active", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    onSave(
                        name,
                        mobile,
                        address,
                        outletCode.takeIf { it.isNotBlank() },
                        selectedEmployee,
                        active
                    )
                },
                modifier = Modifier.testTag("save_retailer_button")
            ) {
                Text(if (isBusy) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
