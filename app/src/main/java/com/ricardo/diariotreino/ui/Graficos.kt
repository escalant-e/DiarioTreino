package com.ricardo.diariotreino.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.ricardo.diariotreino.util.fmt
import com.ricardo.diariotreino.util.fmtCurto
import com.ricardo.diariotreino.util.fmtNum
import java.time.LocalDate

/** Gráfico de linha com eixo X proporcional à data. [pontos] em ordem crescente de data. */
@Composable
fun GraficoLinha(pontos: List<Pair<LocalDate, Double>>, modifier: Modifier = Modifier) {
    if (pontos.isEmpty()) {
        Box(modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
            Text("Sem dados ainda", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val cor = MaterialTheme.colorScheme.primary
    val corGrade = MaterialTheme.colorScheme.outlineVariant
    val estilo = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val medidor = rememberTextMeasurer()

    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        val esq = 44.dp.toPx()
        val dir = 12.dp.toPx()
        val sup = 10.dp.toPx()
        val inf = 22.dp.toPx()
        val w = size.width - esq - dir
        val h = size.height - sup - inf

        var minY = pontos.minOf { it.second }
        var maxY = pontos.maxOf { it.second }
        if (maxY - minY < 1e-9) {
            minY -= 1.0
            maxY += 1.0
        } else {
            val margem = (maxY - minY) * 0.1
            minY -= margem
            maxY += margem
        }
        val minX = pontos.first().first.toEpochDay()
        val maxX = pontos.last().first.toEpochDay()

        fun px(d: LocalDate): Float =
            if (maxX == minX) esq + w / 2 else esq + w * (d.toEpochDay() - minX).toFloat() / (maxX - minX)

        fun py(v: Double): Float = sup + h * (1f - ((v - minY) / (maxY - minY)).toFloat())

        for (i in 0..2) {
            val v = minY + (maxY - minY) * i / 2.0
            val y = py(v)
            drawLine(corGrade, Offset(esq, y), Offset(esq + w, y), 1.dp.toPx())
            val t = medidor.measure(fmtNum(v, 1), estilo)
            drawText(t, topLeft = Offset(esq - t.size.width - 6.dp.toPx(), y - t.size.height / 2f))
        }

        if (pontos.size > 1) {
            val caminho = Path()
            pontos.forEachIndexed { i, (d, v) ->
                if (i == 0) caminho.moveTo(px(d), py(v)) else caminho.lineTo(px(d), py(v))
            }
            drawPath(caminho, cor, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        pontos.forEach { (d, v) -> drawCircle(cor, 4.dp.toPx(), Offset(px(d), py(v))) }

        val t1 = medidor.measure(pontos.first().first.fmt(), estilo)
        if (maxX == minX) {
            drawText(t1, topLeft = Offset(esq + w / 2 - t1.size.width / 2f, size.height - t1.size.height))
        } else {
            drawText(t1, topLeft = Offset(esq, size.height - t1.size.height))
            val t2 = medidor.measure(pontos.last().first.fmt(), estilo)
            drawText(t2, topLeft = Offset(esq + w - t2.size.width, size.height - t2.size.height))
        }
    }
}

/** Barras com os dias treinados por semana; vermelho quando a meta foi batida. */
@Composable
fun GraficoSemanas(semanas: List<Pair<LocalDate, Int>>, meta: Int, modifier: Modifier = Modifier) {
    val corMeta = MaterialTheme.colorScheme.primary
    val corAbaixo = MaterialTheme.colorScheme.outline
    val corLinha = MaterialTheme.colorScheme.onSurfaceVariant
    val estilo = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val medidor = rememberTextMeasurer()

    Canvas(modifier.fillMaxWidth().height(180.dp)) {
        val sup = 18.dp.toPx()
        val inf = 20.dp.toPx()
        val h = size.height - sup - inf
        val n = semanas.size.coerceAtLeast(1)
        val slot = size.width / n
        val larg = slot * 0.55f
        val maxV = 7f
        val base = sup + h

        drawLine(corAbaixo, Offset(0f, base), Offset(size.width, base), 1.dp.toPx())
        val yMeta = sup + h * (1f - meta / maxV)
        drawLine(
            corLinha,
            Offset(0f, yMeta),
            Offset(size.width, yMeta),
            1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
        )

        semanas.forEachIndexed { i, (inicio, qtd) ->
            val x = slot * i + (slot - larg) / 2
            val alt = h * qtd / maxV
            if (qtd > 0) {
                drawRoundRect(
                    if (qtd >= meta) corMeta else corAbaixo,
                    topLeft = Offset(x, base - alt),
                    size = Size(larg, alt),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
            }
            val tv = medidor.measure(qtd.toString(), estilo)
            drawText(tv, topLeft = Offset(x + larg / 2 - tv.size.width / 2f, base - alt - tv.size.height - 2.dp.toPx()))
            val tl = medidor.measure(inicio.fmtCurto(), estilo)
            drawText(tl, topLeft = Offset(slot * i + slot / 2 - tl.size.width / 2f, size.height - tl.size.height))
        }
    }
}
