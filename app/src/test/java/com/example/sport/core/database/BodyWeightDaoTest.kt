package com.example.sport.core.database

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.sport.core.database.entity.BodyWeightEntryEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class BodyWeightDaoTest : DatabaseTest() {

    @Test
    fun bodyWeight_oneEntryPerDay_orderedChronologically() = runTest {
        val dao = db.bodyWeightDao()
        val monday = LocalDate.of(2026, 11, 2)
        dao.upsert(BodyWeightEntryEntity(date = monday.plusDays(1), weightKg = 80.4, recordedAt = T0))
        dao.upsert(BodyWeightEntryEntity(date = monday, weightKg = 81.0, recordedAt = T0))
        dao.upsert(BodyWeightEntryEntity(date = monday, weightKg = 80.8, recordedAt = hoursAfterT0(1)))

        val week = dao.observeBetween(monday, monday.plusDays(6)).first()
        assertEquals(listOf(monday, monday.plusDays(1)), week.map { it.date })
        assertEquals("La seconda pesata del giorno sovrascrive la prima", 80.8, week.first().weightKg, 0.0)
        assertEquals(monday.plusDays(1), dao.observeLatest().first()!!.date)
    }
}
