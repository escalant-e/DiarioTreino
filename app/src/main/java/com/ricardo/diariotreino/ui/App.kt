package com.ricardo.diariotreino.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import kotlinx.coroutines.launch
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ricardo.diariotreino.ui.evolucao.EvolucaoScreen
import com.ricardo.diariotreino.ui.fichas.FichasScreen
import com.ricardo.diariotreino.ui.historico.HistoricoScreen
import com.ricardo.diariotreino.ui.medidas.MedidasScreen
import com.ricardo.diariotreino.ui.treinar.TreinarScreen

private enum class Aba(val rota: String, val rotulo: String, val icone: ImageVector) {
    TREINAR("treinar", "Treinar", Icons.Filled.FitnessCenter),
    HISTORICO("historico", "Histórico", Icons.Filled.History),
    EVOLUCAO("evolucao", "Evolução", Icons.AutoMirrored.Filled.TrendingUp),
    MEDIDAS("medidas", "Medidas", Icons.Filled.Straighten),
    FICHAS("fichas", "Fichas", Icons.Filled.EditNote),
}

@Composable
fun App() {
    val nav = rememberNavController()
    val entrada by nav.currentBackStackEntryAsState()
    val rotaAtual = entrada?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    val escopo = rememberCoroutineScope()
    val avisar: (String) -> Unit = remember {
        { msg ->
            escopo.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(msg)
            }
        }
    }

    fun irPara(aba: Aba) {
        nav.navigate(aba.rota) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalAvisar provides avisar) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar {
                    Aba.entries.forEach { aba ->
                        NavigationBarItem(
                            selected = rotaAtual == aba.rota,
                            onClick = { irPara(aba) },
                            icon = { Icon(aba.icone, null) },
                            label = { Text(aba.rotulo, maxLines = 1) },
                        )
                    }
                }
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = Aba.TREINAR.rota,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding).imePadding(),
            ) {
                composable(Aba.TREINAR.rota) { TreinarScreen(onIrParaFichas = { irPara(Aba.FICHAS) }) }
                composable(Aba.HISTORICO.rota) { HistoricoScreen() }
                composable(Aba.EVOLUCAO.rota) { EvolucaoScreen() }
                composable(Aba.MEDIDAS.rota) { MedidasScreen() }
                composable(Aba.FICHAS.rota) { FichasScreen() }
            }
        }
    }
}
