package com.ricardo.diariotreino.util

import com.ricardo.diariotreino.data.Measurement
import com.ricardo.diariotreino.data.Plan
import com.ricardo.diariotreino.data.SessionSet
import com.ricardo.diariotreino.data.SessionWithSets
import java.time.LocalDate

data class UltimaVez(val data: LocalDate, val series: List<SessionSet>)

object Estatisticas {

    /** Para cada exercício (pela chave do nome), as séries do treino mais recente que o teve. */
    fun ultimasPorExercicio(treinosDesc: List<SessionWithSets>): Map<String, UltimaVez> {
        val mapa = HashMap<String, UltimaVez>()
        for (t in treinosDesc) {
            t.series.groupBy { chaveExercicio(it.nomeExercicio) }.forEach { (chave, series) ->
                if (chave !in mapa) {
                    mapa[chave] = UltimaVez(
                        t.session.data,
                        series.sortedWith(compareBy({ it.ordemExercicio }, { it.numeroSerie })),
                    )
                }
            }
        }
        return mapa
    }

    /** Ficha seguinte à do último treino salvo (A→B→C→A). */
    fun proximaFicha(planos: List<Plan>, treinosDesc: List<SessionWithSets>): Long? {
        if (planos.isEmpty()) return null
        val ultimo = treinosDesc.firstOrNull()?.session ?: return planos.first().id
        val i = planos.indexOfFirst { it.id == ultimo.planId }
        return if (i < 0) planos.first().id else planos[(i + 1) % planos.size].id
    }

    fun diasTreinadosNaSemana(treinos: List<SessionWithSets>, hoje: LocalDate): Set<LocalDate> {
        val inicio = inicioDaSemana(hoje)
        val fim = inicio.plusDays(7)
        return treinos.map { it.session.data }.filter { !it.isBefore(inicio) && it.isBefore(fim) }.toSet()
    }

    /** (início da semana, dias treinados) das últimas [n] semanas, da mais antiga para a atual. */
    fun diasPorSemana(treinos: List<SessionWithSets>, hoje: LocalDate, n: Int = 8): List<Pair<LocalDate, Int>> {
        val atual = inicioDaSemana(hoje)
        val dias = treinos.map { it.session.data }.toSet()
        return (n - 1 downTo 0).map { k ->
            val inicio = atual.minusWeeks(k.toLong())
            inicio to dias.count { !it.isBefore(inicio) && it.isBefore(inicio.plusDays(7)) }
        }
    }

    fun volume(series: List<SessionSet>): Double = series.sumOf { (it.cargaKg ?: 0.0) * (it.reps ?: 0) }

    fun epley(kg: Double, reps: Int): Double = kg * (1 + reps / 30.0)

    /** Séries iniciais: as do último treino; senão o número antes do "x" na meta; senão 3. */
    fun seriesIniciais(meta: String, ultima: UltimaVez?): Int {
        ultima?.series?.size?.takeIf { it > 0 }?.let { return it }
        Regex("""^\s*(\d+)\s*[xX×]""").find(meta)?.groupValues?.get(1)?.toIntOrNull()
            ?.takeIf { it in 1..20 }?.let { return it }
        return 3
    }
}

enum class Medida(val rotulo: String, val unidade: String, val valor: (Measurement) -> Double?) {
    PESO("Peso", "kg", { it.peso }),
    GORDURA("Gordura", "%", { it.gorduraPct }),
    BRACO("Braço", "cm", { it.braco }),
    PEITO("Peito", "cm", { it.peito }),
    OMBROS("Ombros", "cm", { it.ombros }),
    CINTURA("Cintura", "cm", { it.cintura }),
    ABDOMEN("Abdômen", "cm", { it.abdomen }),
    QUADRIL("Quadril", "cm", { it.quadril }),
    COXA("Coxa", "cm", { it.coxa }),
    PANTURRILHA("Panturrilha", "cm", { it.panturrilha }),
}
