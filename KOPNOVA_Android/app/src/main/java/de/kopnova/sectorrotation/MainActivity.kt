package de.kopnova.sectorrotation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

private val BG = Color(0xFF0B1524)
private val PANEL = Color(0xFF122236)
private val BAR_BG = Color(0xFF192C40)
private val FG = Color(0xFFE5EDF7)
private val CYAN = Color(0xFF56D9ED)
private val GREEN = Color(0xFF35C995)
private val RED = Color(0xFFEF6978)
private val BTN = Color(0xFF153B52)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SectorScreen() }
    }
}

@Composable
fun SectorScreen(vm: SectorViewModel = viewModel()) {
    val ui by vm.state.collectAsStateWithLifecycle()
    Column(
        Modifier
            .fillMaxSize()
            .background(BG)
            .systemBarsPadding()
            .padding(horizontal = 12.dp)
    ) {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.kopnova_logo),
                contentDescription = "KOPNOVA",
                modifier = Modifier.size(40.dp)
            )
            Text(
                "KOPNOVA / SEKTOREN",
                color = CYAN, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 10.dp)
            )
        }
        Button(
            onClick = { vm.refresh() },
            enabled = !ui.loading,
            colors = ButtonDefaults.buttonColors(containerColor = BTN, contentColor = FG, disabledContainerColor = BTN.copy(alpha = .5f), disabledContentColor = FG.copy(alpha = .6f)),
            shape = RoundedCornerShape(4.dp)
        ) { Text("Aktualisieren") }

        Text(ui.status, color = FG, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))

        val rows = if (ui.data.isEmpty()) SECTORS.keys.map { SectorResult(it, null, "", "") } else ui.data
        val scale = max(rows.maxOf { abs(it.value ?: 0.0) }, 0.1)

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            rows.forEach { SectorRow(it, scale, Modifier.weight(1f)) }
        }

        Text(
            "Yahoo Finance · 5 Handelstage · alle 12 Std.\nETF-Kursentwicklung, kein direkter Kapitalfluss",
            color = FG, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
    }
}

@Composable
private fun SectorRow(item: SectorResult, scale: Double, modifier: Modifier) {
    val v = item.value
    val color = if (v == null) FG else if (v >= 0) GREEN else RED
    Row(
        modifier.fillMaxWidth().background(PANEL).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(SECTORS[item.symbol] ?: item.symbol, color = FG, fontSize = 13.sp, modifier = Modifier.width(110.dp), maxLines = 2)
        Canvas(Modifier.weight(1f).height(20.dp).padding(horizontal = 6.dp)) {
            drawRect(BAR_BG, size = size)
            val mid = size.width / 2f
            drawLine(FG, Offset(mid, 0f), Offset(mid, size.height), strokeWidth = 2f)
            if (v != null) {
                val x = (mid * v / scale).toFloat()
                val left = minOf(mid, mid + x)
                val right = maxOf(mid, mid + x)
                drawRect(color, topLeft = Offset(left, 3f), size = Size(right - left, size.height - 6f))
            }
        }
        Text(
            if (v == null) "–" else String.format(Locale.GERMANY, "%+.2f %%", v),
            color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End, modifier = Modifier.width(78.dp)
        )
    }
}
