package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DuesRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- REAL-TIME STREAMS ---

    fun observeIsAdmin(uid: String, email: String?, emailVerified: Boolean): Flow<Boolean> {
        if (uid.isBlank()) return flowOf(false)
        if (emailVerified && email != null && normalizeEmail(email) == BOOTSTRAPPED_ADMIN_EMAIL) {
            return flowOf(true)
        }
        val path = "admins/$uid"
        return db.collection("admins").document(uid)
            .snapshots()
            .map { snapshot -> snapshot.exists() }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error) ?: throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(root, OperationType.GET, path)
                }
                emit(false)
            }
    }

    fun observePaymentConfig(): Flow<PaymentConfig?> = flow {
        val uid = requireUserId()
        val path = "app_config/$CONFIG_DOC_ID"
        emitAll(
            db.collection("app_config").document(CONFIG_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PaymentConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val root = unwrapFirestoreThrowable(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllMembers(): Flow<List<Member>> = flow {
        val uid = requireUserId()
        val path = "members"
        emitAll(
            db.collection("members")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Member::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.fullName.lowercase() }
                }
                .catch { error ->
                    val root = unwrapFirestoreThrowable(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemberByEmail(email: String): Flow<Member?> = flow {
        val uid = requireUserId()
        val normalized = normalizeEmail(email)
        if (normalized.isBlank()) {
            emit(null)
            return@flow
        }
        val memberId = emailKey(normalized)
        val path = "members/$memberId"
        emitAll(
            db.collection("members").document(memberId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            Member::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val root = unwrapFirestoreThrowable(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllPayments(): Flow<List<PaymentRecord>> = flow {
        val uid = requireUserId()
        val path = "payments"
        emitAll(
            db.collection("payments")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.billingMonth }
                }
                .catch { error ->
                    val root = unwrapFirestoreThrowable(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemberPayments(email: String): Flow<List<PaymentRecord>> = flow {
        val uid = requireUserId()
        val normalized = normalizeEmail(email)
        if (normalized.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "payments"
        emitAll(
            db.collection("payments")
                .whereEqualTo("memberEmail", normalized)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.billingMonth }
                }
                .catch { error ->
                    val root = unwrapFirestoreThrowable(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- ADMIN CONFIGURATION MUTATIONS ---

    suspend fun savePaymentConfig(
        organizationName: String,
        accountHolderName: String,
        bankName: String,
        accountNumber: String,
        routingCode: String?,
        upiId: String?,
        paymentInstructions: String?,
        currencyCode: String,
        defaultMonthlyAmountCents: Long,
        dueDayOfMonth: Long,
        isExisting: Boolean,
    ): Result<Unit> {
        val path = "app_config/$CONFIG_DOC_ID"
        return try {
            val uid = requireUserId()
            val org = organizationName.trim()
            val holder = accountHolderName.trim()
            val bank = bankName.trim()
            val acct = accountNumber.trim()
            require(org.length in 1..100) { "Organization name must be 1–100 characters." }
            require(holder.length in 1..100) { "Account holder name must be 1–100 characters." }
            require(bank.length in 1..100) { "Bank name must be 1–100 characters." }
            require(acct.length in 2..64) { "Account number must be 2–64 characters." }
            require(defaultMonthlyAmountCents in 100L..100_000_000L) {
                "Default monthly amount must be at least 1.00."
            }
            require(dueDayOfMonth in 1L..28L) { "Due day must be between 1 and 28." }
            val routing = routingCode?.trim()?.takeIf { it.isNotEmpty() }
            val upi = upiId?.trim()?.takeIf { it.isNotEmpty() }
            val instructions = paymentInstructions?.trim()?.takeIf { it.isNotEmpty() }
            require((routing?.length ?: 0) <= 40) { "Routing/IFSC code must be 40 characters or fewer." }
            require((upi?.length ?: 0) <= 100) { "UPI ID must be 100 characters or fewer." }
            require((instructions?.length ?: 0) <= 400) { "Instructions must be 400 characters or fewer." }

            val docRef = db.collection("app_config").document(CONFIG_DOC_ID)
            if (isExisting) {
                val updatePayload = mutableMapOf<String, Any?>(
                    "organizationName" to org,
                    "accountHolderName" to holder,
                    "bankName" to bank,
                    "accountNumber" to acct,
                    "routingCode" to routing,
                    "upiId" to upi,
                    "paymentInstructions" to instructions,
                    "currencyCode" to SupportedCurrency.fromCode(currencyCode).code,
                    "defaultMonthlyAmountCents" to defaultMonthlyAmountCents,
                    "dueDayOfMonth" to dueDayOfMonth,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf<String, Any?>(
                    "organizationName" to org,
                    "accountHolderName" to holder,
                    "bankName" to bank,
                    "accountNumber" to acct,
                    "routingCode" to routing,
                    "upiId" to upi,
                    "paymentInstructions" to instructions,
                    "currencyCode" to SupportedCurrency.fromCode(currencyCode).code,
                    "defaultMonthlyAmountCents" to defaultMonthlyAmountCents,
                    "dueDayOfMonth" to dueDayOfMonth,
                    "updatedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isExisting) OperationType.UPDATE else OperationType.CREATE,
                path
            )
            Result.failure(e)
        }
    }

    // --- ADMIN MEMBER CRUD ---

    suspend fun addMember(
        fullName: String,
        email: String,
        phone: String?,
        planLabel: String?,
        monthlyAmountCents: Long,
        status: MemberStatus,
        notes: String?,
    ): Result<Unit> {
        val normalized = normalizeEmail(email)
        val memberId = emailKey(normalized)
        val path = "members/$memberId"
        return try {
            val uid = requireUserId()
            val name = fullName.trim()
            require(name.length in 2..100) { "Full name must be 2–100 characters." }
            require(normalized.length in 5..100 && normalized.contains("@") && normalized.contains(".")) {
                "Enter a valid Google email address."
            }
            require(monthlyAmountCents in 100L..100_000_000L) {
                "Monthly due amount must be at least 1.00."
            }
            val cleanPhone = phone?.trim()?.takeIf { it.isNotEmpty() }
            val cleanPlan = planLabel?.trim()?.takeIf { it.isNotEmpty() }
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
            require((cleanPhone?.length ?: 0) <= 30) { "Phone must be 30 characters or fewer." }
            require((cleanPlan?.length ?: 0) <= 60) { "Plan/Unit label must be 60 characters or fewer." }
            require((cleanNotes?.length ?: 0) <= 300) { "Notes must be 300 characters or fewer." }

            val docRef = db.collection("members").document(memberId)
            val existingSnap = docRef.get().await()
            require(!existingSnap.exists()) { "A member with $normalized is already registered." }

            val payload = mapOf<String, Any?>(
                "fullName" to name,
                "email" to normalized,
                "phone" to cleanPhone,
                "planLabel" to cleanPlan,
                "monthlyAmountCents" to monthlyAmountCents,
                "status" to status.name,
                "notes" to cleanNotes,
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMember(
        memberId: String,
        fullName: String,
        phone: String?,
        planLabel: String?,
        monthlyAmountCents: Long,
        status: MemberStatus,
        notes: String?,
    ): Result<Unit> {
        val path = "members/$memberId"
        return try {
            requireUserId()
            require(memberId.isNotBlank()) { "Member ID is required." }
            val name = fullName.trim()
            require(name.length in 2..100) { "Full name must be 2–100 characters." }
            require(monthlyAmountCents in 100L..100_000_000L) {
                "Monthly due amount must be at least 1.00."
            }
            val cleanPhone = phone?.trim()?.takeIf { it.isNotEmpty() }
            val cleanPlan = planLabel?.trim()?.takeIf { it.isNotEmpty() }
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
            require((cleanPhone?.length ?: 0) <= 30) { "Phone must be 30 characters or fewer." }
            require((cleanPlan?.length ?: 0) <= 60) { "Plan/Unit label must be 60 characters or fewer." }
            require((cleanNotes?.length ?: 0) <= 300) { "Notes must be 300 characters or fewer." }

            val payload = mapOf<String, Any?>(
                "fullName" to name,
                "phone" to cleanPhone,
                "planLabel" to cleanPlan,
                "monthlyAmountCents" to monthlyAmountCents,
                "status" to status.name,
                "notes" to cleanNotes,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("members").document(memberId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMember(memberId: String): Result<Unit> {
        val path = "members/$memberId"
        return try {
            requireUserId()
            require(memberId.isNotBlank()) { "Member ID is required." }
            db.collection("members").document(memberId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun linkMemberUid(memberId: String): Result<Unit> {
        val path = "members/$memberId"
        return try {
            val uid = requireUserId()
            require(memberId.isNotBlank()) { "Member ID is required." }
            db.collection("members").document(memberId).update(
                mapOf(
                    "linkedUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PAYMENTS (MEMBER SUBMISSION & ADMIN VERIFICATION) ---

    suspend fun submitMemberPayment(
        member: Member,
        billingMonth: String,
        amountCents: Long,
        currencyCode: String,
        method: PaymentMethod,
        transactionRef: String?,
        note: String?,
        existingPayment: PaymentRecord?,
    ): Result<Unit> {
        val docId = paymentDocId(member.id, billingMonth)
        val path = "payments/$docId"
        return try {
            val uid = requireUserId()
            val cleanRef = transactionRef?.trim()?.takeIf { it.isNotEmpty() }
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
            require((cleanRef?.length ?: 0) <= 120) { "Reference number must be 120 characters or fewer." }
            require((cleanNote?.length ?: 0) <= 300) { "Note must be 300 characters or fewer." }
            require(amountCents in 100L..100_000_000L) { "Amount must be at least 1.00." }

            val docRef = db.collection("payments").document(docId)
            if (existingPayment != null) {
                require(existingPayment.parsedStatus() != PaymentStatus.PAID) {
                    "This month's payment has already been verified."
                }
                docRef.update(
                    mapOf<String, Any?>(
                        "status" to PaymentStatus.PENDING_VERIFICATION.name,
                        "paymentMethod" to method.name,
                        "transactionRef" to cleanRef,
                        "note" to cleanNote,
                        "submittedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val payload = mapOf<String, Any?>(
                    "memberId" to member.id,
                    "memberName" to member.fullName,
                    "memberEmail" to normalizeEmail(member.email),
                    "billingMonth" to billingMonth,
                    "amountCents" to amountCents,
                    "currencyCode" to SupportedCurrency.fromCode(currencyCode).code,
                    "status" to PaymentStatus.PENDING_VERIFICATION.name,
                    "paymentMethod" to method.name,
                    "transactionRef" to cleanRef,
                    "note" to cleanNote,
                    "submittedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingPayment != null) OperationType.UPDATE else OperationType.CREATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun adminRecordOrUpdatePayment(
        member: Member,
        billingMonth: String,
        amountCents: Long,
        currencyCode: String,
        status: PaymentStatus,
        method: PaymentMethod,
        transactionRef: String?,
        note: String?,
        existingPayment: PaymentRecord?,
    ): Result<Unit> {
        val docId = paymentDocId(member.id, billingMonth)
        val path = "payments/$docId"
        return try {
            val uid = requireUserId()
            val cleanRef = transactionRef?.trim()?.takeIf { it.isNotEmpty() }
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
            require((cleanRef?.length ?: 0) <= 120) { "Reference number must be 120 characters or fewer." }
            require((cleanNote?.length ?: 0) <= 300) { "Note must be 300 characters or fewer." }
            require(amountCents in 100L..100_000_000L) { "Amount must be at least 1.00." }

            val docRef = db.collection("payments").document(docId)
            val isPaid = status == PaymentStatus.PAID
            if (existingPayment != null) {
                val updatePayload = mutableMapOf<String, Any?>(
                    "memberName" to member.fullName,
                    "amountCents" to amountCents,
                    "currencyCode" to SupportedCurrency.fromCode(currencyCode).code,
                    "status" to status.name,
                    "paymentMethod" to method.name,
                    "transactionRef" to cleanRef,
                    "note" to cleanNote,
                    "verifiedByUid" to if (isPaid) uid else null,
                    "paidAt" to if (isPaid) FieldValue.serverTimestamp() else null,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf<String, Any?>(
                    "memberId" to member.id,
                    "memberName" to member.fullName,
                    "memberEmail" to normalizeEmail(member.email),
                    "billingMonth" to billingMonth,
                    "amountCents" to amountCents,
                    "currencyCode" to SupportedCurrency.fromCode(currencyCode).code,
                    "status" to status.name,
                    "paymentMethod" to method.name,
                    "transactionRef" to cleanRef,
                    "note" to cleanNote,
                    "submittedByUid" to uid,
                    "verifiedByUid" to if (isPaid) uid else null,
                    "paidAt" to if (isPaid) FieldValue.serverTimestamp() else null,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingPayment != null) OperationType.UPDATE else OperationType.CREATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun deletePayment(paymentId: String): Result<Unit> {
        val path = "payments/$paymentId"
        return try {
            requireUserId()
            require(paymentId.isNotBlank()) { "Payment ID is required." }
            db.collection("payments").document(paymentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
