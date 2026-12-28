package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CoachingRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing ClassDesk data.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeCollection(
        uid: String,
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val path = "users/$uid/$collectionName"
        emitAll(
            userDoc(uid).collection(collectionName)
                .snapshots()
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
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(uid: String): Flow<InstituteSettings?> = flow {
        val path = "users/$uid/settings/institute"
        emitAll(
            userDoc(uid).collection("settings").document("institute")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            InstituteSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeBatches(uid: String): Flow<List<Batch>> =
        observeCollection(uid, "batches", Batch::class.java)

    fun observeStudents(uid: String): Flow<List<Student>> =
        observeCollection(uid, "students", Student::class.java)

    fun observePayments(uid: String): Flow<List<FeePayment>> =
        observeCollection(uid, "payments", FeePayment::class.java)

    fun observeAttendance(uid: String): Flow<List<AttendanceRecord>> =
        observeCollection(uid, "attendance", AttendanceRecord::class.java)

    fun observeExpenses(uid: String): Flow<List<Expense>> =
        observeCollection(uid, "expenses", Expense::class.java)

    fun observeInquiries(uid: String): Flow<List<Inquiry>> =
        observeCollection(uid, "inquiries", Inquiry::class.java)

    // --- Settings ---
    suspend fun saveSettings(settings: InstituteSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/institute"
        return try {
            val uid = requireUserId()
            val name = settings.instituteName.trim().take(100)
            require(name.isNotEmpty()) { "Institute name is required." }
            val prefix = settings.receiptPrefix.trim().take(16).ifBlank { "CD" }
            val dueDay = settings.defaultDueDay.coerceIn(1L, 28L)
            val docRef = userDoc(uid).collection("settings").document("institute")
            docPath = docRef.path

            val exists = docRef.get().await().exists()
            if (exists) {
                val updateMap = mapOf(
                    "instituteName" to name,
                    "ownerName" to settings.ownerName.trim().take(80),
                    "phone" to settings.phone.trim().take(25),
                    "address" to settings.address.trim().take(240),
                    "currencySymbol" to settings.currencySymbol.trim().ifBlank { "₹" }.take(8),
                    "defaultDueDay" to dueDay,
                    "receiptPrefix" to prefix,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                val createMap = mapOf(
                    "ownerId" to uid,
                    "instituteName" to name,
                    "ownerName" to settings.ownerName.trim().take(80),
                    "phone" to settings.phone.trim().take(25),
                    "address" to settings.address.trim().take(240),
                    "currencySymbol" to settings.currencySymbol.trim().ifBlank { "₹" }.take(8),
                    "defaultDueDay" to dueDay,
                    "receiptPrefix" to prefix,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Batches ---
    suspend fun saveBatch(batch: Batch): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/batches"
        return try {
            val uid = requireUserId()
            val name = batch.name.trim().take(80)
            require(name.isNotEmpty()) { "Batch name is required." }
            val fee = batch.monthlyFee.coerceIn(0L, 10_000_000L)
            val plan = FeePlanType.fromRaw(batch.feePlanType).name

            val isUpdate = batch.id.isNotBlank()
            val docRef = if (isUpdate) {
                userDoc(uid).collection("batches").document(batch.id)
            } else {
                userDoc(uid).collection("batches").document()
            }
            docPath = docRef.path

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "name" to name,
                        "subject" to batch.subject.trim().take(80),
                        "scheduleDays" to batch.scheduleDays.trim().take(60),
                        "timing" to batch.timing.trim().take(60),
                        "monthlyFee" to fee,
                        "feePlanType" to plan,
                        "active" to batch.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "name" to name,
                        "subject" to batch.subject.trim().take(80),
                        "scheduleDays" to batch.scheduleDays.trim().take(60),
                        "timing" to batch.timing.trim().take(60),
                        "monthlyFee" to fee,
                        "feePlanType" to plan,
                        "active" to batch.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (batch.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBatch(batchId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/batches/$batchId"
        return try {
            val uid = requireUserId()
            require(batchId.isNotBlank()) { "Batch ID missing." }
            val docRef = userDoc(uid).collection("batches").document(batchId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Students ---
    suspend fun saveStudent(student: Student): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/students"
        return try {
            val uid = requireUserId()
            val name = student.name.trim().take(80)
            require(name.isNotEmpty()) { "Student name is required." }
            require(student.batchId.isNotBlank()) { "Please select a batch." }
            val fee = student.monthlyFee.coerceIn(0L, 10_000_000L)
            val discount = student.discount.coerceIn(0L, fee)
            val dueDay = student.dueDay.coerceIn(1L, 28L)
            val plan = FeePlanType.fromRaw(student.feePlanType).name
            val status = StudentStatus.fromRaw(student.status).name
            val admissionDate = student.admissionDate.ifBlank { CoachingFormatters.todayIso() }.take(20)

            val isUpdate = student.id.isNotBlank()
            val docRef = if (isUpdate) {
                userDoc(uid).collection("students").document(student.id)
            } else {
                userDoc(uid).collection("students").document()
            }
            docPath = docRef.path

            val fields = mapOf(
                "rollNumber" to student.rollNumber.trim().take(32),
                "name" to name,
                "phone" to student.phone.trim().take(25),
                "parentName" to student.parentName.trim().take(80),
                "parentPhone" to student.parentPhone.trim().take(25),
                "batchId" to student.batchId.trim().take(128),
                "batchName" to student.batchName.trim().ifBlank { "General" }.take(80),
                "monthlyFee" to fee,
                "discount" to discount,
                "feePlanType" to plan,
                "dueDay" to dueDay,
                "admissionDate" to admissionDate,
                "status" to status,
                "notes" to student.notes.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isUpdate) {
                docRef.update(fields).await()
            } else {
                val createFields = fields + mapOf(
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (student.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleStudentStatus(studentId: String, newStatus: StudentStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/students/$studentId"
        return try {
            val uid = requireUserId()
            require(studentId.isNotBlank()) { "Student ID missing." }
            val docRef = userDoc(uid).collection("students").document(studentId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(studentId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/students/$studentId"
        return try {
            val uid = requireUserId()
            require(studentId.isNotBlank()) { "Student ID missing." }
            val docRef = userDoc(uid).collection("students").document(studentId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Payments ---
    suspend fun recordPayment(payment: FeePayment): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/payments"
        return try {
            val uid = requireUserId()
            require(payment.studentId.isNotBlank()) { "Student is required." }
            require(Regex("^\\d{4}-\\d{2}$").matches(payment.billingMonth)) { "Invalid billing month." }
            val amountDue = payment.amountDue.coerceIn(0L, 10_000_000L)
            val discount = payment.discount.coerceIn(0L, 10_000_000L)
            val amountPaid = payment.amountPaid.coerceIn(0L, 10_000_000L)
            val mode = PaymentMode.fromRaw(payment.paymentMode).name
            val status = PaymentStatus.fromRaw(payment.status).name
            val receipt = payment.receiptNumber.trim().ifBlank {
                CoachingFormatters.generateReceiptNumber("CD", payment.billingMonth, 1)
            }.take(40)
            val paidDate = payment.paidDate.ifBlank { CoachingFormatters.todayIso() }.take(20)
            val dueDate = payment.dueDate.ifBlank {
                CoachingFormatters.buildDueDate(payment.billingMonth, 10L)
            }.take(20)

            val docRef = userDoc(uid).collection("payments").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "ownerId" to uid,
                    "studentId" to payment.studentId.trim().take(128),
                    "studentName" to payment.studentName.trim().ifBlank { "Student" }.take(80),
                    "batchId" to payment.batchId.trim().take(128),
                    "batchName" to payment.batchName.trim().ifBlank { "General" }.take(80),
                    "billingMonth" to payment.billingMonth,
                    "amountDue" to amountDue,
                    "discount" to discount,
                    "amountPaid" to amountPaid,
                    "paymentMode" to mode,
                    "status" to status,
                    "receiptNumber" to receipt,
                    "paidDate" to paidDate,
                    "dueDate" to dueDate,
                    "note" to payment.note.trim().take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePayment(paymentId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/payments/$paymentId"
        return try {
            val uid = requireUserId()
            require(paymentId.isNotBlank()) { "Payment ID missing." }
            val docRef = userDoc(uid).collection("payments").document(paymentId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Attendance ---
    suspend fun saveAttendance(
        batchId: String,
        batchName: String,
        dateIso: String,
        presentIds: List<String>,
        absentIds: List<String>,
        lateIds: List<String>
    ): Result<Unit> {
        val safeBatch = batchId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val docId = "${safeBatch}_$dateIso"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attendance/$docId"
        return try {
            val uid = requireUserId()
            require(batchId.isNotBlank()) { "Please select a batch." }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateIso)) { "Invalid date format." }
            val pList = presentIds.distinct().take(300)
            val aList = absentIds.distinct().take(300)
            val lList = lateIds.distinct().take(300)

            val docRef = userDoc(uid).collection("attendance").document(docId)
            docPath = docRef.path
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "batchName" to batchName.trim().ifBlank { "Batch" }.take(80),
                        "presentIds" to pList,
                        "absentIds" to aList,
                        "lateIds" to lList,
                        "presentCount" to pList.size.toLong(),
                        "absentCount" to aList.size.toLong(),
                        "lateCount" to lList.size.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "batchId" to batchId.trim().take(128),
                        "batchName" to batchName.trim().ifBlank { "Batch" }.take(80),
                        "date" to dateIso,
                        "presentIds" to pList,
                        "absentIds" to aList,
                        "lateIds" to lList,
                        "presentCount" to pList.size.toLong(),
                        "absentCount" to aList.size.toLong(),
                        "lateCount" to lList.size.toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Expenses ---
    suspend fun saveExpense(expense: Expense): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses"
        return try {
            val uid = requireUserId()
            val title = expense.title.trim().take(100)
            require(title.isNotEmpty()) { "Expense title is required." }
            require(expense.amount > 0L) { "Amount must be greater than zero." }
            val amount = expense.amount.coerceIn(1L, 100_000_000L)
            val category = ExpenseCategory.fromRaw(expense.category).name
            val mode = PaymentMode.fromRaw(expense.paymentMode).name
            val date = expense.date.ifBlank { CoachingFormatters.todayIso() }.take(20)

            val isUpdate = expense.id.isNotBlank()
            val docRef = if (isUpdate) {
                userDoc(uid).collection("expenses").document(expense.id)
            } else {
                userDoc(uid).collection("expenses").document()
            }
            docPath = docRef.path

            val fields = mapOf(
                "title" to title,
                "category" to category,
                "amount" to amount,
                "date" to date,
                "paymentMode" to mode,
                "note" to expense.note.trim().take(240),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isUpdate) {
                docRef.update(fields).await()
            } else {
                docRef.set(fields + mapOf("ownerId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (expense.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            require(expenseId.isNotBlank()) { "Expense ID missing." }
            val docRef = userDoc(uid).collection("expenses").document(expenseId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Inquiries ---
    suspend fun saveInquiry(inquiry: Inquiry): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inquiries"
        return try {
            val uid = requireUserId()
            val name = inquiry.studentName.trim().take(80)
            require(name.isNotEmpty()) { "Student name is required." }
            val source = InquirySource.fromRaw(inquiry.source).name
            val status = InquiryStatus.fromRaw(inquiry.status).name

            val isUpdate = inquiry.id.isNotBlank()
            val docRef = if (isUpdate) {
                userDoc(uid).collection("inquiries").document(inquiry.id)
            } else {
                userDoc(uid).collection("inquiries").document()
            }
            docPath = docRef.path

            val fields = mapOf(
                "studentName" to name,
                "phone" to inquiry.phone.trim().take(25),
                "parentPhone" to inquiry.parentPhone.trim().take(25),
                "interestedBatch" to inquiry.interestedBatch.trim().take(80),
                "source" to source,
                "status" to status,
                "followUpDate" to inquiry.followUpDate.trim().take(20),
                "notes" to inquiry.notes.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isUpdate) {
                docRef.update(fields).await()
            } else {
                docRef.set(fields + mapOf("ownerId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (inquiry.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteInquiry(inquiryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inquiries/$inquiryId"
        return try {
            val uid = requireUserId()
            require(inquiryId.isNotBlank()) { "Inquiry ID missing." }
            val docRef = userDoc(uid).collection("inquiries").document(inquiryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
