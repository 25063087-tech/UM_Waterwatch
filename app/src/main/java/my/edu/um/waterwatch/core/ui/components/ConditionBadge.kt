package my.edu.um.waterwatch.core.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.SiteCondition

/** The condition colour used by [ConditionBadge] and the map pins (FR4.1). */
fun SiteCondition.badgeColour(): Color = when (this) {
    SiteCondition.GOOD -> Color(0xFF2E7D32)
    SiteCondition.WATCH -> Color(0xFFF9A825)
    SiteCondition.CONCERN -> Color(0xFFC62828)
    SiteCondition.NO_DATA -> Color(0xFF757575)
}

/** The condition's name, for example "Watch", in English or Malay. */
@StringRes
fun SiteCondition.labelRes(): Int = when (this) {
    SiteCondition.GOOD -> R.string.site_good
    SiteCondition.WATCH -> R.string.site_watch
    SiteCondition.CONCERN -> R.string.site_concern
    SiteCondition.NO_DATA -> R.string.site_no_data
}

private fun SiteCondition.icon(): ImageVector = when (this) {
    SiteCondition.GOOD -> Icons.Filled.CheckCircle
    SiteCondition.WATCH -> Icons.Filled.Info
    SiteCondition.CONCERN -> Icons.Filled.Warning
    SiteCondition.NO_DATA -> Icons.Filled.Close
}

@Composable
fun ConditionBadge(condition: SiteCondition, modifier: Modifier = Modifier) {
    val label = condition.labelRes()
    val icon = condition.icon()
    val background = condition.badgeColour()
    val foreground = if (condition == SiteCondition.WATCH) Color.Black else Color.White
    Surface(modifier = modifier, shape = CircleShape, color = background, contentColor = foreground) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        }
    }
}
