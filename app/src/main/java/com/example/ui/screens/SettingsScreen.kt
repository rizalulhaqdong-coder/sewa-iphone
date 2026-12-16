package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.signOut
import com.example.data.SavedPrinter
import com.example.data.StoreSettings
import com.example.printer.BluetoothPrinterManager
import com.example.ui.RentalViewModel
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.StatusReadyGreen
import com.example.ui.theme.StatusRentedRose
import com.google.firebase.auth.FirebaseUser

@Composable
fun SettingsScreen(
    currentUser: FirebaseUser,
    settings: StoreSettings,
    unitCount: Int,
    rentalCount: Int,
    savedPrinter: SavedPrinter?,
    isBusy: Boolean,
    viewModel: RentalViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var storeName by remember { mutableStateOf(settings.storeName) }
    var storeAddress by remember { mutableStateOf(settings.storeAddress) }
    var storePhone by remember { mutableStateOf(settings.storePhone) }
    var defaultCodFee by remember { mutableStateOf(settings.defaultCodFee.toString()) }
    var receiptFooter by remember { mutableStateOf(settings.receiptFooter) }

    var hasBtPerm by remember { mutableStateOf(BluetoothPrinterManager.hasBluetoothPermission(context)) }
    val pairedCount = remember(hasBtPerm) {
        if (hasBtPerm) BluetoothPrinterManager.getPairedDevices(context).size else 0
    }

    val btLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasBtPerm = results.values.all { it }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(uri)
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupFromUri(uri)
        }
    }

    LaunchedEffect(settings) {
        storeName = settings.storeName
        storeAddress = settings.storeAddress
        storePhone = settings.storePhone
        defaultCodFee = settings.defaultCodFee.toString()
        receiptFooter = settings.receiptFooter
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand & Google Account Card
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0E17)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = Color(0xFF010101),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_sewa_iphone_easy),
                        contentDescription = "Logo Sewa iPhone Easy",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentUser.displayName ?: "Kasir Sewa iPhone Easy",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = currentUser.email ?: currentUser.uid,
                            color = Color(0xFF94A3B8),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    OutlinedButton(
                        onClick = { signOut(credentialManager = credentialManager, scope = scope) },
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Keluar",
                            tint = StatusRentedRose,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Keluar", color = StatusRentedRose)
                    }
                }
            }
        }

        // Store Profile & Receipt Settings
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Store, contentDescription = null, tint = BrandCyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Profil Outlet & Struk Nota", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = { Text("Nama Outlet") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = storeAddress,
                    onValueChange = { storeAddress = it },
                    label = { Text("Alamat Pick Up Outlet") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = storePhone,
                        onValueChange = { storePhone = it },
                        label = { Text("No. WA Outlet") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = defaultCodFee,
                        onValueChange = { defaultCodFee = it.filter { c -> c.isDigit() } },
                        label = { Text("Ongkir COD Default") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = receiptFooter,
                    onValueChange = { receiptFooter = it },
                    label = { Text("Catatan Footer Nota Bluetooth") },
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        viewModel.saveStoreSettings(
                            settings.copy(
                                storeName = storeName,
                                storeAddress = storeAddress,
                                storePhone = storePhone,
                                defaultCodFee = defaultCodFee.toLongOrNull() ?: 20000L,
                                receiptFooter = receiptFooter
                            )
                        )
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Simpan Pengaturan", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Bluetooth Printer & Catalog Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Bluetooth, contentDescription = null, tint = BrandCyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Printer Thermal Bluetooth", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (savedPrinter != null) {
                    Text(
                        text = "Printer default tersimpan: ${savedPrinter.name} (${savedPrinter.address})",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandCyan,
                        fontWeight = FontWeight.Medium
                    )
                }
                Text(
                    text = if (!hasBtPerm) "Izin Bluetooth belum diberikan."
                    else if (pairedCount > 0) "$pairedCount printer/perangkat Bluetooth terpasang."
                    else "Izin aktif. Pasangkan printer thermal 58mm di Pengaturan Bluetooth HP Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasBtPerm && pairedCount > 0) StatusReadyGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!hasBtPerm) {
                    OutlinedButton(
                        onClick = { btLauncher.launch(BluetoothPrinterManager.requiredPermissions()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Aktifkan Izin Printer Bluetooth")
                    }
                }

                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = { viewModel.seedMissingCatalog() },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhoneIphone, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Lengkapi Katalog Default (iPhone XR – 15)")
                }
            }
        }

        // Storage, Offline Cache & Backup Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = BrandCyan)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Penyimpanan & Backup Data",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = "Sinkronisasi aktif",
                        tint = StatusReadyGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Surface(
                    color = StatusReadyGreen.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Cloud Firestore + Cache Offline (100 MB) + Auto-Backup Lokal Aktif",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusReadyGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$unitCount Unit Stok • $rentalCount Transaksi Tersimpan Permanen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Semua transaksi, stok foto unit, draf kasir, dan pilihan printer tersimpan otomatis walau aplikasi ditutup atau offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { exportBackupLauncher.launch("backup_sewa_iphone_easy.json") },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_backup_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Simpan Backup", maxLines = 1)
                    }

                    Button(
                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("import_backup_button")
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pulihkan Data", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}
