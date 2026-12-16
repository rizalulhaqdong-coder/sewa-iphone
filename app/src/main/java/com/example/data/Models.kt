package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class UnitStatus(val label: String) {
    READY("Siap Sewa"),
    RENTED("Disewa"),
    MAINTENANCE("Servis");

    companion object {
        fun fromRaw(raw: String?): UnitStatus =
            entries.firstOrNull { it.name == raw } ?: READY
    }
}

enum class DurationPackage(val label: String, val shortLabel: String, val hours: Int) {
    HOURS_6("6 Jam", "6j", 6),
    HOURS_12("12 Jam", "12j", 12),
    HOURS_24("24 Jam", "24j", 24),
    DAILY("Harian", "Hari", 24);

    companion object {
        fun fromRaw(raw: String?): DurationPackage =
            entries.firstOrNull { it.name == raw } ?: HOURS_24
    }
}

enum class FulfillmentMethod(val label: String) {
    PICK_UP("PICK UP (Ambil di Toko)"),
    COD("COD (Antar ke Lokasi)");

    companion object {
        fun fromRaw(raw: String?): FulfillmentMethod =
            entries.firstOrNull { it.name == raw } ?: PICK_UP
    }
}

enum class PaymentStatus(val label: String) {
    PAID("Lunas"),
    DP("DP / Uang Muka"),
    COD_PENDING("Bayar di Tempat (COD)");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PAID
    }
}

enum class BookingStatus(val label: String) {
    BOOKED("Terjadwal"),
    ACTIVE("Sedang Disewa"),
    COMPLETED("Selesai"),
    CANCELLED("Dibatalkan");

    companion object {
        fun fromRaw(raw: String?): BookingStatus =
            entries.firstOrNull { it.name == raw } ?: BOOKED
    }
}

val SUPPORTED_IPHONE_SERIES = listOf(
    "iPhone XR",
    "iPhone 11",
    "iPhone 11 Pro",
    "iPhone 12",
    "iPhone 12 Pro",
    "iPhone 13",
    "iPhone 13 Pro",
    "iPhone 14 Pro",
    "iPhone 15"
)

