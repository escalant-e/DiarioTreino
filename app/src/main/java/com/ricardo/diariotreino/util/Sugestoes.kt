package com.ricardo.diariotreino.util

import java.text.Normalizer

/** Nomes comuns usados só como sugestão de autocompletar (nada é salvo no banco). */
object CatalogoExercicios {
    val nomes = listOf(
        // Peito
        "Supino reto", "Supino reto com halteres", "Supino inclinado", "Supino inclinado com halteres",
        "Supino declinado", "Crucifixo", "Crucifixo inclinado", "Crossover", "Peck deck", "Flexão de braço",
        // Costas
        "Puxada frente", "Puxada triângulo", "Barra fixa", "Remada curvada", "Remada baixa", "Remada unilateral",
        "Remada cavalinho", "Pulldown", "Levantamento terra", "Pullover",
        // Ombros
        "Desenvolvimento com halteres", "Desenvolvimento militar", "Desenvolvimento na máquina",
        "Elevação lateral", "Elevação frontal", "Crucifixo inverso", "Face pull", "Encolhimento",
        // Braços
        "Rosca direta", "Rosca alternada", "Rosca martelo", "Rosca scott", "Rosca concentrada",
        "Tríceps na polia", "Tríceps corda", "Tríceps testa", "Tríceps francês", "Mergulho no banco", "Paralelas",
        // Pernas
        "Agachamento livre", "Agachamento smith", "Agachamento búlgaro", "Agachamento sumô", "Hack machine",
        "Leg press", "Cadeira extensora", "Mesa flexora", "Cadeira flexora", "Stiff", "Afundo", "Passada",
        "Cadeira adutora", "Cadeira abdutora", "Elevação pélvica", "Glúteo na polia",
        "Panturrilha em pé", "Panturrilha sentado", "Panturrilha no leg press",
        // Core
        "Abdominal", "Abdominal na polia", "Prancha", "Elevação de pernas", "Abdominal infra",
    )
}

fun normalizarBusca(s: String): String =
    Normalizer.normalize(s.trim(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(LocalePtBr)

/** Até [limite] sugestões que contêm o texto digitado (ignorando acentos); as que começam com ele vêm primeiro. */
fun filtrarSugestoes(texto: String, todas: List<String>, limite: Int = 5): List<String> {
    val q = normalizarBusca(texto)
    if (q.length < 2) return emptyList()
    return todas
        .map { it to normalizarBusca(it) }
        .filter { (_, n) -> n != q && n.contains(q) }
        .sortedWith(compareBy({ if (it.second.startsWith(q)) 0 else 1 }, { it.second }))
        .take(limite)
        .map { it.first }
}
