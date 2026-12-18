package com.ventaclara.app.feature.common

import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.money.MoneyFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val esMx = Locale.forLanguageTag("es-MX")

fun Money?.display(): String = this?.let { MoneyFormat.format(it) } ?: "—"

/** Texto editable para un campo de dinero: "849" o "849.50". */
fun Money?.toInput(): String = this?.let { MoneyFormat.format(it, showCents = false).removePrefix("$").replace(",", "") } ?: ""

fun formatDateTime(millis: Long): String =
    SimpleDateFormat("d MMM yyyy, h:mm a", esMx).format(Date(millis))