@Keep
@IgnoreExtraProperties
data class IphoneUnit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val series: String = "",
    val unitCode: String = "",
    val color: String = "",
    val storageGb: Long = 128L,
    val batteryHealth: Long = 95L,
    val price6Hours: Long = 0L,
    val price12Hours: Long = 0L,
    val price24Hours: Long = 0L,
    val priceDaily: Long = 0L,
    val status: String = UnitStatus.READY.name,
    val photoBase64: String? = null,
    val notes: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val unitStatusEnum: UnitStatus get() = UnitStatus.fromRaw(status)

    fun priceForPackage(pkg: DurationPackage, days: Int = 1): Long {
        return when (pkg) {
            DurationPackage.HOURS_6 -> price6Hours
            DurationPackage.HOURS_12 -> price12Hours
            DurationPackage.HOURS_24 -> price24Hours
            DurationPackage.DAILY -> priceDaily * days.coerceAtLeast(1)
        }
    }

    fun toCreateMap(ownerUid: String): Map<String, Any> {
        return mapOf(
            "userId" to ownerUid,
            "series" to series.trim().take(40),
            "unitCode" to unitCode.trim().take(40),
            "color" to color.trim().take(40),
            "storageGb" to storageGb.coerceIn(16L, 2048L),
            "batteryHealth" to batteryHealth.coerceIn(50L, 100L),
            "price6Hours" to price6Hours.coerceAtLeast(0L),
            "price12Hours" to price12Hours.coerceAtLeast(0L),
            "price24Hours" to price24Hours.coerceAtLeast(0L),
            "priceDaily" to priceDaily.coerceAtLeast(0L),
            "status" to UnitStatus.fromRaw(status).name,
            "photoBase64" to photoBase64?.takeIf { it.isNotBlank() }?.take(140000),
            "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class RentalTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceNumber: String = "",
    val unitId: String = "",
    val unitSeries: String = "",
    val unitCode: String = "",
    val unitColor: String = "",
    val unitPhotoBase64: String? = null,
    val customerName: String = "",
    val customerPhone: String = "",
    val collateralType: String = "KTP Asli",
    val durationPackage: String = DurationPackage.HOURS_24.name,
    val durationDays: Long = 0L,
    val durationHours: Long = 24L,
    val startTimeMillis: Long = 0L,
    val endTimeMillis: Long = 0L,
    val fulfillmentMethod: String = FulfillmentMethod.PICK_UP.name,
    val codAddress: String? = null,
    val codLatitude: Double? = null,
    val codLongitude: Double? = null,
    val codFee: Long = 0L,
    val rentalPrice: Long = 0L,
    val discount: Long = 0L,
    val totalPrice: Long = 0L,
    val paymentStatus: String = PaymentStatus.PAID.name,
    val paidAmount: Long = 0L,
    val bookingStatus: String = BookingStatus.ACTIVE.name,
    val notes: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val durationPackageEnum: DurationPackage get() = DurationPackage.fromRaw(durationPackage)
    val fulfillmentMethodEnum: FulfillmentMethod get() = FulfillmentMethod.fromRaw(fulfillmentMethod)
    val paymentStatusEnum: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
    val bookingStatusEnum: BookingStatus get() = BookingStatus.fromRaw(bookingStatus)

    fun durationDisplayText(): String {
        return when (durationPackageEnum) {
            DurationPackage.HOURS_6 -> "6 Jam"
            DurationPackage.HOURS_12 -> "12 Jam"
            DurationPackage.HOURS_24 -> "24 Jam"
            DurationPackage.DAILY -> "${durationDays.coerceAtLeast(1)} Hari (${durationHours} Jam)"
        }
    }

    fun toCreateMap(ownerUid: String): Map<String, Any> {
        return mapOf(
            "userId" to ownerUid,
            "invoiceNumber" to invoiceNumber.trim().take(40),
            "unitId" to unitId.trim(),
            "unitSeries" to unitSeries.trim().take(40),
            "unitCode" to unitCode.trim().take(40),
            "unitColor" to unitColor.trim().take(40),
            "unitPhotoBase64" to unitPhotoBase64?.takeIf { it.isNotBlank() }?.take(140000),
            "customerName" to customerName.trim().take(80),
            "customerPhone" to customerPhone.trim().take(30),
            "collateralType" to collateralType.trim().take(60),
            "durationPackage" to durationPackageEnum.name,
            "durationDays" to durationDays.coerceIn(0L, 60L),
            "durationHours" to durationHours.coerceIn(1L, 1440L),
            "startTimeMillis" to startTimeMillis,
            "endTimeMillis" to endTimeMillis,
            "fulfillmentMethod" to fulfillmentMethodEnum.name,
            "codAddress" to codAddress?.trim()?.takeIf { it.isNotBlank() }?.take(300),
            "codLatitude" to codLatitude,
            "codLongitude" to codLongitude,
            "codFee" to codFee.coerceAtLeast(0L),
            "rentalPrice" to rentalPrice.coerceAtLeast(0L),
            "discount" to discount.coerceAtLeast(0L),
            "totalPrice" to totalPrice.coerceAtLeast(0L),
            "paymentStatus" to paymentStatusEnum.name,
            "paidAmount" to paidAmount.coerceAtLeast(0L),
            "bookingStatus" to bookingStatusEnum.name,
            "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class StoreSettings(
    @DocumentId val id: String = "config",
    val userId: String = "",
    val storeName: String = "Sewa iPhone Easy",
    val storeAddress: String = "Jl. Kemang Raya No. 88, Jakarta Selatan",
    val storePhone: String = "0812-0000-8899",
    val storeLat: Double? = -6.2607,
    val storeLng: Double? = 106.8136,
    val receiptFooter: String = "Unit wajib kembali tepat waktu. Terima kasih!",
    val defaultCodFee: Long = 20000L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> {
        return mapOf(
            "userId" to ownerUid,
            "storeName" to storeName.trim().take(60).ifEmpty { "Sewa iPhone Easy" },
            "storeAddress" to storeAddress.trim().take(200).ifEmpty { "Outlet Utama" },
            "storePhone" to storePhone.trim().take(30).ifEmpty { "081200008899" },
            "storeLat" to storeLat,
            "storeLng" to storeLng,
            "receiptFooter" to receiptFooter.trim().take(200),
            "defaultCodFee" to defaultCodFee.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

fun defaultSeedUnits(ownerUid: String): List<Pair<String, IphoneUnit>> {
    return listOf(
        "unit_xr_01" to IphoneUnit(
            id = "unit_xr_01", userId = ownerUid, series = "iPhone XR", unitCode = "XR-01",
            color = "Black", storageGb = 128, batteryHealth = 89,
            price6Hours = 55000, price12Hours = 85000, price24Hours = 120000, priceDaily = 110000,
            status = UnitStatus.READY.name, notes = "Fullset kabel lightning + softcase"
        ),
        "unit_11_01" to IphoneUnit(
            id = "unit_11_01", userId = ownerUid, series = "iPhone 11", unitCode = "11-01",
            color = "White", storageGb = 128, batteryHealth = 91,
            price6Hours = 70000, price12Hours = 105000, price24Hours = 150000, priceDaily = 140000,
            status = UnitStatus.READY.name, notes = "Kamera jernih, iCloud kosong"
        ),
        "unit_11p_01" to IphoneUnit(
            id = "unit_11p_01", userId = ownerUid, series = "iPhone 11 Pro", unitCode = "11P-01",
            color = "Midnight Green", storageGb = 256, batteryHealth = 90,
            price6Hours = 85000, price12Hours = 130000, price24Hours = 185000, priceDaily = 170000,
            status = UnitStatus.READY.name, notes = "Triple kamera, tempered glass terpasang"
        ),
        "unit_12_01" to IphoneUnit(
            id = "unit_12_01", userId = ownerUid, series = "iPhone 12", unitCode = "12-01",
            color = "Pacific Blue", storageGb = 128, batteryHealth = 93,
            price6Hours = 90000, price12Hours = 140000, price24Hours = 200000, priceDaily = 185000,
            status = UnitStatus.READY.name, notes = "5G Ready, mulus 98%"
        ),
        "unit_12p_01" to IphoneUnit(
            id = "unit_12p_01", userId = ownerUid, series = "iPhone 12 Pro", unitCode = "12P-01",
            color = "Graphite", storageGb = 256, batteryHealth = 92,
            price6Hours = 105000, price12Hours = 165000, price24Hours = 235000, priceDaily = 220000,
            status = UnitStatus.READY.name, notes = "Cocok foto & video konser"
        ),
        "unit_13_01" to IphoneUnit(
            id = "unit_13_01", userId = ownerUid, series = "iPhone 13", unitCode = "13-01",
            color = "Starlight", storageGb = 128, batteryHealth = 95,
            price6Hours = 115000, price12Hours = 175000, price24Hours = 250000, priceDaily = 235000,
            status = UnitStatus.READY.name, notes = "Cinematic mode aktif"
        ),
        "unit_13p_01" to IphoneUnit(
            id = "unit_13p_01", userId = ownerUid, series = "iPhone 13 Pro", unitCode = "13P-01",
            color = "Sierra Blue", storageGb = 256, batteryHealth = 94,
            price6Hours = 135000, price12Hours = 210000, price24Hours = 295000, priceDaily = 275000,
            status = UnitStatus.READY.name, notes = "ProMotion 120Hz + MagSafe case"
        ),
        "unit_14p_01" to IphoneUnit(
            id = "unit_14p_01", userId = ownerUid, series = "iPhone 14 Pro", unitCode = "14P-01",
            color = "Deep Purple", storageGb = 256, batteryHealth = 97,
            price6Hours = 160000, price12Hours = 245000, price24Hours = 350000, priceDaily = 325000,
            status = UnitStatus.READY.name, notes = "48MP ProRAW + Dynamic Island"
        ),
        "unit_15_01" to IphoneUnit(
            id = "unit_15_01", userId = ownerUid, series = "iPhone 15", unitCode = "15-01",
            color = "Black", storageGb = 128, batteryHealth = 99,
            price6Hours = 175000, price12Hours = 270000, price24Hours = 385000, priceDaily = 360000,
            status = UnitStatus.READY.name, notes = "USB-C fast charging, unit terbaru"
        )
    )
}
