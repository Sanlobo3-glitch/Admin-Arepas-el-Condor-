package com.arepaselcondor.admin

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal val Green = Color(0xFF39833C)
internal val GreenDark = Color(0xFF1B4D20)
internal val Lime = Color(0xFFE5D900)
internal val Orange = Color(0xFFB45309)
internal val OrangeLight = Color(0xFFD97706)
internal val Cream = Color(0xFFFFF8ED)
internal val Ink = Color(0xFF382316)
internal val HeaderBrush = Brush.verticalGradient(listOf(GreenDark, Green))

private fun statusColor(code: String): Color = when (code) {
    "pending" -> Color(0xFFF59E0B)
    "confirmed" -> Color(0xFF2563EB)
    "preparing" -> Color(0xFFEA580C)
    "ready" -> Color(0xFF16A34A)
    "out_for_delivery" -> Color(0xFF7C3AED)
    "delivered" -> Color(0xFF0F766E)
    "cancelled" -> Color(0xFFDC2626)
    else -> Color(0xFF6B7280)
}

private fun payColor(o: Order): Color = when {
    o.status == "cancelled" -> Color(0xFF6B7280)
    o.payState == "paid" -> Color(0xFF16A34A)
    o.payState == "partial" -> Color(0xFFF59E0B)
    else -> Color(0xFFDC2626)
}

private fun payTagText(o: Order): String = when {
    o.status == "cancelled" -> "Cancelado"
    o.payState == "paid" -> "💰 Pagado"
    o.payState == "partial" -> "Abono · debe ${Fmt.cop(o.owed)}"
    else -> "Por cobrar ${Fmt.cop(o.owed)}"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Green,
                    onPrimary = Color.White,
                    secondary = Orange,
                    background = Cream,
                    surface = Color.White,
                    onBackground = Ink,
                    onSurface = Ink
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Cream) {
                    AdminApp()
                }
            }
        }
    }
}

@Composable
fun AdminApp() {
    var session by remember { mutableStateOf<Session?>(null) }
    var showProducts by remember { mutableStateOf(false) }
    val current = session
    if (current == null) {
        LoginScreen(onLoggedIn = {
            session = it
            showProducts = false
        })
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            OrdersScreen(
                session = current,
                onLogout = { session = null },
                onOpenProducts = { showProducts = true }
            )
            if (showProducts) {
                ProductsScreen(
                    session = current,
                    onBack = { showProducts = false },
                    onLogout = { session = null }
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Componentes

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    colors: List<Color> = listOf(Green, GreenDark),
    height: Dp = 52.dp
) {
    val shape = RoundedCornerShape(50)
    val fill = if (enabled) colors else listOf(Color(0xFF9CA3AF), Color(0xFF9CA3AF))
    Box(
        modifier = modifier
            .height(height)
            .shadow(if (enabled) 6.dp else 0.dp, shape)
            .clip(shape)
            .background(Brush.horizontalGradient(fill))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (loading) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text,
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit, color: Color = Green) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) color else Color.White)
            .border(1.dp, if (selected) color else Color(0xFFE5DCCB), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text,
            color = if (selected) Color.White else Ink,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}

@Composable
fun StatusTag(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(label, color = color, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
fun InfoChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFFF3EBDD))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun HeaderAction(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.18f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
fun StatCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            label,
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            value,
            color = valueColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun Banner(text: String, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(12.dp)
    ) {
        Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                title.uppercase(),
                color = Orange,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp
            )
            content()
        }
    }
}

// ---------------------------------------------------------------------- Login

@Composable
fun LoginScreen(onLoggedIn: (Session) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("admin_prefs", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()

    var email by remember { mutableStateOf(prefs.getString("last_email", "") ?: "") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(GreenDark, Green, Color(0xFF6BA43A)))
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.logo_condor),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(140.dp)
                    .shadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .border(4.dp, Lime, CircleShape)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Arepas El Cóndor",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                "PANEL ADMINISTRATIVO",
                color = Lime,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp
            )
            Spacer(modifier = Modifier.height(28.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Bienvenido", fontSize = 20.sp, fontWeight = FontWeight.Black)
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Correo") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Clave") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error.isNotBlank()) Banner(error, Color(0xFFDC2626))
                    GradientButton(
                        text = if (loading) "Entrando..." else "Entrar",
                        enabled = !loading,
                        loading = loading,
                        modifier = Modifier.fillMaxWidth(),
                        height = 56.dp,
                        onClick = {
                            if (email.isBlank() || password.isEmpty()) {
                                error = "Escribe tu correo y tu clave."
                            } else {
                                error = ""
                                loading = true
                                scope.launch {
                                    try {
                                        val s = AdminApi.login(email.trim(), password)
                                        prefs.edit().putString("last_email", email.trim()).apply()
                                        onLoggedIn(s)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        error = e.message ?: "No fue posible iniciar sesión."
                                    } finally {
                                        loading = false
                                    }
                                }
                            }
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Acceso exclusivo del propietario",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 12.sp
            )
        }
    }
}

