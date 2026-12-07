package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AdminRole {
    SUPER_ADMIN,
    ADMIN;

    companion object {
        fun fromRaw(raw: String?): AdminRole =
            entries.firstOrNull { it.name == raw } ?: ADMIN
    }
}

enum class EmployeeRole(val label: String) {
    FIELD_EXECUTIVE("Field Executive"),
    SUPERVISOR("Supervisor");

    companion object {
        fun fromRaw(raw: String?): EmployeeRole =
            entries.firstOrNull { it.name == raw } ?: FIELD_EXECUTIVE
    }
}

enum class AttendanceStatus(val label: String) {
    PRESENT("Present"),
    LATE("Late"),
    HALF_DAY("Half Day"),
    ABSENT("Absent");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: PRESENT
    }
}

enum class TransactionType(val label: String) {
    SALE("Sale"),
    RECHARGE("Recharge");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: SALE
    }
}

enum class TransactionStatus(val label: String) {
    COMPLETED("Completed"),
    PENDING("Pending"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): TransactionStatus =
            entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class TaskPriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class TaskStatus(val label: String) {
    PENDING("Pending"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    OVERDUE("Overdue");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class NotificationTargetType(val label: String) {
    ALL("All Employees"),
    INDIVIDUAL("Individual Employee"),
    TASK_REMINDER("Task Reminder");

    companion object {
        fun fromRaw(raw: String?): NotificationTargetType =
            entries.firstOrNull { it.name == raw } ?: ALL
    }
}

enum class ReportPeriod(val label: String, val days: Int) {
    DAILY("Daily", 1),
    WEEKLY("Weekly", 7),
    MONTHLY("Monthly", 30)
}

@Keep
@IgnoreExtraProperties
data class AdminUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = AdminRole.ADMIN.name,
    val active: Boolean = true,
    val fcmToken: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val uid: String? = null,
    val employeeCode: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val territory: String = "",
    val role: String = EmployeeRole.FIELD_EXECUTIVE.name,
    val active: Boolean = true,
    val locationConsentGranted: Boolean = false,
    val photoUrl: String? = null,
    val fcmToken: String? = null,
    val monthlySalesTarget: Double = 0.0,
    val monthlyRechargeTarget: Double = 0.0,
    val passwordResetRequestedAt: Timestamp? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val employeeRoleEnum: EmployeeRole get() = EmployeeRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Retailer(
    @DocumentId val id: String = "",
    val name: String = "",
    val mobileNumber: String = "",
    val address: String = "",
    val outletCode: String? = null,
    val assignedEmployeeId: String? = null,
    val assignedEmployeeName: String? = null,
    val assignedEmployeeUid: String? = null,
    val active: Boolean = true,
    val totalSalesAmount: Double = 0.0,
    val totalRechargeAmount: Double = 0.0,
    val lastTransactionAt: Timestamp? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val employeeId: String = "",
    val employeeCode: String = "",
    val employeeName: String = "",
    val employeeUid: String? = null,
    val dateKey: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val checkInTime: Timestamp? = null,
    val checkOutTime: Timestamp? = null,
    val checkInLat: Double? = null,
    val checkInLng: Double? = null,
    val checkInAddress: String? = null,
    val checkOutAddress: String? = null,
    val locationConsentVerified: Boolean = false,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val attendanceStatusEnum: AttendanceStatus get() = AttendanceStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class SalesTransaction(
    @DocumentId val id: String = "",
    val type: String = TransactionType.SALE.name,
    val category: String = "",
    val amount: Double = 0.0,
    val commission: Double = 0.0,
    val employeeId: String = "",
    val employeeName: String = "",
    val employeeUid: String? = null,
    val retailerId: String = "",
    val retailerName: String = "",
    val referenceNumber: String = "",
    val dateKey: String = "",
    val status: String = TransactionStatus.COMPLETED.name,
    val receiptUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: TransactionType get() = TransactionType.fromRaw(type)
    val statusEnum: TransactionStatus get() = TransactionStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class FieldTask(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val assignedEmployeeId: String = "",
    val assignedEmployeeName: String = "",
    val assignedEmployeeUid: String? = null,
    val retailerId: String? = null,
    val retailerName: String? = null,
    val priority: String = TaskPriority.MEDIUM.name,
    val status: String = TaskStatus.PENDING.name,
    val dueDateKey: String = "",
    val completedAt: Timestamp? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val priorityEnum: TaskPriority get() = TaskPriority.fromRaw(priority)
    val statusEnum: TaskStatus get() = TaskStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val targetType: String = NotificationTargetType.ALL.name,
    val targetEmployeeId: String? = null,
    val targetEmployeeName: String? = null,
    val targetEmployeeUid: String? = null,
    val relatedTaskId: String? = null,
    val fcmTopic: String? = null,
    val deliveryStatus: String = "SENT",
    val readByUids: List<String> = emptyList(),
    val sentBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val targetTypeEnum: NotificationTargetType get() = NotificationTargetType.fromRaw(targetType)
}

data class DashboardMetrics(
    val totalEmployees: Int = 0,
    val activeEmployees: Int = 0,
    val inactiveEmployees: Int = 0,
    val totalRetailers: Int = 0,
    val todaySales: Double = 0.0,
    val todayRecharge: Double = 0.0,
    val pendingTasks: Int = 0,
    val todayPresentCount: Int = 0
)

data class EmployeePerformanceSummary(
    val employee: Employee,
    val totalSales: Double,
    val totalRecharge: Double,
    val completedTransactions: Int,
    val assignedRetailers: Int,
    val presentDays: Int,
    val completedTasks: Int,
    val pendingTasks: Int
) {
    val totalRevenue: Double get() = totalSales + totalRecharge
    val targetAchievementPercent: Int
        get() {
            val totalTarget = employee.monthlySalesTarget + employee.monthlyRechargeTarget
            if (totalTarget <= 0.0) return 0
            return ((totalRevenue / totalTarget) * 100.0).toInt().coerceIn(0, 999)
        }
}
