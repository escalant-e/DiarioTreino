package com.ricardo.diariotreino.util

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

val LocalePtBr: Locale = Locale.forLanguageTag("pt-BR")

private val formatoData = DateTimeFormatter.ofPattern("dd/MM/yy", LocalePtBr)
private val formatoDiaMes = DateTimeFormatter.ofPattern("dd/MM", LocalePtBr)

fun LocalDate.fmt(): String = format(formatoData)
fun LocalDate.fmtCurto(): String = format(formatoDiaMes)

fun inicioDaSemana(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

fun fmtNum(v: Double, casas: Int = 2): String {
    val nf = NumberFormat.getNumberInstance(LocalePtBr)
    nf.isGroupingUsed = false
    nf.minimumFractionDigits = 0
    nf.maximumFractionDigits = casas
    return nf.format(v)
}

fun fmtVolume(v: Double): String {
    val nf = NumberFormat.getNumberInstance(LocalePtBr)
    nf.maximumFractionDigits = 0
    return nf.format(v)
}

/** "+2,5", "−2,4" (sinal de menos tipográfico) ou "0". */
fun fmtDelta(v: Double, casas: Int = 2): String {
    val limite = 0.5 * Math.pow(10.0, -casas.toDouble())
    return when {
        v >= limite -> "+" + fmtNum(v, casas)
        v <= -limite -> "\u2212" + fmtNum(-v, casas)
        else -> "0"
    }
}

fun fmtSerie(kg: Double?, reps: Int?): String = when {
    kg != null && reps != null -> "${fmtNum(kg)}×$reps"
    kg != null -> "${fmtNum(kg)} kg"
    reps != null -> "$reps reps"
    else -> "–"
}

fun parseNum(s: String): Double? =
    s.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

fun parseInteiro(s: String): Int? = s.trim().toIntOrNull()

/** Mantém só dígitos e um separador decimal (sempre exibido como vírgula). */
fun filtrarDecimal(s: String): String {
    val sb = StringBuilder()
    var temSeparador = false
    for (c in s) {
        if (c.isDigit()) sb.append(c)
        else if ((c == ',' || c == '.') && !temSeparador) {
            sb.append(',')
            temSeparador = true
        }
    }
    return sb.toString().take(7)
}

fun filtrarInteiro(s: String): String = s.filter { it.isDigit() }.take(3)

/** Chave usada para ligar o histórico de um exercício pelo nome. */
fun chaveExercicio(nome: String): String = nome.trim().lowercase(LocalePtBr)
