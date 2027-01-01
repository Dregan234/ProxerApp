@file:Suppress("FunctionNaming")

package me.proxer.tv.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import me.proxer.tv.ui.theme.ProxerSurfaceElevated

@Composable
fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(1300, easing = LinearEasing)),
        label = "shimmerProgress"
    )
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = ProxerSurfaceElevated
    val sweep = progress * 2200f - 600f

    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(sweep, 0f),
        end = Offset(sweep + 520f, 0f)
    )
}

@Composable
fun TvSkeletonBox(
    modifier: Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    brush: Brush = rememberShimmerBrush()
) {
    Box(modifier = modifier.clip(shape).background(brush, shape))
}

@Composable
fun TvSkeletonPosterCard(
    modifier: Modifier = Modifier,
    width: Dp = 136.dp,
    fillWidth: Boolean = false,
    brush: Brush = rememberShimmerBrush()
) {
    Column(modifier = if (fillWidth) modifier.fillMaxWidth() else modifier.width(width)) {
        TvSkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
            shape = RoundedCornerShape(12.dp),
            brush = brush
        )
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp)) {
            TvSkeletonBox(
                modifier = Modifier.fillMaxWidth(0.86f).height(14.dp),
                shape = RoundedCornerShape(5.dp),
                brush = brush
            )
            Spacer(Modifier.height(6.dp))
            TvSkeletonBox(
                modifier = Modifier.fillMaxWidth(0.55f).height(14.dp),
                shape = RoundedCornerShape(5.dp),
                brush = brush
            )
            Spacer(Modifier.height(8.dp))
            TvSkeletonBox(
                modifier = Modifier.fillMaxWidth(0.5f).height(12.dp),
                shape = RoundedCornerShape(5.dp),
                brush = brush
            )
        }
    }
}

@Composable
fun TvSkeletonRow(
    modifier: Modifier = Modifier,
    cardWidth: Dp = 136.dp,
    cards: Int = 6
) {
    val brush = rememberShimmerBrush()
    Column(modifier = modifier) {
        TvSkeletonBox(
            modifier = Modifier.padding(horizontal = 36.dp).width(190.dp).height(22.dp),
            shape = RoundedCornerShape(6.dp),
            brush = brush
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth().clipToBounds().padding(horizontal = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            repeat(cards) {
                TvSkeletonPosterCard(width = cardWidth, brush = brush)
            }
        }
    }
}

@Composable
fun TvPosterGridSkeleton(
    columns: Int,
    rows: Int,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 0.dp
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier.padding(horizontal = horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                repeat(columns) {
                    TvSkeletonPosterCard(
                        modifier = Modifier.weight(1f),
                        fillWidth = true,
                        brush = brush
                    )
                }
            }
        }
    }
}

@Composable
fun TvEpisodeGridSkeleton(
    columns: Int,
    rows: Int,
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(columns) {
                    TvSkeletonBox(
                        modifier = Modifier.weight(1f).height(88.dp),
                        shape = RoundedCornerShape(12.dp),
                        brush = brush
                    )
                }
            }
        }
    }
}

@Composable
fun TvListRowSkeleton(
    modifier: Modifier = Modifier,
    showPoster: Boolean = true
) {
    val brush = rememberShimmerBrush()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showPoster) {
                TvSkeletonBox(
                    modifier = Modifier.width(64.dp).height(88.dp),
                    shape = RoundedCornerShape(8.dp),
                    brush = brush
                )
            } else {
                TvSkeletonBox(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    brush = brush
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                TvSkeletonBox(
                    modifier = Modifier.fillMaxWidth(0.5f).height(16.dp),
                    shape = RoundedCornerShape(5.dp),
                    brush = brush
                )
                Spacer(Modifier.height(10.dp))
                TvSkeletonBox(
                    modifier = Modifier.fillMaxWidth(0.3f).height(12.dp),
                    shape = RoundedCornerShape(5.dp),
                    brush = brush
                )
            }
        }
    }
}
