package my.edu.um.waterwatch.wildlife.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import my.edu.um.waterwatch.core.ui.components.PictureTile
import my.edu.um.waterwatch.wildlife.model.WildlifeSpecies

private const val TILES_PER_ROW = 3

/**
 * Single-choice species picture tiles in a grid. Reuses the FR2.1
 * [PictureTile], so selection is shown by a check badge, a thicker border and
 * bold text, not by colour alone.
 */
@Composable
fun SpeciesGrid(
    species: List<WildlifeSpecies>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        species.chunked(TILES_PER_ROW).forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { option ->
                    PictureTile(
                        label = stringResource(option.nameRes),
                        selected = option.id == selectedId,
                        onClick = { onSelect(option.id) },
                        enabled = enabled,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        illustration = { SpeciesIllustrationImage(option.illustration, it) },
                    )
                }
                // Keep tiles in a short last row the same width as the others.
                repeat(TILES_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
