package com.ricardo.diariotreino.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ricardo.diariotreino.DiarioTreinoApp
import com.ricardo.diariotreino.data.Repositorio
import com.ricardo.diariotreino.data.SessionWithSets
import com.ricardo.diariotreino.util.Estatisticas
import com.ricardo.diariotreino.util.filtrarSugestoes
import com.ricardo.diariotreino.util.fmt
import com.ricardo.diariotreino.util.inicioDaSemana
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Mostra uma mensagem rápida (Snackbar). Vive no nível do App, então funciona mesmo se a tela que pediu sair. */
val LocalAvisar = staticCompositionLocalOf<(String) -> Unit> { {} }

@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline criar: (Repositorio) -> VM): VM {
    val app = LocalContext.current.applicationContext as DiarioTreinoApp
    return viewModel(factory = viewModelFactory { initializer { criar(app.repositorio) } })
}

@Composable
fun TituloTela(texto: String, modifier: Modifier = Modifier) {
    Text(
        texto,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(bottom = 4.dp),
    )
}

@Composable
fun TituloSecao(texto: String, modifier: Modifier = Modifier) {
    Text(
        texto,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier,
    )
}

/** Bloco "X de Y treinos nesta semana" com as bolinhas S T Q Q S S D. */
@Composable
fun SemanaCard(treinos: List<SessionWithSets>, meta: Int, modifier: Modifier = Modifier) {
    val hoje = LocalDate.now()
    val inicio = inicioDaSemana(hoje)
    val dias = remember(treinos, hoje) { Estatisticas.diasTreinadosNaSemana(treinos, hoje) }
    val cores = MaterialTheme.colorScheme
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${dias.size} de $meta treinos nesta semana",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (dias.size >= meta) {
                    Text("Meta batida!", color = cores.primary, fontWeight = FontWeight.Bold)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("S", "T", "Q", "Q", "S", "S", "D").forEachIndexed { i, letra ->
                    val dia = inicio.plusDays(i.toLong())
                    val feito = dia in dias
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (feito) cores.primary else cores.surface)
                                .border(
                                    width = if (dia == hoje) 2.dp else 1.dp,
                                    color = if (dia == hoje) cores.primary else cores.outlineVariant,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (feito) {
                                Icon(Icons.Filled.Check, null, tint = cores.onPrimary, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            letra,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (dia == hoje) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampoData(data: LocalDate, onMudar: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    var aberto by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { aberto = true }, modifier = modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Filled.CalendarMonth, null)
        Spacer(Modifier.width(8.dp))
        Text("Data: ${data.fmt()}", style = MaterialTheme.typography.titleSmall)
    }
    if (aberto) {
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = data.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { aberto = false },
            confirmButton = {
                TextButton(onClick = {
                    estado.selectedDateMillis?.let {
                        onMudar(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    aberto = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { aberto = false }) { Text("Cancelar") } },
        ) {
            DatePicker(estado)
        }
    }
}

@Composable
fun DialogoConfirmar(
    titulo: String,
    texto: String,
    textoConfirmar: String,
    onConfirmar: () -> Unit,
    onFechar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirmar()
                    onFechar()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(textoConfirmar) }
        },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
    )
}

/**
 * Campo de texto que salva sozinho meio segundo depois da última digitação
 * (e também ao sair da tela).
 */
@Composable
fun CampoAutoSalvo(
    valor: String,
    chave: Any,
    rotulo: String,
    onSalvar: (String) -> Unit,
    modifier: Modifier = Modifier,
    sugestoes: List<String> = emptyList(),
) {
    var texto by remember(chave) { mutableStateOf(valor) }
    var salvo by remember(chave) { mutableStateOf(valor) }
    val salvarAtual by rememberUpdatedState(onSalvar)
    LaunchedEffect(chave, texto) {
        if (texto != salvo) {
            delay(500)
            salvarAtual(texto)
            salvo = texto
        }
    }
    DisposableEffect(chave) {
        onDispose { if (texto != salvo) salvarAtual(texto) }
    }
    var focado by remember { mutableStateOf(false) }
    val foco = LocalFocusManager.current
    Column(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = texto,
            onValueChange = { texto = it },
            label = { Text(rotulo) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().onFocusChanged { focado = it.isFocused },
        )
        ListaSugestoes(texto, sugestoes, focado) {
            texto = it
            foco.clearFocus()
        }
    }
}

/** Lista de sugestões que aparece embaixo de um campo enquanto ele está em foco. */
@Composable
fun ListaSugestoes(texto: String, sugestoes: List<String>, visivel: Boolean, onEscolher: (String) -> Unit) {
    if (!visivel || sugestoes.isEmpty()) return
    val filtradas = remember(texto, sugestoes) { filtrarSugestoes(texto, sugestoes) }
    if (filtradas.isEmpty()) return
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        Column {
            filtradas.forEach { s ->
                Text(
                    s,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEscolher(s) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}
