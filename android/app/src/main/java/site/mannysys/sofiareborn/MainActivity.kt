package site.mannysys.sofiareborn

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.json.JSONObject
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.Brand
import site.mannysys.sofiareborn.ui.LoadingOverlay
import site.mannysys.sofiareborn.ui.SofiaTheme
import site.mannysys.sofiareborn.ui.SoundFx
import site.mannysys.sofiareborn.ui.screens.*

class MainActivity : ComponentActivity() {
    private val notifLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            SofiaTheme {
                SofiaRoot()
            }
        }
    }
}

@Composable
fun SofiaRoot() {
    var logged by remember { mutableStateOf(Api.token != null) }
    var overview by remember { mutableStateOf<JSONObject?>(null) }
    var loading by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val nav = rememberNavController()

    fun refresh() {
        scope.launch {
            loading = true; err = null
            try { overview = Api.get("overview"); SoundFx.play("whoosh") }
            catch (e: Exception) { err = e.message }
            loading = false
        }
    }

    LaunchedEffect(logged) { if (logged) refresh() }

    if (!logged) {
        LoginScreen(onLogged = { logged = true })
        return
    }

    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "home"

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Brand.BgDeep, Brand.Bg)))) {
        Box(Modifier.weight(1f)) {
            NavHost(navController = nav, startDestination = "home") {
                composable("home") { HomeScreen(overview, ::refresh) { r -> nav.navigate(r) } }
                composable("movements") { MovementsScreen(overview, ::refresh) }
                composable("accounts") { AccountsScreen(overview, ::refresh) }
                composable("cards") { CreditCardsScreen(overview, ::refresh) }
                composable("budgets") { BudgetsScreen(overview, ::refresh) }
                composable("goals") { GoalsScreen(overview, ::refresh) }
                composable("debts") { DebtsScreen(overview, ::refresh) }
                composable("loans") { LoansScreen() }
                composable("scheduled") { ScheduledPaymentsScreen(overview, ::refresh) }
                composable("subscriptions") { SubscriptionsScreen(overview, ::refresh) }
                composable("recurring") { RecurringExpensesScreen(overview, ::refresh) }
                composable("invoices") { InvoicesScreen(overview, ::refresh) }
                composable("agenda") { AgendaScreen() }
                composable("notes") { NotesScreen(overview, ::refresh) }
                composable("shopping") { ShoppingScreen(overview, ::refresh) }
                composable("inventory") { InventoryScreen(overview, ::refresh) }
                composable("products") { ProductsScreen(overview, ::refresh) }
                composable("wishlist") { WishlistScreen(overview, ::refresh) }
                composable("envelopes") { EnvelopesScreen(overview, ::refresh) }
                composable("categories") { CategoriesScreen(overview, ::refresh) }
                composable("allocation") { AllocationScreen(overview) }
                composable("seguros") { SegurosScreen() }
                composable("activos") { ActivosScreen() }
                composable("patrimonio") { PatrimonioScreen() }
                composable("negocio") { BusinessScreen { r -> nav.navigate(r) } }
                composable("equivalences") { EquivalencesScreen(overview, ::refresh) }
                composable("import") { ImportScreen(::refresh) }
                composable("reports") { ReportsScreen() }
                composable("market") { MarketScreen() }
                composable("purchase") { PurchaseScreen(overview) }
                composable("hormiga") { HormigaScreen() }
                composable("challenges") { ChallengesScreen(overview, ::refresh) }
                composable("routines") { RoutinesScreen() }
                composable("emergency") { EmergencyScreen(overview, ::refresh) }
                composable("emergencyFund") { EmergencyFundScreen(overview, ::refresh) }
                composable("sofi") { SofiScreen() }
                composable("modules") { ModulesScreen { r -> nav.navigate(r) } }
                composable("settings") { SettingsScreen(onLogout = { logged = false; overview = null; nav.navigate("home") { popUpTo(0) } }) }
                composable("addTx") { TransactionForm(overview, null, onClose = { nav.popBackStack() }, onSaved = { nav.popBackStack(); refresh() }) }
            }
        }

        NavigationBar(containerColor = Brand.Surface, tonalElevation = 0.dp) {
                val items = listOf(
                    Triple("home", "🏠", "Inicio"), Triple("modules", "🧩", "Módulos"),
                    Triple("sofi", "🦊", "Sofi"), Triple("settings", "⚙️", "Ajustes"),
                )
                items.forEach { (r, icon, label) ->
                    NavigationBarItem(
                        selected = route == r || (r == "home" && route == "addTx"),
                        onClick = { SoundFx.play("click"); if (route != r) nav.navigate(r) { launchSingleTop = true; popUpTo("home") { saveState = true }; restoreState = true } },
                        icon = { Text(icon, fontSize = 20.sp) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Brand.Cyan, selectedTextColor = Brand.Cyan,
                            unselectedIconColor = Brand.Muted, unselectedTextColor = Brand.Muted,
                            indicatorColor = Brand.Violet.copy(alpha = 0.25f),
                        ),
                    )
                }
        }
        LoadingOverlay(loading && overview == null, "Cargando tus finanzas…")
        err?.let {
            LaunchedEffect(it) {
                SoundFx.play("error")
                kotlinx.coroutines.delay(3000); err = null
            }
        }
    }
}
