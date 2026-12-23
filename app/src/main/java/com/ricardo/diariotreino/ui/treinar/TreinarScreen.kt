package com.ricardo.diariotreino.ui.treinar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardo.diariotreino.data.ExercicioRascunho
import com.ricardo.diariotreino.data.PlanWithExercises
import com.ricardo.diariotreino.data.SerieRascunho
import com.ricardo.diariotreino.data.SessionSet
import com.ricardo.diariotreino.data.SessionWithSets
import com.ricardo.diariotreino.data.TreinoRascunho
import com.ricardo.diariotreino.data.exerciciosOrdenados
import com.ricardo.diariotreino.timer.DescansoTimer
import com.ricardo.diariotreino.ui.CampoData
import com.ricardo.diariotreino.ui.DialogoConfirmar
import com.ricardo.diariotreino.ui.ListaSugestoes
import com.ricardo.diariotreino.ui.LocalAvisar
import com.ricardo.diariotreino.ui.SemanaCard
import com.ricardo.diariotreino.ui.TituloTela
import com.ricardo.diariotreino.ui.appViewModel
import com.ricardo.diariotreino.util.Estatisticas
import com.ricardo.diariotreino.util.UltimaVez
import com.ricardo.diariotreino.util.chaveExercicio
import com.ricardo.diariotreino.util.filtrarDecimal
import com.ricardo.diariotreino.util.filtrarInteiro
import com.ricardo.diariotreino.util.fmtCurto
import com.ricardo.diariotreino.util.fmtNum
import com.ricardo.diariotreino.util.fmtSerie
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun TreinarScreen(onIrParaFichas: () -> Unit) {
    val vm = appViewModel { TreinarViewModel(it) }
    val planos by vm.planos.collectAsStateWithLifecycle()
    val treinos by vm.treinos.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val ultimas by vm.ultimas.collectAsStateWithLifecycle()
    val sugestoes by vm.sugestoes.collectAsStateWithLifecycle()
    val rascunho by vm.rascunho.collectAsStateWithLifecycle()
    val carregado by vm.carregado.collectAsStateWithLifecycle()

    val lista = planos
    val r = rascunho
    when {
        !carregado || lista == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        r != null -> TreinoEmAndamento(r, ultimas, sugestoes, vm)
        lista.isEmpty() -> SemFichas(onIrParaFichas, vm::usarModelo)
        else -> EscolherFicha(lista, treinos, meta, vm::iniciar)
    }
}

