package com.ricardo.diariotreino.ui.historico

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ricardo.diariotreino.data.Repositorio
import com.ricardo.diariotreino.data.SessionWithSets
import com.ricardo.diariotreino.data.seriesOrdenadas
import com.ricardo.diariotreino.ui.DialogoConfirmar
import com.ricardo.diariotreino.ui.GraficoSemanas
import com.ricardo.diariotreino.ui.SemanaCard
import com.ricardo.diariotreino.ui.TituloSecao
import com.ricardo.diariotreino.ui.TituloTela
import com.ricardo.diariotreino.ui.appViewModel
import com.ricardo.diariotreino.util.Estatisticas
import com.ricardo.diariotreino.util.chaveExercicio
import com.ricardo.diariotreino.util.fmt
import com.ricardo.diariotreino.util.fmtSerie
import com.ricardo.diariotreino.util.fmtVolume
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class HistoricoViewModel(private val repo: Repositorio) : ViewModel() {
    val treinos = repo.treinos.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val meta = repo.metaSemanal.stateIn(viewModelScope, SharingStarted.Eagerly, 5)
    fun excluir(id: Long) {
        viewModelScope.launch { repo.excluirTreino(id) }
    }
}

@Composable
fun HistoricoScreen() {
    val vm = appViewModel { HistoricoViewModel(it) }
    val treinos by vm.treinos.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val semanas = remember(treinos) { Estatisticas.diasPorSemana(treinos, LocalDate.now()) }
    var expandidos by remember { mutableStateOf(setOf<Long>()) }
    var excluir by remember { mutableStateOf<SessionWithSets?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TituloTela("Histórico") }
        item { SemanaCard(treinos, meta) }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    TituloSecao("Últimas 8 semanas")
                    Text(
                        "Dias treinados por semana · tracejado = meta ($meta)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    GraficoSemanas(semanas, meta)
                }
            }
        }
        item { TituloSecao("Treinos", Modifier.padding(top = 8.dp)) }
        if (treinos.isEmpty()) {
            item {
                Text("Nenhum treino salvo ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(treinos, key = { it.session.id }) { t ->
            val id = t.session.id
            CartaoTreino(
                t = t,
                expandido = id in expandidos,
                onAlternar = { expandidos = if (id in expandidos) expandidos - id else expandidos + id },
                onExcluir = { excluir = t },
            )
        }
    }

    excluir?.let { t ->
        DialogoConfirmar(
            titulo = "Excluir treino?",
            texto = "O treino de ${t.session.data.fmt()} (${t.session.nomeDoPlano}) será apagado.",
            textoConfirmar = "Excluir",
            onConfirmar = { vm.excluir(t.session.id) },
            onFechar = { excluir = null },
        )
    }
}

@Composable
private fun CartaoTreino(t: SessionWithSets, expandido: Boolean, onAlternar: () -> Unit, onExcluir: () -> Unit) {
    val series = remember(t) { t.seriesOrdenadas() }
    val grupos = remember(series) { series.groupBy { it.ordemExercicio }.values.toList() }
    val nExercicios = remember(series) { series.map { chaveExercicio(it.nomeExercicio) }.distinct().size }
    val volume = remember(series) { Estatisticas.volume(series) }

    Card(onClick = onAlternar, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${t.session.data.fmt()} · ${t.session.nomeDoPlano}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "$nExercicios ${if (nExercicios == 1) "exercício" else "exercícios"} · ${fmtVolume(volume)} kg de volume",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(if (expandido) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
            }
            if (expandido) {
                Spacer(Modifier.height(8.dp))
                grupos.forEach { g ->
                    Text(g.first().nomeExercicio, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        g.joinToString(" · ") { fmtSerie(it.cargaKg, it.reps) },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                if (t.session.aqueceuPunhos) {
                    Text("✓ Aqueceu e alongou os punhos", style = MaterialTheme.typography.bodyMedium)
                }
                if (t.session.observacao.isNotBlank()) {
                    Text("Obs.: ${t.session.observacao}", style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(
                    onClick = onExcluir,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Delete, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Excluir treino")
                }
            }
        }
    }
}
