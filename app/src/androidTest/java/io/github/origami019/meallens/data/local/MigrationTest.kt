package io.github.origami019.meallens.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.testing.MigrationTestHelper
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        MealLensDatabase::class.java,
    )

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dbName = "migration-test.db"

    @Before
    fun setUp() {
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    @Test
    fun migrate1To2_preservesData_andCreatesNewTables() = runBlocking {
        helper.createDatabase(dbName, 1).apply {
            execSQL("INSERT INTO app_meta (`key`, `value`) VALUES ('schema_version', '1')")
            close()
        }

        val db = Room.databaseBuilder(
            context,
            MealLensDatabase::class.java,
            dbName,
        ).build()

        try {
            assertEquals("1", db.appMetaDao().get("schema_version"))

            db.weightLogDao().upsert(
                WeightLogEntity(
                    date = "2026-10-28",
                    weightKg = 69.8,
                    createdAt = 1L,
                ),
            )
            assertEquals(69.8, db.weightLogDao().latest()!!.weightKg, 0.001)
        } finally {
            db.close()
        }
    }
}
