package com.arepaselcondor.admin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ApiException(val code: Int, message: String) : IOException(message)

class Session(
    val userId: String,
    var accessToken: String,
    var refreshToken: String
)

data class Route(val id: String, val number: Int)

data class OrderItem(
    val productName: String,
    val quantity: Int,
    val unitPrice: Int,
    val lineTotal: Int
)

data class Payment(
    val id: String,
    val amountCop: Int,
    val method: String,
    val note: String,
    val paidAt: String
)

data class Order(
    val id: String,
    val number: Long,
    val customerName: String,
    val phone: String,
    val address: String,
    val neighborhood: String,
    val notes: String,
    val routeId: String?,
    val status: String,
    val createdAt: String,
    val items: List<OrderItem>,
    val payments: List<Payment> = emptyList()
) {
    val total: Int get() = items.sumOf { it.lineTotal }
    val paid: Int get() = payments.sumOf { it.amountCop }
    val balance: Int get() = (total - paid).coerceAtLeast(0)

    /** Saldo por cobrar: los pedidos cancelados no se cobran. */
    val owed: Int get() = if (status == "cancelled") 0 else balance

    /** unpaid = sin pagos, partial = abono parcial, paid = saldo en cero. */
    val payState: String
        get() = when {
            paid <= 0 -> "unpaid"
            balance == 0 -> "paid"
            else -> "partial"
        }
}

data class Product(
    val id: String,
    val sku: String,
    val name: String,
    val category: String,
    val saleUnit: String, // unit | package | pound
    val unitsPerSale: Int,
    val priceCop: Int,
    val active: Boolean,
    val sortOrder: Int,
    val imageUrl: String?
)

private fun JSONObject.str(name: String): String =
    if (isNull(name)) "" else optString(name, "")

object AdminApi {
    private const val BASE_URL = "https://bznceibkjlkwuhwedckm.supabase.co"

    // Clave pública (publishable). No es secreta; la seguridad la da RLS.
    private const val PUBLISHABLE_KEY = "sb_publishable_01Qeo8Qwqge7WLf-h1czpA_1yHqm9jo"

    private const val IMAGE_BUCKET = "product-images"
    private const val IMAGE_PUBLIC_PREFIX = "/storage/v1/object/public/product-images/"

    private fun errorText(text: String, code: Int): String {
        try {
            val json = JSONObject(text)
            val msg = json.str("msg").ifBlank {
                json.str("message").ifBlank {
                    json.str("error_description").ifBlank { json.str("error") }
                }
            }
            if (msg.contains("invalid", ignoreCase = true) && code == 400) {
                return "Correo o clave incorrectos."
            }
            if (msg.isNotBlank()) return msg
        } catch (e: Exception) {
            // Se usa el mensaje genérico.
        }
        return "Error del servidor ($code)."
    }

