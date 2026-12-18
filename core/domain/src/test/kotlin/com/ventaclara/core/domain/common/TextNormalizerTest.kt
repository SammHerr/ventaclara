package com.ventaclara.core.domain.common

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class TextNormalizerTest {
    @Test
    fun `quita acentos, mayusculas y espacios extra`() {
        assertThat(TextNormalizer.normalize("  Anillo   DIAMONICÉ ")).isEqualTo("anillo diamonice")
        assertThat(TextNormalizer.normalize("Piña Ñandú")).isEqualTo("pina nandu")
    }
}
