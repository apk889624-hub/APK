package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminRepository
import com.example.model.AppNotification
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.DashboardMetrics
import com.example.model.Employee
import com.example.model.EmployeePerformanceSummary
import com.example.model.EmployeeRole
import com.example.model.FieldTask
import com.example.model.NotificationTargetType
import com.example.model.ReportPeriod
import com.example.model.Retailer
import com.example.model.SalesTransaction
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.service.RpBoyMessagingService
import com.example.util.ReportBundle
import com.example.util.ReportExporter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class AdminViewModel(
    private val repository: AdminRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private fun <T> Flow<List<T>>.toUiState(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val employeesState: StateFlow<UiState<List<Employee>>> =
        repository.observeEmployees().toUiState("employees")

    val retailersState: StateFlow<UiState<List<Retailer>>> =
        repository.observeRetailers().toUiState("retailers")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAttendance().toUiState("attendance")

    val transactionsState: StateFlow<UiState<List<SalesTransaction>>> =
        repository.observeTransactions().toUiState("transactions")

    val tasksState: StateFlow<UiState<List<FieldTask>>> =
        repository.observeTasks().toUiState("tasks")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications().toUiState("notifications")

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        employeesState,
        retailersState,
        transactionsState,
        tasksState,
        attendanceState
    ) { empUi, retUi, txnUi, taskUi, attUi ->
        val employees = (empUi as? UiState.Success)?.data.orEmpty()
        val retailers = (retUi as? UiState.Success)?.data.orEmpty()
        val transactions = (txnUi as? UiState.Success)?.data.orEmpty()
        val tasks = (taskUi as? UiState.Success)?.data.orEmpty()
        val attendance = (attUi as? UiState.Success)?.data.orEmpty()

        val today = AdminRepository.todayDateKey()
        val todayCompletedTxns = transactions.filter {
            it.dateKey == today && it.statusEnum == TransactionStatus.COMPLETED
        }
        val todaySales = todayCompletedTxns
            .filter { it.typeEnum == TransactionType.SALE }
            .sumOf { it.amount }
        val todayRecharge = todayCompletedTxns
            .filter { it.typeEnum == TransactionType.RECHARGE }
            .sumOf { it.amount }
        val pendingTasks = tasks.count { it.statusEnum != TaskStatus.COMPLETED }
        val todayPresent = attendance.count {
            it.dateKey == today &&
                (it.attendanceStatusEnum == AttendanceStatus.PRESENT ||
                    it.attendanceStatusEnum == AttendanceStatus.LATE ||
                    it.attendanceStatusEnum == AttendanceStatus.HALF_DAY)
        }

        DashboardMetrics(
            totalEmployees = employees.size,
            activeEmployees = employees.count { it.active },
            inactiveEmployees = employees.count { !it.active },
            totalRetailers = retailers.size,
            todaySales = todaySales,
            todayRecharge = todayRecharge,
            pendingTasks = pendingTasks,
            todayPresentCount = todayPresent
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardMetrics()
    )

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showMessage(message: String) {
        _feedbackMessage.value = message
    }

    fun nextEmployeeCode(): String {
        val current = (employeesState.value as? UiState.Success)?.data.orEmpty()
        return repository.generateNextEmployeeCode(current)
    }

    fun saveEmployee(
        existingEmployee: Employee?,
        employeeCode: String,
        name: String,
        email: String,
        phone: String,
        territory: String,
        role: EmployeeRole,
        active: Boolean,
        locationConsentGranted: Boolean,
        monthlySalesTarget: Double,
        monthlyRechargeTarget: Double,
        linkedUid: String?,
        photoUri: Uri?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            var uploadedUrl = existingEmployee?.photoUrl
            if (photoUri != null) {
                val uploadRes = repository.uploadImageToStorage(
                    folder = "employees",
                    fileName = "${employeeCode.trim()}_${System.currentTimeMillis()}.jpg",
                    uri = photoUri
                )
                uploadRes.onSuccess { uploadedUrl = it }
                    .onFailure {
                        _feedbackMessage.value = "Photo upload skipped (enable Firebase Storage in Console). Saving employee details..."
                    }
            }
            repository.saveEmployee(
                existingEmployee = existingEmployee,
                employeeCode = employeeCode,
                name = name,
                email = email,
                phone = phone,
                territory = territory,
                role = role,
                active = active,
                locationConsentGranted = locationConsentGranted,
                monthlySalesTarget = monthlySalesTarget,
                monthlyRechargeTarget = monthlyRechargeTarget,
                linkedUid = linkedUid,
                photoUrl = uploadedUrl
            ).onSuccess {
                _feedbackMessage.value = if (existingEmployee == null) {
                    "Employee $employeeCode added successfully."
                } else {
                    "Employee $employeeCode updated."
                }
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Failed to save employee."
            }
            _isBusy.value = false
        }
    }

    fun toggleEmployeeActive(employee: Employee) {
        viewModelScope.launch {
            repository.toggleEmployeeActive(employee)
                .onSuccess {
                    val stateLabel = if (!employee.active) "activated" else "deactivated"
                    _feedbackMessage.value = "${employee.name} ($stateLabel)."
                }
                .onFailure { _feedbackMessage.value = it.message ?: "Unable to update status." }
        }
    }

    fun resetEmployeePassword(employee: Employee) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.sendEmployeePasswordReset(employee)
                .onSuccess { msg -> _feedbackMessage.value = msg }
                .onFailure { err -> _feedbackMessage.value = err.message ?: "Failed to trigger password reset." }
            _isBusy.value = false
        }
    }

    fun saveRetailer(
        existingRetailer: Retailer?,
        name: String,
        mobileNumber: String,
        address: String,
        outletCode: String?,
        assignedEmployee: Employee?,
        active: Boolean,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveRetailer(
                existingRetailer = existingRetailer,
                name = name,
                mobileNumber = mobileNumber,
                address = address,
                outletCode = outletCode,
                assignedEmployee = assignedEmployee,
                active = active
            ).onSuccess {
                _feedbackMessage.value = if (existingRetailer == null) {
                    "Retailer added."
                } else {
                    "Retailer updated."
                }
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Failed to save retailer."
            }
            _isBusy.value = false
        }
    }

    fun deleteRetailer(retailer: Retailer) {
        viewModelScope.launch {
            repository.deleteRetailer(retailer.id)
                .onSuccess { _feedbackMessage.value = "${retailer.name} deleted." }
                .onFailure { _feedbackMessage.value = it.message ?: "Failed to delete retailer." }
        }
    }

    fun recordAttendance(
        employee: Employee,
        dateKey: String,
        status: AttendanceStatus,
        checkInAddress: String?,
        checkInLat: Double?,
        checkInLng: Double?,
        markCheckOut: Boolean,
        notes: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.recordAttendance(
                employee = employee,
                dateKey = dateKey,
                status = status,
                checkInAddress = checkInAddress,
                checkInLat = checkInLat,
                checkInLng = checkInLng,
                markCheckOut = markCheckOut,
                notes = notes
            ).onSuccess {
                _feedbackMessage.value = "Attendance logged for ${employee.name} ($dateKey)."
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Failed to record attendance."
            }
            _isBusy.value = false
        }
    }

    fun recordTransaction(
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
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            var receiptUrl: String? = null
            if (receiptUri != null) {
                repository.uploadImageToStorage(
                    folder = "receipts",
                    fileName = "${referenceNumber.trim()}_${System.currentTimeMillis()}.jpg",
                    uri = receiptUri
                ).onSuccess { receiptUrl = it }
            }
            repository.recordTransaction(
                type = type,
                category = category,
                amount = amount,
                commission = commission,
                employee = employee,
                retailer = retailer,
                referenceNumber = referenceNumber,
                dateKey = dateKey,
                status = TransactionStatus.COMPLETED,
                receiptUrl = receiptUrl
            ).onSuccess {
                _feedbackMessage.value = "${type.label} of ${ReportExporter.formatCurrency(amount)} recorded."
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Failed to record transaction."
            }
            _isBusy.value = false
        }
    }

    fun saveTask(
        existingTask: FieldTask?,
        title: String,
        description: String,
        assignedEmployee: Employee,
        retailer: Retailer?,
        priority: TaskPriority,
        status: TaskStatus,
        dueDateKey: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveTask(
                existingTask = existingTask,
                title = title,
                description = description,
                assignedEmployee = assignedEmployee,
                retailer = retailer,
                priority = priority,
                status = status,
                dueDateKey = dueDateKey
            ).onSuccess {
                _feedbackMessage.value = if (existingTask == null) {
                    "Task assigned to ${assignedEmployee.name}."
                } else {
                    "Task updated."
                }
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Failed to save task."
            }
            _isBusy.value = false
        }
    }

    fun updateTaskStatus(task: FieldTask, newStatus: TaskStatus) {
        viewModelScope.launch {
            repository.updateTaskStatus(task, newStatus)
                .onSuccess { _feedbackMessage.value = "Task marked ${newStatus.label}." }
                .onFailure { _feedbackMessage.value = it.message ?: "Failed to update task." }
        }
    }

    fun sendNotification(
        context: Context,
        title: String,
        message: String,
        targetType: NotificationTargetType,
        targetEmployee: Employee?,
        relatedTaskId: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.sendNotification(
                title = title,
                message = message,
                targetType = targetType,
                targetEmployee = targetEmployee,
                relatedTaskId = relatedTaskId
            ).onSuccess {
                RpBoyMessagingService.showLocalNotification(context, title, message)
                _feedbackMessage.value = when (targetType) {
                    NotificationTargetType.ALL -> "Broadcast sent to all employees."
                    NotificationTargetType.INDIVIDUAL -> "Alert sent to ${targetEmployee?.name ?: "employee"}."
                    NotificationTargetType.TASK_REMINDER -> "Task reminder sent to ${targetEmployee?.name ?: "employee"}."
                }
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Failed to send notification."
            }
            _isBusy.value = false
        }
    }

    fun computePerformanceSummaries(period: ReportPeriod? = null): List<EmployeePerformanceSummary> {
        val employees = (employeesState.value as? UiState.Success)?.data.orEmpty()
        val retailers = (retailersState.value as? UiState.Success)?.data.orEmpty()
        val transactions = (transactionsState.value as? UiState.Success)?.data.orEmpty()
        val attendance = (attendanceState.value as? UiState.Success)?.data.orEmpty()
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()

        val cutoffKey = period?.let { cutoffDateKey(it.days) }

        return employees.map { emp ->
            val empTxns = transactions.filter {
                it.employeeId == emp.id &&
                    it.statusEnum == TransactionStatus.COMPLETED &&
                    (cutoffKey == null || it.dateKey >= cutoffKey)
            }
            val empSales = empTxns.filter { it.typeEnum == TransactionType.SALE }.sumOf { it.amount }
            val empRecharge = empTxns.filter { it.typeEnum == TransactionType.RECHARGE }.sumOf { it.amount }
            val empPresent = attendance.count {
                it.employeeId == emp.id &&
                    (cutoffKey == null || it.dateKey >= cutoffKey) &&
                    it.attendanceStatusEnum != AttendanceStatus.ABSENT
            }
            val empTasks = tasks.filter { it.assignedEmployeeId == emp.id }
            val doneTasks = empTasks.count { it.statusEnum == TaskStatus.COMPLETED }
            val openTasks = empTasks.count { it.statusEnum != TaskStatus.COMPLETED }
            val assignedRetailers = retailers.count { it.assignedEmployeeId == emp.id }

            EmployeePerformanceSummary(
                employee = emp,
                totalSales = empSales,
                totalRecharge = empRecharge,
                completedTransactions = empTxns.size,
                assignedRetailers = assignedRetailers,
                presentDays = empPresent,
                completedTasks = doneTasks,
                pendingTasks = openTasks
            )
        }.sortedByDescending { it.totalRevenue }
    }

    fun buildReportBundle(period: ReportPeriod): ReportBundle {
        val cutoffKey = cutoffDateKey(period.days)
        val allTxns = (transactionsState.value as? UiState.Success)?.data.orEmpty()
        val filteredTxns = allTxns.filter { it.dateKey >= cutoffKey }
        val completedTxns = filteredTxns.filter { it.statusEnum == TransactionStatus.COMPLETED }

        val allAttendance = (attendanceState.value as? UiState.Success)?.data.orEmpty()
        val filteredAttendance = allAttendance.filter { it.dateKey >= cutoffKey }

        val summaries = computePerformanceSummaries(period)
        val totalSales = completedTxns.filter { it.typeEnum == TransactionType.SALE }.sumOf { it.amount }
        val totalRecharge = completedTxns.filter { it.typeEnum == TransactionType.RECHARGE }.sumOf { it.amount }
        val totalCommission = completedTxns.sumOf { it.commission }
        val presentCount = filteredAttendance.count { it.attendanceStatusEnum != AttendanceStatus.ABSENT }

        val stamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
        return ReportBundle(
            period = period,
            generatedAtLabel = stamp,
            totalSales = totalSales,
            totalRecharge = totalRecharge,
            totalCommission = totalCommission,
            transactionCount = filteredTxns.size,
            attendanceCount = filteredAttendance.size,
            presentCount = presentCount,
            summaries = summaries,
            transactions = filteredTxns,
            attendanceRecords = filteredAttendance
        )
    }

    fun exportPdfToCache(context: Context, period: ReportPeriod): Result<File> {
        val bundle = buildReportBundle(period)
        return ReportExporter.exportPdfToCache(context, bundle)
    }

    fun exportExcelToCache(context: Context, period: ReportPeriod): Result<File> {
        val bundle = buildReportBundle(period)
        return ReportExporter.exportExcelToCache(context, bundle)
    }

    fun savePdfToUri(context: Context, uri: Uri, period: ReportPeriod) {
        viewModelScope.launch {
            val bundle = buildReportBundle(period)
            ReportExporter.exportPdfToUri(context, uri, bundle)
                .onSuccess { _feedbackMessage.value = "${period.label} PDF report saved." }
                .onFailure { _feedbackMessage.value = it.message ?: "Failed to save PDF." }
        }
    }

    fun saveExcelToUri(context: Context, uri: Uri, period: ReportPeriod) {
        viewModelScope.launch {
            val bundle = buildReportBundle(period)
            ReportExporter.exportExcelToUri(context, uri, bundle)
                .onSuccess { _feedbackMessage.value = "${period.label} Excel (.xlsx) report saved." }
                .onFailure { _feedbackMessage.value = it.message ?: "Failed to save Excel workbook." }
        }
    }

    private fun cutoffDateKey(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(days - 1).coerceAtLeast(0))
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private companion object {
        const val TAG = "AdminVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
