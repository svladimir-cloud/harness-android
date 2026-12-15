package ru.harness.dela

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Настройки записи, которые владелец может задать сам (иначе решает сервер):
// 💡 — это идея (выключено — дело), сфера — одним касанием из ленты.
data class CaptureChoice(val idea: Boolean = false, val sphere: String? = null) {
    val asKind: String? get() = if (idea) "idea" else "task"
}

@Composable
fun CaptureOptions(choice: CaptureChoice, labels: List<String>, onChange: (CaptureChoice) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = choice.idea,
            onClick = { onChange(choice.copy(idea = !choice.idea)) },
            label = { Text(if (choice.idea) "💡 Идея" else "💡") }
        )
        Spacer(Modifier.width(2.dp))
        FilterChip(selected = choice.sphere == null, onClick = { onChange(choice.copy(sphere = null)) }, label = { Text("Авто") })
        // Выбранная сфера — сразу после «Авто», чтобы её было видно без прокрутки.
        val ordered = choice.sphere?.let { sel -> listOf(sel) + labels.filter { it != sel } } ?: labels
        for (l in ordered) {
            FilterChip(
                selected = choice.sphere == l,
                onClick = { onChange(choice.copy(sphere = if (choice.sphere == l) null else l)) },
                leadingIcon = { Box(Modifier.width(8.dp).height(8.dp).background(SphereColors.of(l, null), RoundedCornerShape(4.dp))) },
                label = { Text(l) }
            )
        }
    }
}

@Composable
fun CaptureHint(choice: CaptureChoice) {
    val what = if (choice.idea) "идея" else "дело"
    val where = choice.sphere ?: "сферу определю сам"
    Text("Запишу как: $what · $where", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(start = 4.dp))
}