@Composable
private fun SemFichas(onCriar: () -> Unit, onModelo: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Filled.FitnessCenter,
            null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Monta tua ficha primeiro",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Cria as tuas fichas de treino ou começa com um modelo pronto de três treinos.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onCriar, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Criar minha ficha", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onModelo, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Usar modelo A/B/C", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun EscolherFicha(
    planos: List<PlanWithExercises>,
    treinos: List<SessionWithSets>,
    meta: Int,
    onEscolher: (PlanWithExercises) -> Unit,
) {
    val proxima = remember(planos, treinos) { Estatisticas.proximaFicha(planos.map { it.plan }, treinos) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TituloTela("Treinar")
            Text("Toca na ficha de hoje para começar", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(planos, key = { it.plan.id }) { p ->
            val destaque = p.plan.id == proxima
            val nomes = p.exerciciosOrdenados().map { it.nome }.filter { it.isNotBlank() }
            Card(
                onClick = { onEscolher(p) },
                modifier = Modifier.fillMaxWidth(),
                colors = if (destaque) CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) else CardDefaults.cardColors(),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            p.plan.nome.ifBlank { "Sem nome" },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        if (destaque) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.onPrimary,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ) {
                                Text(
                                    "PRÓXIMO",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when (nomes.size) { 0 -> "Nenhum exercício"; 1 -> "1 exercício"; else -> "${nomes.size} exercícios" },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (nomes.isNotEmpty()) {
                        Text(
                            nomes.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        item { SemanaCard(treinos, meta) }
    }
}

@Composable
private fun TreinoEmAndamento(
    r: TreinoRascunho,
    ultimas: Map<String, UltimaVez>,
    sugestoes: List<String>,
    vm: TreinarViewModel,
) {
    val avisar = LocalAvisar.current
    var confirmarDescarte by remember { mutableStateOf(false) }
    var removerExercicio by remember { mutableStateOf<ExercicioRascunho?>(null) }

    Column(Modifier.fillMaxSize()) {
        BarraDescanso(r.nomeDoPlano)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CampoData(LocalDate.ofEpochDay(r.dataEpochDay), vm::definirData)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(r.aqueceuPunhos, role = Role.Checkbox, onValueChange = vm::definirAqueceu),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = r.aqueceuPunhos, onCheckedChange = null)
                    Spacer(Modifier.width(12.dp))
                    Text("Aqueci e alonguei os punhos", style = MaterialTheme.typography.bodyLarge)
                }
            }
            items(r.exercicios, key = { it.uid }) { e ->
                CartaoExercicio(
                    e = e,
                    ultima = ultimas[chaveExercicio(e.nome)],
                    vm = vm,
                    onRemover = { removerExercicio = e },
                )
            }
            item { AdicionarAvulso(sugestoes, vm::adicionarAvulso) }
            item {
                OutlinedTextField(
                    value = r.observacao,
                    onValueChange = vm::definirObservacao,
                    label = { Text("Observações") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Button(
                    onClick = { vm.finalizar(avisar) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text("Finalizar e salvar", style = MaterialTheme.typography.titleMedium) }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { confirmarDescarte = true },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Descartar") }
            }
        }
    }

    if (confirmarDescarte) {
        DialogoConfirmar(
            titulo = "Descartar treino?",
            texto = "Tudo que foi preenchido neste treino será perdido.",
            textoConfirmar = "Descartar",
            onConfirmar = vm::descartar,
            onFechar = { confirmarDescarte = false },
        )
    }
    removerExercicio?.let { e ->
        DialogoConfirmar(
            titulo = "Remover exercício?",
            texto = "\"${e.nome}\" sai deste treino (a ficha não muda).",
            textoConfirmar = "Remover",
            onConfirmar = { vm.removerExercicio(e.uid) },
            onFechar = { removerExercicio = null },
        )
    }
}

@Composable
private fun BarraDescanso(titulo: String) {
    val contexto = LocalContext.current
    val fim by DescansoTimer.fimEm.collectAsStateWithLifecycle()
    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(fim) {
        while (fim != null) {
            agora = System.currentTimeMillis()
            delay(250)
        }
    }
    var pediuPermissao by rememberSaveable { mutableStateOf(false) }
    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun iniciar(segundos: Int) {
        if (Build.VERSION.SDK_INT >= 33 && !pediuPermissao &&
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pediuPermissao = true
            permissao.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        DescansoTimer.iniciar(contexto, segundos)
    }

    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                titulo,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val f = fim
                if (f == null) {
                    Icon(Icons.Filled.Timer, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Descanso", modifier = Modifier.weight(1f))
                    listOf(60 to "1:00", 90 to "1:30", 120 to "2:00").forEach { (seg, rotulo) ->
                        FilledTonalButton(
                            onClick = { iniciar(seg) },
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(rotulo, style = MaterialTheme.typography.titleSmall) }
                    }
                } else {
                    val restante = (((f - agora).coerceAtLeast(0) + 999) / 1000).toInt()
                    Text(
                        "%d:%02d".format(restante / 60, restante % 60),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = { DescansoTimer.cancelar(contexto) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Parar") }
                }
            }
        }
    }
}

@Composable
private fun CartaoExercicio(
    e: ExercicioRascunho,
    ultima: UltimaVez?,
    vm: TreinarViewModel,
    onRemover: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.nome, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (e.meta.isNotBlank()) {
                        Text(
                            "Meta: ${e.meta}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onRemover) {
                    Icon(Icons.Filled.Close, "Remover exercício", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                if (ultima != null) {
                    "Última vez (${ultima.data.fmtCurto()}): " +
                        ultima.series.joinToString(" · ") { fmtSerie(it.cargaKg, it.reps) }
                } else {
                    "Primeira vez com este exercício"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (ultima != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp, top = 2.dp, bottom = 8.dp),
            )
            e.series.forEachIndexed { i, s ->
                key(s.uid) {
                    LinhaSerie(
                        numero = i + 1,
                        serie = s,
                        anterior = ultima?.series?.getOrNull(i),
                        onKg = { vm.definirKg(e.uid, s.uid, it) },
                        onReps = { vm.definirReps(e.uid, s.uid, it) },
                        onRemover = { vm.removerSerie(e.uid, s.uid) },
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(end = 12.dp, top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { vm.adicionarSerie(e.uid) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Série")
                }
                if (ultima != null) {
                    OutlinedButton(
                        onClick = { vm.repetirUltima(e.uid) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Replay, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Repetir última")
                    }
                }
            }
        }
    }
}

@Composable
private fun LinhaSerie(
    numero: Int,
    serie: SerieRascunho,
    anterior: SessionSet?,
    onKg: (String) -> Unit,
    onReps: (String) -> Unit,
    onRemover: () -> Unit,
) {
    val estilo = MaterialTheme.typography.titleMedium
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "$numero",
            style = estilo,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(24.dp),
        )
        OutlinedTextField(
            value = serie.kg,
            onValueChange = { onKg(filtrarDecimal(it)) },
            placeholder = { Text(anterior?.cargaKg?.let { fmtNum(it) } ?: "", style = estilo) },
            suffix = { Text("kg") },
            singleLine = true,
            textStyle = estilo,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = serie.reps,
            onValueChange = { onReps(filtrarInteiro(it)) },
            placeholder = { Text(anterior?.reps?.toString() ?: "", style = estilo) },
            suffix = { Text("reps") },
            singleLine = true,
            textStyle = estilo,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onRemover) {
            Icon(Icons.Filled.Close, "Remover série $numero", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdicionarAvulso(sugestoes: List<String>, onAdicionar: (String) -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }
    var focado by remember { mutableStateOf(false) }
    val foco = LocalFocusManager.current
    fun adicionar() {
        if (texto.isNotBlank()) {
            onAdicionar(texto)
            texto = ""
        }
    }
    Column {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = texto,
            onValueChange = { texto = it },
            label = { Text("Exercício avulso") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { adicionar() }),
            modifier = Modifier.weight(1f).onFocusChanged { focado = it.isFocused },
        )
        FilledTonalButton(
            onClick = { adicionar() },
            enabled = texto.isNotBlank(),
            modifier = Modifier.heightIn(min = 56.dp),
        ) { Text("Adicionar") }
    }
    ListaSugestoes(texto, sugestoes, focado) {
        onAdicionar(it)
        texto = ""
        foco.clearFocus()
    }
    }
}
