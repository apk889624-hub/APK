package com.example.data

import android.net.Uri
import android.util.Log
import com.example.model.AdminRole
import com.example.model.AdminUser
import com.example.model.AppNotification
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.Employee
import com.example.model.EmployeeRole
import com.example.model.FieldTask
import com.example.model.NotificationTargetType
import com.example.model.Retailer
import com.example.model.SalesTransaction
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.messaging
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface AdminAccessResult {
    data class Authorized(val adminUser: AdminUser) : AdminAccessResult
    data class Denied(val email: String, val reason: String) : AdminAccessResult
}

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "apk889624@gmail.com"
        private const val TAG = "AdminRepository"

        fun todayDateKey(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    private fun requireAdminUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Admin must sign in with Google before accessing data.")
    }

    suspend fun verifyAndBootstrapAdmin(user: FirebaseUser): Result<AdminAccessResult> {
        val docPath = "admins/${user.uid}"
        return try {
            val email = user.email.orEmpty().trim()
            val isBootstrap = email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
            val adminRef = db.collection("admins").document(user.uid)
            val snapshot = adminRef.get().await()

            if (snapshot.exists()) {
                val existingAdmin = snapshot.toObject(
                    AdminUser::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existingAdmin != null && (existingAdmin.active || isBootstrap)) {
                    syncFcmTokenQuietly(user.uid)
                    return Result.success(AdminAccessResult.Authorized(existingAdmin))
                }
                return Result.success(
                    AdminAccessResult.Denied(
                        email = email,
                        reason = "Your administrator account is currently deactivated."
                    )
                )
            }

            if (isBootstrap) {
                val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Head Administrator"
                val payload = mapOf(
                    "uid" to user.uid,
                    "email" to email,
                    "displayName" to displayName.take(80),
                    "role" to AdminRole.SUPER_ADMIN.name,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                adminRef.set(payload).await()
                syncFcmTokenQuietly(user.uid)
                val created = AdminUser(
                    id = user.uid,
                    uid = user.uid,
                    email = email,
                    displayName = displayName.take(80),
                    role = AdminRole.SUPER_ADMIN.name,
                    active = true
                )
                Result.success(AdminAccessResult.Authorized(created))
            } else {
                Result.success(
                    AdminAccessResult.Denied(
                        email = email.ifBlank { user.uid },
                        reason = "Only authorized administrators can access RP BOY ADMIN. No public registration is permitted."
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    private suspend fun syncFcmTokenQuietly(adminUid: String) {
        try {
            val token = Firebase.messaging.token.await()
            if (token.isNotBlank()) {
                db.collection("admins").document(adminUid)
                    .update(
                        mapOf(
                            "fcmToken" to token.take(512),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "FCM token sync skipped: ${e.message}")
        }
    }

    private fun <T> observeCollection(
        collectionName: String,
        query: Query,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val uid = requireAdminUid()
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionName)
                    }
                    throw error
                }
        )
    }

    fun observeEmployees(): Flow<List<Employee>> =
        observeCollection(
            collectionName = "employees",
            query = db.collection("employees").orderBy("createdAt", Query.Direction.DESCENDING),
            clazz = Employee::class.java
        )

    fun observeRetailers(): Flow<List<Retailer>> =
        observeCollection(
            collectionName = "retailers",
            query = db.collection("retailers").orderBy("createdAt", Query.Direction.DESCENDING),
            clazz = Retailer::class.java
        )

    fun observeAttendance(): Flow<List<AttendanceRecord>> =
        observeCollection(
            collectionName = "attendance",
            query = db.collection("attendance").orderBy("createdAt", Query.Direction.DESCENDING),
            clazz = AttendanceRecord::class.java
        )

    fun observeTransactions(): Flow<List<SalesTransaction>> =
        observeCollection(
            collectionName = "transactions",
            query = db.collection("transactions").orderBy("createdAt", Query.Direction.DESCENDING),
            clazz = SalesTransaction::class.java
        )

    fun observeTasks(): Flow<List<FieldTask>> =
        observeCollection(
            collectionName = "tasks",
            query = db.collection("tasks").orderBy("createdAt", Query.Direction.DESCENDING),
            clazz = FieldTask::class.java
        )

    fun observeNotifications(): Flow<List<AppNotification>> =
        observeCollection(
            collectionName = "notifications",
            query = db.collection("notifications").orderBy("createdAt", Query.Direction.DESCENDING),
            clazz = AppNotification::class.java
        )

    // --- Employee Management ---

    fun generateNextEmployeeCode(existingEmployees: List<Employee>): String {
        val maxNum = existingEmployees
            .mapNotNull { emp ->
                val digits = emp.employeeCode.filter { it.isDigit() }
                digits.toIntOrNull()
            }
            .maxOrNull() ?: 1000
        return "RPB-${maxNum + 1}"
    }

    suspend fun saveEmployee(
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
        photoUrl: String?
    ): Result<String> {
        val cleanCode = employeeCode.trim()
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        val cleanPhone = phone.trim()
        val cleanTerritory = territory.trim()

        if (cleanCode.length !in 2..32) return Result.failure(IllegalArgumentException("Employee ID must be 2–32 characters."))
        if (cleanName.length !in 2..80) return Result.failure(IllegalArgumentException("Name must be 2–80 characters."))
        if (cleanEmail.length !in 3..120 || !cleanEmail.contains("@")) return Result.failure(IllegalArgumentException("Enter a valid email address."))
        if (cleanPhone.length !in 7..20) return Result.failure(IllegalArgumentException("Enter a valid phone number (7–20 digits)."))
        if (cleanTerritory.length !in 2..80) return Result.failure(IllegalArgumentException("Territory must be 2–80 characters."))
        if (monthlySalesTarget < 0 || monthlyRechargeTarget < 0) return Result.failure(IllegalArgumentException("Targets cannot be negative."))

        val isEdit = existingEmployee != null && existingEmployee.id.isNotBlank()
        val docRef = if (isEdit) {
            db.collection("employees").document(existingEmployee!!.id)
        } else {
            db.collection("employees").document()
        }

        return try {
            val adminUid = requireAdminUid()
            if (isEdit) {
                val updates = mutableMapOf<String, Any?>(
                    "employeeCode" to cleanCode,
                    "name" to cleanName,
                    "email" to cleanEmail,
                    "phone" to cleanPhone,
                    "territory" to cleanTerritory,
                    "role" to role.name,
                    "active" to active,
                    "locationConsentGranted" to locationConsentGranted,
                    "monthlySalesTarget" to monthlySalesTarget,
                    "monthlyRechargeTarget" to monthlyRechargeTarget,
                    "uid" to linkedUid?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                    "photoUrl" to photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "employeeCode" to cleanCode,
                    "name" to cleanName,
                    "email" to cleanEmail,
                    "phone" to cleanPhone,
                    "territory" to cleanTerritory,
                    "role" to role.name,
                    "active" to active,
                    "locationConsentGranted" to locationConsentGranted,
                    "monthlySalesTarget" to monthlySalesTarget,
                    "monthlyRechargeTarget" to monthlyRechargeTarget,
                    "uid" to linkedUid?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                    "photoUrl" to photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                    "createdBy" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleEmployeeActive(employee: Employee): Result<Unit> {
        val docRef = db.collection("employees").document(employee.id)
        return try {
            requireAdminUid()
            docRef.update(
                mapOf(
                    "active" to !employee.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Triggers Firebase Auth's secure password reset email (never storing or transmitting plain-text passwords)
     * and records an audit timestamp in Firestore.
     */
    suspend fun sendEmployeePasswordReset(employee: Employee): Result<String> {
        val docRef = db.collection("employees").document(employee.id)
        return try {
            requireAdminUid()
            var emailDispatched = false
            var infoMessage = "Password reset request recorded for ${employee.email}."
            try {
                auth.sendPasswordResetEmail(employee.email).await()
                emailDispatched = true
                infoMessage = "Secure password reset link sent to ${employee.email} via Firebase Auth."
            } catch (authEx: Exception) {
                Log.w(TAG, "Auth reset email skipped or requires Email/Password provider in Console: ${authEx.message}")
                infoMessage = "Reset audit logged. Enable Email/Password provider in Firebase Console so reset emails deliver to ${employee.email}."
            }
            docRef.update(
                mapOf(
                    "passwordResetRequestedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(if (emailDispatched) infoMessage else infoMessage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Retailer Management ---

    suspend fun saveRetailer(
        existingRetailer: Retailer?,
        name: String,
        mobileNumber: String,
        address: String,
        outletCode: String?,
        assignedEmployee: Employee?,
        active: Boolean
    ): Result<String> {
        val cleanName = name.trim()
        val cleanPhone = mobileNumber.trim()
        val cleanAddress = address.trim()

        if (cleanName.length !in 2..100) return Result.failure(IllegalArgumentException("Retailer name must be 2–100 characters."))
        if (cleanPhone.length !in 7..20) return Result.failure(IllegalArgumentException("Mobile number must be 7–20 digits."))
        if (cleanAddress.length !in 3..250) return Result.failure(IllegalArgumentException("Address must be 3–250 characters."))

        val isEdit = existingRetailer != null && existingRetailer.id.isNotBlank()
        val docRef = if (isEdit) {
            db.collection("retailers").document(existingRetailer!!.id)
        } else {
            db.collection("retailers").document()
        }

        return try {
            val adminUid = requireAdminUid()
            if (isEdit) {
                val updates = mutableMapOf<String, Any?>(
                    "name" to cleanName,
                    "mobileNumber" to cleanPhone,
                    "address" to cleanAddress,
                    "outletCode" to outletCode?.trim()?.takeIf { it.isNotBlank() }?.take(40),
                    "assignedEmployeeId" to assignedEmployee?.id,
                    "assignedEmployeeName" to assignedEmployee?.name,
                    "assignedEmployeeUid" to assignedEmployee?.uid?.takeIf { it.isNotBlank() },
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "name" to cleanName,
                    "mobileNumber" to cleanPhone,
                    "address" to cleanAddress,
                    "outletCode" to outletCode?.trim()?.takeIf { it.isNotBlank() }?.take(40),
                    "assignedEmployeeId" to assignedEmployee?.id,
                    "assignedEmployeeName" to assignedEmployee?.name,
                    "assignedEmployeeUid" to assignedEmployee?.uid?.takeIf { it.isNotBlank() },
                    "active" to active,
                    "totalSalesAmount" to 0.0,
                    "totalRechargeAmount" to 0.0,
                    "createdBy" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteRetailer(retailerId: String): Result<Unit> {
        val docRef = db.collection("retailers").document(retailerId)
        return try {
            requireAdminUid()
            require(retailerId.isNotBlank())
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Attendance Management ---

    suspend fun recordAttendance(
        employee: Employee,
        dateKey: String,
        status: AttendanceStatus,
        checkInAddress: String?,
        checkInLat: Double?,
        checkInLng: Double?,
        markCheckOut: Boolean,
        notes: String?
    ): Result<String> {
        if (!dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
            return Result.failure(IllegalArgumentException("Invalid date format (expected yyyy-MM-dd)."))
        }
        val docId = "${employee.id}_$dateKey"
        val docRef = db.collection("attendance").document(docId)
        return try {
            requireAdminUid()
            val existing = docRef.get().await()
            val consentVerified = employee.locationConsentGranted
            val safeLat = if (consentVerified) checkInLat else null
            val safeLng = if (consentVerified) checkInLng else null
            val safeAddress = if (consentVerified) checkInAddress?.trim()?.takeIf { it.isNotBlank() }?.take(250) else null

            if (existing.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "employeeCode" to employee.employeeCode,
                    "employeeName" to employee.name,
                    "employeeUid" to employee.uid?.takeIf { it.isNotBlank() },
                    "status" to status.name,
                    "locationConsentVerified" to consentVerified,
                    "checkInAddress" to safeAddress,
                    "checkInLat" to safeLat,
                    "checkInLng" to safeLng,
                    "checkOutTime" to if (markCheckOut) FieldValue.serverTimestamp() else null,
                    "checkOutAddress" to if (markCheckOut && consentVerified) safeAddress else null,
                    "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "employeeId" to employee.id,
                    "employeeCode" to employee.employeeCode,
                    "employeeName" to employee.name,
                    "employeeUid" to employee.uid?.takeIf { it.isNotBlank() },
                    "dateKey" to dateKey,
                    "status" to status.name,
                    "checkInTime" to FieldValue.serverTimestamp(),
                    "checkOutTime" to if (markCheckOut) FieldValue.serverTimestamp() else null,
                    "checkInLat" to safeLat,
                    "checkInLng" to safeLng,
                    "checkInAddress" to safeAddress,
                    "locationConsentVerified" to consentVerified,
                    "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Sales & Recharge Management ---

    suspend fun recordTransaction(
        type: TransactionType,
        category: String,
        amount: Double,
        commission: Double,
        employee: Employee,
        retailer: Retailer,
        referenceNumber: String,
        dateKey: String,
        status: TransactionStatus = TransactionStatus.COMPLETED,
        receiptUrl: String? = null
    ): Result<String> {
        val cleanCategory = category.trim()
        val cleanRef = referenceNumber.trim()
        if (cleanCategory.length !in 2..60) return Result.failure(IllegalArgumentException("Category must be 2–60 characters."))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than 0."))
        if (commission < 0.0) return Result.failure(IllegalArgumentException("Commission cannot be negative."))
        if (cleanRef.length !in 2..60) return Result.failure(IllegalArgumentException("Reference number must be 2–60 characters."))

        val txnRef = db.collection("transactions").document()
        val retailerRef = db.collection("retailers").document(retailer.id)
        return try {
            requireAdminUid()
            val payload = mutableMapOf<String, Any?>(
                "type" to type.name,
                "category" to cleanCategory,
                "amount" to amount,
                "commission" to commission,
                "employeeId" to employee.id,
                "employeeName" to employee.name,
                "employeeUid" to employee.uid?.takeIf { it.isNotBlank() },
                "retailerId" to retailer.id,
                "retailerName" to retailer.name,
                "referenceNumber" to cleanRef,
                "dateKey" to dateKey,
                "status" to status.name,
                "receiptUrl" to receiptUrl?.takeIf { it.isNotBlank() }?.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val batch = db.batch()
            batch.set(txnRef, payload)
            if (status == TransactionStatus.COMPLETED) {
                val totalField = if (type == TransactionType.SALE) "totalSalesAmount" else "totalRechargeAmount"
                batch.update(
                    retailerRef,
                    mapOf(
                        totalField to FieldValue.increment(amount),
                        "lastTransactionAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(txnRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, txnRef.path)
            Result.failure(e)
        }
    }

    // --- Task Management ---

    suspend fun saveTask(
        existingTask: FieldTask?,
        title: String,
        description: String,
        assignedEmployee: Employee,
        retailer: Retailer?,
        priority: TaskPriority,
        status: TaskStatus,
        dueDateKey: String
    ): Result<String> {
        val cleanTitle = title.trim()
        val cleanDesc = description.trim()
        if (cleanTitle.length !in 2..120) return Result.failure(IllegalArgumentException("Task title must be 2–120 characters."))
        if (cleanDesc.length > 500) return Result.failure(IllegalArgumentException("Description max 500 characters."))
        if (!dueDateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return Result.failure(IllegalArgumentException("Deadline must be YYYY-MM-DD."))

        val isEdit = existingTask != null && existingTask.id.isNotBlank()
        val docRef = if (isEdit) {
            db.collection("tasks").document(existingTask!!.id)
        } else {
            db.collection("tasks").document()
        }

        return try {
            val adminUid = requireAdminUid()
            if (isEdit) {
                val updates = mutableMapOf<String, Any?>(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "assignedEmployeeId" to assignedEmployee.id,
                    "assignedEmployeeName" to assignedEmployee.name,
                    "assignedEmployeeUid" to assignedEmployee.uid?.takeIf { it.isNotBlank() },
                    "retailerId" to retailer?.id,
                    "retailerName" to retailer?.name,
                    "priority" to priority.name,
                    "status" to status.name,
                    "dueDateKey" to dueDateKey,
                    "completedAt" to if (status == TaskStatus.COMPLETED) FieldValue.serverTimestamp() else null,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "assignedEmployeeId" to assignedEmployee.id,
                    "assignedEmployeeName" to assignedEmployee.name,
                    "assignedEmployeeUid" to assignedEmployee.uid?.takeIf { it.isNotBlank() },
                    "retailerId" to retailer?.id,
                    "retailerName" to retailer?.name,
                    "priority" to priority.name,
                    "status" to status.name,
                    "dueDateKey" to dueDateKey,
                    "completedAt" to if (status == TaskStatus.COMPLETED) FieldValue.serverTimestamp() else null,
                    "createdBy" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateTaskStatus(task: FieldTask, newStatus: TaskStatus): Result<Unit> {
        val docRef = db.collection("tasks").document(task.id)
        return try {
            requireAdminUid()
            val updates = mutableMapOf<String, Any?>(
                "status" to newStatus.name,
                "completedAt" to if (newStatus == TaskStatus.COMPLETED) FieldValue.serverTimestamp() else null,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Notifications & Reminders ---

    suspend fun sendNotification(
        title: String,
        message: String,
        targetType: NotificationTargetType,
        targetEmployee: Employee? = null,
        relatedTaskId: String? = null
    ): Result<String> {
        val cleanTitle = title.trim()
        val cleanMsg = message.trim()
        if (cleanTitle.length !in 2..120) return Result.failure(IllegalArgumentException("Title must be 2–120 characters."))
        if (cleanMsg.length !in 2..600) return Result.failure(IllegalArgumentException("Message must be 2–600 characters."))
        if (targetType != NotificationTargetType.ALL && targetEmployee == null) {
            return Result.failure(IllegalArgumentException("Select a target employee."))
        }

        val docRef = db.collection("notifications").document()
        return try {
            val adminUid = requireAdminUid()
            val topic = when (targetType) {
                NotificationTargetType.ALL -> "all_employees"
                NotificationTargetType.INDIVIDUAL,
                NotificationTargetType.TASK_REMINDER -> "emp_${targetEmployee?.employeeCode ?: targetEmployee?.id}"
            }
            val payload = mutableMapOf<String, Any?>(
                "title" to cleanTitle,
                "message" to cleanMsg,
                "targetType" to targetType.name,
                "targetEmployeeId" to targetEmployee?.id,
                "targetEmployeeName" to targetEmployee?.name,
                "targetEmployeeUid" to targetEmployee?.uid?.takeIf { it.isNotBlank() },
                "relatedTaskId" to relatedTaskId?.takeIf { it.isNotBlank() },
                "fcmTopic" to topic.take(120),
                "deliveryStatus" to "SENT",
                "readByUids" to emptyList<String>(),
                "sentBy" to adminUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Firebase Storage Upload ---

    suspend fun uploadImageToStorage(folder: String, fileName: String, uri: Uri): Result<String> {
        return try {
            requireAdminUid()
            val ref = Firebase.storage.reference.child("$folder/$fileName")
            ref.putFile(uri).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Storage upload failed: ${e.message}", e)
            Result.failure(e)
        }
    }
}
