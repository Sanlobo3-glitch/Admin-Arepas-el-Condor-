package com.arepaselcondor.admin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

private val GrayTag = Color(0xFF6B7280)
private val RedTag = Color(0xFFDC2626)

@Composable
fun TabPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.18f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(
            text,
            color = if (selected) Green else Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}

private fun unitLabel(p: Product): String = when (p.saleUnit) {
    "unit" -> "unidad"
    "package" -> "paquete de ${p.unitsPerSale}"
    "pound" -> "libra"
    else -> p.saleUnit
}

@Composable
private fun ProductThumb(imageUrl: String?, saleUnit: String, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFFFF1D6)),
        contentAlignment = Alignment.Center
    ) {
        Text(if (saleUnit == "pound") "🌽" else "🫓", fontSize = 26.sp)
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ProductRow(p: Product, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (p.active) Color.White else Color(0xFFF1EBDD)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductThumb(p.imageUrl, p.saleUnit, 66.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    p.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2
                )
                Text(
                    "${Fmt.cop(p.priceCop)} / ${unitLabel(p)}",
                    color = Orange,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!p.active) StatusTag("Oculto", GrayTag)
                    if (p.imageUrl.isNullOrBlank()) InfoChip("Sin foto")
                    InfoChip("Orden ${p.sortOrder}")
                }
            }
        }
    }
}

@Composable
fun ProductsScreen(session: Session, onBack: () -> Unit, onLogout: () -> Unit) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()

    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }

    suspend fun load() {
        loading = true
        try {
            products = AdminApi.fetchProducts(session)
            error = ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.code == 401) onLogout() else error = e.message ?: "Error al cargar los productos."
        } catch (e: Exception) {
            error = "Sin conexión o error al cargar los productos."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    val groups = products.groupBy { it.category }
    val activeCount = products.count { it.active }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Cream)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Productos",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "Menú de la app de clientes",
                            color = Lime,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    HeaderAction(if (loading) "..." else "↻ Actualizar") {
                        if (!loading) scope.launch { load() }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TabPill("📋 Pedidos", false, onBack)
                    TabPill("🥖 Productos", true) { }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("VISIBLES", activeCount.toString(), Lime, Modifier.weight(1f))
                    StatCard(
                        "OCULTOS",
                        (products.size - activeCount).toString(),
                        Color.White,
                        Modifier.weight(1f)
                    )
                    StatCard(
                        "CATEGORÍAS",
                        groups.size.toString(),
                        Color.White,
                        Modifier.weight(1f)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (error.isNotBlank()) {
                    item(key = "error") { Banner(error, RedTag) }
                }
                groups.forEach { (category, list) ->
                    item(key = "header_$category") {
                        Text(
                            category.uppercase(),
                            color = Orange,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.5.sp,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                    items(list, key = { it.id }) { product ->
                        ProductRow(product) { editingId = product.id }
                    }
                }
            }
        }

        GradientButton(
            text = "＋  Nuevo producto",
            onClick = { creating = true },
            colors = listOf(Orange, OrangeLight),
            height = 54.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
        )

        val editing = products.firstOrNull { it.id == editingId }
        if (editing != null || creating) {
            ProductEditor(
                session = session,
                product = editing,
                categories = products.map { it.category }.distinct(),
                nextOrder = (products.maxOfOrNull { it.sortOrder } ?: 0) + 10,
                onClose = {
                    editingId = null
                    creating = false
                    scope.launch { load() }
                }
            )
        }
    }
}

