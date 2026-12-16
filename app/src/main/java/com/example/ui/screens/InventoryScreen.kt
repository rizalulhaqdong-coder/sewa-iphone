package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.IphoneUnit
import com.example.data.SUPPORTED_IPHONE_SERIES
import com.example.data.UnitStatus
import com.example.ui.RentalViewModel
import com.example.ui.UiState
import com.example.ui.components.UnitThumbnail
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.StatusMaintenanceSlate
import com.example.ui.theme.StatusReadyGreen
import com.example.ui.theme.StatusRentedRose
import com.example.util.encodeImageUriToBase64
import com.example.util.formatRupiah
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun InventoryScreen(
    unitsState: UiState<List<IphoneUnit>>,
    isBusy: Boolean,
    viewModel: RentalViewModel,
    onRentUnitClick: (unitId: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val units = (unitsState as? UiState.Success)?.data ?: emptyList()

    var seriesFilter by remember { mutableStateOf("Semua") }
    var editingUnit by remember { mutableStateOf<IphoneUnit?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var photoTargetUnitId by remember { mutableStateOf<String?>(null) }
    var unitToDelete by remember { mutableStateOf<IphoneUnit?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetId = photoTargetUnitId
        if (uri != null && targetId != null) {
            scope.launch {
                val base64 = withContext(Dispatchers.IO) {
                    encodeImageUriToBase64(context, uri)
                }
                if (base64 != null) {
                    viewModel.updateUnitPhoto(targetId, base64)
                } else {
                    viewModel.showFeedback("Gagal memproses foto. Coba gambar lain.")
                }
            }
        }
    }

    val filteredUnits = remember(units, seriesFilter) {
        if (seriesFilter == "Semua") units else units.filter { it.series == seriesFilter }
    }

    if (showAddEditDialog) {
        UnitFormDialog(
            initialUnit = editingUnit,
            isBusy = isBusy,
            onDismiss = { showAddEditDialog = false },
            onSave = { unit, isNew ->
                viewModel.saveUnit(unit, isNew) {
                    showAddEditDialog = false
                }
            }
        )
    }

    unitToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { unitToDelete = null },
            title = { Text("Hapus Unit?") },
            text = { Text("Hapus ${target.series} (${target.unitCode}) dari daftar stok?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteUnit(target.id)
                    unitToDelete = null
                }) {
                    Text("Hapus", color = StatusRentedRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { unitToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingUnit = null
                    showAddEditDialog = true
                },
                containerColor = BrandCyan,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_unit_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah Unit iPhone")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Series Filter Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (listOf("Semua") + SUPPORTED_IPHONE_SERIES).forEach { series ->
                    FilterChip(
                        selected = seriesFilter == series,
                        onClick = { seriesFilter = series },
                        label = { Text(series.replace("iPhone ", "")) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandCyan,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            if (unitsState is UiState.Loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BrandCyan)
                }
            } else if (filteredUnits.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Belum ada stok untuk filter ini. Tap + untuk menambahkan unit.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredUnits, key = { it.id }) { unit ->
                        val statusColor = when (unit.unitStatusEnum) {
                            UnitStatus.READY -> StatusReadyGreen
                            UnitStatus.RENTED -> StatusRentedRose
                            UnitStatus.MAINTENANCE -> StatusMaintenanceSlate
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Photo upload icon directly on each stock item
                                    UnitThumbnail(
                                        series = unit.series,
                                        photoBase64 = unit.photoBase64,
                                        size = 76.dp,
                                        showUploadBadge = true,
                                        onClickUpload = {
                                            photoTargetUnitId = unit.id
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier.testTag("upload_photo_${unit.unitCode}")
                                    )

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = unit.series,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Surface(
                                                color = statusColor.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = unit.unitStatusEnum.label,
                                                    color = statusColor,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        Text(
                                            text = "Kode ${unit.unitCode} • ${unit.color} • ${unit.storageGb}GB • BH ${unit.batteryHealth}%",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!unit.notes.isNullOrBlank()) {
                                            Text(
                                                text = unit.notes,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // 4 duration pricing pills
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PricePill("6 Jam", unit.price6Hours, Modifier.weight(1f))
                                    PricePill("12 Jam", unit.price12Hours, Modifier.weight(1f))
                                    PricePill("24 Jam", unit.price24Hours, Modifier.weight(1f))
                                    PricePill("Harian", unit.priceDaily, Modifier.weight(1f))
                                }

                                Spacer(Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                photoTargetUnitId = unit.id
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Foto", style = MaterialTheme.typography.labelMedium)
                                        }

                                        IconButton(onClick = {
                                            editingUnit = unit
                                            showAddEditDialog = true
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit unit")
                                        }
                                        IconButton(onClick = { unitToDelete = unit }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Hapus unit", tint = StatusRentedRose)
                                        }
                                    }

                                    Button(
                                        onClick = { onRentUnitClick(unit.id) },
                                        enabled = unit.unitStatusEnum != UnitStatus.MAINTENANCE,
                                        colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sewa", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PricePill(label: String, price: Long, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = formatRupiah(price).replace("Rp ", ""),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitFormDialog(
    initialUnit: IphoneUnit?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (IphoneUnit, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNew = initialUnit == null

    var series by remember { mutableStateOf(initialUnit?.series ?: SUPPORTED_IPHONE_SERIES.first()) }
    var seriesExpanded by remember { mutableStateOf(false) }
    var unitCode by remember { mutableStateOf(initialUnit?.unitCode ?: "") }
    var color by remember { mutableStateOf(initialUnit?.color ?: "Black") }
    var storageGb by remember { mutableStateOf((initialUnit?.storageGb ?: 128L).toString()) }
    var batteryHealth by remember { mutableStateOf((initialUnit?.batteryHealth ?: 95L).toString()) }
    var price6Hours by remember { mutableStateOf((initialUnit?.price6Hours ?: 80000L).toString()) }
    var price12Hours by remember { mutableStateOf((initialUnit?.price12Hours ?: 120000L).toString()) }
    var price24Hours by remember { mutableStateOf((initialUnit?.price24Hours ?: 175000L).toString()) }
    var priceDaily by remember { mutableStateOf((initialUnit?.priceDaily ?: 160000L).toString()) }
    var status by remember { mutableStateOf(initialUnit?.unitStatusEnum ?: UnitStatus.READY) }
    var photoBase64 by remember { mutableStateOf(initialUnit?.photoBase64) }
    var notes by remember { mutableStateOf(initialUnit?.notes ?: "") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) { encodeImageUriToBase64(context, uri) }
                if (encoded != null) photoBase64 = encoded
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Tambah Stok iPhone" else "Edit Stok ${initialUnit?.unitCode}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UnitThumbnail(
                        series = series,
                        photoBase64 = photoBase64,
                        size = 64.dp,
                        showUploadBadge = true,
                        onClickUpload = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoBase64 != null) "Ganti Foto Unit" else "Upload Foto Unit")
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = seriesExpanded,
                    onExpandedChange = { seriesExpanded = !seriesExpanded }
                ) {
                    OutlinedTextField(
                        value = series,
                        onValueChange = { series = it },
                        readOnly = true,
                        label = { Text("Seri iPhone") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = seriesExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = seriesExpanded,
                        onDismissRequest = { seriesExpanded = false }
                    ) {
                        SUPPORTED_IPHONE_SERIES.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item) },
                                onClick = {
                                    series = item
                                    seriesExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = unitCode,
                        onValueChange = { unitCode = it },
                        label = { Text("Kode Unit") },
                        placeholder = { Text("15-02") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = color,
                        onValueChange = { color = it },
                        label = { Text("Warna") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = storageGb,
                        onValueChange = { storageGb = it.filter { c -> c.isDigit() } },
                        label = { Text("Storage (GB)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = batteryHealth,
                        onValueChange = { batteryHealth = it.filter { c -> c.isDigit() } },
                        label = { Text("Battery %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = price6Hours,
                        onValueChange = { price6Hours = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga 6 Jam") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = price12Hours,
                        onValueChange = { price12Hours = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga 12 Jam") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = price24Hours,
                        onValueChange = { price24Hours = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga 24 Jam") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = priceDaily,
                        onValueChange = { priceDaily = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga /Hari") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Status Unit", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UnitStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan / Kelengkapan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val unit = IphoneUnit(
                        id = initialUnit?.id ?: "",
                        userId = initialUnit?.userId ?: "",
                        series = series,
                        unitCode = unitCode.ifBlank { series.replace("iPhone ", "") + "-01" },
                        color = color.ifBlank { "Black" },
                        storageGb = (storageGb.toLongOrNull() ?: 128L).coerceIn(16L, 2048L),
                        batteryHealth = (batteryHealth.toLongOrNull() ?: 95L).coerceIn(50L, 100L),
                        price6Hours = price6Hours.toLongOrNull() ?: 0L,
                        price12Hours = price12Hours.toLongOrNull() ?: 0L,
                        price24Hours = price24Hours.toLongOrNull() ?: 0L,
                        priceDaily = priceDaily.toLongOrNull() ?: 0L,
                        status = status.name,
                        photoBase64 = photoBase64,
                        notes = notes.trim().takeIf { it.isNotBlank() }
                    )
                    onSave(unit, isNew)
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = BrandCyan)
            ) {
                Text("Simpan", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
