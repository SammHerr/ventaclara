package com.ventaclara.core.domain.inventory

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class MovementRequestTest {

    private fun req(type: MovementType, qty: Int, reason: String? = null) =
        MovementRequest("v1", type, qty, reason = reason, occurredAt = 0)

    @Test
    fun `el tipo decide el signo`() {
        assertThat(req(MovementType.PURCHASE, 3).signedQuantity).isEqualTo(3)
        assertThat(req(MovementType.SALE, 2).signedQuantity).isEqualTo(-2)
        assertThat(req(MovementType.ADJUSTMENT, -1, "Pieza dañada").signedQuantity).isEqualTo(-1)
    }

    @Test
    fun `no se permite dejar existencias negativas`() {
        assertThat(req(MovementType.SALE, 3).validate(currentStock = 2))
            .containsExactly(MovementError.InsufficientStock(2))
        assertThat(req(MovementType.SALE, 2).validate(currentStock = 2)).isEmpty()
        assertThat(req(MovementType.SALE, 3).validate(currentStock = 2, allowNegativeStock = true)).isEmpty()
    }

    @Test
    fun `ajuste requiere motivo y cantidad distinta de cero`() {
        assertThat(req(MovementType.ADJUSTMENT, -1).validate(5)).contains(MovementError.ReasonRequired)
        assertThat(req(MovementType.PURCHASE, 0).validate(5)).contains(MovementError.ZeroQuantity)
        assertThat(req(MovementType.PURCHASE, -2).validate(5)).contains(MovementError.ZeroQuantity)
    }
}
