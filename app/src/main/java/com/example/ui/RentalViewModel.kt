package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupManager
import com.example.data.BookingStatus
import com.example.data.IphoneUnit
import com.example.data.LocalPreferencesStore
import com.example.data.PaymentStatus
import com.example.data.PosDraft
import com.example.data.RentalRepository
import com.example.data.RentalTransaction
import com.example.data.SavedPrinter
import com.example.data.StoreSettings
import com.example.data.UnitStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class RentalViewModel(
    private val repository: RentalRepository,
    private val prefsStore: LocalPreferencesStore,
    private val appContext: Context,
    val currentUserId: String
) : ViewModel() {

    val unitsState: StateFlow<UiState<List<IphoneUnit>>> = repository.observeUnits(currentUserId)
        .map<List<IphoneUnit>, UiState<List<IphoneUnit>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing units", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat stok unit"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val rentalsState: StateFlow<UiState<List<RentalTransaction>>> = repository.observeRentals(currentUserId)
        .map<List<RentalTransaction>, UiState<List<RentalTransaction>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing rentals", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat data sewa"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val settingsState: StateFlow<StoreSettings> = repository.observeStoreSettings(currentUserId)
        .map { it ?: StoreSettings(userId = currentUserId) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing settings", firestoreError ?: error)
            emit(StoreSettings(userId = currentUserId))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = StoreSettings(userId = currentUserId)
        )

    val savedPrinter: StateFlow<SavedPrinter?> = prefsStore.savedPrinterFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val posDraft: StateFlow<PosDraft> = prefsStore.posDraftFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = PosDraft()
        )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _activeReceiptRental = MutableStateFlow<RentalTransaction?>(null)
    val activeReceiptRental: StateFlow<RentalTransaction?> = _activeReceiptRental.asStateFlow()

    private val _preselectedUnitId = MutableStateFlow<String?>(null)
    val preselectedUnitId: StateFlow<String?> = _preselectedUnitId.asStateFlow()

    private val _preselectedStartMillis = MutableStateFlow<Long?>(null)
    val preselectedStartMillis: StateFlow<Long?> = _preselectedStartMillis.asStateFlow()

    init {
        viewModelScope.launch {
            val alreadySeeded = prefsStore.isCatalogSeededFlow(currentUserId).first()
            if (!alreadySeeded) {
                repository.seedInitialCatalogIfEmpty().onSuccess {
                    prefsStore.markCatalogSeeded(currentUserId)
                }
            }
        }
        // Automatically persist local JSON backup snapshot whenever cloud data changes
        viewModelScope.launch {
            combine(unitsState, rentalsState, settingsState) { u, r, s ->
                Triple(u, r, s)
            }.collect { (uState, rState, settings) ->
                if (uState is UiState.Success && rState is UiState.Success) {
                    BackupManager.saveInternalAutoBackup(
                        context = appContext,
                        units = uState.data,
                        rentals = rState.data,
                        settings = settings
                    )
                }
            }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(msg: String) {
        _feedbackMessage.value = msg
    }

    fun openReceipt(rental: RentalTransaction) {
        _activeReceiptRental.value = rental
    }

    fun closeReceipt() {
        _activeReceiptRental.value = null
    }

    fun prefillPosSelection(unitId: String?, startMillis: Long? = null) {
        _preselectedUnitId.value = unitId
        _preselectedStartMillis.value = startMillis
    }

    fun consumePrefill() {
        _preselectedUnitId.value = null
        _preselectedStartMillis.value = null
    }

    fun savePrinterSelection(name: String, address: String) {
        viewModelScope.launch {
            prefsStore.savePrinter(name, address)
        }
    }

    fun savePosDraft(draft: PosDraft) {
        viewModelScope.launch {
            prefsStore.savePosDraft(draft)
        }
    }

    fun clearPosDraft() {
        viewModelScope.launch {
            prefsStore.clearPosDraft()
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            val units = (unitsState.value as? UiState.Success)?.data ?: emptyList()
            val rentals = (rentalsState.value as? UiState.Success)?.data ?: emptyList()
            val settings = settingsState.value
            _isBusy.value = true
            val res = BackupManager.exportToUri(appContext, uri, units, rentals, settings)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "Backup tersimpan (${units.size} unit, ${rentals.size} transaksi)"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan file backup"
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val parsed = BackupManager.importFromUri(appContext, uri)
            parsed.onSuccess { payload ->
                val restored = repository.restoreFromBackup(payload)
                _isBusy.value = false
                restored.onSuccess { (uCount, rCount) ->
                    _feedbackMessage.value = "Dipulihkan: $uCount unit & $rCount transaksi ke penyimpanan cloud"
                }.onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Gagal memulihkan data backup"
                }
            }.onFailure { err ->
                _isBusy.value = false
                _feedbackMessage.value = err.localizedMessage ?: "File backup tidak valid"
            }
        }
    }

    fun seedMissingCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.ensureDefaultDataSeeded()
            _isBusy.value = false
            res.onSuccess { added ->
                _feedbackMessage.value = if (added > 0) {
                    "$added seri iPhone default berhasil ditambahkan"
                } else {
                    "Semua seri default (XR – 15) sudah tersedia"
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal memuat katalog default"
            }
        }
    }

    fun saveUnit(unit: IphoneUnit, isNew: Boolean, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveUnit(unit, isNew)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = if (isNew) "Unit ${unit.series} berhasil ditambahkan" else "Data unit diperbarui"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan unit"
            }
        }
    }

    fun updateUnitPhoto(unitId: String, photoBase64: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateUnitPhoto(unitId, photoBase64)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "Foto unit berhasil disimpan"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal mengunggah foto unit"
            }
        }
    }

    fun updateUnitStatus(unitId: String, status: UnitStatus) {
        viewModelScope.launch {
            val res = repository.updateUnitStatus(unitId, status)
            res.onSuccess {
                _feedbackMessage.value = "Status unit diubah ke ${status.label}"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal mengubah status unit"
            }
        }
    }

    fun deleteUnit(unitId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteUnit(unitId)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "Unit dihapus dari stok"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menghapus unit"
            }
        }
    }

    fun createRental(rental: RentalTransaction, openReceiptOnSave: Boolean = true, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createRental(rental)
            _isBusy.value = false
            res.onSuccess { saved ->
                prefsStore.clearPosDraft()
                _feedbackMessage.value = "Transaksi ${saved.invoiceNumber} tersimpan permanen"
                if (openReceiptOnSave) {
                    _activeReceiptRental.value = saved
                }
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan transaksi"
            }
        }
    }

    fun updateRentalStatus(
        rental: RentalTransaction,
        newStatus: BookingStatus,
        newPaymentStatus: PaymentStatus? = null,
        newPaidAmount: Long? = null
    ) {
        viewModelScope.launch {
            val allRentals = (rentalsState.value as? UiState.Success)?.data ?: emptyList()
            val allUnits = (unitsState.value as? UiState.Success)?.data ?: emptyList()
            val unitExists = allUnits.any { it.id == rental.unitId }
            val unitIsMaintenance = allUnits.firstOrNull { it.id == rental.unitId }?.unitStatusEnum == UnitStatus.MAINTENANCE
            val hasOtherActive = allRentals.any {
                it.id != rental.id &&
                    it.unitId == rental.unitId &&
                    it.bookingStatusEnum == BookingStatus.ACTIVE
            }
            val shouldUpdateUnit = unitExists && !unitIsMaintenance && when (newStatus) {
                BookingStatus.ACTIVE -> true
                BookingStatus.COMPLETED, BookingStatus.CANCELLED -> rental.bookingStatusEnum == BookingStatus.ACTIVE
                BookingStatus.BOOKED -> false
            }
            _isBusy.value = true
            val res = repository.updateRentalStatus(
                rental = rental,
                newStatus = newStatus,
                newPaymentStatus = newPaymentStatus,
                newPaidAmount = newPaidAmount,
                hasOtherActiveRentalForUnit = hasOtherActive,
                shouldUpdateUnitStatus = shouldUpdateUnit
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = if (newStatus == BookingStatus.CANCELLED) {
                    "Booking ${rental.invoiceNumber} dibatalkan, jadwal kembali tersedia"
                } else {
                    "Status nota ${rental.invoiceNumber}: ${newStatus.label}"
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal memperbarui status transaksi"
            }
        }
    }

    fun deleteRental(rental: RentalTransaction) {
        viewModelScope.launch {
            val allRentals = (rentalsState.value as? UiState.Success)?.data ?: emptyList()
            val allUnits = (unitsState.value as? UiState.Success)?.data ?: emptyList()
            val unitExists = allUnits.any { it.id == rental.unitId }
            val unitIsMaintenance = allUnits.firstOrNull { it.id == rental.unitId }?.unitStatusEnum == UnitStatus.MAINTENANCE
            val hasOtherActive = allRentals.any {
                it.id != rental.id &&
                    it.unitId == rental.unitId &&
                    it.bookingStatusEnum == BookingStatus.ACTIVE
            }
            val shouldReleaseUnit = unitExists &&
                !unitIsMaintenance &&
                rental.bookingStatusEnum == BookingStatus.ACTIVE
            _isBusy.value = true
            val res = repository.deleteRental(
                rental = rental,
                hasOtherActiveRentalForUnit = hasOtherActive,
                shouldReleaseUnit = shouldReleaseUnit
            )
            _isBusy.value = false
            res.onSuccess {
                if (_activeReceiptRental.value?.id == rental.id) {
                    _activeReceiptRental.value = null
                }
                _feedbackMessage.value = "Jadwal booking ${rental.invoiceNumber} berhasil dihapus"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menghapus jadwal booking"
            }
        }
    }

    fun saveStoreSettings(settings: StoreSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveStoreSettings(settings)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "Pengaturan toko & nota tersimpan"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan pengaturan"
            }
        }
    }

    fun findConflictingRental(
        unitId: String,
        startMillis: Long,
        endMillis: Long,
        rentals: List<RentalTransaction>
    ): RentalTransaction? {
        return rentals.firstOrNull { r ->
            r.unitId == unitId &&
                (r.bookingStatusEnum == BookingStatus.BOOKED || r.bookingStatusEnum == BookingStatus.ACTIVE) &&
                r.startTimeMillis < endMillis &&
                r.endTimeMillis > startMillis
        }
    }

    private companion object {
        const val TAG = "RentalViewModel"
    }
}
