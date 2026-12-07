package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import com.example.data.AdminRepository
import com.example.model.AppNotification
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.Employee
import com.example.model.FieldTask
import com.example.model.NotificationTargetType
import com.example.model.Retailer
import com.example.model.SalesTransaction
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.model.TransactionType
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyInfo
import com.example.util.ReportExporter
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun OperationsScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    employees: List<Employee>,
    retailers: List<Retailer>,
    attendance: List<AttendanceRecord>,
    transactions: List<SalesTransaction>,
    tasks: List<FieldTask>,
    notifications: List<AppNotification>,
    isBusy: Boolean,
    onRecordAttendance: (
        employee: Employee,
        dateKey: String,
        status: AttendanceStatus,
        address: String?,
        lat: Double?,
        lng: Double?,
        markCheckOut: Boolean,
        notes: String?,
        onDone: () -> Unit
    ) -> Unit,
    onRecordTransaction: (
        type: TransactionType,
        category: String,
        amount: Double,
        commission: Double,
        employee: Employee,
        retailer: Retailer,
        referenceNumber: String,
        dateKey: String,
        receiptUri: Uri?,
        onDone: () -> Unit
    ) -> Unit,
    onSaveTask: (
        existing: FieldTask?,
        title: String,
        description: String,
        employee: Employee,
        retailer: Retailer?,
        priority: TaskPriority,
        status: TaskStatus,
        dueDateKey: String,
        onDone: () -> Unit
    ) -> Unit,
    onUpdateTaskStatus: (FieldTask, TaskStatus) -> Unit,
    onSendNotification: (
        title: String,
        message: String,
        targetType: NotificationTargetType,
        targetEmployee: Employee?,
        relatedTaskId: String?,
        onDone: () -> Unit
    ) -> Unit
) {
    val tabs = listOf("Attendance", "Sales & Recharge", "Tasks", "Notifications")
    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
            edgePadding = 16.dp
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { onSelectTab(index) },
                    text = { Text(title, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        when (selectedTab) {
            0 -> AttendanceTab(
                employees = employees,
                attendance = attendance,
                isBusy = isBusy,
                onRecordAttendance = onRecordAttendance
            )
            1 -> SalesAndRechargeTab(
                employees = employees,
                retailers = retailers,
                transactions = transactions,
                isBusy = isBusy,
                onRecordTransaction = onRecordTransaction
            )
            2 -> TasksTab(
                employees = employees,
                retailers = retailers,
                tasks = tasks,
                isBusy = isBusy,
                onSaveTask = onSaveTask,
                onUpdateTaskStatus = onUpdateTaskStatus,
                onSendTaskReminder = { task, emp ->
                    onSendNotification(
                        "Task Reminder: ${task.title}",
                        "Due ${task.dueDateKey} (${task.priorityEnum.label} priority). ${task.description}",
                        NotificationTargetType.TASK_REMINDER,
                        emp,
                        task.id,
                        {}
                    )
                }
            )
            else -> NotificationsTab(
                employees = employees,
                notifications = notifications,
                isBusy = isBusy,
                onSendNotification = onSendNotification
            )
        }
    }
}

@Composable
private fun AttendanceTab(
    employees: List<Employee>,
    attendance: List<AttendanceRecord>,
    isBusy: Boolean,
    onRecordAttendance: (
        employee: Employee,
        dateKey: String,
        status: AttendanceStatus,
        address: String?,
        lat: Double?,
        lng: Double?,
        markCheckOut: Boolean,
        notes: String?,
        onDone: () -> Unit
    ) -> Unit
) {
    var todayOnly by remember { mutableStateOf(true) }
    var showLogDialog by remember { mutableStateOf(false) }
    val today = remember { AdminRepository.todayDateKey() }

    val displayed = remember(attendance, todayOnly, today) {
        if (todayOnly) attendance.filter { it.dateKey == today } else attendance
    }

    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.US) }

    Scaffold(
        floatingActionButton = {
            if (employees.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showLogDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("log_attendance_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Log Attendance")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = todayOnly,
                    onClick = { todayOnly = true },
                    label = { Text("Today ($today)") }
                )
                FilterChip(
                    selected = !todayOnly,
                    onClick = { todayOnly = false },
                    label = { Text("All Reports (${attendance.size})") }
                )
            }
            Spacer(Modifier.height(8.dp))

            if (displayed.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.EventAvailable, null, Modifier.size(46.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        Text("No attendance records", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Check-in/check-out records with consent-based GPS appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayed, key = { it.id }) { rec ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${rec.employeeName} (${rec.employeeCode})", style = MaterialTheme.typography.titleSmall)
                                        Text(rec.dateKey, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Surface(
                                        color = when (rec.attendanceStatusEnum) {
                                            AttendanceStatus.PRESENT -> EmeraldContainer
                                            AttendanceStatus.LATE, AttendanceStatus.HALF_DAY -> AmberContainer
                                            AttendanceStatus.ABSENT -> MaterialTheme.colorScheme.errorContainer
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = rec.attendanceStatusEnum.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (rec.attendanceStatusEnum) {
                                                AttendanceStatus.PRESENT -> EmeraldTertiary
                                                AttendanceStatus.LATE, AttendanceStatus.HALF_DAY -> AmberWarning
                                                AttendanceStatus.ABSENT -> MaterialTheme.colorScheme.error
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Text(
                                        text = "In: ${rec.checkInTime?.toDate()?.let { timeFmt.format(it) } ?: "--"}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily)
                                    )
                                    Text(
                                        text = "Out: ${rec.checkOutTime?.toDate()?.let { timeFmt.format(it) } ?: "Active"}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (rec.locationConsentVerified) Icons.Filled.VerifiedUser else Icons.Filled.LocationOn,
                                        null,
                                        Modifier.size(14.dp),
                                        tint = if (rec.locationConsentVerified) EmeraldTertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (rec.locationConsentVerified) {
                                            rec.checkInAddress?.takeIf { it.isNotBlank() }
                                                ?: rec.checkInLat?.let { lat -> "GPS: %.4f, %.4f (Consent Verified)".format(lat, rec.checkInLng ?: 0.0) }
                                                ?: "Consent Verified"
                                        } else {
                                            "Location skipped (employee consent not granted)"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogDialog && employees.isNotEmpty()) {
        LogAttendanceDialog(
            employees = employees,
            isBusy = isBusy,
            onDismiss = { showLogDialog = false },
            onSave = { emp, dateKey, status, address, lat, lng, checkOut, notes ->
                onRecordAttendance(emp, dateKey, status, address, lat, lng, checkOut, notes) {
                    showLogDialog = false
                }
            }
        )
    }
}

@Composable
private fun SalesAndRechargeTab(
    employees: List<Employee>,
    retailers: List<Retailer>,
    transactions: List<SalesTransaction>,
    isBusy: Boolean,
    onRecordTransaction: (
        type: TransactionType,
        category: String,
        amount: Double,
        commission: Double,
        employee: Employee,
        retailer: Retailer,
        referenceNumber: String,
        dateKey: String,
        receiptUri: Uri?,
        onDone: () -> Unit
    ) -> Unit
) {
    var filterType by remember { mutableStateOf<TransactionType?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(transactions, filterType) {
        if (filterType == null) transactions else transactions.filter { it.typeEnum == filterType }
    }
    val totalSales = remember(transactions) {
        transactions.filter { it.typeEnum == TransactionType.SALE }.sumOf { it.amount }
    }
    val totalRecharge = remember(transactions) {
        transactions.filter { it.typeEnum == TransactionType.RECHARGE }.sumOf { it.amount }
    }

    Scaffold(
        floatingActionButton = {
            if (employees.isNotEmpty() && retailers.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("add_transaction_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Record Sale or Recharge")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Total Sales", style = MaterialTheme.typography.labelSmall)
                        Text(
                            ReportExporter.formatCurrency(totalSales),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    color = EmeraldContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Total Recharge", style = MaterialTheme.typography.labelSmall, color = EmeraldTertiary)
                        Text(
                            ReportExporter.formatCurrency(totalRecharge),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            color = EmeraldTertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filterType == null,
                    onClick = { filterType = null },
                    label = { Text("All (${transactions.size})") }
                )
                FilterChip(
                    selected = filterType == TransactionType.SALE,
                    onClick = { filterType = TransactionType.SALE },
                    label = { Text("Sales") }
                )
                FilterChip(
                    selected = filterType == TransactionType.RECHARGE,
                    onClick = { filterType = TransactionType.RECHARGE },
                    label = { Text("Recharge") }
                )
            }
            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.ReceiptLong, null, Modifier.size(46.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        Text("No sales or recharge records", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (employees.isEmpty() || retailers.isEmpty()) {
                                "Add at least one Employee and Retailer first, then record transactions."
                            } else {
                                "Tap + to log an Airtel sale or LAPU recharge."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { txn ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        color = if (txn.typeEnum == TransactionType.SALE) MaterialTheme.colorScheme.primaryContainer else EmeraldContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                if (txn.typeEnum == TransactionType.SALE) Icons.Filled.PointOfSale else Icons.Filled.Bolt,
                                                null,
                                                tint = if (txn.typeEnum == TransactionType.SALE) MaterialTheme.colorScheme.primary else EmeraldTertiary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("${txn.category} • ${txn.retailerName}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${txn.employeeName} • Ref ${txn.referenceNumber} • ${txn.dateKey}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        ReportExporter.formatCurrency(txn.amount),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                        color = if (txn.typeEnum == TransactionType.SALE) MaterialTheme.colorScheme.primary else EmeraldTertiary
                                    )
                                    Text(
                                        "Comm: ${ReportExporter.formatCurrency(txn.commission)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog && employees.isNotEmpty() && retailers.isNotEmpty()) {
        RecordTransactionDialog(
            employees = employees,
            retailers = retailers,
            isBusy = isBusy,
            onDismiss = { showAddDialog = false },
            onSave = { type, category, amount, commission, emp, ret, ref, dateKey, uri ->
                onRecordTransaction(type, category, amount, commission, emp, ret, ref, dateKey, uri) {
                    showAddDialog = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogAttendanceDialog(
    employees: List<Employee>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        employee: Employee,
        dateKey: String,
        status: AttendanceStatus,
        address: String?,
        lat: Double?,
        lng: Double?,
        markCheckOut: Boolean,
        notes: String?
    ) -> Unit
) {
    var selectedEmp by remember { mutableStateOf(employees.first()) }
    var empExpanded by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(AttendanceStatus.PRESENT) }
    var statusExpanded by remember { mutableStateOf(false) }
    var dateKey by remember { mutableStateOf(AdminRepository.todayDateKey()) }
    var address by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("") }
    var lngText by remember { mutableStateOf("") }
    var markCheckOut by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Employee Attendance") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = empExpanded, onExpandedChange = { empExpanded = !empExpanded }) {
                    OutlinedTextField(
                        value = "${selectedEmp.name} (${selectedEmp.employeeCode})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Employee") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(empExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = empExpanded, onDismissRequest = { empExpanded = false }) {
                        employees.forEach { emp ->
                            DropdownMenuItem(
                                text = { Text("${emp.name} (${emp.employeeCode})") },
                                onClick = { selectedEmp = emp; empExpanded = false }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = statusExpanded, onExpandedChange = { statusExpanded = !statusExpanded }) {
                    OutlinedTextField(
                        value = status.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Attendance Status") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(statusExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = statusExpanded, onDismissRequest = { statusExpanded = false }) {
                        AttendanceStatus.entries.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt.label) },
                                onClick = { status = opt; statusExpanded = false }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = dateKey,
                    onValueChange = { dateKey = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = if (selectedEmp.locationConsentGranted) SkyContainer else AmberContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (selectedEmp.locationConsentGranted) {
                            "Employee location consent granted. Check-in coordinates/address will be recorded."
                        } else {
                            "Employee has NOT granted location consent. Location fields will not be stored."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selectedEmp.locationConsentGranted) SkyInfo else AmberWarning,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (selectedEmp.locationConsentGranted) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Check-In Location / Beat Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = { latText = it },
                            label = { Text("Latitude") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lngText,
                            onValueChange = { lngText = it },
                            label = { Text("Longitude") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mark Check-Out Complete", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = markCheckOut, onCheckedChange = { markCheckOut = it })
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    onSave(
                        selectedEmp,
                        dateKey.trim(),
                        status,
                        address.takeIf { it.isNotBlank() },
                        latText.toDoubleOrNull(),
                        lngText.toDoubleOrNull(),
                        markCheckOut,
                        notes.takeIf { it.isNotBlank() }
                    )
                }
            ) {
                Text(if (isBusy) "Saving…" else "Save Log")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordTransactionDialog(
    employees: List<Employee>,
    retailers: List<Retailer>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        type: TransactionType,
        category: String,
        amount: Double,
        commission: Double,
        employee: Employee,
        retailer: Retailer,
        referenceNumber: String,
        dateKey: String,
        receiptUri: Uri?
    ) -> Unit
) {
    var type by remember { mutableStateOf(TransactionType.RECHARGE) }
    var category by remember { mutableStateOf("Prepaid Recharge") }
    var amountText by remember { mutableStateOf("") }
    var commissionText by remember { mutableStateOf("0") }
    var selectedEmp by remember { mutableStateOf(employees.first()) }
    var empExpanded by remember { mutableStateOf(false) }
    var selectedRet by remember { mutableStateOf(retailers.first()) }
    var retExpanded by remember { mutableStateOf(false) }
    var refNumber by remember { mutableStateOf("TXN-${System.currentTimeMillis() % 100000}") }
    var dateKey by remember { mutableStateOf(AdminRepository.todayDateKey()) }
    var receiptUri by remember { mutableStateOf<Uri?>(null) }

    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> receiptUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Sale / Recharge") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransactionType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                category = if (t == TransactionType.SALE) "SIM Activation" else "Prepaid Recharge"
                            },
                            label = { Text(t.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category (e.g. Prepaid Recharge, SIM, DTH)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount (INR) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = commissionText,
                        onValueChange = { commissionText = it },
                        label = { Text("Commission") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                ExposedDropdownMenuBox(expanded = empExpanded, onExpandedChange = { empExpanded = !empExpanded }) {
                    OutlinedTextField(
                        value = selectedEmp.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Field Employee") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(empExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = empExpanded, onDismissRequest = { empExpanded = false }) {
                        employees.forEach { emp ->
                            DropdownMenuItem(
                                text = { Text("${emp.name} (${emp.employeeCode})") },
                                onClick = { selectedEmp = emp; empExpanded = false }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = retExpanded, onExpandedChange = { retExpanded = !retExpanded }) {
                    OutlinedTextField(
                        value = selectedRet.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Retailer") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(retExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = retExpanded, onDismissRequest = { retExpanded = false }) {
                        retailers.forEach { ret ->
                            DropdownMenuItem(
                                text = { Text("${ret.name} (${ret.mobileNumber})") },
                                onClick = { selectedRet = ret; retExpanded = false }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = refNumber,
                    onValueChange = { refNumber = it },
                    label = { Text("Reference / LAPU Txn ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateKey,
                    onValueChange = { dateKey = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (receiptUri != null) "Receipt Image Attached" else "Attach Receipt Slip (Optional)")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    onSave(
                        type,
                        category,
                        amountText.toDoubleOrNull() ?: 0.0,
                        commissionText.toDoubleOrNull() ?: 0.0,
                        selectedEmp,
                        selectedRet,
                        refNumber,
                        dateKey.trim(),
                        receiptUri
                    )
                }
            ) {
                Text(if (isBusy) "Saving…" else "Submit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
