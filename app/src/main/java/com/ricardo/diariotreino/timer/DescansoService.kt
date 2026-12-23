package com.ricardo.diariotreino.timer

import android.Manifest
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ricardo.diariotreino.DiarioTreinoApp
import com.ricardo.diariotreino.MainActivity
import com.ricardo.diariotreino.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Estado do timer de descanso, observado pela tela de treino. */
object DescansoTimer {
    private val _fimEm = MutableStateFlow<Long?>(null)
    val fimEm: StateFlow<Long?> = _fimEm.asStateFlow()

    internal fun definir(v: Long?) {
        _fimEm.value = v
    }

    fun iniciar(context: Context, segundos: Int) {
        val i = Intent(context, DescansoService::class.java)
            .setAction(DescansoService.ACAO_INICIAR)
            .putExtra(DescansoService.EXTRA_SEGUNDOS, segundos)
        runCatching { ContextCompat.startForegroundService(context, i) }
    }

    fun cancelar(context: Context) {
        val i = Intent(context, DescansoService::class.java).setAction(DescansoService.ACAO_CANCELAR)
        runCatching { context.startService(i) }
        _fimEm.value = null
    }
}

/**
 * Foreground Service curto (shortService, até 3 min) que mantém a contagem do descanso
 * mesmo com a tela apagada. No fim vibra e mostra uma notificação.
 */
class DescansoService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null
    private var emPrimeiroPlano = false
    private val aoTerminar = Runnable { terminar() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACAO_INICIAR -> iniciar(intent.getIntExtra(EXTRA_SEGUNDOS, 60))
            else -> parar()
        }
        return START_NOT_STICKY
    }

    private fun iniciar(segundos: Int) {
        val duracao = segundos * 1000L
        val fim = System.currentTimeMillis() + duracao
        NotificationManagerCompat.from(this).cancel(ID_FIM)

        // Reinicia o serviço curto para zerar o limite de tempo do Android 14+.
        if (emPrimeiroPlano) ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        try {
            ServiceCompat.startForeground(
                this,
                ID_ANDAMENTO,
                notificacaoAndamento(fim),
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE else 0,
            )
            emPrimeiroPlano = true
        } catch (e: Exception) {
            parar()
            return
        }

        DescansoTimer.definir(fim)
        handler.removeCallbacks(aoTerminar)
        handler.postDelayed(aoTerminar, duracao)
        segurarWakeLock(duracao + 10_000)
    }

    private fun terminar() {
        vibrar()
        val podeNotificar = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (podeNotificar) {
            val n = NotificationCompat.Builder(this, DiarioTreinoApp.CANAL_FIM_DESCANSO)
                .setSmallIcon(R.drawable.ic_stat_haltere)
                .setContentTitle("Descanso terminado")
                .setContentText("Bora para a próxima série!")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentIntent(abrirApp())
                .setAutoCancel(true)
                .setTimeoutAfter(60_000)
                .build()
            try {
                NotificationManagerCompat.from(this).notify(ID_FIM, n)
            } catch (_: SecurityException) {
            }
        }
        parar()
    }

    private fun parar() {
        handler.removeCallbacks(aoTerminar)
        DescansoTimer.definir(null)
        liberarWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        emPrimeiroPlano = false
        stopSelf()
    }

    override fun onTimeout(startId: Int) {
        parar()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        parar()
    }

    override fun onDestroy() {
        handler.removeCallbacks(aoTerminar)
        liberarWakeLock()
        DescansoTimer.definir(null)
        super.onDestroy()
    }

    private fun notificacaoAndamento(fim: Long) =
        NotificationCompat.Builder(this, DiarioTreinoApp.CANAL_DESCANSO)
            .setSmallIcon(R.drawable.ic_stat_haltere)
            .setContentTitle("Descansando")
            .setWhen(fim)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(abrirApp())
            .addAction(
                0,
                "Parar",
                PendingIntent.getService(
                    this,
                    1,
                    Intent(this, DescansoService::class.java).setAction(ACAO_CANCELAR),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            .build()

    private fun abrirApp(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun vibrar() {
        val vibrador: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        vibrador?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 200, 500, 200, 700), -1))
    }

    private fun segurarWakeLock(ms: Long) {
        liberarWakeLock()
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DiarioTreino:descanso").apply {
            setReferenceCounted(false)
            acquire(ms)
        }
    }

    private fun liberarWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    companion object {
        const val ACAO_INICIAR = "com.ricardo.diariotreino.DESCANSO_INICIAR"
        const val ACAO_CANCELAR = "com.ricardo.diariotreino.DESCANSO_CANCELAR"
        const val EXTRA_SEGUNDOS = "segundos"
        private const val ID_ANDAMENTO = 10
        private const val ID_FIM = 11
    }
}
