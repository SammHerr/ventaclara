package com.ventaclara.core.domain.customer

import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.domain.money.Money
import org.junit.jupiter.api.Test

class CustomerDraftTest {
    @Test
    fun `nombre obligatorio y telefono valido`() {
        assertThat(CustomerDraft(name = " ").validate()).containsExactly(CustomerError.NameRequired)
        assertThat(CustomerDraft(name = "Lupita", phone = "55 1234 5678").validate()).isEmpty()
        assertThat(CustomerDraft(name = "Lupita", phone = "+52 (55) 1234-5678").validate()).isEmpty()
        assertThat(CustomerDraft(name = "Lupita", phone = "abc").validate()).containsExactly(CustomerError.InvalidPhone)
        assertThat(CustomerDraft(name = "Lupita", previousBalance = Money(-1)).validate())
            .containsExactly(CustomerError.NegativeBalance)
    }
}
