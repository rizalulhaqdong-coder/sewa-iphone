package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.data.BookingStatus
import com.example.data.FulfillmentMethod
import com.example.data.IphoneUnit
import com.example.data.RentalTransaction
import com.example.data.UnitStatus
import com.example.ui.UiState
import com.example.ui.components.UnitThumbnail
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.StatusBookedAmber
import com.example.ui.theme.StatusReadyGreen
import com.example.ui.theme.StatusRentedRose
import com.example.util.buildNext30Days
import com.example.util.formatMonthYear
import com.example.util.formatShortDate
import com.example.util.formatTimeOnly

@Composable
fun ScheduleScreen(
    unitsState: UiState<List<IphoneUnit>>,
    rentalsState: UiState<List<RentalTransaction>>,
    onBookUnitForDay: (unitId: String, dayStartMillis: Long) -> Unit,
    onCancelBooking: (RentalTransaction) -> Unit = {},
    onDeleteBooking: (RentalTransaction) -> Unit = {}
) {
    val units = (unitsState as? UiState.Success)?.data ?: emptyList()
    val rentals = (rentalsState as? UiState.Success)?.data ?: emptyList()
    val days30 = remember { buildNext30Days() }
    var selectedDayIndex by remember { mutableIntStateOf(0) }
    val selectedDay = days30.getOrElse(selectedDayIndex) { days30.first() }
    var bookingToCancel by remember { mutableStateOf<RentalTransaction?>(null) }
    var bookingToDelete by remember { mutableStateOf<RentalTransaction?>(null) }

    bookingToCancel?.let { target ->
        AlertDialog(
            onDismissRequest = { bookingToCancel = null },
            title = { Text("Batalkan Booking?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Booking ${target.invoiceNumber} atas nama ${target.customerName} (${target.unitSeries}) akan dibatalkan. Slot jadwal pada kalender 30 hari akan langsung kembali kosong, sedangkan riwayat nota tetap tersimpan sebagai Dibatalkan."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCancelBooking(target)
                        bookingToCancel = null
                    },
                    modifier = Modifier.testTag("confirm_cancel_schedule_booking")
                ) {
                    Text("Ya, Batalkan", color = StatusBookedAmber, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { bookingToCancel = null }) {
                    Text("Tutup")
                }
            }
        )
    }

    bookingToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { bookingToDelete = null },
            title = { Text("Hapus Jadwal Booking?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Jadwal & nota ${target.invoiceNumber} (${target.customerName} • ${target.unitSeries}) akan dihapus permanen. Tindakan ini tidak dapat dibatalkan."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteBooking(target)
                        bookingToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_schedule_booking")
                ) {
                    Text("Hapus Permanen", color = StatusRentedRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { bookingToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }

    val activeBookingsOnSelectedDay = remember(rentals, selectedDay) {
        rentals.filter { r ->
            (r.bookingStatusEnum == BookingStatus.BOOKED || r.bookingStatusEnum == BookingStatus.ACTIVE) &&
                r.startTimeMillis <= selectedDay.endOfDayMillis &&
                r.endTimeMillis >= selectedDay.startOfDayMillis
        }
    }

    val bookedUnitCount = remember(units, activeBookingsOnSelectedDay) {
        units.count { u -> activeBookingsOnSelectedDay.any { it.unitId == u.id } }
    }
    val readyUnitCount = (units.size - bookedUnitCount).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 10.dp)
    ) {
        // Header summary card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Jadwal Realtime 30 Hari",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${formatShortDate(selectedDay.startOfDayMillis)} (${formatMonthYear(selectedDay.startOfDayMillis)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBadge(count = readyUnitCount, label = "Ready", color = StatusReadyGreen)
                    StatBadge(count = bookedUnitCount, label = "Terisi", color = StatusBookedAmber)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 30-day Horizontal Calendar Strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(days30, key = { it.dayIndex }) { day ->
                val isSelected = day.dayIndex == selectedDayIndex
                val dayBookings = rentals.count { r ->
                    (r.bookingStatusEnum == BookingStatus.BOOKED || r.bookingStatusEnum == BookingStatus.ACTIVE) &&
                        r.startTimeMillis <= day.endOfDayMillis &&
                        r.endTimeMillis >= day.startOfDayMillis
                }
                val dotColor = when {
                    dayBookings == 0 -> StatusReadyGreen
                    dayBookings >= units.size && units.isNotEmpty() -> StatusRentedRose
                    else -> StatusBookedAmber
                }

                Surface(
                    modifier = Modifier
                        .width(66.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) BrandCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { selectedDayIndex = day.dayIndex },
                    color = if (isSelected) BrandCyan else MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (day.isToday) "Hari Ini" else day.dayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = day.dayNumber,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) Color.White else dotColor)
                            )
                            Text(
                                text = "$dayBookings",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (unitsState is UiState.Loading || rentalsState is UiState.Loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BrandCyan)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(units, key = { it.id }) { unit ->
                    val unitBookings = activeBookingsOnSelectedDay
                        .filter { it.unitId == unit.id }
                        .sortedBy { it.startTimeMillis }
                    val isMaintenance = unit.unitStatusEnum == UnitStatus.MAINTENANCE

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                UnitThumbnail(
                                    series = unit.series,
                                    photoBase64 = unit.photoBase64,
                                    size = 54.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${unit.series} (${unit.unitCode})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${unit.color} • ${unit.storageGb}GB • BH ${unit.batteryHealth}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    val statusLabel = when {
                                        isMaintenance -> "Servis / Maintenance"
                                        unitBookings.isEmpty() -> "Kosong / Siap Booking"
                                        else -> "${unitBookings.size} Jadwal Aktif"
                                    }
                                    val statusTint = when {
                                        isMaintenance -> MaterialTheme.colorScheme.onSurfaceVariant
                                        unitBookings.isEmpty() -> StatusReadyGreen
                                        else -> StatusBookedAmber
                                    }
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusTint,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                FilledTonalButton(
                                    onClick = { onBookUnitForDay(unit.id, selectedDay.startOfDayMillis) },
                                    enabled = !isMaintenance,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = BrandCyan.copy(alpha = 0.14f),
                                        contentColor = BrandCyan
                                    ),
                                    modifier = Modifier.testTag("schedule_book_${unit.unitCode}")
                                ) {
                                    Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Booking", fontWeight = FontWeight.Bold)
                                }
                            }

                            if (unitBookings.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    unitBookings.forEach { booking ->
                                        val isActiveNow = booking.bookingStatusEnum == BookingStatus.ACTIVE
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    (if (isActiveNow) StatusRentedRose else StatusBookedAmber)
                                                        .copy(alpha = 0.12f)
                                                )
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${formatTimeOnly(booking.startTimeMillis)} – ${formatTimeOnly(booking.endTimeMillis)} (${booking.durationDisplayText()})",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isActiveNow) StatusRentedRose else StatusBookedAmber
                                                    )
                                                    Text(
                                                        text = "${booking.customerName} • ${if (booking.fulfillmentMethodEnum == FulfillmentMethod.COD) "COD" else "PICK UP"} • ${booking.invoiceNumber}",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                Text(
                                                    text = booking.bookingStatusEnum.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedButton(
                                                    onClick = { bookingToCancel = booking },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.testTag("schedule_cancel_${booking.invoiceNumber}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Close,
                                                        contentDescription = null,
                                                        tint = StatusBookedAmber,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Batalkan", color = StatusBookedAmber)
                                                }
                                                Spacer(Modifier.width(6.dp))
                                                IconButton(
                                                    onClick = { bookingToDelete = booking },
                                                    modifier = Modifier.testTag("schedule_delete_${booking.invoiceNumber}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.DeleteOutline,
                                                        contentDescription = "Hapus jadwal booking",
                                                        tint = StatusRentedRose
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun StatBadge(count: Int, label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
    }
}
