package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class LogisticsRepository(
    private val db: FirebaseFirestore,
) {
    private val couriersRef = db.collection(COLLECTION_COURIERS)
    private val recordsRef = db.collection(COLLECTION_DAILY_RECORDS)

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    init {
        configurePersistentOnlineMode()
    }

    private fun configurePersistentOnlineMode() {
        try {
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                        .build()
                )
                .build()
            db.firestoreSettings = settings
        } catch (e: IllegalStateException) {
            // Firestore was already started in this process; reuse existing settings.
            Log.d(TAG, "Firestore settings already initialized: ${e.message}")
        }
        db.enableNetwork()
    }

    suspend fun ensureOnline() {
        try {
            db.enableNetwork().await()
            _isOnline.value = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "enableNetwork retry deferred: ${e.message}")
            _isOnline.value = false
        }
    }

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("Please connect your Google account for live cloud sync.")

    fun observeAllCouriers(): Flow<List<Courier>> = callbackFlow {
        val registration = couriersRef.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                try {
                    handleFirestoreError(error, OperationType.LIST, COLLECTION_COURIERS)
                } catch (t: Throwable) {
                    close(t)
                }
                return@addSnapshotListener
            }
            if (snapshot != null) {
                _isOnline.value = !snapshot.metadata.isFromCache
            }
            val list = snapshot?.documents
                ?.mapNotNull { it.toCourierOrNull() }
                ?.sortedBy { it.name.lowercase() }
                .orEmpty()
            trySend(list)
        }
        awaitClose { registration.remove() }
    }

    fun observeCourier(courierId: String): Flow<Courier?> = callbackFlow {
        val docPath = "$COLLECTION_COURIERS/$courierId"
        val registration = couriersRef.document(courierId).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                try {
                    handleFirestoreError(error, OperationType.GET, docPath)
                } catch (t: Throwable) {
                    close(t)
                }
                return@addSnapshotListener
            }
            if (snapshot != null) {
                _isOnline.value = !snapshot.metadata.isFromCache
            }
            trySend(snapshot?.toCourierOrNull())
        }
        awaitClose { registration.remove() }
    }

    fun observeAllDailyRecords(): Flow<List<DailyRecord>> = callbackFlow {
        val registration = recordsRef.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                try {
                    handleFirestoreError(error, OperationType.LIST, COLLECTION_DAILY_RECORDS)
                } catch (t: Throwable) {
                    close(t)
                }
                return@addSnapshotListener
            }
            if (snapshot != null) {
                _isOnline.value = !snapshot.metadata.isFromCache
            }
            val list = snapshot?.documents
                ?.mapNotNull { it.toDailyRecordOrNull() }
                ?.sortedWith(
                    compareByDescending<DailyRecord> { it.date }
                        .thenByDescending { it.createdAt?.seconds ?: 0L }
                )
                .orEmpty()
            trySend(list)
        }
        awaitClose { registration.remove() }
    }

    fun observeCourierRecords(courierId: String, courierUid: String): Flow<List<DailyRecord>> =
        callbackFlow {
            val registration = recordsRef
                .whereEqualTo("courierId", courierId)
                .whereEqualTo("courierUid", courierUid)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) {
                        try {
                            handleFirestoreError(error, OperationType.LIST, COLLECTION_DAILY_RECORDS)
                        } catch (t: Throwable) {
                            close(t)
                        }
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        _isOnline.value = !snapshot.metadata.isFromCache
                    }
                    val list = snapshot?.documents
                        ?.mapNotNull { it.toDailyRecordOrNull() }
                        ?.filter { it.status == STATUS_ACTIVE }
                        ?.sortedWith(
                            compareByDescending<DailyRecord> { it.date }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                        .orEmpty()
                    trySend(list)
                }
            awaitClose { registration.remove() }
        }

    suspend fun findLinkedCourierForCurrentUser(): Result<Courier?> {
        return try {
            val uid = requireUserId()
            val query = couriersRef
                .whereEqualTo("linkedUid", uid)
                .limit(1)
                .get()
                .await()
            val courier = query.documents.firstOrNull()?.toCourierOrNull()
            Result.success(courier)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.LIST, COLLECTION_COURIERS)
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
    }

    suspend fun registerCourier(
        rawIdNumber: String,
        rawName: String,
        password: String,
    ): Result<Unit> {
        val idNumber = rawIdNumber.trim().uppercase()
        val name = rawName.trim()
        val docPath = "$COLLECTION_COURIERS/$idNumber"
        return try {
            val uid = requireUserId()
            require(SecurityUtils.isValidCourierId(idNumber)) {
                "ID number must be 1–40 characters using letters, numbers, '-' or '_'."
            }
            require(name.length in 2..80) {
                "Courier name must be between 2 and 80 characters."
            }
            require(password.length in 4..64) {
                "Password must be between 4 and 64 characters."
            }

            val docRef = couriersRef.document(idNumber)
            val existing = docRef.get().await().toCourierOrNull()
            if (existing != null && existing.status == STATUS_ACTIVE) {
                return Result.failure(
                    IllegalStateException("Courier ID '$idNumber' is already registered.")
                )
            }

            val salt = SecurityUtils.generateSaltHex()
            val passwordHash = SecurityUtils.hashCourierPassword(salt, password)

            if (existing != null) {
                docRef.update(
                    mapOf<String, Any>(
                        "name" to name,
                        "passwordSalt" to salt,
                        "passwordHash" to passwordHash,
                        "status" to STATUS_ACTIVE,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                syncCourierNameToRecords(idNumber, name)
            } else {
                val payload = mapOf<String, Any?>(
                    "idNumber" to idNumber,
                    "name" to name,
                    "passwordSalt" to salt,
                    "passwordHash" to passwordHash,
                    "status" to STATUS_ACTIVE,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, docPath)
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
    }

    suspend fun updateCourierStatus(
        courierId: String,
        newStatus: String,
    ): Result<Unit> {
        val docPath = "$COLLECTION_COURIERS/$courierId"
        return try {
            requireUserId()
            require(SecurityUtils.isValidCourierId(courierId)) { "Invalid courier ID." }
            require(newStatus == STATUS_ACTIVE || newStatus == STATUS_CANCELLED) {
                "Invalid status."
            }
            couriersRef.document(courierId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
    }

    suspend fun updateCourier(
        courierId: String,
        rawName: String,
        newPassword: String?,
    ): Result<Unit> {
        val name = rawName.trim()
        val docPath = "$COLLECTION_COURIERS/$courierId"
        return try {
            requireUserId()
            require(SecurityUtils.isValidCourierId(courierId)) { "Invalid courier ID." }
            require(name.length in 2..80) {
                "Courier name must be between 2 and 80 characters."
            }
            val docRef = couriersRef.document(courierId)
            val existing = docRef.get().await().toCourierOrNull()
                ?: return Result.failure(IllegalArgumentException("Courier ID '$courierId' was not found."))

            val cleanPassword = newPassword?.takeIf { it.isNotEmpty() }
            if (cleanPassword != null) {
                require(cleanPassword.length in 4..64) {
                    "Password must be between 4 and 64 characters."
                }
            }

            val updates = mutableMapOf<String, Any>(
                "name" to name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanPassword != null) {
                val salt = SecurityUtils.generateSaltHex()
                val hash = SecurityUtils.hashCourierPassword(salt, cleanPassword)
                updates["passwordSalt"] = salt
                updates["passwordHash"] = hash
            }

            docRef.update(updates).await()
            if (existing.name != name) {
                syncCourierNameToRecords(courierId, name)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
    }

    suspend fun addDailyRecord(
        courier: Courier,
        date: String,
        orders: Long,
        salary: Double,
        salaryAdvance: Double = 0.0,
        notes: String?,
    ): Result<Unit> {
        val newDocRef = recordsRef.document()
        val docPath = "$COLLECTION_DAILY_RECORDS/${newDocRef.id}"
        return try {
            val uid = requireUserId()
            require(SecurityUtils.isValidCourierId(courier.idNumber)) {
                "Invalid courier selected."
            }
            require(courier.status == STATUS_ACTIVE) {
                "Cannot add records for a cancelled courier registration."
            }
            require(SecurityUtils.isValidDateString(date)) {
                "Date must be in YYYY-MM-DD format."
            }
            require(orders in 0L..100_000L) {
                "Orders must be between 0 and 100,000."
            }
            require(salary in 0.0..10_000_000.0 && !salary.isNaN() && !salary.isInfinite()) {
                "Salary must be a valid non-negative amount."
            }
            require(salaryAdvance in 0.0..10_000_000.0 && !salaryAdvance.isNaN() && !salaryAdvance.isInfinite()) {
                "Salary advance must be a valid non-negative amount."
            }
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
            require(cleanNotes == null || cleanNotes.length <= 200) {
                "Notes cannot exceed 200 characters."
            }

            val freshCourier = couriersRef.document(courier.idNumber).get().await().toCourierOrNull()
            val effectiveUid = freshCourier?.linkedUid ?: courier.linkedUid.orEmpty()
            val effectiveName = freshCourier?.name ?: courier.name

            val payload = mapOf<String, Any?>(
                "courierId" to courier.idNumber,
                "courierUid" to effectiveUid,
                "courierName" to effectiveName,
                "date" to date,
                "orders" to orders,
                "salary" to salary,
                "salaryAdvance" to salaryAdvance,
                "notes" to cleanNotes,
                "status" to STATUS_ACTIVE,
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            newDocRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.CREATE, docPath)
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
    }

    suspend fun updateRecordStatus(
        recordId: String,
        newStatus: String,
    ): Result<Unit> {
        val docPath = "$COLLECTION_DAILY_RECORDS/$recordId"
        return try {
            requireUserId()
            require(recordId.isNotBlank()) { "Invalid record ID." }
            require(newStatus == STATUS_ACTIVE || newStatus == STATUS_CANCELLED) {
                "Invalid status."
            }
            recordsRef.document(recordId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
    }

    suspend fun updateDailyRecord(
        recordId: String,
        date: String,
        orders: Long,
        salary: Double,
        salaryAdvance: Double = 0.0,
        notes: String?,
    ): Result<Unit> {
        val docPath = "$COLLECTION_DAILY_RECORDS/$recordId"
        return try {
            requireUserId()
            require(recordId.isNotBlank()) { "Invalid record ID." }
            require(SecurityUtils.isValidDateString(date)) {
                "Date must be in YYYY-MM-DD format."
            }
            require(orders in 0L..100_000L) {
                "Orders must be between 0 and 100,000."
            }
            require(salary in 0.0..10_000_000.0 && !salary.isNaN() && !salary.isInfinite()) {
                "Salary must be a valid non-negative amount."
            }
            require(salaryAdvance in 0.0..10_000_000.0 && !salaryAdvance.isNaN() && !salaryAdvance.isInfinite()) {
                "Salary advance must be a valid non-negative amount."
            }
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
            require(cleanNotes == null || cleanNotes.length <= 200) {
                "Notes cannot exceed 200 characters."
            }

            val updates = mapOf<String, Any>(
                "date" to date,
                "orders" to orders,
                "salary" to salary,
                "salaryAdvance" to salaryAdvance,
                "notes" to (cleanNotes ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            recordsRef.document(recordId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
    }

    suspend fun authenticateCourier(
        rawIdNumber: String,
        password: String,
    ): Result<Courier> {
        val idNumber = rawIdNumber.trim().uppercase()
        val docPath = "$COLLECTION_COURIERS/$idNumber"
        return try {
            val uid = requireUserId()
            require(SecurityUtils.isValidCourierId(idNumber)) {
                "Please enter a valid Courier ID number."
            }
            require(password.isNotEmpty()) {
                "Please enter your password."
            }
            val docRef = couriersRef.document(idNumber)
            val snap = docRef.get().await()
            val courier = snap.toCourierOrNull()
                ?: return Result.failure(
                    IllegalArgumentException("Courier ID '$idNumber' was not found.")
                )

            if (courier.status != STATUS_ACTIVE) {
                return Result.failure(
                    IllegalStateException("This courier registration has been cancelled. Contact Admin.")
                )
            }

            val expectedHash = SecurityUtils.hashCourierPassword(courier.passwordSalt, password)
            if (expectedHash != courier.passwordHash) {
                return Result.failure(
                    IllegalArgumentException("Incorrect Courier ID or password.")
                )
            }

            if (courier.linkedUid.isNullOrBlank()) {
                docRef.update(
                    mapOf(
                        "linkedUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(courier.copy(linkedUid = uid))
            } else if (courier.linkedUid == uid) {
                Result.success(courier)
            } else {
                Result.failure(
                    IllegalStateException("This Courier ID is already linked to another Google account.")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.GET, docPath)
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
    }

    suspend fun syncCourierUidToRecords(recordIds: List<String>, targetUid: String) {
        if (recordIds.isEmpty() || targetUid.isBlank()) return
        try {
            recordIds.chunked(MAX_BATCH_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.update(
                        recordsRef.document(id),
                        mapOf(
                            "courierUid" to targetUid,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                batch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, COLLECTION_DAILY_RECORDS)
            } catch (_: Throwable) {
                // Logged structurally above.
            }
        }
    }

    private suspend fun syncCourierNameToRecords(courierId: String, newName: String) {
        val snap = recordsRef.whereEqualTo("courierId", courierId).get().await()
        val docs = snap.documents
        if (docs.isEmpty()) return
        docs.chunked(MAX_BATCH_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "courierName" to newName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
        }
    }

    private fun DocumentSnapshot.toCourierOrNull(): Courier? {
        if (!exists()) return null
        val data = data ?: return null
        val idNum = (data["idNumber"] as? String) ?: id
        val name = (data["name"] as? String) ?: return null
        val salt = (data["passwordSalt"] as? String).orEmpty()
        val hash = (data["passwordHash"] as? String).orEmpty()
        val status = (data["status"] as? String) ?: STATUS_ACTIVE
        val linkedUid = (data["linkedUid"] as? String)?.takeIf { it.isNotBlank() }
        val createdByUid = (data["createdByUid"] as? String).orEmpty()
        val createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return Courier(
            id = id,
            idNumber = idNum,
            name = name,
            passwordSalt = salt,
            passwordHash = hash,
            status = status,
            linkedUid = linkedUid,
            createdByUid = createdByUid,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }

    private fun DocumentSnapshot.toDailyRecordOrNull(): DailyRecord? {
        if (!exists()) return null
        val data = data ?: return null
        val courierId = (data["courierId"] as? String) ?: return null
        val courierUid = (data["courierUid"] as? String).orEmpty()
        val courierName = (data["courierName"] as? String).orEmpty()
        val date = (data["date"] as? String).orEmpty()
        val orders = (data["orders"] as? Number)?.toLong() ?: 0L
        val salary = (data["salary"] as? Number)?.toDouble() ?: 0.0
        val salaryAdvance = (data["salaryAdvance"] as? Number)?.toDouble() ?: 0.0
        val notes = (data["notes"] as? String)?.takeIf { it.isNotBlank() }
        val status = (data["status"] as? String) ?: STATUS_ACTIVE
        val createdByUid = (data["createdByUid"] as? String).orEmpty()
        val createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return DailyRecord(
            id = id,
            courierId = courierId,
            courierUid = courierUid,
            courierName = courierName,
            date = date,
            orders = orders,
            salary = salary,
            salaryAdvance = salaryAdvance,
            notes = notes,
            status = status,
            createdByUid = createdByUid,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }

    private companion object {
        const val TAG = "LogisticsRepository"
        const val COLLECTION_COURIERS = "couriers"
        const val COLLECTION_DAILY_RECORDS = "daily_records"
        const val MAX_BATCH_SIZE = 450
    }
}
