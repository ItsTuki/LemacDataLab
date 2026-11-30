package com.losk.lemacdatalab.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Dibuja una o más series diarias. Cada valor null es un día SIN registro:
 * no se dibuja punto y la línea se corta (nunca se muestra como 0 = «sin síntomas»).
 *
 * @param minimo / maximo rango del eje vertical (0..4, o −4..4 en Ánimo).
 */
@Composable
fun GraficoLineas(
    series: List<Pair<List<Int?>, Color>>,
    minimo: Int,
    maximo: Int,
    descripcion: String,
    modifier: Modifier = Modifier
) {
    val colorGuia = MaterialTheme.colorScheme.outlineVariant
    val colorCero = MaterialTheme.colorScheme.outline
    Canvas(modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = descripcion }) {
        val margen = 6.dp.toPx()
        val ancho = size.width - margen * 2
        val alto = size.height - margen * 2
        val rango = (maximo - minimo).toFloat()

        fun y(valor: Int) = margen + (maximo - valor) / rango * alto

        // Líneas guía horizontales, una por cada valor de la escala.
        for (v in minimo..maximo) {
            val color = if (v == 0 && minimo < 0) colorCero else colorGuia
            drawLine(color, Offset(margen, y(v)), Offset(margen + ancho, y(v)), if (v == 0 && minimo < 0) 2f else 1f)
        }

        for ((valores, color) in series) {
            dibujarSerie(valores, color, margen, ancho, ::y)
        }
    }
}

private fun DrawScope.dibujarSerie(valores: List<Int?>, color: Color, margen: Float, ancho: Float, y: (Int) -> Float) {
    if (valores.isEmpty()) return
    val paso = if (valores.size == 1) 0f else ancho / (valores.size - 1)
    fun x(i: Int) = if (valores.size == 1) margen + ancho / 2 else margen + i * paso

    for (i in 1 until valores.size) {
        val anterior = valores[i - 1]
        val actual = valores[i]
        // Solo se unen dos días consecutivos que tienen registro.
        if (anterior != null && actual != null) {
            drawLine(color, Offset(x(i - 1), y(anterior)), Offset(x(i), y(actual)), 3f)
        }
    }
    valores.forEachIndexed { i, v ->
        if (v != null) drawCircle(color, 4.dp.toPx(), Offset(x(i), y(v)))
    }
}

@Composable
fun Leyenda(texto: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(texto, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.width(8.dp))
    }
}
