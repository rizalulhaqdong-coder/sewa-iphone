package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BookingStatus
import com.example.data.FulfillmentMethod
import com.example.data.PaymentStatus
import com.example.data.RentalTransaction
import com.example.ui.RentalViewModel
import com.example.ui.UiState
import com.example.ui.components.UnitThumbnail
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.StatusBookedAmber
import com.example.ui.theme.StatusMaintenanceSlate
import com.example.ui.theme.StatusReadyGreen
import com.example.ui.theme.StatusRentedRose
import com.example.util.formatDateTime
import com.example.util.formatRupiah

@Composable
fun TransactionsScreen(
    rentalsState: UiState<List<RentalTransaction>>,
    viewModel: RentalViewModel
) {
    val context = LocalContext.current
    val rentals = (rentalsState as? UiState.Success)?.data ?: emptyList()

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<BookingStatus?>(null) }
    var rentalToCancel by remember { mutableStateOf<RentalTransaction?>(null) }
    var rentalToDelete by remember { mutableStateOf<RentalTransaction?>(null) }

    rentalToCancel?.let { target ->
        AlertDialog(
            onDismissRequest = { rentalToCancel = null },
            title = { Text("Batalkan Booking?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Booking ${target.invoiceNumber} atas nama ${target.customerName} (${target.unitSeries}) akan dibatalkan. Slot jadwal di kalender 30 hari otomatis kembali tersedia, sementara riwayat nota tetap tercatat sebagai Dibatalkan."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateRentalStatus(target, BookingStatus.CANCELLED)
                        rentalToCancel = null
                    },
                    modifier = Modifier.testTag("confirm_cancel_nota")
                ) {
                    Text("Ya, Batalkan", color = StatusBookedAmber, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { rentalToCancel = null }) {
                    Text("Tutup")
                }
            }
        )
    }

    rentalToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { rentalToDelete = null },
            title = { Text("Hapus Jadwal / Nota?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Jadwal booking dan nota ${target.invoiceNumber} (${target.customerName} • ${target.unitSeries}) akan dihapus permanen. Tindakan ini tidak dapat dibatalkan."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteRental(target)
                        rentalToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_nota")
                ) {
                    Text("Hapus Permanen", color = StatusRentedRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { rentalToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }

    val filtered = remember(rentals, searchQuery, statusFilter) {
        rentals.filter { r ->
            val matchStatus = statusFilter == null || r.bookingStatusEnum == statusFilter
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                r.customerName.lowercase().contains(q) ||
                r.invoiceNumber.lowercase().contains(q) ||
                r.unitSeries.lowercase().contains(q) ||
                r.unitCode.lowercase().contains(q)
            matchStatus && matchQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Cari nama penyewa, no nota, atau seri iPhone...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = statusFilter == null,
                onClick = { statusFilter = null },
                label = { Text("Semua (${rentals.size})") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BrandCyan,
                    selectedLabelColor = Color.White
                )
            )
            BookingStatus.entries.forEach { st ->
                val count = rentals.count { it.bookingStatusEnum == st }
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = st },
                    label = { Text("${st.label} ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BrandCyan,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        when (rentalsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BrandCyan)
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(rentalsState.message, color = StatusRentedRose)
                }
            }
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Belum ada transaksi sewa. Buat pesanan di menu Sewa / Booking.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { rental ->
                            val statusColor = when (rental.bookingStatusEnum) {
                                BookingStatus.BOOKED -> StatusBookedAmber
                                BookingStatus.ACTIVE -> BrandCyan
                                BookingStatus.COMPLETED -> StatusReadyGreen
                                BookingStatus.CANCELLED -> StatusMaintenanceSlate
                            }
                            val remaining = (rental.totalPrice - rental.paidAmount).coerceAtLeast(0L)

                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = rental.invoiceNumber,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrandCyan,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = if (rental.fulfillmentMethodEnum == FulfillmentMethod.COD) {
                                                            Icons.Filled.LocalShipping
                                                        } else {
                                                            Icons.Filled.Storefront
                                                        },
                                                        contentDescription = null,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = if (rental.fulfillmentMethodEnum == FulfillmentMethod.COD) "COD" else "PICK UP",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Surface(
                                                color = statusColor.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = rental.bookingStatusEnum.label,
                                                    color = statusColor,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(10.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        UnitThumbnail(
                                            series = rental.unitSeries,
                                            photoBase64 = rental.unitPhotoBase64,
                                            size = 56.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${rental.unitSeries} (${rental.unitCode})",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${rental.customerName} • ${rental.customerPhone}",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = "Paket ${rental.durationDisplayText()} • Jaminan: ${rental.collateralType}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "${formatDateTime(rental.startTimeMillis)}  →  ${formatDateTime(rental.endTimeMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )

                                    if (rental.fulfillmentMethodEnum == FulfillmentMethod.COD && !rental.codAddress.isNullOrBlank()) {
                                        Text(
                                            text = "COD: ${rental.codAddress}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "Total ${formatRupiah(rental.totalPrice)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (remaining > 0) "${rental.paymentStatusEnum.label} • Sisa ${formatRupiah(remaining)}"
                                                else "Lunas",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (remaining > 0) StatusBookedAmber else StatusReadyGreen
                                            )
                                        }

                                        Button(
                                            onClick = { viewModel.openReceipt(rental) },
                                            colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("print_nota_${rental.invoiceNumber}")
                                        ) {
                                            Icon(Icons.Filled.Print, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Cetak Nota", color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    // Lifecycle, Cancel, Delete & COD Map Action Buttons
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (rental.bookingStatusEnum == BookingStatus.BOOKED) {
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.updateRentalStatus(rental, BookingStatus.ACTIVE)
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Serahkan Unit")
                                            }
                                        }
                                        if (rental.bookingStatusEnum == BookingStatus.ACTIVE || rental.bookingStatusEnum == BookingStatus.BOOKED) {
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.updateRentalStatus(
                                                        rental = rental,
                                                        newStatus = BookingStatus.COMPLETED,
                                                        newPaymentStatus = PaymentStatus.PAID,
                                                        newPaidAmount = rental.totalPrice
                                                    )
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Filled.Check, contentDescription = null, tint = StatusReadyGreen, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Selesai & Kembali")
                                            }

                                            if (remaining > 0) {
                                                OutlinedButton(
                                                    onClick = {
                                                        viewModel.updateRentalStatus(
                                                            rental = rental,
                                                            newStatus = rental.bookingStatusEnum,
                                                            newPaymentStatus = PaymentStatus.PAID,
                                                            newPaidAmount = rental.totalPrice
                                                        )
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Lunasi")
                                                }
                                            }

                                            OutlinedButton(
                                                onClick = { rentalToCancel = rental },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.testTag("cancel_nota_${rental.invoiceNumber}")
                                            ) {
                                                Icon(Icons.Filled.Close, contentDescription = null, tint = StatusBookedAmber, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Batalkan", color = StatusBookedAmber)
                                            }
                                        }

                                        if (rental.fulfillmentMethodEnum == FulfillmentMethod.COD &&
                                            (rental.codLatitude != null || !rental.codAddress.isNullOrBlank())
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    val uri = if (rental.codLatitude != null && rental.codLongitude != null) {
                                                        Uri.parse("geo:${rental.codLatitude},${rental.codLongitude}?q=${rental.codLatitude},${rental.codLongitude}(${Uri.encode(rental.customerName)})")
                                                    } else {
                                                        Uri.parse("geo:0,0?q=${Uri.encode(rental.codAddress ?: "")}")
                                                    }
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Filled.Map, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Rute COD")
                                            }
                                        }

                                        OutlinedButton(
                                            onClick = { rentalToDelete = rental },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("delete_nota_${rental.invoiceNumber}")
                                        ) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = StatusRentedRose, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Hapus", color = StatusRentedRose)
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
    }
}
