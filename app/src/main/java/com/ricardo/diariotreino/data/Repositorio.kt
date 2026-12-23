package com.ricardo.diariotreino.data

import androidx.room.withTransaction
import com.ricardo.diariotreino.util.CatalogoExercicios
import com.ricardo.diariotreino.util.chaveExercicio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

class Repositorio(
    private val db: AppDatabase,
    private val config: Configuracoes,
) {
    private val planDao = db.planDao()
    private val sessionDao = db.sessionDao()
    private val measurementDao = db.measurementDao()

    val planos: Flow<List<PlanWithExercises>> = planDao.observar()
    val treinos: Flow<List<SessionWithSets>> = sessionDao.observar()
    val medicoes: Flow<List<Measurement>> = measurementDao.observar()
    val metaSemanal: Flow<Int> = config.metaSemanal

    /** Nomes para sugerir ao digitar um exercício: histórico, fichas e catálogo comum. */
    val nomesExercicios: Flow<List<String>> = combine(planos, treinos) { p, t ->
        val mapa = LinkedHashMap<String, String>()
        t.forEach { s -> s.series.forEach { mapa.putIfAbsent(chaveExercicio(it.nomeExercicio), it.nomeExercicio.trim()) } }
        p.forEach { f -> f.exercicios.forEach { e -> if (e.nome.isNotBlank()) mapa.putIfAbsent(chaveExercicio(e.nome), e.nome.trim()) } }
        CatalogoExercicios.nomes.forEach { mapa.putIfAbsent(chaveExercicio(it), it) }
        mapa.values.toList()
    }

    suspend fun definirMeta(v: Int) = config.definirMeta(v)

    // ---------- Fichas ----------

    suspend fun novaFicha(): Long {
        val existentes = planDao.todos()
        val nomes = existentes.map { it.nome.trim().lowercase() }.toSet()
        var i = existentes.size
        var nome: String
        do {
            nome = "Treino " + letra(i)
            i++
        } while (nome.lowercase() in nomes)
        return planDao.inserir(Plan(nome = nome, ordem = planDao.maiorOrdem() + 1))
    }

    private fun letra(i: Int): String = if (i < 26) ('A' + i).toString() else (i + 1).toString()

    suspend fun renomearFicha(id: Long, nome: String) = planDao.renomear(id, nome)
    suspend fun excluirFicha(id: Long) = planDao.excluir(id)

    suspend fun adicionarExercicio(planId: Long): Long {
        val ordem = (planDao.exerciciosDe(planId).maxOfOrNull { it.ordem } ?: -1) + 1
        return planDao.inserirExercicio(PlanExercise(planId = planId, nome = "", meta = "", ordem = ordem))
    }

    suspend fun definirNomeExercicio(id: Long, nome: String) = planDao.definirNomeExercicio(id, nome)
    suspend fun definirMetaExercicio(id: Long, meta: String) = planDao.definirMetaExercicio(id, meta)
    suspend fun excluirExercicio(id: Long) = planDao.excluirExercicio(id)

    suspend fun moverExercicio(planId: Long, exercicioId: Long, delta: Int) {
        db.withTransaction {
            val lista = planDao.exerciciosDe(planId).toMutableList()
            val i = lista.indexOfFirst { it.id == exercicioId }
            val j = i + delta
            if (i < 0 || j !in lista.indices) return@withTransaction
            val tmp = lista[i]
            lista[i] = lista[j]
            lista[j] = tmp
            lista.forEachIndexed { idx, e -> planDao.definirOrdemExercicio(e.id, idx) }
        }
    }

    suspend fun criarModeloABC() {
        val modelo = listOf(
            "Treino A" to listOf(
                "Supino reto" to "4x8-10",
                "Supino inclinado com halteres" to "3x10",
                "Desenvolvimento com halteres" to "3x10",
                "Elevação lateral" to "3x12-15",
                "Tríceps na polia" to "3x12",
            ),
            "Treino B" to listOf(
                "Puxada frente" to "4x8-10",
                "Remada curvada" to "3x10",
                "Remada baixa" to "3x10-12",
                "Rosca martelo" to "3x10",
                "Face pull" to "3x15",
            ),
            "Treino C" to listOf(
                "Agachamento livre" to "4x6-8",
                "Leg press" to "3x10-12",
                "Cadeira extensora" to "3x12",
                "Mesa flexora" to "3x12",
                "Panturrilha em pé" to "4x12-15",
            ),
        )
        db.withTransaction {
            var ordem = planDao.maiorOrdem() + 1
            for ((nome, exercicios) in modelo) {
                val id = planDao.inserir(Plan(nome = nome, ordem = ordem++))
                planDao.inserirExercicios(
                    exercicios.mapIndexed { i, (n, m) -> PlanExercise(planId = id, nome = n, meta = m, ordem = i) }
                )
            }
        }
    }

    // ---------- Treinos ----------

    suspend fun salvarTreino(session: Session, series: List<SessionSet>) {
        db.withTransaction {
            val id = sessionDao.inserir(session)
            sessionDao.inserirSeries(series.map { it.copy(sessionId = id) })
        }
    }

    suspend fun excluirTreino(id: Long) = sessionDao.excluir(id)

    suspend fun lerRascunho(): TreinoRascunho? = config.lerRascunho()
    suspend fun salvarRascunho(r: TreinoRascunho?) = config.salvarRascunho(r)

    // ---------- Medidas ----------

    suspend fun salvarMedicao(m: Measurement) {
        measurementDao.inserir(m)
    }

    suspend fun excluirMedicao(id: Long) = measurementDao.excluir(id)

    // ---------- Backup ----------

    private val jsonBackup = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    suspend fun exportarJson(): String {
        val backup = Backup(
            exportadoEm = System.currentTimeMillis(),
            metaSemanal = config.metaSemanal.first(),
            fichas = planDao.todos(),
            exerciciosDasFichas = planDao.todosExercicios(),
            treinos = sessionDao.todas(),
            series = sessionDao.todasSeries(),
            medicoes = measurementDao.todas(),
        )
        return jsonBackup.encodeToString(Backup.serializer(), backup)
    }

    /** Mescla os dados do backup por id. Retorna um resumo para mostrar ao usuário. */
    suspend fun importarJson(texto: String): String {
        val b = jsonBackup.decodeFromString(Backup.serializer(), texto)
        db.withTransaction {
            planDao.upsertPlanos(b.fichas)
            val planosExistentes = planDao.todos().map { it.id }.toSet()
            planDao.upsertExercicios(b.exerciciosDasFichas.filter { it.planId in planosExistentes })

            sessionDao.upsert(b.treinos)
            val treinosExistentes = sessionDao.todas().map { it.id }.toSet()
            sessionDao.upsertSeries(b.series.filter { it.sessionId in treinosExistentes })

            measurementDao.upsert(b.medicoes)
        }
        config.definirMeta(b.metaSemanal)
        return "Backup importado: ${b.fichas.size} fichas, ${b.treinos.size} treinos, ${b.medicoes.size} medições."
    }
}
