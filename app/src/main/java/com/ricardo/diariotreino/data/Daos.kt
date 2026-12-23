package com.ricardo.diariotreino.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {
    @Transaction
    @Query("SELECT * FROM plans ORDER BY ordem, id")
    fun observar(): Flow<List<PlanWithExercises>>

    @Query("SELECT * FROM plans ORDER BY ordem, id")
    suspend fun todos(): List<Plan>

    @Query("SELECT * FROM plan_exercises")
    suspend fun todosExercicios(): List<PlanExercise>

    @Query("SELECT * FROM plan_exercises WHERE planId = :planId ORDER BY ordem, id")
    suspend fun exerciciosDe(planId: Long): List<PlanExercise>

    @Query("SELECT COALESCE(MAX(ordem), -1) FROM plans")
    suspend fun maiorOrdem(): Int

    @Insert
    suspend fun inserir(plan: Plan): Long

    @Insert
    suspend fun inserirExercicios(e: List<PlanExercise>)

    @Insert
    suspend fun inserirExercicio(e: PlanExercise): Long

    @Query("UPDATE plans SET nome = :nome WHERE id = :id")
    suspend fun renomear(id: Long, nome: String)

    @Query("DELETE FROM plans WHERE id = :id")
    suspend fun excluir(id: Long)

    @Query("UPDATE plan_exercises SET nome = :nome WHERE id = :id")
    suspend fun definirNomeExercicio(id: Long, nome: String)

    @Query("UPDATE plan_exercises SET meta = :meta WHERE id = :id")
    suspend fun definirMetaExercicio(id: Long, meta: String)

    @Query("UPDATE plan_exercises SET ordem = :ordem WHERE id = :id")
    suspend fun definirOrdemExercicio(id: Long, ordem: Int)

    @Query("DELETE FROM plan_exercises WHERE id = :id")
    suspend fun excluirExercicio(id: Long)

    @Upsert
    suspend fun upsertPlanos(p: List<Plan>)

    @Upsert
    suspend fun upsertExercicios(e: List<PlanExercise>)
}

@Dao
interface SessionDao {
    @Transaction
    @Query("SELECT * FROM sessions ORDER BY data DESC, criadoEm DESC, id DESC")
    fun observar(): Flow<List<SessionWithSets>>

    @Query("SELECT * FROM sessions")
    suspend fun todas(): List<Session>

    @Query("SELECT * FROM session_sets")
    suspend fun todasSeries(): List<SessionSet>

    @Insert
    suspend fun inserir(s: Session): Long

    @Insert
    suspend fun inserirSeries(s: List<SessionSet>)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun excluir(id: Long)

    @Upsert
    suspend fun upsert(s: List<Session>)

    @Upsert
    suspend fun upsertSeries(s: List<SessionSet>)
}

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurements ORDER BY data DESC, id DESC")
    fun observar(): Flow<List<Measurement>>

    @Query("SELECT * FROM measurements")
    suspend fun todas(): List<Measurement>

    @Insert
    suspend fun inserir(m: Measurement): Long

    @Query("DELETE FROM measurements WHERE id = :id")
    suspend fun excluir(id: Long)

    @Upsert
    suspend fun upsert(m: List<Measurement>)
}
