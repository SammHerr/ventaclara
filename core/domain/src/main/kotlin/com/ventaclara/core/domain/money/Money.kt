package com.ventaclara.core.domain.money

/**
 * Cantidad de dinero en pesos mexicanos, guardada en **centavos enteros**.
 *
 * Nunca se usan `Double` ni `Float` para dinero: los decimales binarios producen
 * errores de redondeo que, acumulados en saldos y abonos, terminan en diferencias
 * de centavos que la vendedora no puede explicar.
 *
 * Ejemplo: `Money.ofPesos(849)` = $849.00 = 84 900 centavos.
 */
@JvmInline
value class Money(val centavos: Long) : Comparable<Money> {

    operator fun plus(other: Money): Money = Money(Math.addExact(centavos, other.centavos))

    operator fun minus(other: Money): Money = Money(Math.subtractExact(centavos, other.centavos))

    operator fun times(quantity: Int): Money = Money(Math.multiplyExact(centavos, quantity.toLong()))

    operator fun unaryMinus(): Money = Money(Math.negateExact(centavos))

    override fun compareTo(other: Money): Int = centavos.compareTo(other.centavos)

    val isZero: Boolean get() = centavos == 0L
    val isPositive: Boolean get() = centavos > 0L
    val isNegative: Boolean get() = centavos < 0L

    /** Parte entera en pesos (trunca hacia cero). */
    val pesos: Long get() = centavos / CENTAVOS_PER_PESO

    /**
     * Aplica un porcentaje expresado en **puntos básicos** (1 % = 100 pb) para no
     * depender de decimales. Redondea al centavo más cercano (mitad hacia arriba).
     *
     * `Money.ofPesos(1000).percent(2550)` = $255.00 (25.50 %).
     */
    fun percent(basisPoints: Int): Money {
        require(basisPoints >= 0) { "El porcentaje no puede ser negativo" }
        val product = Math.multiplyExact(centavos, basisPoints.toLong())
        return Money(roundHalfUpDiv(product, BASIS_POINTS_100_PERCENT))
    }

    /**
     * Reparte este monto entre varias partes proporcionalmente a [weights],
     * garantizando que la suma del resultado sea **exactamente** este monto.
     *
     * Usa el método del residuo mayor: cada parte recibe su cuota truncada y los
     * centavos sobrantes se asignan, uno por uno, a las partes con mayor residuo
     * (en empate, a la que aparece primero). Es la base para distribuir un abono
     * general entre las piezas de una venta.
     *
     * Si todos los pesos son cero, se reparte en partes iguales.
     */
    fun allocate(weights: List<Long>): List<Money> {
        require(weights.isNotEmpty()) { "Se necesita al menos una parte" }
        require(weights.all { it >= 0 }) { "Los pesos no pueden ser negativos" }
        require(centavos >= 0) { "Solo se pueden repartir montos positivos o cero" }

        val effective = if (weights.all { it == 0L }) List(weights.size) { 1L } else weights
        val total = effective.fold(0L) { acc, w -> Math.addExact(acc, w) }

        val shares = LongArray(effective.size)
        val remainders = LongArray(effective.size)
        var assigned = 0L
        effective.forEachIndexed { i, w ->
            val numerator = Math.multiplyExact(centavos, w)
            shares[i] = numerator / total
            remainders[i] = numerator % total
            assigned += shares[i]
        }

        var leftover = centavos - assigned
        val order = effective.indices.sortedWith(
            compareByDescending<Int> { remainders[it] }.thenBy { it },
        )
        var k = 0
        while (leftover > 0) {
            shares[order[k % order.size]] += 1
            leftover--
            k++
        }
        return shares.map { Money(it) }
    }

    override fun toString(): String = MoneyFormat.format(this)

    companion object {
        const val CENTAVOS_PER_PESO = 100L
        private const val BASIS_POINTS_100_PERCENT = 10_000L

        val ZERO = Money(0)

        fun ofPesos(pesos: Long): Money = Money(Math.multiplyExact(pesos, CENTAVOS_PER_PESO))

        fun ofPesos(pesos: Int): Money = ofPesos(pesos.toLong())

        private fun roundHalfUpDiv(numerator: Long, denominator: Long): Long {
            val q = numerator / denominator
            val r = numerator % denominator
            return if (r * 2 >= denominator) q + 1 else q
        }
    }
}

/** Suma una colección de montos. */
fun Iterable<Money>.sum(): Money = fold(Money.ZERO) { acc, m -> acc + m }
