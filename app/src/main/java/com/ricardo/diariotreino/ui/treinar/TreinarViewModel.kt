package com.ricardo.diariotreino.ui.treinar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardo.diariotreino.data.ExercicioRascunho
import com.ricardo.diariotreino.data.PlanWithExercises
import com.ricardo.diariotreino.data.Repositorio
import com.ricardo.diariotreino.data.SerieRascunho
import com.ricardo.diariotreino.data.Session
import com.ricardo.diariotreino.data.SessionSet
import com.ricardo.diariotreino.data.SessionWithSets
import com.ricardo.diariotreino.data.TreinoRascunho
import com.ricardo.diariotreino.data.exerciciosOrdenados
import com.ricardo.diariotreino.data.novoUid
import com.ricardo.diariotreino.util.Estatisticas
import com.ricardo.diariotreino.util.UltimaVez
import com.ricardo.diariotreino.util.chaveExercicio
import com.ricardo.diariotreino.util.fmtNum
import com.ricardo.diariotreino.util.parseInteiro
import com.ricardo.diariotreino.util.parseNum
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

class TreinarViewModel(private val repo: Repositorio) : ViewModel() {

    val planos: StateFlow<List<PlanWithExercises>?> =
        repo.planos.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val treinos: StateFlow<List<SessionWithSets>> =
        repo.treinos.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val meta: StateFlow<Int> = repo.metaSemanal.stateIn(viewModelScope, SharingStarted.Eagerly, 5)
    val ultimas: StateFlow<Map<String, UltimaVez>> =
        repo.treinos.map { Estatisticas.ultimasPorExercicio(it) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val sugestoes: StateFlow<List<String>> =
        repo.nomesExercicios.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _rascunho = MutableStateFlow<TreinoRascunho?>(null)
    val rascunho: StateFlow<TreinoRascunho?> = _rascunho.asStateFlow()

    private val _carregado = MutableStateFlow(false)
    val carregado: StateFlow<Boolean> = _carregado.asStateFlow()

    private var salvando = false

    init {
        viewModelScope.launch {
            _rascunho.value = repo.lerRascunho()
            _carregado.value = true
            _rascunho.drop(1).collectLatest {
                delay(300)
                repo.salvarRascunho(it)
            }
        }
    }

    fun usarModelo() {
        viewModelScope.launch { repo.criarModeloABC() }
    }

    fun iniciar(p: PlanWithExercises) {
        val ult = ultimas.value
        val exercicios = p.exerciciosOrdenados().filter { it.nome.isNotBlank() }.map { e ->
            val u = ult[chaveExercicio(e.nome)]
            ExercicioRascunho(
                uid = novoUid(),
                nome = e.nome.trim(),
                meta = e.meta.trim(),
                series = List(Estatisticas.seriesIniciais(e.meta, u)) { SerieRascunho(novoUid()) },
            )
        }
        _rascunho.value = TreinoRascunho(
            planId = p.plan.id,
            nomeDoPlano = p.plan.nome,
            dataEpochDay = LocalDate.now().toEpochDay(),
            exercicios = exercicios,
            iniciadoEm = System.currentTimeMillis(),
        )
    }

    private fun editar(f: (TreinoRascunho) -> TreinoRascunho) = _rascunho.update { it?.let(f) }

    private fun editarExercicio(uid: Long, f: (ExercicioRascunho) -> ExercicioRascunho) = editar { r ->
        r.copy(exercicios = r.exercicios.map { if (it.uid == uid) f(it) else it })
    }

    private fun editarSerie(ex: Long, serie: Long, f: (SerieRascunho) -> SerieRascunho) = editarExercicio(ex) { e ->
        e.copy(series = e.series.map { if (it.uid == serie) f(it) else it })
    }

    fun definirData(d: LocalDate) = editar { it.copy(dataEpochDay = d.toEpochDay()) }
    fun definirAqueceu(v: Boolean) = editar { it.copy(aqueceuPunhos = v) }
    fun definirObservacao(v: String) = editar { it.copy(observacao = v) }
    fun definirKg(ex: Long, serie: Long, v: String) = editarSerie(ex, serie) { it.copy(kg = v) }
    fun definirReps(ex: Long, serie: Long, v: String) = editarSerie(ex, serie) { it.copy(reps = v) }

    fun removerSerie(ex: Long, serie: Long) = editarExercicio(ex) { e ->
        e.copy(series = e.series.filterNot { it.uid == serie })
    }

    fun adicionarSerie(ex: Long) = editarExercicio(ex) { e ->
        val anterior = e.series.lastOrNull()
        e.copy(series = e.series + SerieRascunho(novoUid(), anterior?.kg ?: "", anterior?.reps ?: ""))
    }

    /** Preenche os campos vazios com os valores do último treino desse exercício. */
    fun repetirUltima(ex: Long) {
        val e = _rascunho.value?.exercicios?.find { it.uid == ex } ?: return
        val u = ultimas.value[chaveExercicio(e.nome)] ?: return
        editarExercicio(ex) { atual ->
            val series = atual.series.toMutableList()
            while (series.size < u.series.size) series += SerieRascunho(novoUid())
            atual.copy(series = series.mapIndexed { i, s ->
                val us = u.series.getOrNull(i) ?: return@mapIndexed s
                s.copy(
                    kg = s.kg.ifBlank { us.cargaKg?.let { fmtNum(it) } ?: "" },
                    reps = s.reps.ifBlank { us.reps?.toString() ?: "" },
                )
            })
        }
    }

    fun adicionarAvulso(nome: String) {
        if (nome.isBlank()) return
        val u = ultimas.value[chaveExercicio(nome)]
        editar { r ->
            r.copy(
                exercicios = r.exercicios + ExercicioRascunho(
                    uid = novoUid(),
                    nome = nome.trim(),
                    meta = "",
                    series = List(Estatisticas.seriesIniciais("", u)) { SerieRascunho(novoUid()) },
                )
            )
        }
    }

    fun removerExercicio(ex: Long) = editar { r -> r.copy(exercicios = r.exercicios.filterNot { it.uid == ex }) }

    /** Salva só as séries com kg ou reps preenchidos. Chama [aoTerminar] com a mensagem para o usuário. */
    fun finalizar(aoTerminar: (String) -> Unit) {
        val r = _rascunho.value ?: return
        if (salvando) return
        val series = mutableListOf<SessionSet>()
        var ordem = 0
        for (e in r.exercicios) {
            val validas = e.series.mapNotNull { s ->
                val kg = parseNum(s.kg)
                val reps = parseInteiro(s.reps)
                if (kg == null && reps == null) null else kg to reps
            }
            if (validas.isEmpty()) continue
            validas.forEachIndexed { i, (kg, reps) ->
                series += SessionSet(
                    sessionId = 0,
                    nomeExercicio = e.nome,
                    ordemExercicio = ordem,
                    numeroSerie = i + 1,
                    cargaKg = kg,
                    reps = reps,
                )
            }
            ordem++
        }
        if (series.isEmpty()) {
            aoTerminar("Preencha pelo menos uma série antes de salvar.")
            return
        }
        salvando = true
        viewModelScope.launch {
            try {
                repo.salvarTreino(
                    Session(
                        data = LocalDate.ofEpochDay(r.dataEpochDay),
                        planId = r.planId,
                        nomeDoPlano = r.nomeDoPlano,
                        aqueceuPunhos = r.aqueceuPunhos,
                        observacao = r.observacao.trim(),
                        criadoEm = System.currentTimeMillis(),
                    ),
                    series,
                )
                _rascunho.value = null
                repo.salvarRascunho(null)
                aoTerminar("Treino salvo!")
            } finally {
                salvando = false
            }
        }
    }

    fun descartar() {
        _rascunho.value = null
        viewModelScope.launch { repo.salvarRascunho(null) }
    }
}
