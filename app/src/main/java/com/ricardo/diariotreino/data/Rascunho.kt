package com.ricardo.diariotreino.data

import kotlinx.serialization.Serializable
import kotlin.random.Random

/** Treino em andamento, salvo no DataStore para sobreviver ao fechamento do app. */
@Serializable
data class TreinoRascunho(
    val planId: Long,
    val nomeDoPlano: String,
    val dataEpochDay: Long,
    val aqueceuPunhos: Boolean = false,
    val observacao: String = "",
    val exercicios: List<ExercicioRascunho>,
    val iniciadoEm: Long,
)

@Serializable
data class ExercicioRascunho(
    val uid: Long,
    val nome: String,
    val meta: String,
    val series: List<SerieRascunho>,
)

@Serializable
data class SerieRascunho(
    val uid: Long,
    val kg: String = "",
    val reps: String = "",
)

fun novoUid(): Long = Random.nextLong()

@Serializable
data class Backup(
    val versao: Int = 1,
    val exportadoEm: Long,
    val metaSemanal: Int,
    val fichas: List<Plan>,
    val exerciciosDasFichas: List<PlanExercise>,
    val treinos: List<Session>,
    val series: List<SessionSet>,
    val medicoes: List<Measurement>,
)
