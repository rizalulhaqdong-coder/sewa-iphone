package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BookingStatus
import com.example.data.DurationPackage
import com.example.data.FulfillmentMethod
import com.example.data.IphoneUnit
import com.example.data.PaymentStatus
import com.example.data.PosDraft
import com.example.data.RentalTransaction
import com.example.data.SUPPORTED_IPHONE_SERIES
import com.example.data.StoreSettings
import com.example.data.UnitStatus
import com.example.ui.RentalViewModel
import com.example.ui.UiState
import com.example.ui.components.CodLocationPickerDialog
import com.example.ui.components.UnitThumbnail
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.StatusBookedAmber
import com.example.ui.theme.StatusReadyGreen
import com.example.ui.theme.StatusRentedRose
import com.example.util.buildNext30Days
import com.example.util.formatDateTime
import com.example.util.formatRupiah
import com.example.util.generateInvoiceNumber
import com.example.util.startOfDayMillis
import java.util.Calendar
import kotlinx.coroutines.delay

@Composable
fun PosBookingScreen(
    unitsState: UiState<List<IphoneUnit>>,
    rentalsState: UiState<List<RentalTransaction>>,
    settings: StoreSettings,
    isBusy: Boolean,
    preselectedUnitId: String?,
    preselectedStartMillis: Long?,
    onConsumePrefill: () -> Unit,
    viewModel: RentalViewModel
) {
    val units = (unitsState as? UiState.Success)?.data ?: emptyList()
    val rentals = (rentalsState as? UiState.Success)?.data ?: emptyList()
    val days30 = remember { buildNext30Days() }

    var seriesFilter by remember { mutableStateOf("Semua") }
    var selectedUnitId by remember { mutableStateOf<String?>(null) }

    // Order Mode: true = Sewa Sekarang (mulai sekarang), false = Booking Jadwal (pilih tanggal & jam)
    var isImmediateRental by remember { mutableStateOf(true) }
    var selectedDayIndex by remember { mutableIntStateOf(0) }
    var selectedStartHour by remember { mutableIntStateOf(9) }

    var durationPackage by remember { mutableStateOf(DurationPackage.HOURS_24) }
    var dailyCount by remember { mutableIntStateOf(2) }

    // Fulfillment: PICK_UP vs COD
    var fulfillmentMethod by remember { mutableStateOf(FulfillmentMethod.PICK_UP) }
    var codAddress by remember { mutableStateOf("") }
    var codLat by remember { mutableStateOf<Double?>(null) }
    var codLng by remember { mutableStateOf<Double?>(null) }
    var codFeeText by remember { mutableStateOf(settings.defaultCodFee.toString()) }
    var showCodMapDialog by remember { mutableStateOf(false) }

    // Customer & Payment fields
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var collateralType by remember { mutableStateOf("KTP Asli") }
    var discountText by remember { mutableStateOf("0") }
    var paymentStatus by remember { mutableStateOf(PaymentStatus.PAID) }
    var paidAmountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val savedDraft by viewModel.posDraft.collectAsStateWithLifecycle()
    var draftRestored by remember { mutableStateOf(false) }

    LaunchedEffect(savedDraft) {
        if (!draftRestored) {
            val hasDraftContent = savedDraft.customerName.isNotBlank() ||
                savedDraft.customerPhone.isNotBlank() ||
                savedDraft.codAddress.isNotBlank() ||
                savedDraft.notes.isNotBlank() ||
                savedDraft.unitId.isNotBlank()
            if (hasDraftContent) {
                if (selectedUnitId == null && savedDraft.unitId.isNotBlank()) {
                    selectedUnitId = savedDraft.unitId
                }
                if (customerName.isBlank()) customerName = savedDraft.customerName
                if (customerPhone.isBlank()) customerPhone = savedDraft.customerPhone
                if (savedDraft.collateralType.isNotBlank()) collateralType = savedDraft.collateralType
                runCatching { DurationPackage.valueOf(savedDraft.durationPackage) }
                    .getOrNull()?.let { durationPackage = it }
                runCatching { FulfillmentMethod.valueOf(savedDraft.fulfillmentMethod) }
                    .getOrNull()?.let { fulfillmentMethod = it }
                if (codAddress.isBlank()) codAddress = savedDraft.codAddress
                if (savedDraft.codFee.isNotBlank()) codFeeText = savedDraft.codFee
                if (notes.isBlank()) notes = savedDraft.notes
                draftRestored = true
            }
        }
    }

    LaunchedEffect(
        selectedUnitId,
        customerName,
        customerPhone,
        collateralType,
        durationPackage,
        fulfillmentMethod,
        codAddress,
        codFeeText,
        notes
    ) {
        delay(350L)
        viewModel.savePosDraft(
            PosDraft(
                unitId = selectedUnitId ?: "",
                customerName = customerName,
                customerPhone = customerPhone,
                collateralType = collateralType,
                durationPackage = durationPackage.name,
                fulfillmentMethod = fulfillmentMethod.name,
                codAddress = codAddress,
                codFee = codFeeText,
                notes = notes
            )
        )
    }

    LaunchedEffect(settings.defaultCodFee) {
        if (codFeeText == "20000" || codFeeText.isBlank()) {
            codFeeText = settings.defaultCodFee.toString()
        }
    }

    // Apply prefill when coming from Schedule / Inventory
    LaunchedEffect(preselectedUnitId, preselectedStartMillis, units) {
        if (preselectedUnitId != null) {
            selectedUnitId = preselectedUnitId
            val targetUnit = units.firstOrNull { it.id == preselectedUnitId }
            if (targetUnit != null) {
                seriesFilter = "Semua"
            }
        }
        if (preselectedStartMillis != null) {
            val targetDayStart = startOfDayMillis(preselectedStartMillis)
            val idx = days30.indexOfFirst { it.startOfDayMillis == targetDayStart }
            if (idx >= 0) {
                isImmediateRental = idx == 0 && System.currentTimeMillis() - preselectedStartMillis < 3600_000L
                selectedDayIndex = idx
            }
        }
        if (preselectedUnitId != null || preselectedStartMillis != null) {
            onConsumePrefill()
        }
    }

    // Default unit selection
    LaunchedEffect(units) {
        if (selectedUnitId == null && units.isNotEmpty()) {
            selectedUnitId = units.firstOrNull { it.unitStatusEnum == UnitStatus.READY }?.id ?: units.first().id
        }
    }

    val filteredUnits = remember(units, seriesFilter) {
        if (seriesFilter == "Semua") units else units.filter { it.series == seriesFilter }
    }
    val selectedUnit = remember(units, selectedUnitId) {
        units.firstOrNull { it.id == selectedUnitId }
    }

    val startTimeMillis = remember(isImmediateRental, selectedDayIndex, selectedStartHour, days30) {
        if (isImmediateRental) {
            System.currentTimeMillis()
        } else {
            val daySlot = days30.getOrElse(selectedDayIndex) { days30.first() }
            Calendar.getInstance().apply {
                timeInMillis = daySlot.startOfDayMillis
                set(Calendar.HOUR_OF_DAY, selectedStartHour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
    }

    val totalHours = remember(durationPackage, dailyCount) {
        when (durationPackage) {
            DurationPackage.HOURS_6 -> 6
            DurationPackage.HOURS_12 -> 12
            DurationPackage.HOURS_24 -> 24
            DurationPackage.DAILY -> dailyCount.coerceIn(1, 30) * 24
        }
    }
    val endTimeMillis = startTimeMillis + totalHours.toLong() * 3600_000L

    val rentalPrice = remember(selectedUnit, durationPackage, dailyCount) {
        selectedUnit?.priceForPackage(durationPackage, dailyCount) ?: 0L
    }
    val codFee = remember(fulfillmentMethod, codFeeText) {
        if (fulfillmentMethod == FulfillmentMethod.COD) codFeeText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L else 0L
    }
    val discount = discountText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val totalPrice = (rentalPrice + codFee - discount).coerceAtLeast(0L)

    // Auto-sync paid amount when PAID or COD_PENDING
    LaunchedEffect(totalPrice, paymentStatus) {
        when (paymentStatus) {
            PaymentStatus.PAID -> paidAmountText = totalPrice.toString()
            PaymentStatus.COD_PENDING -> paidAmountText = "0"
            PaymentStatus.DP -> if (paidAmountText.isBlank()) paidAmountText = (totalPrice / 2).toString()
        }
    }

    val conflictRental = remember(selectedUnit, startTimeMillis, endTimeMillis, rentals) {
        selectedUnit?.let { u ->
            viewModel.findConflictingRental(u.id, startTimeMillis, endTimeMillis, rentals)
        }
    }

    if (showCodMapDialog) {
        CodLocationPickerDialog(
            initialAddress = codAddress,
            initialLat = codLat,
            initialLng = codLng,
            storeLat = settings.storeLat ?: -6.2607,
            storeLng = settings.storeLng ?: 106.8136,
            defaultCodFee = settings.defaultCodFee,
            onConfirm = { addr, lat, lng, suggestedFee ->
                codAddress = addr
                codLat = lat
                codLng = lng
                codFeeText = suggestedFee.toString()
                showCodMapDialog = false
            },
            onDismiss = { showCodMapDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Mode Switch: Sewa Sekarang vs Booking Jadwal
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val modes = listOf(true to "Sewa Sekarang", false to "Booking Jadwal")
            modes.forEach { (immediate, label) ->
                val active = isImmediateRental == immediate
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (active) BrandCyan else Color.Transparent)
                        .clickable {
                            isImmediateRental = immediate
                            if (!immediate && fulfillmentMethod == FulfillmentMethod.COD) {
                                paymentStatus = PaymentStatus.DP
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Section 1: Pilih Unit iPhone
        Text(
            text = "1. Pilih Seri & Unit iPhone",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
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
            Box(Modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BrandCyan)
            }
        } else if (filteredUnits.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Belum ada unit di seri ini. Tambahkan unit pada tab Stok.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(filteredUnits, key = { it.id }) { unit ->
                    val isSelected = unit.id == selectedUnitId
                    val hasSlotConflict = viewModel.findConflictingRental(
                        unit.id, startTimeMillis, endTimeMillis, rentals
                    ) != null
                    val statusColor = when {
                        unit.unitStatusEnum == UnitStatus.MAINTENANCE -> MaterialTheme.colorScheme.onSurfaceVariant
                        hasSlotConflict -> StatusRentedRose
                        unit.unitStatusEnum == UnitStatus.RENTED && isImmediateRental -> StatusRentedRose
                        else -> StatusReadyGreen
                    }

                    Card(
                        modifier = Modifier
                            .width(188.dp)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) BrandCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { selectedUnitId = unit.id },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) BrandCyan.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                UnitThumbnail(
                                    series = unit.series,
                                    photoBase64 = unit.photoBase64,
                                    size = 52.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = unit.series,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${unit.unitCode} • ${unit.storageGb}GB",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = when {
                                            unit.unitStatusEnum == UnitStatus.MAINTENANCE -> "Servis"
                                            hasSlotConflict -> "Bentrok Jadwal"
                                            else -> "Tersedia"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "${formatRupiah(unit.price6Hours)} / 6j",
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandCyan,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Section 2: Durasi Sewa (6 Jam, 12 Jam, 24 Jam, Harian) & Jadwal
        Text(
            text = "2. Durasi & Waktu Sewa",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DurationPackage.entries.forEach { pkg ->
                val active = durationPackage == pkg
                val pkgPrice = selectedUnit?.priceForPackage(pkg, if (pkg == DurationPackage.DAILY) dailyCount else 1) ?: 0L
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            width = if (active) 2.dp else 1.dp,
                            color = if (active) BrandCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { durationPackage = pkg },
                    color = if (active) BrandCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = pkg.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (active) BrandCyan else MaterialTheme.colorScheme.onSurface
                        )
                        if (selectedUnit != null) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = formatRupiah(pkgPrice).replace("Rp ", ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (durationPackage == DurationPackage.DAILY) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Jumlah Hari Sewa", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${dailyCount * 24} Jam total sewa", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (dailyCount > 1) dailyCount-- },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "Kurangi hari")
                        }
                        Text(
                            text = "$dailyCount Hari",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = { if (dailyCount < 30) dailyCount++ },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Tambah hari")
                        }
                    }
                }
            }
        }

        if (!isImmediateRental) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pilih Tanggal Booking (30 Hari Ke Depan)", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(days30, key = { it.dayIndex }) { day ->
                        val active = selectedDayIndex == day.dayIndex
                        Surface(
                            modifier = Modifier
                                .width(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) BrandCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedDayIndex = day.dayIndex },
                            color = if (active) BrandCyan else MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (day.isToday) "Hari Ini" else day.dayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = day.dayNumber,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = day.monthShort,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (active) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Text("Jam Mulai Pengambilan / Antar (WIB)", style = MaterialTheme.typography.labelLarge)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items((4..24).toList(), key = { it }) { hr ->
                        val displayHour = if (hr == 24) 0 else hr
                        val hourLabel = "${displayHour.toString().padStart(2, '0')}:00"
                        FilterChip(
                            selected = selectedStartHour == hr,
                            onClick = { selectedStartHour = hr },
                            label = { Text(hourLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandCyan,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("start_hour_chip_$hourLabel")
                        )
                    }
                }
            }
        }

        // Start & End time summary + Conflict check
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (conflictRental != null) StatusRentedRose.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.surfaceVariant
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (conflictRental != null) Icons.Filled.Warning else Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = if (conflictRental != null) StatusRentedRose else BrandCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${formatDateTime(startTimeMillis)}  →  ${formatDateTime(endTimeMillis)} WIB",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (conflictRental != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Jadwal bentrok dengan ${conflictRental.customerName} (${conflictRental.invoiceNumber}) sampai ${formatDateTime(conflictRental.endTimeMillis)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusRentedRose,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Section 3: Menu PICK UP dan COD
        Text(
            text = "3. Metode Serah-Terima (Pick Up / COD)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FulfillmentCard(
                title = "PICK UP",
                subtitle = "Ambil di Toko",
                icon = Icons.Filled.Storefront,
                selected = fulfillmentMethod == FulfillmentMethod.PICK_UP,
                onClick = { fulfillmentMethod = FulfillmentMethod.PICK_UP },
                modifier = Modifier
                    .weight(1f)
                    .testTag("fulfillment_pickup")
            )
            FulfillmentCard(
                title = "COD",
                subtitle = "Antar ke Lokasi",
                icon = Icons.Filled.LocalShipping,
                selected = fulfillmentMethod == FulfillmentMethod.COD,
                onClick = {
                    fulfillmentMethod = FulfillmentMethod.COD
                    if (isImmediateRental) {
                        paymentStatus = PaymentStatus.COD_PENDING
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("fulfillment_cod")
            )
        }

        if (fulfillmentMethod == FulfillmentMethod.PICK_UP) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Storefront, contentDescription = null, tint = BrandCyan)
                    Column {
                        Text("Lokasi Pick Up Outlet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(settings.storeAddress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BrandCyan.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = codAddress,
                        onValueChange = { codAddress = it },
                        label = { Text("Alamat Pengantaran COD") },
                        placeholder = { Text("Contoh: Jl. Sudirman No. 45, Lobby Utara") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showCodMapDialog = true },
                            modifier = Modifier.weight(1.2f)
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (codLat != null) "Ubah Titik Maps" else "Pilih Peta / GPS")
                        }

                        OutlinedTextField(
                            value = codFeeText,
                            onValueChange = { codFeeText = it.filter { c -> c.isDigit() } },
                            label = { Text("Ongkir COD") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (codLat != null && codLng != null) {
                        Text(
                            text = "Titik koordinat tersimpan: ${"%.5f".format(codLat)}, ${"%.5f".format(codLng)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusReadyGreen
                        )
                    }
                }
            }
        }

        // Section 4: Data Penyewa & Pembayaran
        Text(
            text = "4. Data Penyewa & Pembayaran",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Nama Lengkap Penyewa") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("No. HP / WhatsApp") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("customer_phone_input")
                    )
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it.filter { c -> c.isDigit() } },
                        label = { Text("Diskon (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }

                Text("Jaminan Penyewa", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("KTP Asli", "SIM A/C", "Paspor", "Deposit Rp 500rb", "KTM").forEach { col ->
                        FilterChip(
                            selected = collateralType == col,
                            onClick = { collateralType = col },
                            label = { Text(col) }
                        )
                    }
                }

                Text("Status Pembayaran", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentStatus.entries.forEach { st ->
                        FilterChip(
                            selected = paymentStatus == st,
                            onClick = { paymentStatus = st },
                            label = { Text(st.label) }
                        )
                    }
                }

                if (paymentStatus == PaymentStatus.DP) {
                    OutlinedTextField(
                        value = paidAmountText,
                        onValueChange = { paidAmountText = it.filter { c -> c.isDigit() } },
                        label = { Text("Nominal DP Dibayar (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Kasir / Kelengkapan (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Total & Submit Card
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SummaryPriceRow("Sewa ${selectedUnit?.series ?: "-"} (${durationPackage.label})", formatRupiah(rentalPrice))
                if (codFee > 0) {
                    SummaryPriceRow("Ongkos Kirim COD", formatRupiah(codFee))
                }
                if (discount > 0) {
                    SummaryPriceRow("Diskon", "-${formatRupiah(discount)}")
                }
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("TOTAL BAYAR", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = formatRupiah(totalPrice),
                            color = Color(0xFF38BDF8),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (isImmediateRental) "Status: Aktif" else "Status: Booking",
                        color = if (isImmediateRental) StatusReadyGreen else StatusBookedAmber,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(14.dp))

                Button(
                    onClick = {
                        val unit = selectedUnit
                        if (unit == null) {
                            viewModel.showFeedback("Pilih unit iPhone terlebih dahulu")
                            return@Button
                        }
                        if (unit.unitStatusEnum == UnitStatus.MAINTENANCE) {
                            viewModel.showFeedback("Unit ${unit.unitCode} sedang dalam servis/maintenance")
                            return@Button
                        }
                        if (conflictRental != null) {
                            viewModel.showFeedback("Jadwal bentrok! Pilih unit atau jam lain.")
                            return@Button
                        }
                        if (customerName.isBlank()) {
                            viewModel.showFeedback("Nama penyewa wajib diisi")
                            return@Button
                        }
                        if (customerPhone.trim().length < 4) {
                            viewModel.showFeedback("No. HP/WA minimal 4 digit")
                            return@Button
                        }
                        if (fulfillmentMethod == FulfillmentMethod.COD && codAddress.isBlank()) {
                            viewModel.showFeedback("Alamat pengantaran COD wajib diisi")
                            return@Button
                        }

                        val paidAmt = when (paymentStatus) {
                            PaymentStatus.PAID -> totalPrice
                            PaymentStatus.COD_PENDING -> 0L
                            PaymentStatus.DP -> (paidAmountText.toLongOrNull() ?: 0L).coerceAtMost(totalPrice)
                        }

                        val rental = RentalTransaction(
                            invoiceNumber = generateInvoiceNumber(),
                            unitId = unit.id,
                            unitSeries = unit.series,
                            unitCode = unit.unitCode,
                            unitColor = unit.color,
                            unitPhotoBase64 = unit.photoBase64,
                            customerName = customerName.trim(),
                            customerPhone = customerPhone.trim(),
                            collateralType = collateralType,
                            durationPackage = durationPackage.name,
                            durationDays = if (durationPackage == DurationPackage.DAILY) dailyCount.toLong() else 0L,
                            durationHours = totalHours.toLong(),
                            startTimeMillis = startTimeMillis,
                            endTimeMillis = endTimeMillis,
                            fulfillmentMethod = fulfillmentMethod.name,
                            codAddress = if (fulfillmentMethod == FulfillmentMethod.COD) codAddress.trim() else null,
                            codLatitude = if (fulfillmentMethod == FulfillmentMethod.COD) codLat else null,
                            codLongitude = if (fulfillmentMethod == FulfillmentMethod.COD) codLng else null,
                            codFee = codFee,
                            rentalPrice = rentalPrice,
                            discount = discount,
                            totalPrice = totalPrice,
                            paymentStatus = paymentStatus.name,
                            paidAmount = paidAmt,
                            bookingStatus = if (isImmediateRental) BookingStatus.ACTIVE.name else BookingStatus.BOOKED.name,
                            notes = notes.trim().takeIf { it.isNotBlank() }
                        )

                        viewModel.createRental(rental, openReceiptOnSave = true) {
                            customerName = ""
                            customerPhone = ""
                            codAddress = ""
                            notes = ""
                            discountText = "0"
                        }
                    },
                    enabled = !isBusy && conflictRental == null,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("submit_rental_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = if (isImmediateRental) Icons.Filled.Print else Icons.Filled.CalendarToday,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isImmediateRental) "Proses Sewa & Cetak Nota" else "Simpan Booking & Cetak Nota",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FulfillmentCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) BrandCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (selected) BrandCyan.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) BrandCyan else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SummaryPriceRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodySmall)
        Text(value, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