@Composable
private fun ProductEditor(
    session: Session,
    product: Product?,
    categories: List<String>,
    nextOrder: Int,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentProduct by remember { mutableStateOf(product) }
    var name by remember { mutableStateOf(product?.name ?: "") }
    var category by remember { mutableStateOf(product?.category ?: (categories.firstOrNull() ?: "")) }
    var saleUnit by remember { mutableStateOf(product?.saleUnit ?: "unit") }
    var unitsText by remember { mutableStateOf((product?.unitsPerSale ?: 1).toString()) }
    var priceText by remember { mutableStateOf(product?.priceCop?.toString() ?: "") }
    var orderText by remember { mutableStateOf((product?.sortOrder ?: nextOrder).toString()) }
    var active by remember { mutableStateOf(product?.active ?: true) }

    var pendingImage by remember { mutableStateOf<ByteArray?>(null) }
    var pendingPreview by remember { mutableStateOf<ImageBitmap?>(null) }
    var removeImage by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    BackHandler(onBack = { if (!saving) onClose() })

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val bytes = prepareImage(context, uri)
                        val preview = BitmapFactory
                            .decodeByteArray(bytes, 0, bytes.size)
                            .asImageBitmap()
                        Pair(bytes, preview)
                    }
                    pendingImage = result.first
                    pendingPreview = result.second
                    removeImage = false
                    error = ""
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = "No se pudo leer la imagen: ${e.message}"
                }
            }
        }
    }

    fun save() {
        val trimmedName = name.trim()
        val trimmedCategory = category.trim()
        val price = priceText.toIntOrNull()
        val units = if (saleUnit == "package") unitsText.toIntOrNull() else 1
        val order = orderText.toIntOrNull() ?: 0

        if (trimmedName.isEmpty()) { error = "Escribe el nombre del producto."; return }
        if (trimmedName.length > 120) { error = "El nombre es demasiado largo."; return }
        if (trimmedCategory.isEmpty()) { error = "Elige o escribe una categoría."; return }
        if (price == null || price <= 0) { error = "Escribe un precio mayor que cero."; return }
        if (units == null || units < 1) { error = "Escribe cuántas unidades trae el paquete."; return }

        saving = true
        error = ""
        scope.launch {
            val base = currentProduct
            try {
                val draft = Product(
                    id = base?.id ?: "",
                    sku = base?.sku ?: "NUEVO-${System.currentTimeMillis()}",
                    name = trimmedName,
                    category = trimmedCategory,
                    saleUnit = saleUnit,
                    unitsPerSale = units,
                    priceCop = price,
                    active = active,
                    sortOrder = order,
                    imageUrl = base?.imageUrl
                )
                val saved = AdminApi.saveProduct(session, draft, isNew = base == null)
                currentProduct = saved

                val oldUrl = saved.imageUrl
                val bytes = pendingImage
                if (bytes != null) {
                    val newUrl = AdminApi.uploadProductImage(session, saved.id, bytes)
                    AdminApi.setProductImage(session, saved.id, newUrl)
                    if (oldUrl != null) AdminApi.deleteProductImageFile(session, oldUrl)
                    currentProduct = saved.copy(imageUrl = newUrl)
                    pendingImage = null
                    pendingPreview = null
                } else if (removeImage && oldUrl != null) {
                    AdminApi.setProductImage(session, saved.id, null)
                    AdminApi.deleteProductImageFile(session, oldUrl)
                    currentProduct = saved.copy(imageUrl = null)
                    removeImage = false
                }
                onClose()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val createdNow = base == null && currentProduct != null
                error = (if (createdNow) "El producto se guardó, pero falló la foto: " else "") +
                    (e.message ?: "No se pudo guardar.")
            } finally {
                saving = false
            }
        }
    }

    val shownUrl = if (removeImage) null else currentProduct?.imageUrl
    val hasImage = pendingPreview != null || !shownUrl.isNullOrBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Cream)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(HeaderBrush)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (product == null) "NUEVO" else "EDITAR",
                        color = Lime,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp
                    )
                    Text(
                        "Producto",
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                HeaderAction("✕  Cerrar") { if (!saving) onClose() }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionCard("Foto") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFFFFF1D6)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (saleUnit == "pound") "🌽" else "🫓", fontSize = 56.sp)
                    val preview = pendingPreview
                    if (preview != null) {
                        Image(
                            bitmap = preview,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (!shownUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = shownUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientButton(
                        text = if (hasImage) "📷  Cambiar foto" else "📷  Elegir foto",
                        onClick = {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !saving,
                        height = 46.dp,
                        modifier = Modifier.weight(1f)
                    )
                    if (hasImage) {
                        GradientButton(
                            text = "Quitar",
                            onClick = {
                                pendingImage = null
                                pendingPreview = null
                                removeImage = true
                            },
                            enabled = !saving,
                            colors = listOf(Color(0xFFEF4444), Color(0xFFB91C1C)),
                            height = 46.dp
                        )
                    }
                }
                Text(
                    "La foto se reduce sola (máx. 900 px) para que cargue rápido en el celular del cliente. Se guarda al tocar “Guardar producto”.",
                    fontSize = 12.sp,
                    color = Ink.copy(alpha = 0.65f)
                )
            }

            SectionCard("Datos del producto") {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Categoría", fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { c ->
                        Pill(c, category.trim() == c, { category = c })
                    }
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Categoría (escribe una nueva si hace falta)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Se vende por", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Unidad", saleUnit == "unit", { saleUnit = "unit" })
                    Pill("Paquete", saleUnit == "package", { saleUnit = "package" })
                    Pill("Libra", saleUnit == "pound", { saleUnit = "pound" })
                }
                if (saleUnit == "package") {
                    OutlinedTextField(
                        value = unitsText,
                        onValueChange = { unitsText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Unidades por paquete") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            SectionCard("Precio y orden") {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { c -> c.isDigit() }.take(9) },
                    label = { Text("Precio (COP)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Un cambio de precio solo afecta los pedidos nuevos. Los pedidos ya hechos conservan el precio con el que se registraron.",
                    fontSize = 12.sp,
                    color = Ink.copy(alpha = 0.65f)
                )
                OutlinedTextField(
                    value = orderText,
                    onValueChange = { orderText = it.filter { c -> c.isDigit() }.take(5) },
                    label = { Text("Orden en el menú (el menor sale primero)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SectionCard("Visibilidad") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("✅ Visible en el menú", active, { active = true }, Green)
                    Pill("🙈 Oculto", !active, { active = false }, GrayTag)
                }
                Text(
                    "Un producto oculto no aparece en la app de clientes. No se borra, para conservar el historial de pedidos.",
                    fontSize = 12.sp,
                    color = Ink.copy(alpha = 0.65f)
                )
            }

            if (error.isNotBlank()) Banner(error, RedTag)
            Spacer(modifier = Modifier.height(8.dp))
        }

        Surface(
            color = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(14.dp)
            ) {
                GradientButton(
                    text = if (saving) "Guardando..." else "💾  Guardar producto",
                    onClick = { save() },
                    enabled = !saving,
                    loading = saving,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/** Lee la imagen elegida, corrige la rotación, la reduce a 900 px y la comprime a JPEG. */
private fun prepareImage(context: Context, uri: Uri): ByteArray {
    val resolver = context.contentResolver
    val maxSide = 900

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw IOException("El archivo no parece una imagen válida.")
    }

    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) sample *= 2

    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    } ?: throw IOException("No se pudo abrir la imagen.")

    val orientation = try {
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    } catch (e: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }

    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
    }
    val longest = maxOf(decoded.width, decoded.height).toFloat()
    val scale = if (longest > maxSide) maxSide / longest else 1f
    matrix.postScale(scale, scale)

    val finalBitmap = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    val out = ByteArrayOutputStream()
    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
    return out.toByteArray()
}
