package com.example.printer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.FulfillmentMethod
import com.example.data.RentalTransaction
import com.example.data.StoreSettings
import com.example.util.formatDateTime
import com.example.util.formatRupiah
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

data class BluetoothPrinterDevice(
    val name: String,
    val address: String
)

object BluetoothPrinterManager {

    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                android.Manifest.permission.BLUETOOTH_CONNECT,
                android.Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(
                android.Manifest.permission.BLUETOOTH,
                android.Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    fun hasBluetoothPermission(context: Context): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun isBluetoothAvailable(context: Context): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter != null
    }

    fun isBluetoothEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter?.isEnabled == true
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(context: Context): List<BluetoothPrinterDevice> {
        if (!hasBluetoothPermission(context)) return emptyList()
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter = manager?.adapter ?: return emptyList()
        return adapter.bondedDevices
            ?.map { device ->
                BluetoothPrinterDevice(
                    name = device.name ?: "Printer Bluetooth",
                    address = device.address
                )
            }
            ?.sortedBy { it.name }
            ?: emptyList()
    }

    fun buildPlainTextReceipt(
        rental: RentalTransaction,
        settings: StoreSettings
    ): String {
        val line = "--------------------------------"
        val sb = StringBuilder()
        sb.appendLine(settings.storeName.uppercase())
        sb.appendLine(settings.storeAddress)
        sb.appendLine("Telp/WA: ${settings.storePhone}")
        sb.appendLine(line)
        sb.appendLine("No Nota : ${rental.invoiceNumber}")
        sb.appendLine("Tanggal : ${formatDateTime(System.currentTimeMillis())}")
        sb.appendLine("Status  : ${rental.bookingStatusEnum.label}")
        sb.appendLine(line)
        sb.appendLine("PENYEWA : ${rental.customerName}")
        sb.appendLine("HP/WA   : ${rental.customerPhone}")
        sb.appendLine("Jaminan : ${rental.collateralType}")
        sb.appendLine(line)
        sb.appendLine("UNIT    : ${rental.unitSeries}")
        sb.appendLine("Kode    : ${rental.unitCode} (${rental.unitColor})")
        sb.appendLine("Paket   : ${rental.durationDisplayText()}")
        sb.appendLine("Mulai   : ${formatDateTime(rental.startTimeMillis)}")
        sb.appendLine("Kembali : ${formatDateTime(rental.endTimeMillis)}")
        sb.appendLine("Metode  : ${if (rental.fulfillmentMethodEnum == FulfillmentMethod.COD) "COD (Antar)" else "PICK UP (Toko)"}")
        if (rental.fulfillmentMethodEnum == FulfillmentMethod.COD && !rental.codAddress.isNullOrBlank()) {
            sb.appendLine("Alamat  : ${rental.codAddress}")
        }
        sb.appendLine(line)
        sb.appendLine(padRow("Harga Sewa", formatRupiah(rental.rentalPrice)))
        if (rental.codFee > 0) {
            sb.appendLine(padRow("Ongkir COD", formatRupiah(rental.codFee)))
        }
        if (rental.discount > 0) {
            sb.appendLine(padRow("Diskon", "-${formatRupiah(rental.discount)}"))
        }
        sb.appendLine(line)
        sb.appendLine(padRow("TOTAL", formatRupiah(rental.totalPrice)))
        sb.appendLine(padRow("Dibayar", formatRupiah(rental.paidAmount)))
        val remaining = (rental.totalPrice - rental.paidAmount).coerceAtLeast(0L)
        sb.appendLine(padRow("Sisa Bayar", formatRupiah(remaining)))
        sb.appendLine("Pembayaran: ${rental.paymentStatusEnum.label}")
        if (!rental.notes.isNullOrBlank()) {
            sb.appendLine(line)
            sb.appendLine("Catatan: ${rental.notes}")
        }
        sb.appendLine(line)
        sb.appendLine(settings.receiptFooter)
        sb.appendLine("Powered by Sewa iPhone Easy")
        return sb.toString()
    }

    private fun padRow(left: String, right: String, width: Int = 32): String {
        val spaces = (width - left.length - right.length).coerceAtLeast(1)
        return left + " ".repeat(spaces) + right
    }

