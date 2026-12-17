package my.edu.um.waterwatch.sites.page

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.ui.components.ChoiceChip
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SiteTrendsChart(weeks: List<WeekTrend>) {
    var metric by rememberSaveable { mutableStateOf(TrendMetric.LITTER) }
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    val percentFormat = NumberFormat.getPercentInstance(locale)

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.site_trends_period), style = MaterialTheme.typography.bodyMedium)
            if (weeks.none { it.observations > 0 }) {
                Text(stringResource(R.string.site_no_trends))
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TrendMetric.entries.forEach { option ->
                        ChoiceChip(stringResource(option.label()), metric == option) { metric = option }
                    }
                }
                Text(stringResource(metric.explanation()), style = MaterialTheme.typography.bodySmall)
                weeks.forEach { week ->
                    val date = dateFormat.format(week.start)
                    if (week.observations == 0) {
                        Text(
                            stringResource(R.string.site_week_empty, date),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        val count = week.count(metric)
                        val fraction = count.toFloat() / week.observations
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                stringResource(
                                    R.string.site_week_value, date, count, week.observations,
                                    percentFormat.format(fraction.toDouble()),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            // The adjacent label exposes the exact numerator, denominator and percentage.
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                            )
                        }
                    }
                }
            }
        }
    }
}

@StringRes
private fun TrendMetric.label(): Int = when (this) {
    TrendMetric.LITTER -> R.string.checklist_litter
    TrendMetric.CLOUDY_WATER -> R.string.checklist_clarity
    TrendMetric.ALGAE -> R.string.checklist_algae
}

@StringRes
private fun TrendMetric.explanation(): Int = when (this) {
    TrendMetric.LITTER -> R.string.site_metric_litter
    TrendMetric.CLOUDY_WATER -> R.string.site_metric_clarity
    TrendMetric.ALGAE -> R.string.site_metric_algae
}
