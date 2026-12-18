package com.ventaclara.core.domain.backup

/** Lo que contiene un respaldo, para mostrarlo antes de restaurar. */
data class BackupSummary(
    val createdAt: Long,
    val appVersion: String,
    val schemaVersion: Int,
    val products: Int,
    val customers: Int,
    val sales: Int,
    val payments: Int,
    val photos: Int,
)

sealed interface BackupError {
    /** Contraseña equivocada o archivo modificado: el cifrado autenticado no coincide. */
    data object WrongPasswordOrCorrupt : BackupError
    /** El archivo no es un respaldo de VentaClara. */
    data object NotABackup : BackupError
    /** Respaldo hecho con una versión más nueva de la app. */
    data class NewerVersion(val schemaVersion: Int) : BackupError
    /** El contenido no pasó la suma de verificación. */
    data object ChecksumMismatch : BackupError
    data class Failed(val reason: String) : BackupError
}

/** Reglas para la contraseña del respaldo. */
object BackupPassword {
    const val MIN_LENGTH = 8

    fun validate(password: CharArray, confirmation: CharArray): List<PasswordError> = buildList {
        if (password.size < MIN_LENGTH) add(PasswordError.TooShort)
        if (!password.contentEquals(confirmation)) add(PasswordError.Mismatch)
    }
}

enum class PasswordError { TooShort, Mismatch }

/** Resultado de revisar que los datos guardados cuadren entre sí. */
data class ConsistencyReport(
    /** Variantes cuyas existencias no coinciden con la suma de sus movimientos. */
    val stockMismatches: Int,
    /** Variantes con existencias negativas. */
    val negativeStock: Int,
    /** Piezas vendidas con más abonado que su total. */
    val overpaidLines: Int,
    /** Abonos que reparten más dinero del que se recibió. */
    val overallocatedPayments: Int,
) {
    val isHealthy: Boolean get() = stockMismatches == 0 && negativeStock == 0 && overpaidLines == 0 && overallocatedPayments == 0
}

/** Copia guardada dentro del teléfono (automática o previa a una restauración). */
data class LocalBackup(val name: String, val createdAt: Long, val sizeBytes: Long, val kind: Kind) {
    enum class Kind { DAILY, BEFORE_RESTORE }
}
