package com.ricardo.diariotreino.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import androidx.room.TypeConverter
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate

/** Ficha de treino (ex.: "Treino A"). */
@Serializable
@Entity(tableName = "plans")
data class Plan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    val ordem: Int,
)

@Serializable
@Entity(
    tableName = "plan_exercises",
    foreignKeys = [
        ForeignKey(
            entity = Plan::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("planId")],
)
data class PlanExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val nome: String,
    val meta: String,
    val ordem: Int,
)

/** Treino realizado. */
@Serializable
@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @Serializable(with = LocalDateSerializer::class) val data: LocalDate,
    val planId: Long,
    val nomeDoPlano: String,
    val aqueceuPunhos: Boolean,
    val observacao: String,
    val criadoEm: Long,
)

@Serializable
@Entity(
    tableName = "session_sets",
    foreignKeys = [
        ForeignKey(
            entity = Session::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class SessionSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val nomeExercicio: String,
    val ordemExercicio: Int,
    val numeroSerie: Int,
    val cargaKg: Double?,
    val reps: Int?,
)

@Serializable
@Entity(tableName = "measurements")
data class Measurement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @Serializable(with = LocalDateSerializer::class) val data: LocalDate,
    val peso: Double? = null,
    val gorduraPct: Double? = null,
    val braco: Double? = null,
    val peito: Double? = null,
    val ombros: Double? = null,
    val cintura: Double? = null,
    val abdomen: Double? = null,
    val quadril: Double? = null,
    val coxa: Double? = null,
    val panturrilha: Double? = null,
)

data class PlanWithExercises(
    @Embedded val plan: Plan,
    @Relation(parentColumn = "id", entityColumn = "planId")
    val exercicios: List<PlanExercise>,
)

fun PlanWithExercises.exerciciosOrdenados(): List<PlanExercise> =
    exercicios.sortedWith(compareBy({ it.ordem }, { it.id }))

data class SessionWithSets(
    @Embedded val session: Session,
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    val series: List<SessionSet>,
)

fun SessionWithSets.seriesOrdenadas(): List<SessionSet> =
    series.sortedWith(compareBy({ it.ordemExercicio }, { it.numeroSerie }, { it.id }))

class Converters {
    @TypeConverter
    fun deData(d: LocalDate): Long = d.toEpochDay()

    @TypeConverter
    fun paraData(v: Long): LocalDate = LocalDate.ofEpochDay(v)
}

object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: LocalDate) =
        encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}
