package com.northfield.paceband.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PaceBandDao {
    @Query("SELECT * FROM race_plans ORDER BY updatedAtMillis DESC")
    fun observeRacePlans(): Flow<List<RacePlanEntity>>

    @Query("SELECT * FROM race_plans ORDER BY updatedAtMillis DESC")
    suspend fun getAllRacePlans(): List<RacePlanEntity>

    @Query("SELECT * FROM race_plans WHERE id = :planId LIMIT 1")
    suspend fun getRacePlanById(planId: String): RacePlanEntity?

    @Query("SELECT COUNT(*) FROM race_plans")
    suspend fun getRacePlanCount(): Int

    @Query("SELECT * FROM split_checkpoints WHERE planId = :planId ORDER BY indexOrder ASC")
    fun observeCheckpoints(planId: String): Flow<List<SplitCheckpointEntity>>

    @Query("SELECT * FROM fuel_items WHERE planId = :planId ORDER BY triggerMinute ASC")
    fun observeFuelItems(planId: String): Flow<List<FuelItemEntity>>

    @Query("SELECT * FROM vdot_benchmarks ORDER BY recordedAtMillis ASC")
    fun observeBenchmarks(): Flow<List<VdotBenchmarkEntity>>

    @Query("SELECT * FROM vdot_benchmarks ORDER BY recordedAtMillis ASC")
    suspend fun getAllBenchmarks(): List<VdotBenchmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRacePlan(plan: RacePlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCheckpoints(checkpoints: List<SplitCheckpointEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFuelItems(items: List<FuelItemEntity>)

    @Query("DELETE FROM split_checkpoints WHERE planId = :planId")
    suspend fun deleteCheckpointsForPlan(planId: String)

    @Query("DELETE FROM fuel_items WHERE planId = :planId")
    suspend fun deleteFuelItemsForPlan(planId: String)

    @Query("DELETE FROM race_plans WHERE id = :planId")
    suspend fun deleteRacePlan(planId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBenchmark(benchmark: VdotBenchmarkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBenchmarks(benchmarks: List<VdotBenchmarkEntity>)

    @Query("DELETE FROM vdot_benchmarks WHERE id = :id")
    suspend fun deleteBenchmark(id: String)

    @Transaction
    suspend fun savePlanWithDetails(
        plan: RacePlanEntity,
        checkpoints: List<SplitCheckpointEntity>,
        fuelItems: List<FuelItemEntity>,
    ) {
        upsertRacePlan(plan)
        deleteCheckpointsForPlan(plan.id)
        deleteFuelItemsForPlan(plan.id)
        insertCheckpoints(checkpoints)
        insertFuelItems(fuelItems)
    }
}
