package com.vehiclemanager.app.ui.spend

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.components.VmCard
import com.vehiclemanager.app.ui.theme.NumberStyle
import com.vehiclemanager.domain.logic.Money

/** [years] are newest first. "Previous" goes to an older year. */
@Composable
fun YearSelector(year: Int, years: List<Int>, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val index = years.indexOf(year)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { years.getOrNull(index + 1)?.let(onChange) },
            enabled = index in 0 until years.lastIndex,
            modifier = Modifier.testTag(TestTags.SPEND_YEAR_PREV),
        ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year") }
        Text("$year", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp).testTag(TestTags.SPEND_YEAR))
        IconButton(
            onClick = { years.getOrNull(index - 1)?.let(onChange) },
            enabled = index > 0,
            modifier = Modifier.testTag(TestTags.SPEND_YEAR_NEXT),
        ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year") }
    }
}

@Composable
fun TotalCard(label: String, totalPaise: Long, sub: String, tag: String) {
    VmCard(Modifier.testTag(tag)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(Money.format(totalPaise), style = MaterialTheme.typography.displaySmall.merge(NumberStyle))
        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun BarRow(
    icon: ImageVector?,
    label: String,
    sublabel: String?,
    amountPaise: Long,
    fraction: Float,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val muted = amountPaise == 0L
    val textColor = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Column(modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            icon?.let { Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                sublabel?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text(Money.format(amountPaise), style = MaterialTheme.typography.bodyMedium.merge(NumberStyle), color = textColor)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            if (!muted) {
                Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}

private val MONTH_LETTERS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
private val MONTH_NAMES = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** 12 simple bars. Tapping one shows its amount above the chart. [selected] and [highlight] are 0-based months. */
@Composable
fun MonthBars(byMonth: List<Long>, selected: Int?, highlight: Int?, onSelect: (Int) -> Unit) {
    val max = byMonth.maxOrNull() ?: 0L
    if (max == 0L) {
        Text("No spending this year", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Text(
        selected?.let { "${MONTH_NAMES[it]} · ${Money.format(byMonth[it])}" } ?: "Tap a month",
        style = MaterialTheme.typography.bodyMedium.merge(NumberStyle),
        color = if (selected != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        byMonth.forEachIndexed { i, value ->
            val dimmed = selected != null && selected != i
            val color = MaterialTheme.colorScheme.primary.copy(alpha = if (dimmed) 0.45f else 1f)
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                val fraction = value.toFloat() / max
                Box(
                    Modifier.fillMaxWidth()
                        .height(if (value > 0) (120.dp * fraction).coerceAtLeast(2.dp) else 0.dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(color),
                )
                Text(
                    MONTH_LETTERS[i],
                    style = MaterialTheme.typography.labelSmall,
                    color = if (i == highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
