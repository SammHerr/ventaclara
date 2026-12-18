package com.ventaclara.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.data.repository.Clock
import com.ventaclara.core.data.repository.IdGenerator

class FakeClock(var time: Long = 1_766_000_000_000) : Clock {
    override fun now(): Long = time++
}

class SequentialIds : IdGenerator {
    private var n = 0
    override fun newId(): String = "id-${++n}"
}

fun inMemoryDatabase(): VentaClaraDatabase = Room.inMemoryDatabaseBuilder(
    ApplicationProvider.getApplicationContext(),
    VentaClaraDatabase::class.java,
).addCallback(VentaClaraDatabase.seedCallback)
    .allowMainThreadQueries()
    .build()
