package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.ui.theme.BrandCyan
import com.example.util.distanceKm
import com.example.util.formatRupiah
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToLong

@SuppressLint("MissingPermission")
@Composable
fun CodLocationPickerDialog(
    initialAddress: String,
    initialLat: Double?,
    initialLng: Double?,
    storeLat: Double,
    storeLng: Double,
    defaultCodFee: Long,
    onConfirm: (address: String, lat: Double, lng: Double, suggestedFee: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fusedClient = remember(context) { LocationServices.getFusedLocationProviderClient(context) }

    val hasValidMapsKey = remember {
        BuildConfig.MAPS_API_KEY.isNotBlank() &&
            !BuildConfig.MAPS_API_KEY.contains("MY_MAPS_API_KEY", ignoreCase = true)
    }

    var searchQuery by remember { mutableStateOf(initialAddress) }
    var selectedLat by remember { mutableDoubleStateOf(initialLat ?: storeLat) }
    var selectedLng by remember { mutableDoubleStateOf(initialLng ?: storeLng) }
    var isLocating by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }

    val distKm = remember(selectedLat, selectedLng, storeLat, storeLng) {
        distanceKm(storeLat, storeLng, selectedLat, selectedLng)
    }
    val suggestedFee = remember(distKm, defaultCodFee) {
        if (distKm < 0.5) defaultCodFee
        else ((distKm * 5000.0).roundToLong().coerceAtLeast(defaultCodFee) / 1000L) * 1000L
    }

    suspend fun resolveAddressFromCoords(lat: Double, lng: Double): String {
        return withContext(Dispatchers.IO) {
            try {
                @Suppress("DEPRECATION")
                val list = Geocoder(context, Locale("id", "ID")).getFromLocation(lat, lng, 1)
                list?.firstOrNull()?.getAddressLine(0) ?: String.format(Locale.US, "%.5f, %.5f", lat, lng)
            } catch (_: Exception) {
                String.format(Locale.US, "%.5f, %.5f", lat, lng)
            }
        }
    }

    fun fetchCurrentGps() {
        isLocating = true
        statusText = null
        scope.launch {
            try {
                val loc = fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
                    ?: fusedClient.lastLocation.await()
                if (loc != null) {
                    selectedLat = loc.latitude
                    selectedLng = loc.longitude
                    searchQuery = resolveAddressFromCoords(loc.latitude, loc.longitude)
                    statusText = "Titik GPS berhasil diambil."
                } else {
                    statusText = "GPS belum mengunci lokasi. Coba cari alamat di atas."
                }
            } catch (e: Exception) {
                statusText = "Gagal membaca GPS: ${e.localizedMessage}"
            } finally {
                isLocating = false
            }
        }
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentGps()
        } else {
            statusText = "Izin lokasi ditolak. Anda tetap dapat mengetik alamat secara manual."
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Lokasi Antar COD",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tentukan titik pengantaran & estimasi ongkir",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup peta COD")
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Alamat lengkap / patokan COD") },
                        singleLine = false,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (searchQuery.isBlank()) return@IconButton
                            isLocating = true
                            scope.launch {
                                val found = withContext(Dispatchers.IO) {
                                    try {
                                        @Suppress("DEPRECATION")
                                        Geocoder(context, Locale("id", "ID"))
                                            .getFromLocationName(searchQuery, 1)
                                            ?.firstOrNull()
                                    } catch (_: Exception) {
                                        null
                                    }
                                }
                                isLocating = false
                                if (found != null) {
                                    selectedLat = found.latitude
                                    selectedLng = found.longitude
                                    statusText = "Koordinat alamat ditemukan."
                                } else {
                                    statusText = "Alamat tidak ditemukan di Geocoder, gunakan koordinat/GPS."
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Cari alamat")
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Map View: Real GoogleMap when MAPS_API_KEY is configured, otherwise sleek GPS coordinate radar view
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    if (hasValidMapsKey) {
                        val markerPos = LatLng(selectedLat, selectedLng)
                        val cameraPositionState = rememberCameraPositionState {
                            position = CameraPosition.fromLatLngZoom(markerPos, 15f)
                        }
                        GoogleMap(
                            modifier = Modifier.fillMaxSize(),
                            cameraPositionState = cameraPositionState,
                            onMapClick = { latLng ->
                                selectedLat = latLng.latitude
                                selectedLng = latLng.longitude
                                scope.launch {
                                    searchQuery = resolveAddressFromCoords(latLng.latitude, latLng.longitude)
                                }
                            }
                        ) {
                            Marker(
                                state = MarkerState(position = markerPos),
                                title = "Titik Antar COD",
                                snippet = searchQuery.ifBlank { "Lokasi Pelanggan" }
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF0E1726)),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val step = 28.dp.toPx()
                                var x = 0f
                                while (x < size.width) {
                                    drawLine(
                                        color = Color(0xFF1E293B),
                                        start = Offset(x, 0f),
                                        end = Offset(x, size.height),
                                        strokeWidth = 1f
                                    )
                                    x += step
                                }
                                var y = 0f
                                while (y < size.height) {
                                    drawLine(
                                        color = Color(0xFF1E293B),
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 1f
                                    )
                                    y += step
                                }
                                drawCircle(
                                    color = Color(0xFF00A8C6).copy(alpha = 0.22f),
                                    radius = 52.dp.toPx(),
                                    center = Offset(size.width / 2f, size.height / 2f)
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = "Pin Lokasi COD",
                                    tint = BrandCyan,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = String.format(Locale.US, "Lat %.5f, Lng %.5f", selectedLat, selectedLng),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Tambahkan MAPS_API_KEY di panel Secrets untuk tampilan peta interaktif Google Maps.",
                                    color = Color(0xFF94A3B8),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val fineGranted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            val coarseGranted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (fineGranted || coarseGranted) {
                                fetchCurrentGps()
                            } else {
                                locationPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        enabled = !isLocating,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isLocating) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("GPS Saya")
                    }

                    OutlinedButton(
                        onClick = {
                            val label = Uri.encode(searchQuery.ifBlank { "Titik COD Sewa iPhone Easy" })
                            val gmmIntentUri = Uri.parse("geo:$selectedLat,$selectedLng?q=$selectedLat,$selectedLng($label)")
                            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                            context.startActivity(mapIntent)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buka Maps")
                    }
                }

                if (!statusText.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = statusText ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(Modifier.height(12.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Estimasi Jarak", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = String.format(Locale.US, "%.1f km dari toko", distKm),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Saran Ongkir COD", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = formatRupiah(suggestedFee),
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {
                        onConfirm(
                            searchQuery.trim().ifBlank {
                                String.format(Locale.US, "Titik COD (%.5f, %.5f)", selectedLat, selectedLng)
                            },
                            selectedLat,
                            selectedLng,
                            suggestedFee
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Gunakan Titik COD Ini", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
