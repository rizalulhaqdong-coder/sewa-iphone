package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BackupPayload(
    val units: List<IphoneUnit>,
    val rentals: List<RentalTransaction>,
    val settings: StoreSettings?
)

object BackupManager {

    private const val AUTO_BACKUP_FILENAME = "sewa_iphone_easy_autobackup.json"

    fun buildBackupJson(
        units: List<IphoneUnit>,
        rentals: List<RentalTransaction>,
        settings: StoreSettings
    ): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val settingsObj = JSONObject().apply {
            put("storeName", settings.storeName)
            put("storeAddress", settings.storeAddress)
            put("storePhone", settings.storePhone)
            if (settings.storeLat != null) put("storeLat", settings.storeLat)
            if (settings.storeLng != null) put("storeLng", settings.storeLng)
            put("receiptFooter", settings.receiptFooter)
            put("defaultCodFee", settings.defaultCodFee)
        }
        root.put("settings", settingsObj)

        val unitsArr = JSONArray()
        units.forEach { u ->
            unitsArr.put(JSONObject().apply {
                put("id", u.id)
                put("series", u.series)
                put("unitCode", u.unitCode)
                put("color", u.color)
                put("storageGb", u.storageGb)
                put("batteryHealth", u.batteryHealth)
                put("price6Hours", u.price6Hours)
                put("price12Hours", u.price12Hours)
                put("price24Hours", u.price24Hours)
                put("priceDaily", u.priceDaily)
                put("status", u.status)
                if (!u.photoBase64.isNullOrBlank()) put("photoBase64", u.photoBase64)
                if (!u.notes.isNullOrBlank()) put("notes", u.notes)
            })
        }
        root.put("units", unitsArr)

