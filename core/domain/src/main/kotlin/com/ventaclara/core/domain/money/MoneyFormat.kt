package com.ventaclara.core.domain.money

/**
 * Conversión entre [Money] y texto en formato mexicano: `$1,234.50`.
 *
 * Se implementa sin `java.text` para que el dominio siga siendo Kotlin puro.
 */
object MoneyFormat {

    /** `$1,234.50`, `-$20.00`. Con [showCents] = false omite `.00` cuando no hay centavos. */
    fun format(money: Money, showCents: Boolean = true): String {
        val negative = money.centavos < 0
        val abs = kotlin.math.abs(money.centavos)
        val pesos = abs / Money.CENTAVOS_PER_PESO
        val cents = abs % Money.CENTAVOS_PER_PESO
        val grouped = pesos.toString().reversed().chunked(3).joinToString(",").reversed()
        val decimals = if (showCents || cents != 0L) "." + cents.toString().padStart(2, '0') else ""
        return (if (negative) "-" else "") + "$" + grouped + decimals
    }

    /**
     * Interpreta lo que escribe la vendedora: `"849"`, `"$1,299"`, `"12.5"`, `"12,50"`.
     * Devuelve `null` si el texto no es un monto válido o tiene más de 2 decimales.
     */
    fun parse(input: String): Money? {
        var text = input.trim().removePrefix("$").replace(" ", "")
        if (text.isEmpty()) return null
        val negative = text.startsWith("-")
        if (negative) text = text.substring(1)

        // Una coma seguida de 1 o 2 dígitos al final se toma como separador decimal.
        val commaDecimal = Regex(",(\\d{1,2})$")
        if (!text.contains('.') && commaDecimal.containsMatchIn(text)) {
            text = text.replace(commaDecimal, ".$1")
        }
        text = text.replace(",", "")

        val match = Regex("^(\\d+)(?:\\.(\\d{1,2}))?$").matchEntire(text) ?: return null
        val pesos = match.groupValues[1].toLongOrNull() ?: return null
        val cents = match.groupValues[2].padEnd(2, '0').ifEmpty { "00" }.toLong()
        return try {
            val total = Math.addExact(Math.multiplyExact(pesos, Money.CENTAVOS_PER_PESO), cents)
            Money(if (negative) -total else total)
        } catch (_: ArithmeticException) {
            null
        }
    }
}