// -------------------------------------------------------------------- Pedidos

@Composable
fun OrdersScreen(session: Session, onLogout: () -> Unit, onOpenProducts: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var orders by remember { mutableStateOf<List<Order>>(emptyList()) }
    var routes by remember { mutableStateOf<List<Route>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }
    var lastUpdate by remember { mutableStateOf("") }

    var statusFilter by remember { mutableStateOf<String?>(null) }
    var routeFilter by remember { mutableStateOf<Int?>(null) } // null = todas, 0 = sin ruta
    var onlyToday by remember { mutableStateOf(false) }
    var payFilter by remember { mutableStateOf<String?>(null) } // null, "owing", "paid"
    var payBusy by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var exportMenu by remember { mutableStateOf(false) }

    val routeNumberById: Map<String, Int> = routes.associate { it.id to it.number }

    fun routeLabel(routeId: String?): String {
        val number = routeId?.let { routeNumberById[it] }
        return if (number != null) "Ruta $number" else "Sin ruta"
    }

    suspend fun load() {
        loading = true
        try {
            if (routes.isEmpty()) routes = AdminApi.fetchRoutes(session)
            orders = AdminApi.fetchOrders(session)
            error = ""
            lastUpdate = java.time.LocalTime.now().withNano(0).toString()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.code == 401) onLogout() else error = e.message ?: "Error al cargar los pedidos."
        } catch (e: Exception) {
            error = "Sin conexión o error al cargar. Se reintentará."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            load()
            delay(30_000)
        }
    }

    val q = query.trim().lowercase()
    val rf = routeFilter
    val filtered = orders.filter { o ->
        val routeNumber = o.routeId?.let { routeNumberById[it] }
        (statusFilter == null || o.status == statusFilter) &&
            (!onlyToday || Fmt.localDate(o.createdAt) == Fmt.today()) &&
            (rf == null || (rf == 0 && o.routeId == null) || (rf != 0 && routeNumber == rf)) &&
            (
                payFilter == null ||
                    (payFilter == "owing" && o.owed > 0) ||
                    (payFilter == "paid" && o.status != "cancelled" && o.payState == "paid")
                ) &&
            (
                q.isEmpty() ||
                    o.customerName.lowercase().contains(q) ||
                    o.number.toString().contains(q) ||
                    o.phone.contains(q) ||
                    o.neighborhood.lowercase().contains(q)
                )
    }
    val pendingCount = orders.count { it.status == "pending" }

    fun export(kind: String, list: List<Order>) {
        if (list.isEmpty()) {
            info = "No hay pedidos para exportar."
            return
        }
        info = ""
        scope.launch {
            try {
                val file: File = withContext(Dispatchers.IO) {
                    when (kind) {
                        "xlsx" -> Exports.excel(context, list, ::routeLabel)
                        "docx" -> Exports.word(context, list, ::routeLabel)
                        else -> Exports.pdf(context, list, ::routeLabel)
                    }
                }
                Exports.share(context, file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                info = "No se pudo exportar: ${e.message}"
            }
        }
    }

    fun changeStatus(order: Order, status: String) {
        if (order.status == status) return
        scope.launch {
            try {
                AdminApi.updateStatus(session, order.id, status)
                orders = orders.map { if (it.id == order.id) it.copy(status = status) else it }
                info = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                info = "No se pudo cambiar el estado: ${e.message}"
            }
        }
    }

    fun changeRoute(order: Order, route: Route?) {
        if (order.routeId == route?.id) return
        scope.launch {
            try {
                AdminApi.updateRoute(session, order.id, route?.id)
                orders = orders.map { if (it.id == order.id) it.copy(routeId = route?.id) else it }
                info = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                info = "No se pudo asignar la ruta: ${e.message}"
            }
        }
    }

    fun addPayment(order: Order, amount: Int, method: String, note: String) {
        if (payBusy) return
        payBusy = true
        scope.launch {
            try {
                AdminApi.addPayment(session, order.id, amount, method, note)
                info = ""
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                info = "No se pudo registrar el pago: ${e.message}"
            } finally {
                payBusy = false
            }
        }
    }

    fun voidPayment(payment: Payment) {
        if (payBusy) return
        payBusy = true
        scope.launch {
            try {
                AdminApi.voidPayment(session, payment.id)
                info = ""
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                info = "No se pudo anular el pago: ${e.message}"
            } finally {
                payBusy = false
            }
        }
    }

    fun openWhatsApp(phone: String) {
        var digits = phone.filter { it.isDigit() }
        if (digits.length == 10) digits = "57$digits"
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            info = "No se pudo abrir WhatsApp."
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ---------- Encabezado inmersivo
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(HeaderBrush)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.logo_condor),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .border(2.dp, Lime, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Pedidos",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "Arepas El Cóndor",
                            color = Lime,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box {
                        HeaderAction("Exportar ▾") { exportMenu = true }
                        DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("📗  Excel (.xlsx)") },
                                onClick = { exportMenu = false; export("xlsx", filtered) }
                            )
                            DropdownMenuItem(
                                text = { Text("📘  Word (.docx)") },
                                onClick = { exportMenu = false; export("docx", filtered) }
                            )
                            DropdownMenuItem(
                                text = { Text("📕  PDF (.pdf)") },
                                onClick = { exportMenu = false; export("pdf", filtered) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    HeaderAction("Salir", onLogout)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TabPill("📋 Pedidos", true) { }
                    TabPill("🥖 Productos", false, onOpenProducts)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("PENDIENTES", pendingCount.toString(), Lime, Modifier.weight(1f))
                    StatCard(
                        "COBRADO",
                        Fmt.cop(filtered.sumOf { it.paid }),
                        Color.White,
                        Modifier.weight(1.3f)
                    )
                    StatCard(
                        "POR COBRAR",
                        Fmt.cop(filtered.sumOf { it.owed }),
                        Color(0xFFFFC38A),
                        Modifier.weight(1.3f)
                    )
                }
                Text(
                    "${filtered.size} pedido(s)  ·  Venta total: ${Fmt.cop(filtered.sumOf { it.total })}",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // ---------- Filtros y lista
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("🔍  Buscar nombre, número, teléfono o barrio") },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 6.dp)
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Pill("☀ Hoy", onlyToday, { onlyToday = !onlyToday }, Orange)
                    Pill("Todos", statusFilter == null, { statusFilter = null })
                    STATUSES.forEach { (code, label) ->
                        Pill(
                            label,
                            statusFilter == code,
                            { statusFilter = if (statusFilter == code) null else code },
                            statusColor(code)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Pill("🚚 Todas", routeFilter == null, { routeFilter = null }, Orange)
                    Pill("Sin ruta", routeFilter == 0, { routeFilter = 0 }, Orange)
                    routes.forEach { route ->
                        Pill(
                            "Ruta ${route.number}",
                            routeFilter == route.number,
                            { routeFilter = route.number },
                            Orange
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Pill("💰 Todos los pagos", payFilter == null, { payFilter = null }, Green)
                    Pill(
                        "🔴 Por cobrar",
                        payFilter == "owing",
                        { payFilter = if (payFilter == "owing") null else "owing" },
                        Color(0xFFDC2626)
                    )
                    Pill(
                        "✅ Pagados",
                        payFilter == "paid",
                        { payFilter = if (payFilter == "paid") null else "paid" },
                        Color(0xFF16A34A)
                    )
                }

                if (error.isNotBlank()) Banner(error, Color(0xFFDC2626))
                if (info.isNotBlank()) Banner(info, Color(0xFFDC2626))

                if (filtered.isEmpty() && !loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "🫓  No hay pedidos con estos filtros",
                            fontWeight = FontWeight.Bold,
                            color = Ink.copy(alpha = 0.6f)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { order ->
                        OrderCard(
                            order = order,
                            route = routeLabel(order.routeId),
                            onClick = { selectedId = order.id }
                        )
                    }
                }
            }
        }

        // ---------- Botón flotante de actualizar
        GradientButton(
            text = if (loading) "Actualizando..." else
                "↻  Actualizar" + (if (lastUpdate.isNotBlank()) "  ·  $lastUpdate" else ""),
            onClick = { scope.launch { load() } },
            enabled = !loading,
            loading = loading,
            colors = listOf(Orange, OrangeLight),
            height = 54.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
        )

        // ---------- Detalle a pantalla completa
        val selected = orders.firstOrNull { it.id == selectedId }
        if (selected != null) {
            OrderDetail(
                order = selected,
                routes = routes,
                onClose = { selectedId = null },
                onStatus = { changeStatus(selected, it) },
                onRoute = { changeRoute(selected, it) },
                onExport = { export(it, listOf(selected)) },
                onWhatsApp = { openWhatsApp(selected.phone) },
                onAddPayment = { amount, method, note -> addPayment(selected, amount, method, note) },
                onVoidPayment = { voidPayment(it) },
                busy = payBusy,
                message = info
            )
        }
    }
}

