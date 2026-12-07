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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminRepository
import com.example.model.AppNotification
import com.example.model.Employee
import com.example.model.FieldTask
import com.example.model.NotificationTargetType
import com.example.model.Retailer
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyInfo

@Composable
fun TasksTab(
    employees: List<Employee>,
    retailers: List<Retailer>,
    tasks: List<FieldTask>,
    isBusy: Boolean,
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
    onSendTaskReminder: (FieldTask, Employee) -> Unit
) {
    var statusFilter by remember { mutableStateOf<TaskStatus?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<FieldTask?>(null) }

    val filtered = remember(tasks, statusFilter) {
        if (statusFilter == null) tasks else tasks.filter { it.statusEnum == statusFilter }
    }

    Scaffold(
        floatingActionButton = {
            if (employees.isNotEmpty()) {
                FloatingActionButton(
                    onClick = {
                        editingTask = null
                        showTaskDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("create_task_fab")
                ) {
                    Icon(Icons.Filled.AddTask, contentDescription = "Create Task")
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("All (${tasks.size})") }
                    )
                }
                items(TaskStatus.entries) { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text("${st.label} (${tasks.count { it.statusEnum == st }})") }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.AutoMirrored.Filled.Assignment, null, Modifier.size(46.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        Text("No tasks found", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (employees.isEmpty()) "Add field employees first to assign tasks." else "Tap + to assign a field task with a deadline.",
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
                    items(filtered, key = { it.id }) { task ->
                        val assignedEmp = employees.firstOrNull { it.id == task.assignedEmployeeId }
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
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        color = when (task.statusEnum) {
                                            TaskStatus.COMPLETED -> EmeraldContainer
                                            TaskStatus.IN_PROGRESS -> SkyContainer
                                            TaskStatus.PENDING -> AmberContainer
                                            TaskStatus.OVERDUE -> MaterialTheme.colorScheme.errorContainer
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = task.statusEnum.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (task.statusEnum) {
                                                TaskStatus.COMPLETED -> EmeraldTertiary
                                                TaskStatus.IN_PROGRESS -> SkyInfo
                                                TaskStatus.PENDING -> AmberWarning
                                                TaskStatus.OVERDUE -> MaterialTheme.colorScheme.error
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (task.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = task.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Assignee: ${task.assignedEmployeeName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Schedule, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Due ${task.dueDateKey}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text("${task.priorityEnum.label} Priority", style = MaterialTheme.typography.labelSmall)
                                }
                                if (!task.retailerName.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Retailer: ${task.retailerName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            editingTask = task
                                            showTaskDialog = true
                                        },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text("Edit", style = MaterialTheme.typography.labelMedium)
                                    }
                                    if (assignedEmp != null && task.statusEnum != TaskStatus.COMPLETED) {
                                        OutlinedButton(
                                            onClick = { onSendTaskReminder(task, assignedEmp) },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Filled.NotificationsActive, null, Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Remind", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    if (task.statusEnum != TaskStatus.COMPLETED) {
                                        Button(
                                            onClick = { onUpdateTaskStatus(task, TaskStatus.COMPLETED) },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Filled.CheckCircle, null, Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Complete", style = MaterialTheme.typography.labelMedium)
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

    if (showTaskDialog && employees.isNotEmpty()) {
        TaskFormDialog(
            existing = editingTask,
            employees = employees,
            retailers = retailers,
            isBusy = isBusy,
            onDismiss = { showTaskDialog = false },
            onSave = { title, desc, emp, ret, prio, status, due ->
                onSaveTask(editingTask, title, desc, emp, ret, prio, status, due) {
                    showTaskDialog = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsTab(
    employees: List<Employee>,
    notifications: List<AppNotification>,
    isBusy: Boolean,
    onSendNotification: (
        title: String,
        message: String,
        targetType: NotificationTargetType,
        targetEmployee: Employee?,
        relatedTaskId: String?,
        onDone: () -> Unit
    ) -> Unit
) {
    var targetType by remember { mutableStateOf(NotificationTargetType.ALL) }
    var selectedEmp by remember { mutableStateOf(employees.firstOrNull()) }
    var empExpanded by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Campaign, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Dispatch Field Notification", style = MaterialTheme.typography.titleMedium)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NotificationTargetType.entries.forEach { t ->
                            FilterChip(
                                selected = targetType == t,
                                onClick = { targetType = t },
                                label = { Text(t.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    if (targetType != NotificationTargetType.ALL) {
                        if (employees.isEmpty()) {
                            Text(
                                "Add employees first to send individual notifications.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            ExposedDropdownMenuBox(
                                expanded = empExpanded,
                                onExpandedChange = { empExpanded = !empExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedEmp?.let { "${it.name} (${it.employeeCode})" } ?: "Select Employee",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Recipient Employee") },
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
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Alert Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message *") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        enabled = !isBusy && (targetType == NotificationTargetType.ALL || selectedEmp != null),
                        onClick = {
                            onSendNotification(
                                title,
                                message,
                                targetType,
                                if (targetType == NotificationTargetType.ALL) null else selectedEmp,
                                null
                            ) {
                                title = ""
                                message = ""
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("send_notification_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBusy) "Sending…" else "Send Notification")
                    }
                }
            }
        }

        item {
            Text("Sent Notifications (${notifications.size})", style = MaterialTheme.typography.titleMedium)
        }

        if (notifications.isEmpty()) {
            item {
                Text(
                    "No notifications dispatched yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(notifications, key = { it.id }) { notif ->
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
                            Text(notif.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Surface(color = EmeraldContainer, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = notif.targetTypeEnum.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldTertiary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(notif.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (notif.targetEmployeeName != null) {
                                "To: ${notif.targetEmployeeName} • Topic: ${notif.fcmTopic ?: "-"}"
                            } else {
                                "Broadcast: All Employees • Topic: ${notif.fcmTopic ?: "all_employees"}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskFormDialog(
    existing: FieldTask?,
    employees: List<Employee>,
    retailers: List<Retailer>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        employee: Employee,
        retailer: Retailer?,
        priority: TaskPriority,
        status: TaskStatus,
        dueDateKey: String
    ) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var selectedEmp by remember {
        mutableStateOf(employees.firstOrNull { it.id == existing?.assignedEmployeeId } ?: employees.first())
    }
    var empExpanded by remember { mutableStateOf(false) }
    var selectedRet by remember {
        mutableStateOf(retailers.firstOrNull { it.id == existing?.retailerId })
    }
    var retExpanded by remember { mutableStateOf(false) }
    var priority by remember { mutableStateOf(existing?.priorityEnum ?: TaskPriority.MEDIUM) }
    var status by remember { mutableStateOf(existing?.statusEnum ?: TaskStatus.PENDING) }
    var dueDate by remember { mutableStateOf(existing?.dueDateKey ?: AdminRepository.todayDateKey()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Field Task" else "Edit Field Task") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Instructions / Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(expanded = empExpanded, onExpandedChange = { empExpanded = !empExpanded }) {
                    OutlinedTextField(
                        value = "${selectedEmp.name} (${selectedEmp.employeeCode})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Assign to Employee") },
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
                        value = selectedRet?.name ?: "None (General Territory Task)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Retailer (Optional)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(retExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = retExpanded, onDismissRequest = { retExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("None") },
                            onClick = { selectedRet = null; retExpanded = false }
                        )
                        retailers.forEach { ret ->
                            DropdownMenuItem(
                                text = { Text(ret.name) },
                                onClick = { selectedRet = ret; retExpanded = false }
                            )
                        }
                    }
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) }
                        )
                    }
                }

                if (existing != null) {
                    Text("Status", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TaskStatus.entries) { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Deadline (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    onSave(title, description, selectedEmp, selectedRet, priority, status, dueDate.trim())
                }
            ) {
                Text(if (isBusy) "Saving…" else "Save Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