        val rentalsArr = JSONArray()
        rentals.forEach { r ->
            rentalsArr.put(JSONObject().apply {
                put("id", r.id)
                put("invoiceNumber", r.invoiceNumber)
                put("unitId", r.unitId)
                put("unitSeries", r.unitSeries)
                put("unitCode", r.unitCode)
                put("unitColor", r.unitColor)
                if (!r.unitPhotoBase64.isNullOrBlank()) put("unitPhotoBase64", r.unitPhotoBase64)
                put("customerName", r.customerName)
                put("customerPhone", r.customerPhone)
                put("collateralType", r.collateralType)
                put("durationPackage", r.durationPackage)
                put("durationDays", r.durationDays)
                put("durationHours", r.durationHours)
                put("startTimeMillis", r.startTimeMillis)
                put("endTimeMillis", r.endTimeMillis)
                put("fulfillmentMethod", r.fulfillmentMethod)
                if (!r.codAddress.isNullOrBlank()) put("codAddress", r.codAddress)
                if (r.codLatitude != null) put("codLatitude", r.codLatitude)
                if (r.codLongitude != null) put("codLongitude", r.codLongitude)
                put("codFee", r.codFee)
                put("rentalPrice", r.rentalPrice)
                put("discount", r.discount)
                put("totalPrice", r.totalPrice)
                put("paymentStatus", r.paymentStatus)
                put("paidAmount", r.paidAmount)
                put("bookingStatus", r.bookingStatus)
                if (!r.notes.isNullOrBlank()) put("notes", r.notes)
            })
        }
        root.put("rentals", rentalsArr)

        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): BackupPayload {
        val root = JSONObject(rawJson)
        val settingsObj = root.optJSONObject("settings")
        val settings = settingsObj?.let { s ->
            StoreSettings(
                storeName = s.optString("storeName", "Sewa iPhone Easy"),
                storeAddress = s.optString("storeAddress", "Outlet Utama"),
                storePhone = s.optString("storePhone", "081200008899"),
                storeLat = if (s.has("storeLat")) s.optDouble("storeLat") else null,
                storeLng = if (s.has("storeLng")) s.optDouble("storeLng") else null,
                receiptFooter = s.optString("receiptFooter", ""),
                defaultCodFee = s.optLong("defaultCodFee", 20000L)
            )
        }

        val units = mutableListOf<IphoneUnit>()
        val unitsArr = root.optJSONArray("units") ?: JSONArray()
        for (i in 0 until unitsArr.length()) {
            val u = unitsArr.optJSONObject(i) ?: continue
            units.add(
                IphoneUnit(
                    id = u.optString("id", ""),
                    series = u.optString("series", "iPhone"),
                    unitCode = u.optString("unitCode", "UNIT-${i + 1}"),
                    color = u.optString("color", "Black"),
                    storageGb = u.optLong("storageGb", 128L),
                    batteryHealth = u.optLong("batteryHealth", 95L),
                    price6Hours = u.optLong("price6Hours", 0L),
                    price12Hours = u.optLong("price12Hours", 0L),
                    price24Hours = u.optLong("price24Hours", 0L),
                    priceDaily = u.optLong("priceDaily", 0L),
                    status = u.optString("status", UnitStatus.READY.name),
                    photoBase64 = u.optString("photoBase64", "").ifBlank { null },
                    notes = u.optString("notes", "").ifBlank { null }
                )
            )
        }

        val rentals = mutableListOf<RentalTransaction>()
        val rentalsArr = root.optJSONArray("rentals") ?: JSONArray()
        for (i in 0 until rentalsArr.length()) {
            val r = rentalsArr.optJSONObject(i) ?: continue
            rentals.add(
                RentalTransaction(
                    id = r.optString("id", ""),
                    invoiceNumber = r.optString("invoiceNumber", "SIE-BACKUP-${i + 1}"),
                    unitId = r.optString("unitId", ""),
                    unitSeries = r.optString("unitSeries", ""),
                    unitCode = r.optString("unitCode", ""),
                    unitColor = r.optString("unitColor", ""),
                    unitPhotoBase64 = r.optString("unitPhotoBase64", "").ifBlank { null },
                    customerName = r.optString("customerName", "Pelanggan"),
                    customerPhone = r.optString("customerPhone", "0800"),
                    collateralType = r.optString("collateralType", "KTP Asli"),
                    durationPackage = r.optString("durationPackage", DurationPackage.HOURS_24.name),
                    durationDays = r.optLong("durationDays", 0L),
                    durationHours = r.optLong("durationHours", 24L),
                    startTimeMillis = r.optLong("startTimeMillis", System.currentTimeMillis()),
                    endTimeMillis = r.optLong("endTimeMillis", System.currentTimeMillis() + 3600_000L),
                    fulfillmentMethod = r.optString("fulfillmentMethod", FulfillmentMethod.PICK_UP.name),
                    codAddress = r.optString("codAddress", "").ifBlank { null },
                    codLatitude = if (r.has("codLatitude")) r.optDouble("codLatitude") else null,
                    codLongitude = if (r.has("codLongitude")) r.optDouble("codLongitude") else null,
                    codFee = r.optLong("codFee", 0L),
                    rentalPrice = r.optLong("rentalPrice", 0L),
                    discount = r.optLong("discount", 0L),
                    totalPrice = r.optLong("totalPrice", 0L),
                    paymentStatus = r.optString("paymentStatus", PaymentStatus.PAID.name),
                    paidAmount = r.optLong("paidAmount", 0L),
                    bookingStatus = r.optString("bookingStatus", BookingStatus.COMPLETED.name),
                    notes = r.optString("notes", "").ifBlank { null }
                )
            )
        }

        return BackupPayload(units = units, rentals = rentals, settings = settings)
    }

    suspend fun saveInternalAutoBackup(
        context: Context,
        units: List<IphoneUnit>,
        rentals: List<RentalTransaction>,
        settings: StoreSettings
    ) = withContext(Dispatchers.IO) {
        try {
            val json = buildBackupJson(units, rentals, settings)
            File(context.filesDir, AUTO_BACKUP_FILENAME).writeText(json)
        } catch (_: Exception) {
            // Non-fatal auto-snapshot
        }
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        units: List<IphoneUnit>,
        rentals: List<RentalTransaction>,
        settings: StoreSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val json = buildBackupJson(units, rentals, settings)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Tidak dapat membuka file tujuan")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importFromUri(context: Context, uri: Uri): Result<BackupPayload> = withContext(Dispatchers.IO) {
        try {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("File backup tidak dapat dibaca")
            Result.success(parseBackupJson(text))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