    private fun buildEscPosBytes(rental: RentalTransaction, settings: StoreSettings): ByteArray {
        val out = ByteArrayOutputStream()
        fun cmd(vararg bytes: Int) = bytes.forEach { out.write(it) }
        fun text(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))

        // ESC @ Initialize
        cmd(0x1B, 0x40)
        // Center align + Bold + Double height
        cmd(0x1B, 0x61, 0x01)
        cmd(0x1B, 0x45, 0x01)
        cmd(0x1D, 0x21, 0x11)
        text(settings.storeName.uppercase() + "\n")
        cmd(0x1D, 0x21, 0x00)
        cmd(0x1B, 0x45, 0x00)
        text(settings.storeAddress.take(32) + "\n")
        text("WA: ${settings.storePhone}\n")
        text("--------------------------------\n")

        // Left align body
        cmd(0x1B, 0x61, 0x00)
        text("Nota   : ${rental.invoiceNumber}\n")
        text("Sewa   : ${rental.customerName}\n")
        text("HP/WA  : ${rental.customerPhone}\n")
        text("Jaminan: ${rental.collateralType}\n")
        text("--------------------------------\n")
        cmd(0x1B, 0x45, 0x01)
        text("${rental.unitSeries} [${rental.unitCode}]\n")
        cmd(0x1B, 0x45, 0x00)
        text("Warna  : ${rental.unitColor}\n")
        text("Durasi : ${rental.durationDisplayText()}\n")
        text("Mulai  : ${formatDateTime(rental.startTimeMillis)}\n")
        text("Selesai: ${formatDateTime(rental.endTimeMillis)}\n")
        text("Metode : ${if (rental.fulfillmentMethodEnum == FulfillmentMethod.COD) "COD (Antar)" else "PICK UP"}\n")
        if (rental.fulfillmentMethodEnum == FulfillmentMethod.COD && !rental.codAddress.isNullOrBlank()) {
            text("Alamat : ${rental.codAddress.take(64)}\n")
        }
        text("--------------------------------\n")
        text(padRow("Sewa", formatRupiah(rental.rentalPrice)) + "\n")
        if (rental.codFee > 0) text(padRow("Ongkir COD", formatRupiah(rental.codFee)) + "\n")
        if (rental.discount > 0) text(padRow("Diskon", "-${formatRupiah(rental.discount)}") + "\n")
        cmd(0x1B, 0x45, 0x01)
        text(padRow("TOTAL", formatRupiah(rental.totalPrice)) + "\n")
        cmd(0x1B, 0x45, 0x00)
        text(padRow("Bayar (${rental.paymentStatusEnum.label})", formatRupiah(rental.paidAmount)) + "\n")
        val remaining = (rental.totalPrice - rental.paidAmount).coerceAtLeast(0L)
        text(padRow("Sisa", formatRupiah(remaining)) + "\n")
        text("--------------------------------\n")
        cmd(0x1B, 0x61, 0x01)
        text(settings.receiptFooter + "\n\n\n")
        // Feed & partial cut if supported
        cmd(0x1D, 0x56, 0x42, 0x00)
        return out.toByteArray()
    }

    @SuppressLint("MissingPermission")
    suspend fun printReceipt(
        context: Context,
        deviceAddress: String,
        rental: RentalTransaction,
        settings: StoreSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!hasBluetoothPermission(context)) {
            return@withContext Result.failure(SecurityException("Izin Bluetooth belum diberikan."))
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter
            ?: return@withContext Result.failure(IllegalStateException("Perangkat tidak mendukung Bluetooth."))
        if (!adapter.isEnabled) {
            return@withContext Result.failure(IllegalStateException("Bluetooth sedang mati. Aktifkan Bluetooth terlebih dahulu."))
        }

        return@withContext try {
            val device: BluetoothDevice = adapter.getRemoteDevice(deviceAddress)
            adapter.cancelDiscovery()
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.use { s ->
                s.connect()
                val bytes = buildEscPosBytes(rental, settings)
                s.outputStream.write(bytes)
                s.outputStream.flush()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception("Gagal mencetak ke printer Bluetooth: ${e.localizedMessage ?: "koneksi terputus"}"))
        }
    }
}