@Composable
fun OrderCard(order: Order, route: String, onClick: () -> Unit) {
    val color = statusColor(order.status)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (order.status == "pending") Color(0xFFFFFBEB) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .fillMaxHeight()
                    .background(color)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("N.º ${order.number}", fontSize = 18.sp, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusTag(statusLabel(order.status), color)
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        Fmt.cop(order.total),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = Green
                    )
                }
                Text(
                    order.customerName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "📍 ${order.neighborhood}",
                    fontSize = 13.sp,
                    color = Ink.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoChip("🚚 $route")
                    InfoChip("🕒 ${Fmt.dateTime(order.createdAt)}")
                }
                StatusTag(payTagText(order), payColor(order))
            }
        }
    }
}

@Composable
fun OrderDetail(
    order: Order,
    routes: List<Route>,
    onClose: () -> Unit,
    onStatus: (String) -> Unit,
    onRoute: (Route?) -> Unit,
    onExport: (String) -> Unit,
    onWhatsApp: () -> Unit,
    onAddPayment: (Int, String, String) -> Unit,
    onVoidPayment: (Payment) -> Unit,
    busy: Boolean,
    message: String
) {
    BackHandler(onBack = onClose)
    val color = statusColor(order.status)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Cream)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(HeaderBrush)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "PEDIDO",
                        color = Lime,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp
                    )
                    Text(
                        "N.º ${order.number}",
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                HeaderAction("✕  Cerrar", onClose)
            }
            Text(
                Fmt.dateTime(order.createdAt),
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        statusLabel(order.status),
                        color = color,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        payTagText(order),
                        color = payColor(order),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (message.isNotBlank()) Banner(message, Color(0xFFDC2626))

            SectionCard("Cliente") {
                Text(order.customerName, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text("📞  ${order.phone}")
                Text("📍  ${order.address}")
                Text("🏘  ${order.neighborhood}")
                if (order.notes.isNotBlank()) Text("📝  ${order.notes}")
                GradientButton(
                    text = "💬  Escribir por WhatsApp",
                    onClick = onWhatsApp,
                    colors = listOf(Color(0xFF25D366), Color(0xFF128C7E)),
                    height = 46.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SectionCard("Productos") {
                order.items.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${item.quantity} ×",
                            color = Green,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.width(44.dp)
                        )
                        Text(item.productName, modifier = Modifier.weight(1f))
                        Text(Fmt.cop(item.lineTotal), fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFFE5DCCB))
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "TOTAL",
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        Fmt.cop(order.total),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Green
                    )
                }
            }

            PaymentsSection(order, busy, onAddPayment, onVoidPayment)

            SectionCard("Estado del pedido") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    STATUSES.forEach { (code, label) ->
                        Pill(label, order.status == code, { onStatus(code) }, statusColor(code))
                    }
                }
            }

            SectionCard("Ruta de entrega") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Pill("Sin ruta", order.routeId == null, { onRoute(null) }, Orange)
                    routes.forEach { route ->
                        Pill(
                            "🚚 Ruta ${route.number}",
                            order.routeId == route.id,
                            { onRoute(route) },
                            Orange
                        )
                    }
                }
            }

            SectionCard("Exportar este pedido") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientButton(
                        text = "Excel",
                        onClick = { onExport("xlsx") },
                        colors = listOf(Color(0xFF22A06B), Color(0xFF166534)),
                        height = 46.dp,
                        modifier = Modifier.weight(1f)
                    )
                    GradientButton(
                        text = "Word",
                        onClick = { onExport("docx") },
                        colors = listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8)),
                        height = 46.dp,
                        modifier = Modifier.weight(1f)
                    )
                    GradientButton(
                        text = "PDF",
                        onClick = { onExport("pdf") },
                        colors = listOf(Color(0xFFEF4444), Color(0xFFB91C1C)),
                        height = 46.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp).navigationBarsPadding())
        }
    }
}

