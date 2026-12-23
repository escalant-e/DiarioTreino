package com.ricardo.diariotreino.ui.medidas

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ricardo.diariotreino.data.Measurement
import com.ricardo.diariotreino.data.Repositorio
import com.ricardo.diariotreino.ui.CampoData
import com.ricardo.diariotreino.ui.DialogoConfirmar
import com.ricardo.diariotreino.ui.GraficoLinha
import com.ricardo.diariotreino.ui.LocalAvisar
import com.ricardo.diariotreino.ui.TituloSecao
import com.ricardo.diariotreino.ui.TituloTela
import com.ricardo.diariotreino.ui.appViewModel
import com.ricardo.diariotreino.util.Medida
import com.ricardo.diariotreino.util.filtrarDecimal
import com.ricardo.diariotreino.util.fmt
import com.ricardo.diariotreino.util.fmtCurto
import com.ricardo.diariotreino.util.fmtDelta
import com.ricardo.diariotreino.util.fmtNum
import com.ricardo.diariotreino.util.parseNum
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class MedidasViewModel(private val repo: Repositorio) : ViewModel() {
    val medicoes = repo.medicoes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    fun salvar(m: Measurement) {
        viewModelScope.launch { repo.salvarMedicao(m) }
    }

    fun excluir(id: Long) {
        viewModelScope.launch { repo.excluirMedicao(id) }
    }
}

@Composable
fun MedidasScreen() {
    val vm = appViewModel { MedidasViewModel(it) }
    val medicoes by vm.medicoes.collectAsStateWithLifecycle()
    val avisar = LocalAvisar.current
    var formAberto by rememberSaveable { mutableStateOf(false) }
    var medidaGrafico by rememberSaveable { mutableStateOf(Medida.PESO) }
    var excluir by remember { mutableStateOf<Measurement?>(null) }

    val registradas = remember(medicoes) { Medida.entries.filter { m -> medicoes.any { m.valor(it) != null } } }
    val medidaAtual = if (medidaGrafico in registradas) medidaGrafico else registradas.firstOrNull()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TituloTela("Medidas") }
        item {
            if (formAberto) {
                FormularioMedicao(
                    onSalvar = {
                        vm.salvar(it)
                        formAberto = false
                        avisar("Medição salva!")
                    },
                    onCancelar = { formAberto = false },
                )
            } else {
                Button(onClick = { formAberto = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Nova medição", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        if (medicoes.isEmpty()) {
            item { Text("Nenhuma medição registrada ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            return@LazyColumn
        }

        item { TituloSecao("Última medição", Modifier.padding(top = 8.dp)) }
        registradas.chunked(2).forEach { par ->
            item(key = "card-" + par.joinToString { it.name }) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    par.forEach { m -> CartaoMedida(m, medicoes, Modifier.weight(1f)) }
                    if (par.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        if (medidaAtual != null) {
            item { TituloSecao("Evolução", Modifier.padding(top = 8.dp)) }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    registradas.forEach { m ->
                        FilterChip(
                            selected = m == medidaAtual,
                            onClick = { medidaGrafico = m },
                            label = { Text(m.rotulo) },
                        )
                    }
                }
            }
            item {
                val pontos = medicoes.reversed().mapNotNull { m -> medidaAtual.valor(m)?.let { m.data to it } }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        TituloSecao("${medidaAtual.rotulo} (${medidaAtual.unidade})")
                        Spacer(Modifier.height(12.dp))
                        GraficoLinha(pontos)
                    }
                }
            }
        }

        item { TituloSecao("Histórico", Modifier.padding(top = 8.dp)) }
        items(medicoes, key = { it.id }) { m ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.data.fmt(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            Medida.entries.mapNotNull { md -> md.valor(m)?.let { "${md.rotulo} ${fmtNum(it, 1)} ${md.unidade}" } }
                                .joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    IconButton(onClick = { excluir = m }) {
                        Icon(Icons.Filled.Delete, "Excluir medição", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    excluir?.let { m ->
        DialogoConfirmar(
            titulo = "Excluir medição?",
            texto = "A medição de ${m.data.fmt()} será apagada.",
            textoConfirmar = "Excluir",
            onConfirmar = { vm.excluir(m.id) },
            onFechar = { excluir = null },
        )
    }
}

@Composable
private fun CartaoMedida(m: Medida, medicoesDesc: List<Measurement>, modifier: Modifier = Modifier) {
    val comValor = medicoesDesc.filter { m.valor(it) != null }
    val ultima = comValor.first()
    val primeira = comValor.last()
    val valor = m.valor(ultima)!!
    Card(modifier) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(m.rotulo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${fmtNum(valor, 1)} ${m.unidade}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                if (comValor.size > 1) "${fmtDelta(valor - m.valor(primeira)!!, 1)} desde ${primeira.data.fmtCurto()}"
                else "primeiro registro",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun FormularioMedicao(onSalvar: (Measurement) -> Unit, onCancelar: () -> Unit) {
    val avisar = LocalAvisar.current
    var data by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    val valores = remember { mutableStateMapOf<Medida, String>() }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TituloSecao("Nova medição")
            Text(
                "Preenche só o que mediu hoje.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CampoData(LocalDate.ofEpochDay(data), { data = it.toEpochDay() })
            Medida.entries.chunked(2).forEach { par ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    par.forEach { m ->
                        OutlinedTextField(
                            value = valores[m] ?: "",
                            onValueChange = { valores[m] = filtrarDecimal(it) },
                            label = { Text(m.rotulo) },
                            suffix = { Text(m.unidade) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCancelar, modifier = Modifier.weight(1f).height(52.dp)) { Text("Cancelar") }
                Button(
                    onClick = {
                        val v = Medida.entries.associateWith { parseNum(valores[it] ?: "") }
                        if (v.values.all { it == null }) {
                            avisar("Preenche pelo menos uma medida.")
                        } else {
                            onSalvar(
                                Measurement(
                                    data = LocalDate.ofEpochDay(data),
                                    peso = v[Medida.PESO],
                                    gorduraPct = v[Medida.GORDURA],
                                    braco = v[Medida.BRACO],
                                    peito = v[Medida.PEITO],
                                    ombros = v[Medida.OMBROS],
                                    cintura = v[Medida.CINTURA],
                                    abdomen = v[Medida.ABDOMEN],
                                    quadril = v[Medida.QUADRIL],
                                    coxa = v[Medida.COXA],
                                    panturrilha = v[Medida.PANTURRILHA],
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text("Salvar") }
            }
        }
    }
}
