package com.rajotiya.mytestapp.primegrid

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.abs

// ---------------------------------------------------------------------------
// Tunable constants
// ---------------------------------------------------------------------------

/** Scale of the card that is currently in focus (1.05 = 5% bigger). */
private const val FOCUSED_SCALE = 1.10f

/** Scale of cards that are not in focus. */
private const val UNFOCUSED_SCALE = 1.0f

/** Width of each card. Anything left over on the screen becomes the "peek". */
private val CardWidth = 260.dp

/** Gap between cards. */
private val CardSpacing = 24.dp

// ---------------------------------------------------------------------------
// Simple data model for the demo
// ---------------------------------------------------------------------------

data class CardItem(val title: String, val subtitle: String)

// ---------------------------------------------------------------------------
// Public composable: use this in your screen
// ---------------------------------------------------------------------------

/**
 * Horizontal carousel where:
 *  1. The focused (centered) card is scaled up by 5%.
 *  2. Neighbouring cards peek in from the left and right edges.
 *
 * How the peek works:
 *  HorizontalPager normally makes each page fill the full width. We instead
 *  give the pager a fixed [pageSize] (CardWidth) and add horizontal
 *  contentPadding so the first/last card can still sit in the center.
 *  The space around the centered card is where neighbours show up.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusCardCarousel(
    items: List<CardItem>,
    modifier: Modifier = Modifier,
    onCardClick: (CardItem) -> Unit = {}
) {
    // Remembers which page is selected and the live scroll position.
    val pagerState = rememberPagerState(pageCount = { items.size })

    // Screen width is needed to compute how much padding centers a card.
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp

    // Padding on each side = (screen width - card width) / 2.
    // This centers the focused card and exposes equal "peeks" on both sides.
    val sidePadding = centeringPadding(screenWidth, CardWidth)

    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxWidth(),
        // Gives each page a fixed width instead of full-screen width.
        pageSize = androidx.compose.foundation.pager.PageSize.Fixed(CardWidth),
        // Space reserved at the start/end so first and last cards can center.
        contentPadding = PaddingValues(horizontal = sidePadding),
        // Gap between cards.
        pageSpacing = CardSpacing,
        // Snap to the nearest card when the user lifts their finger.
        flingBehavior = PagerDefaults.flingBehavior(
            state = pagerState,
            pagerSnapDistance = PagerSnapDistance.atMost(1) // move 1 card per fling
        ),
        // Keeps vertically-tall cards aligned nicely.
        verticalAlignment = Alignment.CenterVertically
    ) { page ->
        FocusCard(
            item = items[page],
            page = page,
            pagerState = pagerState,
            onClick = { onCardClick(items[page]) }
        )
    }
}

// ---------------------------------------------------------------------------
// A single card with the scale animation applied
// ---------------------------------------------------------------------------

/**
 * Draws one card and scales it based on how close it is to the center.
 *
 * The scale is driven directly by scroll position (not by a separate
 * animation), so the zoom follows the user's finger smoothly while dragging.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FocusCard(
    item: CardItem,
    page: Int,
    pagerState: PagerState,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .graphicsLayer {
                // graphicsLayer runs at draw time, so scale changes during
                // scrolling don't trigger recomposition (cheap and smooth).
                val distance = pagerState.distanceToPage(page)

                // distance = 0 -> focused, distance >= 1 -> fully unfocused.
                // lerp blends between the two scales based on that distance.
                val scale = lerp(
                    start = FOCUSED_SCALE,
                    stop = UNFOCUSED_SCALE,
                    fraction = distance.coerceIn(0f, 1f)
                )
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            androidx.compose.foundation.layout.Column {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/**
 * Returns how far a page is from the center of the pager, in "pages".
 *
 *  - 0.0 -> the page is exactly centered (focused)
 *  - 0.5 -> the page is halfway between focused and its neighbour
 *  - 1.0 -> the page is one full card away from center
 *
 * currentPage is the page nearest to center; currentPageOffsetFraction is
 * how far the user has dragged away from it (-0.5..0.5). Combining both
 * gives a continuous value for every page while scrolling.
 */
@OptIn(ExperimentalFoundationApi::class)
private fun PagerState.distanceToPage(page: Int): Float {
    return abs((currentPage - page) + currentPageOffsetFraction)
}

/**
 * Horizontal padding needed to center a card of [cardWidth] on a screen of
 * [screenWidth]. Never returns a negative value.
 */
private fun centeringPadding(screenWidth: Dp, cardWidth: Dp): Dp {
    return ((screenWidth - cardWidth) / 2).coerceAtLeast(0.dp)
}

// ---------------------------------------------------------------------------
// Usage example
// ---------------------------------------------------------------------------

@Preview
@Composable
fun CarouselDemoScreen() {
    val items = List(8) { index ->
        CardItem(title = "Card ${index + 1}", subtitle = "Swipe to see more")
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        FocusCardCarousel(items = items)
    }
}