package com.ventaclara.core.data.repository

import java.util.UUID
import javax.inject.Inject

/** Reloj e identificadores inyectables para que las pruebas sean deterministas. */
interface Clock { fun now(): Long }
interface IdGenerator { fun newId(): String }

class SystemClock @Inject constructor() : Clock {
    override fun now(): Long = System.currentTimeMillis()
}

class UuidGenerator @Inject constructor() : IdGenerator {
    override fun newId(): String = UUID.randomUUID().toString()
}
