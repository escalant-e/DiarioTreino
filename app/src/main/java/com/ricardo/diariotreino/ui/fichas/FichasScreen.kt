package com.ricardo.diariotreino.ui.fichas

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ricardo.diariotreino.data.PlanExercise
import com.ricardo.diariotreino.data.PlanWithExercises
import com.ricardo.diariotreino.data.Repositorio
import com.ricardo.diariotreino.data.exerciciosOrdenados
import com.ricardo.diariotreino.ui.CampoAutoSalvo
import com.ricardo.diariotreino.ui.DialogoConfirmar
import com.ricardo.diariotreino.ui.LocalAvisar
import com.ricardo.diariotreino.ui.TituloSecao
import com.ricardo.diariotreino.ui.TituloTela
import com.ricardo.diariotreino.ui.appViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class FichasViewModel(private val repo: Repositorio) : ViewModel() {
    val planos: StateFlow<List<PlanWithExercises>?> = repo.planos.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val meta: StateFlow<Int> = repo.metaSemanal.stateIn(viewModelScope, SharingStarted.Eagerly, 5)
    val sugestoes: StateFlow<List<String>> = repo.nomesExercicios.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun rodar(bloco: suspend () -> Unit) {
        viewModelScope.launch { bloco() }
    }

    fun novaFicha(aoCriar: (Long) -> Unit) = viewModelScope.launch { aoCriar(repo.novaFicha()) }
    fun renomear(id: Long, nome: String) {
        if (nome.isNotBlank()) rodar { repo.renomearFicha(id, nome.trim()) }
    }

    fun excluirFicha(id: Long) = rodar { repo.excluirFicha(id) }
    fun adicionarExercicio(planId: Long) = rodar { repo.adicionarExercicio(planId) }
    fun nomeExercicio(id: Long, nome: String) = rodar { repo.definirNomeExercicio(id, nome.trim()) }
    fun metaExercicio(id: Long, meta: String) = rodar { repo.definirMetaExercicio(id, meta.trim()) }
    fun excluirExercicio(id: Long) = rodar { repo.excluirExercicio(id) }
    fun mover(planId: Long, exId: Long, delta: Int) = rodar { repo.moverExercicio(planId, exId, delta) }
    fun definirMeta(v: Int) = rodar { repo.definirMeta(v) }

    fun exportar(uri: Uri, resolver: ContentResolver, aoTerminar: (String) -> Unit) = viewModelScope.launch {
        val msg = try {
            val json = repo.exportarJson()
            withContext(Dispatchers.IO) {
                resolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    ?: error("não foi possível abrir o arquivo")
            }
            "Backup exportado."
        } catch (e: Exception) {
            "Erro ao exportar: ${e.message}"
        }
        aoTerminar(msg)
    }

    fun importar(uri: Uri, resolver: ContentResolver, aoTerminar: (String) -> Unit) = viewModelScope.launch {
        val msg = try {
            val texto = withContext(Dispatchers.IO) {
                resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                    ?: error("não foi possível abrir o arquivo")
            }
            repo.importarJson(texto)
        } catch (e: Exception) {
            "Erro ao importar: arquivo inválido (${e.message?.take(80)})"
        }
        aoTerminar(msg)
    }
}

