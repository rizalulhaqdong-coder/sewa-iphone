package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

object FirestoreClientProvider {
    @Volatile
    private var configured = false

    fun getDatabase(context: Context): FirebaseFirestore {
        val appContext = context.applicationContext
        val databaseId = appContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        if (!configured) {
            synchronized(this) {
                if (!configured) {
                    try {
                        val settings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(
                                PersistentCacheSettings.newBuilder()
                                    .setSizeBytes(100L * 1024L * 1024L)
                                    .build()
                            )
                            .build()
                        db.firestoreSettings = settings
                    } catch (_: IllegalStateException) {
                        // Already started/configured earlier in process lifecycle
                    }
                    configured = true
                }
            }
        }
        return db
    }
}

class RentalRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirestoreClientProvider.getDatabase(context))

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    fun observeUnits(userId: String): Flow<List<IphoneUnit>> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "users/$userId/units"
        emitAll(
            db.collection("users").document(userId).collection("units")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        IphoneUnit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<IphoneUnit> { unit ->
                            val idx = SUPPORTED_IPHONE_SERIES.indexOf(unit.series)
                            if (idx >= 0) idx else Int.MAX_VALUE
                        }.thenBy { it.unitCode }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRentals(userId: String): Flow<List<RentalTransaction>> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "users/$userId/rentals"
        emitAll(
            db.collection("users").document(userId).collection("rentals")
                .orderBy("startTimeMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RentalTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeStoreSettings(userId: String): Flow<StoreSettings?> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "users/$userId/store_settings/config"
        emitAll(
            db.collection("users").document(userId).collection("store_settings").document("config")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StoreSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun seedInitialCatalogIfEmpty(): Result<Boolean> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/units"
        return try {
            val uid = requireUserId()
            val unitsRef = db.collection("users").document(uid).collection("units")
            val existingUnits = unitsRef.get().await()
            val settingsRef = db.collection("users").document(uid)
                .collection("store_settings").document("config")
            val settingsSnap = settingsRef.get().await()

            if (!existingUnits.isEmpty || settingsSnap.exists()) {
                return Result.success(false)
            }

            val batch = db.batch()
            for ((docId, unit) in defaultSeedUnits(uid)) {
                val docRef = unitsRef.document(docId)
                currentPath = docRef.path
                batch.set(docRef, unit.toCreateMap(uid))
            }
            batch.set(settingsRef, StoreSettings(userId = uid).toCreateMap(uid))
            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun ensureDefaultDataSeeded(): Result<Int> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/units"
        return try {
            val uid = requireUserId()
            val unitsRef = db.collection("users").document(uid).collection("units")
            val existingUnits = unitsRef.get().await()
            val existingSeries = existingUnits.documents.mapNotNull { it.getString("series") }.toSet()

            var addedCount = 0
            val batch = db.batch()
            for ((docId, unit) in defaultSeedUnits(uid)) {
                if (unit.series !in existingSeries && existingUnits.documents.none { it.id == docId }) {
                    val docRef = unitsRef.document(docId)
                    currentPath = docRef.path
                    batch.set(docRef, unit.toCreateMap(uid))
                    addedCount++
                }
            }

            val settingsRef = db.collection("users").document(uid)
                .collection("store_settings").document("config")
            val settingsSnap = settingsRef.get().await()
            if (!settingsSnap.exists()) {
                batch.set(settingsRef, StoreSettings(userId = uid).toCreateMap(uid))
            }

            if (addedCount > 0 || !settingsSnap.exists()) {
                batch.commit().await()
            }
            Result.success(addedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun restoreFromBackup(payload: BackupPayload): Result<Pair<Int, Int>> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)
            val unitsCol = userDoc.collection("units")
            val rentalsCol = userDoc.collection("rentals")
            val existingUnitIds = unitsCol.get().await().documents.map { it.id }.toSet()
            val existingRentalIds = rentalsCol.get().await().documents.map { it.id }.toSet()

            val idPattern = Regex("^[a-zA-Z0-9_\\-]+$")
            val unitIdMap = mutableMapOf<String, String>()
            var restoredUnits = 0

            // Commit units first so rentals existence rule passes
            val unitsBatch = db.batch()
            for (unit in payload.units) {
                val targetId = if (unit.id.isNotBlank() && idPattern.matches(unit.id)) {
                    unit.id
                } else {
                    unitsCol.document().id
                }
                if (unit.id.isNotBlank()) {
                    unitIdMap[unit.id] = targetId
                }
                if (targetId !in existingUnitIds) {
                    val ref = unitsCol.document(targetId)
                    currentPath = ref.path
                    unitsBatch.set(ref, unit.toCreateMap(uid))
                    restoredUnits++
                }
            }
            if (restoredUnits > 0) {
                unitsBatch.commit().await()
            }

            // Restore settings if provided
            payload.settings?.let { st ->
                saveStoreSettings(st)
            }

            // Commit rentals referencing valid existing/restored units
            val validUnitIds = existingUnitIds + unitIdMap.values
            var restoredRentals = 0
            val rentalsBatch = db.batch()
            for (rental in payload.rentals) {
                val mappedUnitId = unitIdMap[rental.unitId] ?: rental.unitId
                if (mappedUnitId.isBlank() || mappedUnitId !in validUnitIds) continue
                val targetRentalId = if (rental.id.isNotBlank() && idPattern.matches(rental.id)) {
                    rental.id
                } else {
                    rentalsCol.document().id
                }
                if (targetRentalId !in existingRentalIds) {
                    val ref = rentalsCol.document(targetRentalId)
                    currentPath = ref.path
                    rentalsBatch.set(ref, rental.copy(unitId = mappedUnitId).toCreateMap(uid))
                    restoredRentals++
                }
            }
            if (restoredRentals > 0) {
                rentalsBatch.commit().await()
            }

            Result.success(restoredUnits to restoredRentals)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun saveUnit(unit: IphoneUnit, isNew: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/units"
        return try {
            val uid = requireUserId()
            require(unit.series.isNotBlank()) { "Seri iPhone wajib diisi" }
            require(unit.unitCode.isNotBlank()) { "Kode unit wajib diisi" }
            require(unit.color.isNotBlank()) { "Warna unit wajib diisi" }

            val unitsCol = db.collection("users").document(uid).collection("units")
            val docRef = if (isNew || unit.id.isBlank()) {
                unitsCol.document()
            } else {
                unitsCol.document(unit.id)
            }
            docPath = docRef.path

            if (isNew || unit.id.isBlank()) {
                docRef.set(unit.toCreateMap(uid)).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "series" to unit.series.trim().take(40),
                    "unitCode" to unit.unitCode.trim().take(40),
                    "color" to unit.color.trim().take(40),
                    "storageGb" to unit.storageGb.coerceIn(16L, 2048L),
                    "batteryHealth" to unit.batteryHealth.coerceIn(50L, 100L),
                    "price6Hours" to unit.price6Hours.coerceAtLeast(0L),
                    "price12Hours" to unit.price12Hours.coerceAtLeast(0L),
                    "price24Hours" to unit.price24Hours.coerceAtLeast(0L),
                    "priceDaily" to unit.priceDaily.coerceAtLeast(0L),
                    "status" to UnitStatus.fromRaw(unit.status).name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                unit.photoBase64?.takeIf { it.isNotBlank() }?.let {
                    updatePayload["photoBase64"] = it.take(140000)
                }
                unit.notes?.trim()?.takeIf { it.isNotBlank() }?.let {
                    updatePayload["notes"] = it.take(300)
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUnitPhoto(unitId: String, photoBase64: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/units/$unitId"
        return try {
            val uid = requireUserId()
            require(unitId.isNotBlank()) { "Unit ID tidak valid" }
            require(photoBase64.isNotBlank() && photoBase64.length <= 140000) { "Ukuran foto terlalu besar" }
            val docRef = db.collection("users").document(uid).collection("units").document(unitId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "photoBase64" to photoBase64,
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

    suspend fun updateUnitStatus(unitId: String, status: UnitStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/units/$unitId"
        return try {
            val uid = requireUserId()
            require(unitId.isNotBlank()) { "Unit ID tidak valid" }
            val docRef = db.collection("users").document(uid).collection("units").document(unitId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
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

    suspend fun deleteUnit(unitId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/units/$unitId"
        return try {
            val uid = requireUserId()
            require(unitId.isNotBlank()) { "Unit ID tidak valid" }
            val docRef = db.collection("users").document(uid).collection("units").document(unitId)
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

    suspend fun createRental(rental: RentalTransaction): Result<RentalTransaction> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rentals"
        return try {
            val uid = requireUserId()
            require(rental.unitId.isNotBlank()) { "Unit iPhone harus dipilih" }
            require(rental.customerName.isNotBlank()) { "Nama penyewa wajib diisi" }
            require(rental.customerPhone.trim().length >= 4) { "Nomor HP/WA penyewa minimal 4 digit" }
            require(rental.endTimeMillis > rental.startTimeMillis) { "Waktu selesai harus setelah waktu mulai" }

            val rentalsCol = db.collection("users").document(uid).collection("rentals")
            val rentalDocRef = rentalsCol.document()
            docPath = rentalDocRef.path

            val batch = db.batch()
            batch.set(rentalDocRef, rental.toCreateMap(uid))

            if (rental.bookingStatusEnum == BookingStatus.ACTIVE) {
                val unitDocRef = db.collection("users").document(uid)
                    .collection("units").document(rental.unitId)
                batch.update(
                    unitDocRef,
                    mapOf(
                        "status" to UnitStatus.RENTED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(rental.copy(id = rentalDocRef.id, userId = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRentalStatus(
        rental: RentalTransaction,
        newStatus: BookingStatus,
        newPaymentStatus: PaymentStatus? = null,
        newPaidAmount: Long? = null,
        hasOtherActiveRentalForUnit: Boolean = false,
        shouldUpdateUnitStatus: Boolean = true
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rentals/${rental.id}"
        return try {
            val uid = requireUserId()
            require(rental.id.isNotBlank()) { "ID Transaksi tidak valid" }
            val rentalRef = db.collection("users").document(uid).collection("rentals").document(rental.id)
            docPath = rentalRef.path

            val payload = mutableMapOf<String, Any>(
                "bookingStatus" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newPaymentStatus != null) {
                payload["paymentStatus"] = newPaymentStatus.name
            }
            if (newPaidAmount != null) {
                payload["paidAmount"] = newPaidAmount.coerceAtLeast(0L)
            }

            val batch = db.batch()
            batch.update(rentalRef, payload)

            if (shouldUpdateUnitStatus && rental.unitId.isNotBlank()) {
                val unitRef = db.collection("users").document(uid).collection("units").document(rental.unitId)
                val targetUnitStatus = when (newStatus) {
                    BookingStatus.ACTIVE -> UnitStatus.RENTED
                    BookingStatus.COMPLETED, BookingStatus.CANCELLED -> {
                        if (hasOtherActiveRentalForUnit) UnitStatus.RENTED else UnitStatus.READY
                    }
                    BookingStatus.BOOKED -> null
                }
                if (targetUnitStatus != null) {
                    batch.update(
                        unitRef,
                        mapOf(
                            "status" to targetUnitStatus.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRental(
        rental: RentalTransaction,
        hasOtherActiveRentalForUnit: Boolean = false,
        shouldReleaseUnit: Boolean = false
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rentals/${rental.id}"
        return try {
            val uid = requireUserId()
            require(rental.id.isNotBlank()) { "ID Transaksi tidak valid" }
            val rentalRef = db.collection("users").document(uid).collection("rentals").document(rental.id)
            docPath = rentalRef.path

            val batch = db.batch()
            batch.delete(rentalRef)

            if (shouldReleaseUnit && rental.unitId.isNotBlank()) {
                val unitRef = db.collection("users").document(uid).collection("units").document(rental.unitId)
                val targetUnitStatus = if (hasOtherActiveRentalForUnit) UnitStatus.RENTED else UnitStatus.READY
                batch.update(
                    unitRef,
                    mapOf(
                        "status" to targetUnitStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveStoreSettings(settings: StoreSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/store_settings/config"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("store_settings").document("config")
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(settings.toCreateMap(uid)).await()
            } else {
                val updateMap = mapOf(
                    "storeName" to settings.storeName.trim().take(60).ifEmpty { "Sewa iPhone Easy" },
                    "storeAddress" to settings.storeAddress.trim().take(200).ifEmpty { "Outlet Utama" },
                    "storePhone" to settings.storePhone.trim().take(30).ifEmpty { "081200008899" },
                    "storeLat" to settings.storeLat,
                    "storeLng" to settings.storeLng,
                    "receiptFooter" to settings.receiptFooter.trim().take(200),
                    "defaultCodFee" to settings.defaultCodFee.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
