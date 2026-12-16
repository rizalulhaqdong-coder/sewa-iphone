package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RentalTransaction
import com.example.data.SavedPrinter
import com.example.data.StoreSettings
import com.example.printer.BluetoothPrinterDevice
import com.example.printer.BluetoothPrinterManager
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusReadyGreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptSheet(
    rental: RentalTransaction,
    settings: StoreSettings,
    savedPrinter: SavedPrinter? = null,
    onPrinterSelected: (String, String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var hasBtPerm by remember { mutableStateOf(BluetoothPrinterManager.hasBluetoothPermission(context)) }
    var pairedPrinters by remember { mutableStateOf<List<BluetoothPrinterDevice>>(emptyList()) }
    var selectedPrinter by remember { mutableStateOf<BluetoothPrinterDevice?>(null) }
    var isPrinting by remember { mutableStateOf(false) }
    var printStatus by remember { mutableStateOf<String?>(null) }
    var printSuccess by remember { mutableStateOf(false) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasBtPerm = results.values.all { it }
        if (hasBtPerm) {
            pairedPrinters = BluetoothPrinterManager.getPairedDevices(context)
            if (selectedPrinter == null && pairedPrinters.isNotEmpty()) {
                selectedPrinter = pairedPrinters.firstOrNull { it.address == savedPrinter?.address }
                    ?: pairedPrinters.first()
            }
        } else {
            printStatus = "Izin Bluetooth diperlukan untuk terhubung ke printer thermal."
            printSuccess = false
        }
    }

    LaunchedEffect(hasBtPerm, savedPrinter) {
        if (hasBtPerm) {
            pairedPrinters = BluetoothPrinterManager.getPairedDevices(context)
            if (pairedPrinters.isNotEmpty()) {
                val matchedSaved = savedPrinter?.let { sp ->
                    pairedPrinters.firstOrNull { it.address == sp.address }
                }
                if (selectedPrinter == null) {
                    selectedPrinter = matchedSaved ?: pairedPrinters.first()
                }
            }
        }
    }

    val receiptText = remember(rental, settings) {
        BluetoothPrinterManager.buildPlainTextReceipt(rental, settings)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Nota & Cetak Bluetooth",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = rental.invoiceNumber,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Tutup nota")
                }
            }

            Spacer(Modifier.height(12.dp))

            // Authentic 58mm Thermal Paper Preview
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(14.dp)),
                color = Color(0xFFFFFBEB),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "PRATINJAU STRUK 58MM",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = receiptText,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFF0F172A)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Bluetooth Thermal Printer Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Bluetooth,
                        contentDescription = null,
                        tint = BrandCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Printer Thermal Bluetooth",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (hasBtPerm) {
                    IconButton(
                        onClick = {
                            pairedPrinters = BluetoothPrinterManager.getPairedDevices(context)
                            printStatus = if (pairedPrinters.isEmpty()) {
                                "Belum ada printer terpasang. Pasangkan printer di Pengaturan Bluetooth Android."
                            } else {
                                "${pairedPrinters.size} perangkat Bluetooth terdeteksi."
                            }
                            printSuccess = false
                        }
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh printer")
                    }
                }
            }

            if (!BluetoothPrinterManager.isBluetoothAvailable(context)) {
                Text(
                    text = "Perangkat / emulator ini tidak memiliki adapter Bluetooth aktif. Gunakan tombol Bagikan Struk di bawah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (!hasBtPerm) {
                OutlinedButton(
                    onClick = {
                        btPermissionLauncher.launch(BluetoothPrinterManager.requiredPermissions())
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Izinkan Akses Printer Bluetooth")
                }
            } else if (pairedPrinters.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada printer Bluetooth yang di-pair. Buka Pengaturan > Bluetooth di HP Anda lalu hubungkan ke printer thermal (58mm/80mm).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pairedPrinters.forEach { device ->
                        val isSelected = selectedPrinter?.address == device.address
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) BrandCyan.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) BrandCyan else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    selectedPrinter = device
                                    onPrinterSelected(device.name, device.address)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = device.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = device.address,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Dipilih",
                                    tint = BrandCyan
                                )
                            }
                        }
                    }
                }
            }

            if (!printStatus.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = printStatus ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (printSuccess) StatusReadyGreen else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Nota ${rental.invoiceNumber}")
                            putExtra(Intent.EXTRA_TEXT, receiptText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Bagikan Nota Sewa"))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("share_receipt_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bagikan")
                }

                Button(
                    onClick = {
                        if (!hasBtPerm) {
                            btPermissionLauncher.launch(BluetoothPrinterManager.requiredPermissions())
                            return@Button
                        }
                        val target = selectedPrinter
                        if (target == null) {
                            printStatus = "Pilih printer Bluetooth terlebih dahulu."
                            printSuccess = false
                            return@Button
                        }
                        isPrinting = true
                        printStatus = null
                        scope.launch {
                            val result = BluetoothPrinterManager.printReceipt(
                                context = context,
                                deviceAddress = target.address,
                                rental = rental,
                                settings = settings
                            )
                            isPrinting = false
                            result.onSuccess {
                                onPrinterSelected(target.name, target.address)
                                printSuccess = true
                                printStatus = "Nota berhasil dicetak ke ${target.name}!"
                            }.onFailure { err ->
                                printSuccess = false
                                printStatus = err.localizedMessage ?: "Gagal mencetak nota"
                            }
                        }
                    },
                    enabled = !isPrinting,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("print_bluetooth_button")
                ) {
                    if (isPrinting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Mencetak...", color = Color.White)
                    } else {
                        Icon(Icons.Filled.Print, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print Bluetooth", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