@Composable
fun FichasScreen() {
    val vm = appViewModel { FichasViewModel(it) }
    val planos by vm.planos.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val sugestoes by vm.sugestoes.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val avisar = LocalAvisar.current

    var selecionadaId by rememberSaveable { mutableStateOf<Long?>(null) }
    var excluirFicha by remember { mutableStateOf<PlanWithExercises?>(null) }
    var excluirExercicio by remember { mutableStateOf<PlanExercise?>(null) }

    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportar(uri, contexto.contentResolver, avisar)
    }
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importar(uri, contexto.contentResolver, avisar)
    }

    val lista = planos ?: return
    val sel = lista.find { it.plan.id == selecionadaId } ?: lista.firstOrNull()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TituloTela("Fichas") }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                lista.forEach { p ->
                    FilterChip(
                        selected = p.plan.id == sel?.plan?.id,
                        onClick = { selecionadaId = p.plan.id },
                        label = { Text(p.plan.nome.ifBlank { "Sem nome" }, style = MaterialTheme.typography.titleSmall) },
                    )
                }
                AssistChip(
                    onClick = { vm.novaFicha { selecionadaId = it } },
                    label = { Text("Nova ficha", style = MaterialTheme.typography.titleSmall) },
                    leadingIcon = { Icon(Icons.Filled.Add, null) },
                )
            }
        }

        if (sel == null) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Nenhuma ficha ainda.", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { vm.novaFicha { selecionadaId = it } }, modifier = Modifier.height(56.dp)) {
                        Icon(Icons.Filled.Add, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Criar ficha", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        } else {
            val exercicios = sel.exerciciosOrdenados()
            item(key = "nome-${sel.plan.id}") {
                CampoAutoSalvo(
                    valor = sel.plan.nome,
                    chave = "ficha-${sel.plan.id}",
                    rotulo = "Nome da ficha",
                    onSalvar = { vm.renomear(sel.plan.id, it) },
                )
            }
            itemsIndexed(exercicios, key = { _, e -> e.id }) { i, e ->
                CartaoExercicioFicha(
                    e = e,
                    posicao = i,
                    total = exercicios.size,
                    sugestoes = sugestoes,
                    vm = vm,
                    onExcluir = { if (e.nome.isBlank()) vm.excluirExercicio(e.id) else excluirExercicio = e },
                )
            }
            item(key = "acoes-${sel.plan.id}") {
                OutlinedButton(
                    onClick = { vm.adicionarExercicio(sel.plan.id) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Adicionar exercício")
                }
                TextButton(
                    onClick = { excluirFicha = sel },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Delete, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Excluir esta ficha")
                }
            }
        }

        item {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            TituloSecao("Meta semanal")
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = { vm.definirMeta(meta - 1) }, enabled = meta > 1, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Filled.Remove, "Diminuir meta")
                }
                Text(
                    "$meta ${if (meta == 1) "treino" else "treinos"} por semana",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalIconButton(onClick = { vm.definirMeta(meta + 1) }, enabled = meta < 7, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Filled.Add, "Aumentar meta")
                }
            }
        }

        item {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            TituloSecao("Backup")
            Text(
                "Exporta tudo (fichas, treinos, medidas e meta) num arquivo JSON. Ao importar, os dados são mesclados por id.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { exportar.launch("diario-treino-${LocalDate.now()}.json") },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text("Exportar backup") }
                OutlinedButton(
                    onClick = { importar.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text("Importar backup") }
            }
        }
    }

    excluirFicha?.let { p ->
        DialogoConfirmar(
            titulo = "Excluir ficha?",
            texto = "\"${p.plan.nome}\" e os exercícios dela serão apagados. Os treinos já salvos continuam no histórico.",
            textoConfirmar = "Excluir",
            onConfirmar = {
                vm.excluirFicha(p.plan.id)
                selecionadaId = null
            },
            onFechar = { excluirFicha = null },
        )
    }
    excluirExercicio?.let { e ->
        DialogoConfirmar(
            titulo = "Remover exercício?",
            texto = "\"${e.nome}\" sai desta ficha. O histórico dele continua salvo.",
            textoConfirmar = "Remover",
            onConfirmar = { vm.excluirExercicio(e.id) },
            onFechar = { excluirExercicio = null },
        )
    }
}

@Composable
private fun CartaoExercicioFicha(
    e: PlanExercise,
    posicao: Int,
    total: Int,
    sugestoes: List<String>,
    vm: FichasViewModel,
    onExcluir: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${posicao + 1}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { vm.mover(e.planId, e.id, -1) }, enabled = posicao > 0) {
                    Icon(Icons.Filled.KeyboardArrowUp, "Mover para cima")
                }
                IconButton(onClick = { vm.mover(e.planId, e.id, 1) }, enabled = posicao < total - 1) {
                    Icon(Icons.Filled.KeyboardArrowDown, "Mover para baixo")
                }
                IconButton(onClick = onExcluir) {
                    Icon(Icons.Filled.Delete, "Remover exercício")
                }
            }
            CampoAutoSalvo(
                valor = e.nome,
                chave = "ex-nome-${e.id}",
                rotulo = "Exercício",
                onSalvar = { vm.nomeExercicio(e.id, it) },
                sugestoes = sugestoes,
            )
            Spacer(Modifier.height(8.dp))
            CampoAutoSalvo(
                valor = e.meta,
                chave = "ex-meta-${e.id}",
                rotulo = "Meta (ex.: 4x8-10)",
                onSalvar = { vm.metaExercicio(e.id, it) },
            )
        }
    }
}
