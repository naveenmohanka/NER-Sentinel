package com.kiit.nersentinel.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.kiit.nersentinel.model.IncidentReport
import kotlinx.coroutines.flow.Flow

@Dao
interface IncidentDao {
    @Insert
    suspend fun insertIncident(report: IncidentReport): Long

    @Query("SELECT * FROM incident_reports ORDER BY timestamp DESC")
    fun getAllIncidents(): Flow<List<IncidentReport>>

    @Query("SELECT * FROM incident_reports WHERE offlineSynced = 0 AND syncError IS NULL ORDER BY timestamp ASC")
    suspend fun getUnsyncedIncidents(): List<IncidentReport>

    @Query("UPDATE incident_reports SET offlineSynced = 1, syncError = NULL WHERE id = :incidentId")
    suspend fun markAsSynced(incidentId: Long)

    @Query("UPDATE incident_reports SET syncError = :error WHERE id = :incidentId")
    suspend fun markFailed(incidentId: Long, error: String)

    // Only authentication failures are retried after an explicit new session.
    @Query("UPDATE incident_reports SET syncError = NULL WHERE offlineSynced = 0 AND syncError IN ('HTTP 401', 'HTTP 403')")
    suspend fun resumeAuthFailures(): Int

    @Query("UPDATE incident_reports SET syncError = NULL WHERE id = :incidentId")
    suspend fun retry(incidentId: Long)
}
