package com.example

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.BabyCareEngine
import com.example.data.BabyDailyCareLog
import com.example.data.BabyGrowthLog
import com.example.data.BabyProfileEntity
import com.example.data.BabyVaccinationRecord
import com.example.data.FetalGrowthLog
import com.example.data.MaternalWeightLog
import com.example.data.MedicationAdherenceLog
import com.example.data.MedicationLog
import com.example.data.PeriodLog
import com.example.data.PregnancyEntity
import com.example.data.VaccineStatus
import com.example.data.WaterLog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabasePersistenceTest {

    private lateinit var context: Context
    private val dbName = "persistence-verification-test.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    private fun openDiskDatabase(): AppDatabase {
        return Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    db.execSQL("PRAGMA foreign_keys = ON;")
                }
            })
            .allowMainThreadQueries()
            .build()
    }

    @Test
    fun persistsUserRecordsAcrossDatabaseCloseAndReopen_andPropagatesComputedImpact() = runTest {
        val now = 1_780_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L
        val babyBirth = now - (62L * dayMs) // ~2 months old
        val todayMidnight = 1_779_926_400_000L

        val db1 = openDiskDatabase()
        val dao1 = db1.womanCompanionDao()

        val pregId = dao1.insertOrUpdatePregnancy(
            PregnancyEntity(
                motherName = "سلمى",
                isPregnant = false,
                isDelivered = true,
                isOnboardingCompleted = true,
                babyName = "آدم",
                isActive = true
            )
        ).toInt()
        assertTrue(pregId > 0)

        dao1.insertPeriodLog(
            PeriodLog(
                startDate = now - (30L * dayMs),
                endDate = now - (25L * dayMs),
                flowIntensity = "medium",
                symptoms = "تقلصات",
                painLevel = 4
            )
        )
        dao1.insertWaterLog(WaterLog(date = todayMidnight, amountMl = 1750))

        val babyId = dao1.insertOrUpdateBabyProfile(
            BabyProfileEntity(
                pregnancyId = pregId,
                name = "آدم",
                gender = "ولد",
                birthDateMillis = babyBirth,
                birthWeightKg = 3.3,
                birthLengthCm = 50.0,
                birthHeadCircumferenceCm = 34.5,
                deliveryMethod = "طبيعي",
                isActive = true,
                createdAt = babyBirth
            )
        ).toInt()
        assertTrue(babyId > 0)

        dao1.insertOrUpdateBabyVaccination(
            BabyVaccinationRecord(
                babyId = babyId,
                vaccineCode = "EG_BIRTH_HEPB",
                isTaken = true,
                takenDateMillis = babyBirth,
                healthUnitName = "مكتب صحة الدقي"
            )
        )
        dao1.insertBabyGrowthLog(
            BabyGrowthLog(
                babyId = babyId,
                dateMillis = now,
                weightKg = 5.6,
                lengthCm = 58.4,
                headCircumferenceCm = 39.1,
                notes = "زيارة الشهرين"
            )
        )
        dao1.insertBabyDailyCareLog(
            BabyDailyCareLog(
                babyId = babyId,
                timestamp = now - 3_600_000L,
                careType = "FEED_BREAST",
                durationMinutes = 18,
                side = "يمين"
            )
        )

        // Simulate closing the app completely
        db1.close()

        // Reopen a brand new database instance from disk
        val db2 = openDiskDatabase()
        val dao2 = db2.womanCompanionDao()

        val savedPreg = dao2.getPregnancy()
        assertNotNull(savedPreg)
        assertEquals("سلمى", savedPreg?.motherName)
        assertTrue(savedPreg?.isDelivered == true)

        val savedPeriods = dao2.getAllPeriodLogsFlow().first()
        assertEquals(1, savedPeriods.size)
        assertEquals("medium", savedPeriods.first().flowIntensity)

        val savedWater = dao2.getWaterLogForDate(todayMidnight)
        assertNotNull(savedWater)
        assertEquals(1750, savedWater?.amountMl)

        val savedBaby = dao2.getActiveBabyProfile()
        assertNotNull(savedBaby)
        assertEquals("آدم", savedBaby?.name)

        val savedVax = dao2.getVaccinationsForBabyFlow(babyId).first()
        assertEquals(1, savedVax.size)
        assertEquals("مكتب صحة الدقي", savedVax.first().healthUnitName)

        val savedGrowth = dao2.getAllBabyGrowthLogsFlow().first()
        assertEquals(1, savedGrowth.size)
        assertEquals(5.6, savedGrowth.first().weightKg ?: 0.0, 0.01)

        val savedDaily = dao2.getAllBabyDailyCareLogsFlow().first()
        assertEquals(1, savedDaily.size)
        assertEquals("FEED_BREAST", savedDaily.first().careType)

        // Verify computed impact from persisted data
        val schedule = BabyCareEngine.computeScheduleForBaby(savedBaby!!.birthDateMillis, savedVax, now)
        assertEquals(VaccineStatus.TAKEN, schedule.first { it.def.code == "EG_BIRTH_HEPB" }.status)
        assertEquals(VaccineStatus.OVERDUE, schedule.first { it.def.code == "EG_BIRTH_BCG" }.status)
        assertEquals(VaccineStatus.DUE_NOW, schedule.first { it.def.code == "EG_2M_PENTA" }.status)

        val latestGrowth = savedGrowth.last()
        val metrics = BabyCareEngine.evaluateBabyGrowth(
            ageMonths = 2,
            gender = savedBaby.gender,
            weightKg = latestGrowth.weightKg,
            lengthCm = latestGrowth.lengthCm,
            headCm = latestGrowth.headCircumferenceCm
        )
        assertEquals(3, metrics.size)
        assertTrue(metrics.all { it.isWithinNormal })

        db2.close()
    }

    @Test
    fun updatingParentEntitiesDoesNotCascadeDeleteChildLogs() = runTest {
        val now = 1_780_000_000_000L
        val db1 = openDiskDatabase()
        val dao1 = db1.womanCompanionDao()

        // 1. Pregnancy parent + fetal growth & maternal weight children
        val pregId = dao1.insertOrUpdatePregnancy(
            PregnancyEntity(
                motherName = "مريم",
                isPregnant = true,
                isOnboardingCompleted = true,
                isActive = true
            )
        ).toInt()
        dao1.insertFetalGrowthLog(
            FetalGrowthLog(pregnancyId = pregId, date = now, pregnancyWeek = 20, weightGrams = 310.0, lengthCm = 25.0)
        )
        dao1.insertMaternalWeightLog(
            MaternalWeightLog(pregnancyId = pregId, date = now, pregnancyWeek = 20, weightKg = 64.5)
        )

        // Update parent pregnancy record (must NOT trigger ON DELETE CASCADE)
        val savedPreg1 = dao1.getPregnancy()!!
        dao1.insertOrUpdatePregnancy(savedPreg1.copy(motherName = "مريم أحمد", isDelivered = true))

        // 2. Medication parent + adherence child
        val medId = dao1.insertMedication(
            MedicationLog(name = "حديد", dosage = "100mg", remainingQuantity = 10, totalQuantity = 10, isActive = true)
        ).toInt()
        dao1.insertMedicationAdherenceLog(
            MedicationAdherenceLog(medicationId = medId, scheduledTime = now, actualTime = now, status = "TAKEN")
        )
        dao1.decrementMedicationQuantity(medId)
        val currentMed = dao1.getAllMedicationsFlow().first().first { it.id == medId }
        dao1.insertMedication(currentMed.copy(notes = "بعد الغداء"))

        // 3. Baby parent + vaccination, growth, daily care children
        val babyId = dao1.insertOrUpdateBabyProfile(
            BabyProfileEntity(
                pregnancyId = pregId,
                name = "ليلى",
                gender = "بنت",
                birthDateMillis = now - (30L * 24 * 60 * 60 * 1000),
                isActive = true,
                createdAt = now
            )
        ).toInt()
        dao1.insertOrUpdateBabyVaccination(
            BabyVaccinationRecord(babyId = babyId, vaccineCode = "EG_BIRTH_BCG", isTaken = true, takenDateMillis = now)
        )
        dao1.insertBabyGrowthLog(BabyGrowthLog(babyId = babyId, dateMillis = now, weightKg = 4.2))
        dao1.insertBabyDailyCareLog(BabyDailyCareLog(babyId = babyId, timestamp = now, careType = "DIAPER_WET"))

        // Update parent baby profile (must NOT trigger ON DELETE CASCADE)
        val savedBaby1 = dao1.getActiveBabyProfile()!!
        dao1.insertOrUpdateBabyProfile(savedBaby1.copy(name = "ليلى محمد", deliveryMethod = "قيصري"))

        db1.close()

        // Reopen from disk and assert every child row survived parent updates
        val db2 = openDiskDatabase()
        val dao2 = db2.womanCompanionDao()

        val updatedPreg = dao2.getPregnancy()
        assertEquals("مريم أحمد", updatedPreg?.motherName)
        assertEquals(1, dao2.getFetalGrowthLogsForPregnancyFlow(pregId).first().size)
        assertEquals(1, dao2.getMaternalWeightLogsForPregnancyFlow(pregId).first().size)

        val updatedMed = dao2.getAllMedicationsFlow().first().first { it.id == medId }
        assertEquals("بعد الغداء", updatedMed.notes)
        assertEquals(9, updatedMed.remainingQuantity)
        assertEquals(1, dao2.getAdherenceLogsForMedicationFlow(medId).first().size)

        val updatedBaby = dao2.getActiveBabyProfile()
        assertEquals("ليلى محمد", updatedBaby?.name)
        assertEquals("قيصري", updatedBaby?.deliveryMethod)
        assertEquals(1, dao2.getVaccinationsForBabyFlow(babyId).first().size)
        assertEquals(1, dao2.getAllBabyGrowthLogsFlow().first().size)
        assertEquals(1, dao2.getAllBabyDailyCareLogsFlow().first().size)

        db2.close()
    }
}
