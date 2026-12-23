package com.ricardo.diariotreino.ui.evolucao

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ricardo.diariotreino.data.Repositorio
import com.ricardo.diariotreino.data.Session
import com.ricardo.diariotreino.data.SessionSet
import com.ricardo.diariotreino.ui.GraficoLinha
import com.ricardo.diariotreino.ui.TituloSecao
import com.ricardo.diariotreino.ui.TituloTela
import com.ricardo.diariotreino.ui.appViewModel
import com.ricardo.diariotreino.util.Estatisticas
import com.ricardo.diariotreino.util.LocalePtBr
import com.ricardo.diariotreino.util.chaveExercicio
import com.ricardo.diariotreino.util.fmt
import com.ricardo.diariotreino.util.fmtCurto
import com.ricardo.diariotreino.util.fmtDelta
import com.ricardo.diariotreino.util.fmtNum
import com.ricardo.diariotreino.util.fmtSerie
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import java.text.Collator

class EvolucaoViewModel(repo: Repositorio) : ViewModel() {
    val treinos = repo.treinos.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
}

private data class OpcaoExercicio(val chave: String, val nome: String)

@Composable
fun EvolucaoScreen() {
    val vm = appViewModel { EvolucaoViewModel(it) }
    val treinos by vm.treinos.collectAsStateWithLifecycle()

    // Exercícios com carga registrada. O nome exibido é o usado mais recentemente.
    val opcoes = remember(treinos) {
        val vistos = LinkedHashMap<String, String>()
        for (t in treinos) for (s in t.series) {
            if (s.cargaKg == null) continue
            val k = chaveExercicio(s.nomeExercicio)
            if (k !in vistos) vistos[k] = s.nomeExercicio.trim()
        }
        vistos.map { (k, n) -> OpcaoExercicio(k, n) }
    }
    var selecionada by rememberSaveable { mutableStateOf<String?>(null) }
    val atual = opcoes.find { it.chave == selecionada } ?: opcoes.firstOrNull()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TituloTela("Evolução") }
        if (atual == null) {
            item {
                Text(
                    "Assim que tu salvar treinos com carga, a evolução de cada exercício aparece aqui.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@LazyColumn
        }
        item { SeletorExercicio(opcoes, atual) { selecionada = it.chave } }

        // Treinos (do mais antigo para o mais recente) com as séries desse exercício.
        val historico: List<Pair<Session, List<SessionSet>>> = treinos.reversed().mapNotNull { t ->
            val s = t.series.filter { chaveExercicio(it.nomeExercicio) == atual.chave }
                .sortedWith(compareBy({ it.ordemExercicio }, { it.numeroSerie }))
            if (s.isEmpty()) null else t.session to s
        }
        val comCarga = historico.mapNotNull { (sessao, s) ->
            s.mapNotNull { it.cargaKg }.maxOrNull()?.let { sessao to it }
        }
        val cargaMax = comCarga.maxOfOrNull { it.second }
        val rm = historico.flatMap { it.second }
            .filter { it.cargaKg != null && it.reps != null && it.reps > 0 }
            .maxOfOrNull { Estatisticas.epley(it.cargaKg!!, it.reps!!) }
        val variacao = if (comCarga.size >= 2) comCarga.last().second - comCarga.first().second else null

        item {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Numero("Carga máx.", cargaMax?.let { "${fmtNum(it)} kg" } ?: "–", null, Modifier.weight(1f))
                Numero("1RM estimado", rm?.let { "${fmtNum(it, 1)} kg" } ?: "–", "Epley", Modifier.weight(1f))
                Numero(
                    "Variação",
                    variacao?.let { "${fmtDelta(it)} kg" } ?: "–",
                    if (variacao != null) "desde ${comCarga.first().first.data.fmtCurto()}" else "precisa de 2 treinos",
                    Modifier.weight(1f),
                )
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    TituloSecao("Maior carga por treino")
                    Spacer(Modifier.height(12.dp))
                    GraficoLinha(comCarga.map { it.first.data to it.second })
                }
            }
        }
        item { TituloSecao("Treinos com ${atual.nome}", Modifier.padding(top = 8.dp)) }
        items(historico.reversed(), key = { it.first.id }) { (sessao, s) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "${sessao.data.fmt()} · ${sessao.nomeDoPlano}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(s.joinToString(" · ") { fmtSerie(it.cargaKg, it.reps) }, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun SeletorExercicio(opcoes: List<OpcaoExercicio>, atual: OpcaoExercicio, onEscolher: (OpcaoExercicio) -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    val ordenadas = remember(opcoes) {
        val c = Collator.getInstance(LocalePtBr)
        opcoes.sortedWith { a, b -> c.compare(a.nome, b.nome) }
    }
    Box {
        OutlinedCard(onClick = { aberto = true }, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Exercício", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(atual.nome, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Icon(Icons.Filled.ArrowDropDown, "Escolher exercício")
            }
        }
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            ordenadas.forEach { o ->
                DropdownMenuItem(
                    text = { Text(o.nome, style = MaterialTheme.typography.bodyLarge) },
                    onClick = {
                        onEscolher(o)
                        aberto = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun Numero(rotulo: String, valor: String, detalhe: String?, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxHeight()) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(rotulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Text(
                valor,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            if (detalhe != null) {
                Text(detalhe, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}
