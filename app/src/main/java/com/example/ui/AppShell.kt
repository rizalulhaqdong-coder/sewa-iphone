package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.PhoneIphone
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.FirestoreClientProvider
import com.example.data.LocalPreferencesStore
import com.example.data.RentalRepository
import com.example.ui.components.ReceiptSheet
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.PosBookingScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.StatusReadyGreen
import com.google.firebase.auth.FirebaseUser

sealed class AppRoute(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Pos : AppRoute("pos", "Kasir", Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale)
    data object Schedule : AppRoute("schedule", "Jadwal 30H", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth)
    data object Inventory : AppRoute("inventory", "Stok Unit", Icons.Filled.PhoneIphone, Icons.Outlined.PhoneIphone)
    data object History : AppRoute("history", "Nota", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong)
    data object Settings : AppRoute("settings", "Toko", Icons.Filled.Settings, Icons.Outlined.Settings)
}

private val NAV_ITEMS = listOf(
    AppRoute.Pos,
    AppRoute.Schedule,
    AppRoute.Inventory,
    AppRoute.History,
    AppRoute.Settings
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(
    currentUser: FirebaseUser,
    currentUserId: String
) {
    val viewModel: RentalViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirestoreClientProvider.getDatabase(app)
                val prefsStore = LocalPreferencesStore(app)
                RentalViewModel(
                    repository = RentalRepository(db),
                    prefsStore = prefsStore,
                    appContext = app.applicationContext,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val unitsState by viewModel.unitsState.collectAsStateWithLifecycle()
    val rentalsState by viewModel.rentalsState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val savedPrinter by viewModel.savedPrinter.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val activeReceipt by viewModel.activeReceiptRental.collectAsStateWithLifecycle()
    val preselectedUnitId by viewModel.preselectedUnitId.collectAsStateWithLifecycle()
    val preselectedStartMillis by viewModel.preselectedStartMillis.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppRoute.Pos.route

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    activeReceipt?.let { rental ->
        ReceiptSheet(
            rental = rental,
            settings = settings,
            savedPrinter = savedPrinter,
            onPrinterSelected = { name, address ->
                viewModel.savePrinterSelection(name, address)
            },
            onDismiss = { viewModel.closeReceipt() }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF0A0E17),
                        titleContentColor = Color.White
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = Color(0xFF010101),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .width(106.dp)
                                    .height(38.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.logo_sewa_iphone_easy),
                                    contentDescription = "Logo Sewa iPhone Easy",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = NAV_ITEMS.firstOrNull { it.route == currentRoute }?.label ?: "Kasir POS",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = settings.storeName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF38BDF8),
                                    maxLines = 1
                                )
                            }
                        }
                    },
                    actions = {
                        Surface(
                            color = StatusReadyGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudDone,
                                    contentDescription = "Penyimpanan aktif",
                                    tint = StatusReadyGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Tersimpan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusReadyGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        maxLines = 1,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BrandCyan,
                                    selectedTextColor = BrandCyan,
                                    indicatorColor = BrandCyan.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(Modifier.height(12.dp))
                        NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoute.Pos.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AppRoute.Pos.route) {
                        PosBookingScreen(
                            unitsState = unitsState,
                            rentalsState = rentalsState,
                            settings = settings,
                            isBusy = isBusy,
                            preselectedUnitId = preselectedUnitId,
                            preselectedStartMillis = preselectedStartMillis,
                            onConsumePrefill = { viewModel.consumePrefill() },
                            viewModel = viewModel
                        )
                    }
                    composable(AppRoute.Schedule.route) {
                        ScheduleScreen(
                            unitsState = unitsState,
                            rentalsState = rentalsState,
                            onBookUnitForDay = { unitId, dayMillis ->
                                viewModel.prefillPosSelection(unitId, dayMillis)
                                navigateToTab(AppRoute.Pos.route)
                            },
                            onCancelBooking = { booking ->
                                viewModel.updateRentalStatus(booking, com.example.data.BookingStatus.CANCELLED)
                            },
                            onDeleteBooking = { booking ->
                                viewModel.deleteRental(booking)
                            }
                        )
                    }
                    composable(AppRoute.Inventory.route) {
                        InventoryScreen(
                            unitsState = unitsState,
                            isBusy = isBusy,
                            viewModel = viewModel,
                            onRentUnitClick = { unitId ->
                                viewModel.prefillPosSelection(unitId, System.currentTimeMillis())
                                navigateToTab(AppRoute.Pos.route)
                            }
                        )
                    }
                    composable(AppRoute.History.route) {
                        TransactionsScreen(
                            rentalsState = rentalsState,
                            viewModel = viewModel
                        )
                    }
                    composable(AppRoute.Settings.route) {
                        val unitCount = (unitsState as? UiState.Success)?.data?.size ?: 0
                        val rentalCount = (rentalsState as? UiState.Success)?.data?.size ?: 0
                        SettingsScreen(
                            currentUser = currentUser,
                            settings = settings,
                            unitCount = unitCount,
                            rentalCount = rentalCount,
                            savedPrinter = savedPrinter,
                            isBusy = isBusy,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }
}
