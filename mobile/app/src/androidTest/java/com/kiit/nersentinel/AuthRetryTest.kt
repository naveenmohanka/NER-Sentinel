package com.kiit.nersentinel

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kiit.nersentinel.data.local.AppDatabase
import com.kiit.nersentinel.model.IncidentReport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AuthRetryTest {
    @Test
    fun newSessionOnlyResumesAuthenticationFailures() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.incidentDao()
            fun report(error: String?, sent: Boolean = false) = IncidentReport(
                deviceId = "test", lat = 27.33, lng = 88.61, reportType = "road_blockage",
                syncError = error, offlineSynced = sent
            )
            dao.insertIncident(report("HTTP 401"))
            dao.insertIncident(report("HTTP 403"))
            dao.insertIncident(report("HTTP 400"))
            dao.insertIncident(report("Photo unavailable"))
            dao.insertIncident(report(null))
            dao.insertIncident(report("HTTP 401", sent = true))
            assertEquals(2, dao.resumeAuthFailures())
            assertEquals(0, dao.resumeAuthFailures())
            assertEquals(3, dao.getUnsyncedIncidents().size)
        } finally {
            db.close()
        }
    }
}
