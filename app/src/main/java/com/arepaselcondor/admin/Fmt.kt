package com.arepaselcondor.admin

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val STATUSES: List<Pair<String, String>> = listOf(
    "pending" to "Recibido",
    "confirmed" to "Confirmado",
    "preparing" to "En preparación",
    "ready" to "Listo para entregar",
    "out_for_delivery" to "En camino",
    "delivered" to "Entregado",
    "cancelled" to "Cancelado"
)

fun statusLabel(code: String): String =
    STATUSES.firstOrNull { it.first == code }?.second ?: code

object Fmt {
    private val zone: ZoneId = ZoneId.of("America/Bogota")
    private val dateTimeFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

    fun cop(value: Int): String {
        val number = String.format(Locale.US, "%,d", value).replace(',', '.')
        return "\$ $number"
    }

    fun dateTime(iso: String): String =
        try {
            OffsetDateTime.parse(iso).atZoneSameInstant(zone).format(dateTimeFormat)
        } catch (e: Exception) {
            iso
        }

    fun localDate(iso: String): LocalDate? =
        try {
            OffsetDateTime.parse(iso).atZoneSameInstant(zone).toLocalDate()
        } catch (e: Exception) {
            null
        }

    fun today(): LocalDate = LocalDate.now(zone)
}

val PAY_METHODS: List<Pair<String, String>> = listOf(
    "cash" to "Efectivo",
    "transfer" to "Transferencia",
    "nequi" to "Nequi",
    "daviplata" to "Daviplata",
    "card" to "Tarjeta",
    "other" to "Otro"
)

fun payMethodLabel(code: String): String =
    PAY_METHODS.firstOrNull { it.first == code }?.second ?: code

fun paymentLabel(o: Order): String = when {
    o.status == "cancelled" -> "Cancelado"
    o.payState == "paid" -> "Pagado"
    o.payState == "partial" -> "Abono parcial"
    else -> "Por cobrar"
}
