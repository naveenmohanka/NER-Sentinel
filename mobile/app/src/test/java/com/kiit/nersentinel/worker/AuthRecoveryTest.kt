package com.kiit.nersentinel.worker

import android.app.Application
import androidx.room.Room
import com.kiit.nersentinel.data.local.AppDatabase
import com.kiit.nersentinel.model.IncidentReport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AuthRecoveryTest {
    @Test fun requeuesOnlyPreviouslyBlockedUnsentReports() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).build()
        try {
            val dao = db.incidentDao()
            suspend fun insert(error: String?, sent: Boolean = false) =
                dao.insertIncident(IncidentReport(deviceId = "fixture", lat = 27.33, lng = 88.61,
                    reportType = "landslide", syncError = error, offlineSynced = sent))
            val unauthorized = insert("HTTP 401")
            val forbidden = insert("HTTP 403")
            val queued = insert(null)
            insert("HTTP 409")
            insert("Photo unavailable")
            insert("HTTP 401", sent = true)
            assertEquals(2, dao.requeueAuthenticationFailures())
            assertEquals(setOf(unauthorized, forbidden, queued), dao.getUnsyncedIncidents().map { it.id }.toSet())
            assertEquals(0, dao.requeueAuthenticationFailures())
        } finally { db.close() }
    }
}