    private fun call(
        method: String,
        path: String,
        token: String?,
        body: String? = null,
        prefer: String? = null
    ): String {
        val conn = URL(BASE_URL + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 25000
            conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
            conn.setRequestProperty("Accept", "application/json")
            if (token != null) conn.setRequestProperty("Authorization", "Bearer $token")
            if (prefer != null) conn.setRequestProperty("Prefer", prefer)
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) throw ApiException(code, errorText(text, code))
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun callBinary(
        method: String,
        path: String,
        token: String,
        bytes: ByteArray,
        contentType: String
    ): String {
        val conn = URL(BASE_URL + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", contentType)
            conn.setRequestProperty("Cache-Control", "max-age=31536000")
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) throw ApiException(code, errorText(text, code))
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun refresh(session: Session) {
        try {
            val text = call(
                "POST",
                "/auth/v1/token?grant_type=refresh_token",
                null,
                JSONObject().put("refresh_token", session.refreshToken).toString()
            )
            val json = JSONObject(text)
            session.accessToken = json.getString("access_token")
            session.refreshToken = json.getString("refresh_token")
        } catch (e: ApiException) {
            throw ApiException(401, "Tu sesión expiró. Inicia sesión de nuevo.")
        }
    }

    private suspend fun <T> withAuth(session: Session, block: (String) -> T): T =
        withContext(Dispatchers.IO) {
            try {
                block(session.accessToken)
            } catch (e: ApiException) {
                if (e.code == 401) {
                    refresh(session)
                    block(session.accessToken)
                } else {
                    throw e
                }
            }
        }

    suspend fun login(email: String, password: String): Session =
        withContext(Dispatchers.IO) {
            val text = call(
                "POST",
                "/auth/v1/token?grant_type=password",
                null,
                JSONObject().put("email", email).put("password", password).toString()
            )
            val json = JSONObject(text)
            val userId = json.getJSONObject("user").getString("id")
            val session = Session(
                userId,
                json.getString("access_token"),
                json.getString("refresh_token")
            )

            // Solo pueden entrar usuarios activos de la tabla admin_users.
            val admin = call(
                "GET",
                "/rest/v1/admin_users?select=role&active=eq.true&user_id=eq.$userId",
                session.accessToken
            )
            if (JSONArray(admin).length() == 0) {
                throw ApiException(403, "Este usuario no tiene permisos de administrador.")
            }
            session
        }

    suspend fun fetchRoutes(session: Session): List<Route> =
        withAuth(session) { token ->
            val arr = JSONArray(
                call(
                    "GET",
                    "/rest/v1/delivery_routes?select=id,route_number&active=eq.true&order=route_number",
                    token
                )
            )
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Route(o.getString("id"), o.getInt("route_number"))
            }
        }

    suspend fun fetchOrders(session: Session): List<Order> =
        withAuth(session) { token ->
            val select = "id,order_number,customer_name,customer_phone,delivery_address," +
                "neighborhood,delivery_notes,route_id,status,created_at," +
                "order_items(product_name,quantity,unit_price_cop,line_total_cop)," +
                "order_payments(id,amount_cop,method,note,paid_at,voided_at)"
            val arr = JSONArray(
                call(
                    "GET",
                    "/rest/v1/orders?select=$select&order=created_at.desc&limit=1000",
                    token
                )
            )
            (0 until arr.length()).map { i -> parseOrder(arr.getJSONObject(i)) }
        }

    private fun parseOrder(o: JSONObject): Order {
        val itemsJson = o.optJSONArray("order_items") ?: JSONArray()
        val items = (0 until itemsJson.length()).map { i ->
            val item = itemsJson.getJSONObject(i)
            OrderItem(
                item.str("product_name"),
                item.optInt("quantity"),
                item.optInt("unit_price_cop"),
                item.optInt("line_total_cop")
            )
        }
        val paysJson = o.optJSONArray("order_payments") ?: JSONArray()
        val payments = (0 until paysJson.length()).mapNotNull { i ->
            val p = paysJson.getJSONObject(i)
            if (!p.isNull("voided_at")) {
                null
            } else {
                Payment(
                    p.getString("id"),
                    p.optInt("amount_cop"),
                    p.str("method"),
                    p.str("note"),
                    p.str("paid_at")
                )
            }
        }.sortedBy { it.paidAt }
        return Order(
            id = o.getString("id"),
            number = o.optLong("order_number"),
            customerName = o.str("customer_name"),
            phone = o.str("customer_phone"),
            address = o.str("delivery_address"),
            neighborhood = o.str("neighborhood"),
            notes = o.str("delivery_notes"),
            routeId = if (o.isNull("route_id")) null else o.getString("route_id"),
            status = o.str("status"),
            createdAt = o.str("created_at"),
            items = items,
            payments = payments
        )
    }

    suspend fun updateStatus(session: Session, orderId: String, status: String) {
        withAuth(session) { token ->
            call(
                "PATCH",
                "/rest/v1/orders?id=eq.$orderId",
                token,
                JSONObject().put("status", status).toString(),
                "return=minimal"
            )
        }
    }

    private fun parseProduct(o: JSONObject): Product =
        Product(
            id = o.getString("id"),
            sku = o.str("sku"),
            name = o.str("name"),
            category = o.str("category"),
            saleUnit = o.str("sale_unit"),
            unitsPerSale = o.optInt("units_per_sale", 1),
            priceCop = o.optInt("price_cop"),
            active = o.optBoolean("active", true),
            sortOrder = o.optInt("sort_order"),
            imageUrl = if (o.isNull("image_url")) null else o.getString("image_url")
        )

    suspend fun fetchProducts(session: Session): List<Product> =
        withAuth(session) { token ->
            val select = "id,sku,name,category,sale_unit,units_per_sale,price_cop," +
                "active,sort_order,image_url"
            val arr = JSONArray(
                call(
                    "GET",
                    "/rest/v1/products?select=$select&order=sort_order.asc,name.asc",
                    token
                )
            )
            (0 until arr.length()).map { i -> parseProduct(arr.getJSONObject(i)) }
        }

    /** Crea (isNew) o actualiza un producto y devuelve la fila guardada. */
    suspend fun saveProduct(session: Session, product: Product, isNew: Boolean): Product =
        withAuth(session) { token ->
            val body = JSONObject()
                .put("name", product.name)
                .put("category", product.category)
                .put("sale_unit", product.saleUnit)
                .put("units_per_sale", product.unitsPerSale)
                .put("price_cop", product.priceCop)
                .put("active", product.active)
                .put("sort_order", product.sortOrder)
            val text = if (isNew) {
                body.put("sku", product.sku)
                call("POST", "/rest/v1/products", token, body.toString(), "return=representation")
            } else {
                call(
                    "PATCH",
                    "/rest/v1/products?id=eq.${product.id}",
                    token,
                    body.toString(),
                    "return=representation"
                )
            }
            val arr = JSONArray(text)
            if (arr.length() == 0) {
                throw ApiException(403, "No se pudo guardar el producto (sin permiso).")
            }
            parseProduct(arr.getJSONObject(0))
        }

    suspend fun setProductImage(session: Session, productId: String, url: String?) {
        withAuth(session) { token ->
            call(
                "PATCH",
                "/rest/v1/products?id=eq.$productId",
                token,
                JSONObject().put("image_url", url ?: JSONObject.NULL).toString(),
                "return=minimal"
            )
        }
    }

    /** Sube la foto (JPEG ya comprimido) y devuelve su dirección pública. */
    suspend fun uploadProductImage(session: Session, productId: String, bytes: ByteArray): String =
        withAuth(session) { token ->
            val path = "$productId/${System.currentTimeMillis()}.jpg"
            callBinary("POST", "/storage/v1/object/$IMAGE_BUCKET/$path", token, bytes, "image/jpeg")
            BASE_URL + IMAGE_PUBLIC_PREFIX + path
        }

    /** Borra el archivo anterior; si falla no importa, solo queda un archivo huérfano. */
    suspend fun deleteProductImageFile(session: Session, imageUrl: String) {
        val index = imageUrl.indexOf(IMAGE_PUBLIC_PREFIX)
        if (index < 0) return
        val path = imageUrl.substring(index + IMAGE_PUBLIC_PREFIX.length)
        try {
            withAuth(session) { token ->
                call("DELETE", "/storage/v1/object/$IMAGE_BUCKET/$path", token)
            }
        } catch (e: ApiException) {
            // Se ignora a propósito.
        }
    }

    suspend fun addPayment(
        session: Session,
        orderId: String,
        amount: Int,
        method: String,
        note: String
    ) {
        withAuth(session) { token ->
            val body = JSONObject()
                .put("order_id", orderId)
                .put("amount_cop", amount)
                .put("method", method)
            if (note.isNotBlank()) body.put("note", note.trim().take(300))
            call("POST", "/rest/v1/order_payments", token, body.toString(), "return=minimal")
        }
    }

    suspend fun voidPayment(session: Session, paymentId: String) {
        withAuth(session) { token ->
            call(
                "PATCH",
                "/rest/v1/order_payments?id=eq.$paymentId",
                token,
                JSONObject().put("voided_at", java.time.Instant.now().toString()).toString(),
                "return=minimal"
            )
        }
    }

    suspend fun updateRoute(session: Session, orderId: String, routeId: String?) {
        withAuth(session) { token ->
            call(
                "PATCH",
                "/rest/v1/orders?id=eq.$orderId",
                token,
                JSONObject().put("route_id", routeId ?: JSONObject.NULL).toString(),
                "return=minimal"
            )
        }
    }
}
