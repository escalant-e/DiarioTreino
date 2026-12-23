package com.ricardo.diariotreino

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.ricardo.diariotreino.data.AppDatabase
import com.ricardo.diariotreino.data.Configuracoes
import com.ricardo.diariotreino.data.Repositorio

class DiarioTreinoApp : Application() {

    val repositorio: Repositorio by lazy {
        Repositorio(AppDatabase.criar(this), Configuracoes(this))
    }

    override fun onCreate() {
        super.onCreate()
        criarCanais()
    }

    private fun criarCanais() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CANAL_DESCANSO, "Descanso em andamento", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Contagem regressiva do descanso entre séries"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CANAL_FIM_DESCANSO, "Fim do descanso", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Avisa quando o descanso acaba"
                enableVibration(false) // a vibração é feita direto pelo app
            }
        )
    }

    companion object {
        const val CANAL_DESCANSO = "descanso"
        const val CANAL_FIM_DESCANSO = "fim_descanso"
    }
}
