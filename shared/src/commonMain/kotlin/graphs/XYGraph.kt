package fi.tuska.beerclock.graphs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.koalaplot.core.style.KoalaPlotTheme
import io.github.koalaplot.core.util.VerticalRotation
import io.github.koalaplot.core.util.rotateVertically
import io.github.koalaplot.core.xygraph.AxisContent
import io.github.koalaplot.core.xygraph.GridStyle
import io.github.koalaplot.core.xygraph.TickPosition
import io.github.koalaplot.core.xygraph.XYGraphScope
import io.github.koalaplot.core.xygraph.rememberAxisStyle
import io.github.koalaplot.core.xygraph.XYGraph as KoalaXYGraph

@Composable
fun XYGraph(
    graph: GraphDefinition,
    modifier: Modifier = Modifier,
    showYGridLines: Boolean = false,
    content: @Composable XYGraphScope<Float, Float>.() -> Unit,
) {
    val labelColor = graphLabelColor()
    val gridColor = gridLineColor()
    KoalaXYGraph(
        graph.xAxisModel,
        graph.yAxisModel,
        modifier = modifier,
        xAxisContent = AxisContent(
            style = rememberAxisStyle(
                color = gridColor,
                labelRotation = 90,
                tickPosition = TickPosition.Outside,
                lineWidth = 0.dp
            ),
            labels = {
                Text(
                    graph.formatXLabel(it),
                    color = labelColor,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(end = 2.dp),
                )
            },
            title = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Text(
                        graph.xTitle,
                        color = labelColor,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = KoalaPlotTheme.sizes.gap),
                    )
                }
            },
        ),
        yAxisContent = AxisContent(
            style = rememberAxisStyle(
                color = gridColor,
            ),
            labels = {
                Text(
                    graph.formatYLabel(it),
                    color = labelColor,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .rotateVertically(VerticalRotation.COUNTER_CLOCKWISE)
                        .padding(bottom = KoalaPlotTheme.sizes.gap)
                )
            },
            title = {
                Text(
                    graph.yTitle,
                    color = labelColor,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .rotateVertically(VerticalRotation.COUNTER_CLOCKWISE),
                )
            },
        ),
        gridStyle = GridStyle(
            horizontalMajorStyle = KoalaPlotTheme.axis.majorGridlineStyle,
            horizontalMinorStyle = KoalaPlotTheme.axis.minorGridlineStyle,
            verticalMajorStyle = if (showYGridLines) KoalaPlotTheme.axis.majorGridlineStyle else NoLine,
            verticalMinorStyle = if (showYGridLines) KoalaPlotTheme.axis.minorGridlineStyle else NoLine,
        ),
        content = content
    )
}
