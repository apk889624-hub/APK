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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.Employee
import com.example.model.EmployeePerformanceSummary
import com.example.model.EmployeeRole
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.MonoFontFamily
import com.example.util.ReportExporter

private enum class EmployeeFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    INACTIVE("Inactive")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeesScreen(
    employees: List<Employee>,
    performanceList: List<EmployeePerformanceSummary>,
    isBusy: Boolean,
    generateNextCode: () -> String,
    onSaveEmployee: (
        existing: Employee?,
        code: String,
        name: String,
        email: String,
        phone: String,
        territory: String,
        role: EmployeeRole,
        active: Boolean,
        locationConsent: Boolean,
        salesTarget: Double,
        rechargeTarget: Double,
        linkedUid: String?,
        photoUri: Uri?,
        onDone: () -> Unit
    ) -> Unit,
    onToggleActive: (Employee) -> Unit,
    onResetPassword: (Employee) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(EmployeeFilter.ALL) }
    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var selectedPerformance by remember { mutableStateOf<EmployeePerformanceSummary?>(null) }
    var passwordResetTarget by remember { mutableStateOf<Employee?>(null) }

    val filtered = remember(employees, searchQuery, selectedFilter) {
        employees.filter { emp ->
            val matchesFilter = when (selectedFilter) {
                EmployeeFilter.ALL -> true
                EmployeeFilter.ACTIVE -> emp.active
                EmployeeFilter.INACTIVE -> !emp.active
            }
            val q = searchQuery.trim()
            val matchesSearch = q.isBlank() ||
                emp.name.contains(q, ignoreCase = true) ||
                emp.employeeCode.contains(q, ignoreCase = true) ||
                emp.territory.contains(q, ignoreCase = true) ||
                emp.phone.contains(q, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingEmployee = null
                    showFormDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_employee_fab")
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = "Add Employee")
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
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Search name, RPB ID, phone, territory…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("employee_search_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EmployeeFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        EmployeeFilter.ALL -> employees.size
                        EmployeeFilter.ACTIVE -> employees.count { it.active }
                        EmployeeFilter.INACTIVE -> employees.count { !it.active }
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
                            imageVector = Icons.Filled.Badge,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (employees.isEmpty()) "No field employees added yet" else "No matching employees",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap + to register an Airtel field employee with an auto-generated Employee ID.",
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
                    items(filtered, key = { it.id }) { emp ->
                        val perf = performanceList.firstOrNull { it.employee.id == emp.id }
                        EmployeeCard(
                            employee = emp,
                            performance = perf,
                            onEdit = {
                                editingEmployee = emp
                                showFormDialog = true
                            },
                            onToggleActive = { onToggleActive(emp) },
                            onResetPassword = { passwordResetTarget = emp },
                            onViewPerformance = { selectedPerformance = perf }
                        )
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        EmployeeFormDialog(
            existing = editingEmployee,
            initialCode = editingEmployee?.employeeCode ?: generateNextCode(),
            isBusy = isBusy,
            onDismiss = { showFormDialog = false },
            onSave = { code, name, email, phone, territory, role, active, consent, salesTarget, rechargeTarget, linkedUid, photoUri ->
                onSaveEmployee(
                    editingEmployee,
                    code,
                    name,
                    email,
                    phone,
                    territory,
                    role,
                    active,
                    consent,
                    salesTarget,
                    rechargeTarget,
                    linkedUid,
                    photoUri
                ) {
                    showFormDialog = false
                }
            }
        )
    }

    passwordResetTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { passwordResetTarget = null },
            title = { Text("Reset Employee Password") },
            text = {
                Text(
                    "Send a secure password reset link via Firebase Authentication to ${target.email} for ${target.name} (${target.employeeCode})? Plain-text passwords are never stored."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetPassword(target)
                        passwordResetTarget = null
                    }
                ) {
                    Text("Send Reset Link")
                }
            },
            dismissButton = {
                TextButton(onClick = { passwordResetTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    selectedPerformance?.let { summary ->
        ModalBottomSheet(onDismissRequest = { selectedPerformance = null }) {
            EmployeePerformanceSheet(summary = summary)
        }
    }
}

@Composable
private fun EmployeeCard(
    employee: Employee,
    performance: EmployeePerformanceSummary?,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onResetPassword: () -> Unit,
    onViewPerformance: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    if (!employee.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = employee.photoUrl,
                            contentDescription = employee.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = employee.name.take(2).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = employee.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = employee.employeeCode,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${employee.employeeRoleEnum.label} • ${employee.territory}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = employee.active,
                    onCheckedChange = { onToggleActive() }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Phone, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(employee.phone, style = MaterialTheme.typography.bodySmall)
                Icon(Icons.Filled.Email, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    employee.email,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (employee.active) EmeraldContainer else AmberContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (employee.active) "Active" else "Inactive",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (employee.active) EmeraldTertiary else AmberWarning,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.LocationOn,
                            null,
                            Modifier.size(13.dp),
                            tint = if (employee.locationConsentGranted) EmeraldTertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (employee.locationConsentGranted) "GPS Consent On" else "GPS Consent Off",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                if (performance != null) {
                    Text(
                        text = "Rev: ${ReportExporter.formatCurrency(performance.totalRevenue)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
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
                    onClick = onResetPassword,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.LockReset, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onViewPerformance,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Assessment, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stats", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun EmployeePerformanceSheet(summary: EmployeePerformanceSummary) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "${summary.employee.name} (${summary.employee.employeeCode})",
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "Territory: ${summary.employee.territory} • ${summary.employee.employeeRoleEnum.label}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Target Achievement", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${summary.targetAchievementPercent}%",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { (summary.targetAchievementPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PerfStatTile("Total Sales", ReportExporter.formatCurrency(summary.totalSales), Modifier.weight(1f))
            PerfStatTile("Total Recharge", ReportExporter.formatCurrency(summary.totalRecharge), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PerfStatTile("Assigned Retailers", summary.assignedRetailers.toString(), Modifier.weight(1f))
            PerfStatTile("Present Days", "${summary.presentDays} days", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PerfStatTile("Tasks Completed", summary.completedTasks.toString(), Modifier.weight(1f))
            PerfStatTile("Tasks Pending", summary.pendingTasks.toString(), Modifier.weight(1f))
        }
    }
}

@Composable
private fun PerfStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(14.dp),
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
private fun EmployeeFormDialog(
    existing: Employee?,
    initialCode: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        code: String,
        name: String,
        email: String,
        phone: String,
        territory: String,
        role: EmployeeRole,
        active: Boolean,
        locationConsent: Boolean,
        salesTarget: Double,
        rechargeTarget: Double,
        linkedUid: String?,
        photoUri: Uri?
    ) -> Unit
) {
    var code by remember { mutableStateOf(initialCode) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var territory by remember { mutableStateOf(existing?.territory ?: "") }
    var role by remember { mutableStateOf(existing?.employeeRoleEnum ?: EmployeeRole.FIELD_EXECUTIVE) }
    var roleExpanded by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(existing?.active ?: true) }
    var locationConsent by remember { mutableStateOf(existing?.locationConsentGranted ?: true) }
    var salesTarget by remember { mutableStateOf(existing?.monthlySalesTarget?.takeIf { it > 0 }?.toInt()?.toString() ?: "50000") }
    var rechargeTarget by remember { mutableStateOf(existing?.monthlyRechargeTarget?.takeIf { it > 0 }?.toInt()?.toString() ?: "30000") }
    var linkedUid by remember { mutableStateOf(existing?.uid ?: "") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> photoUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Field Employee" else "Edit Employee") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoCamera, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (photoUri != null) "Photo Selected" else "Upload Employee Photo (Optional)")
                }

                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Employee ID (Auto-Generated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Login Email ID *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Credentials Note: Never store plain-text passwords. Use 'Reset' after adding to send a Firebase Auth password setup link.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = territory,
                    onValueChange = { territory = it },
                    label = { Text("Assigned Territory / Beat *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(
                    expanded = roleExpanded,
                    onExpandedChange = { roleExpanded = !roleExpanded }
                ) {
                    OutlinedTextField(
                        value = role.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Role") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = roleExpanded,
                        onDismissRequest = { roleExpanded = false }
                    ) {
                        EmployeeRole.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    role = option
                                    roleExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = salesTarget,
                        onValueChange = { salesTarget = it },
                        label = { Text("Sales Target") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rechargeTarget,
                        onValueChange = { rechargeTarget = it },
                        label = { Text("Recharge Target") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = linkedUid,
                    onValueChange = { linkedUid = it },
                    label = { Text("RP BOY EMPLOYEE UID (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Account Active", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Location Attendance Consent", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = locationConsent, onCheckedChange = { locationConsent = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    onSave(
                        code,
                        name,
                        email,
                        phone,
                        territory,
                        role,
                        active,
                        locationConsent,
                        salesTarget.toDoubleOrNull() ?: 0.0,
                        rechargeTarget.toDoubleOrNull() ?: 0.0,
                        linkedUid.takeIf { it.isNotBlank() },
                        photoUri
                    )
                },
                modifier = Modifier.testTag("save_employee_button")
            ) {
                Text(if (isBusy) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