@Composable
fun PaymentsSection(
    order: Order,
    busy: Boolean,
    onAdd: (Int, String, String) -> Unit,
    onVoid: (Payment) -> Unit
) {
    var amount by remember(order.id, order.paid) {
        mutableStateOf(if (order.owed > 0) order.owed.toString() else "")
    }
    var method by remember(order.id) { mutableStateOf("cash") }
    var note by remember(order.id, order.paid) { mutableStateOf("") }
    var confirmId by remember(order.id) { mutableStateOf<String?>(null) }
    var localError by remember(order.id, order.paid) { mutableStateOf("") }

    val red = Color(0xFFDC2626)
    val fraction =
        if (order.total > 0) (order.paid.toFloat() / order.total.toFloat()).coerceIn(0f, 1f) else 0f

    SectionCard("Pagos") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Total del pedido", modifier = Modifier.weight(1f))
            Text(Fmt.cop(order.total), fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Pagado", color = Green, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(Fmt.cop(order.paid), color = Green, fontWeight = FontWeight.Black)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Saldo por cobrar", fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            Text(
                Fmt.cop(order.owed),
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                color = if (order.owed > 0) red else Green
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFFEFE6D6))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(Green, Lime)))
            )
        }

        if (order.payments.isNotEmpty()) {
            Text("Abonos registrados", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            order.payments.forEach { p ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${payMethodLabel(p.method)} · ${Fmt.cop(p.amountCop)}",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            Fmt.dateTime(p.paidAt) +
                                (if (p.note.isNotBlank()) " · ${p.note}" else ""),
                            fontSize = 12.sp,
                            color = Ink.copy(alpha = 0.65f)
                        )
                    }
                    if (confirmId == p.id) {
                        Pill("Sí, anular", true, { confirmId = null; onVoid(p) }, red)
                        Spacer(modifier = Modifier.width(6.dp))
                        Pill("No", false, { confirmId = null })
                    } else {
                        Pill("Anular", false, { confirmId = p.id }, red)
                    }
                }
            }
        }

        if (order.status == "cancelled") {
            Text(
                "Pedido cancelado: no se registran pagos.",
                color = Ink.copy(alpha = 0.7f),
                fontWeight = FontWeight.Bold
            )
        } else if (order.owed <= 0) {
            Text("✅  Pedido pagado por completo", color = Green, fontWeight = FontWeight.Black)
        } else {
            Text("Registrar pago", fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = amount,
                onValueChange = {
                    amount = it.filter { c -> c.isDigit() }.take(9)
                    localError = ""
                },
                label = { Text("Monto (COP)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Pill(
                    "Saldo completo",
                    amount == order.owed.toString(),
                    { amount = order.owed.toString(); localError = "" },
                    Orange
                )
                Pill(
                    "Mitad",
                    amount == (order.owed / 2).toString(),
                    { amount = (order.owed / 2).toString(); localError = "" },
                    Orange
                )
            }
            Text("Método de pago", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PAY_METHODS.forEach { (code, label) ->
                    Pill(label, method == code, { method = code }, Green)
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(300) },
                label = { Text("Nota (opcional)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (localError.isNotBlank()) Banner(localError, red)
            GradientButton(
                text = if (busy) "Guardando..." else "💵  Registrar pago",
                enabled = !busy,
                loading = busy,
                height = 50.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val value = amount.toIntOrNull() ?: 0
                    if (value <= 0) {
                        localError = "Escribe un monto mayor que cero."
                    } else if (value > order.owed) {
                        localError = "El monto no puede superar el saldo (${Fmt.cop(order.owed)})."
                    } else {
                        localError = ""
                        onAdd(value, method, note)
                    }
                }
            )
        }
    }
}
