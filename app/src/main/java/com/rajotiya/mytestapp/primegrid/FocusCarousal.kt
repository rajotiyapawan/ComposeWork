package com.rajotiya.mytestapp.primegrid

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.rajotiya.mytestapp.R
import com.rajotiya.mytestapp.aob_revamp.ui.theme.textColorDark
import com.rajotiya.mytestapp.aob_revamp.ui.theme.textColorExtraLight
import com.rajotiya.mytestapp.aob_revamp.ui.theme.textColorLight
import com.rajotiya.mytestapp.utility.getFontFamily
import kotlin.math.abs

// ---------------------------------------------------------------------------
// Public API
// ---------------------------------------------------------------------------

/**
 * A generic horizontal carousel.
 *
 * - The focused (centered) card is scaled up (default 5%).
 * - Neighbouring cards peek in from both sides.
 * - The card UI is NOT defined here: the caller passes it via [cardContent],
 *   so any item type [T] and any card design can be used.
 *
 * @param items         Data to show, one card per item.
 * @param modifier      Modifier for the whole carousel.
 * @param cardWidth     Width of each card. Screen space left over becomes the peek.
 * @param cardSpacing   Gap between cards.
 * @param focusedScale  Scale of the centered card (1.05f = 5% bigger).
 * @param unfocusedScale Scale of all other cards.
 * @param pagerState    Optional. Hoist it to read or control the current page
 *                      from outside (e.g. scrollToPage, show page indicators).
 * @param key           Optional stable key per item, helps Compose when the list changes.
 * @param cardContent   Your custom card UI. Receives the item and its index.
 *                      It fills the card slot (cardWidth x available height),
 *                      so set the height you want inside your own UI.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> FocusCarousel(
    items: List<T>,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 260.dp,
    cardSpacing: Dp = 24.dp,
    focusedScale: Float = 1.1f,
    unfocusedScale: Float = 1.0f,
    pagerState: PagerState = rememberPagerState(pageCount = { items.size }),
    key: ((item: T) -> Any)? = null,
    cardContent: @Composable (item: T, index: Int) -> Unit
) {
    // Screen width is needed to compute the padding that centers a card.
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp

    // Padding on each side = (screen width - card width) / 2.
    // This centers the focused card and exposes equal peeks on both sides.
    val sidePadding = centeringPadding(screenWidth, cardWidth)

    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxWidth(),
        // Fixed page width (instead of full screen) is what creates the peek.
        pageSize = PageSize.Fixed(cardWidth),
        // Space at the start/end so the first and last cards can also center.
        contentPadding = PaddingValues(horizontal = sidePadding),
        pageSpacing = cardSpacing,
        // Snap to the nearest card on release, at most one card per fling.
        flingBehavior = PagerDefaults.flingBehavior(
            state = pagerState,
            pagerSnapDistance = PagerSnapDistance.atMost(1)
        ),
        verticalAlignment = Alignment.CenterVertically,
        // Forward the optional key so item identity survives list changes.
        key = key?.let { keyOf -> { index: Int -> keyOf(items[index]) } }
    ) { page ->
        // The wrapper owns the focus-scale behaviour; the content owns the UI.
        FocusScaleBox(
            page = page,
            pagerState = pagerState,
            focusedScale = focusedScale,
            unfocusedScale = unfocusedScale
        ) {
            cardContent(items[page], page)
        }
    }
}

// ---------------------------------------------------------------------------
// Internal building blocks
// ---------------------------------------------------------------------------

/**
 * Wraps any content and scales it based on how close its page is to center.
 *
 * The scale is read inside graphicsLayer, which runs at draw time. That means
 * scrolling updates the scale without recomposing, so it stays smooth, and
 * the zoom follows the user's finger while dragging.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FocusScaleBox(
    page: Int,
    pagerState: PagerState,
    focusedScale: Float,
    unfocusedScale: Float,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                // 0 = focused, 1 or more = fully unfocused.
                val distance = pagerState.distanceToPage(page).coerceIn(0f, 1f)

                // Blend between the two scales based on that distance.
                val scale = lerp(focusedScale, unfocusedScale, distance)
                scaleX = scale
                scaleY = scale
            }
    ) {
        content()
    }
}

/**
 * How far a page is from the center of the pager, in "pages".
 *
 *  - 0.0 -> exactly centered (focused)
 *  - 0.5 -> halfway between focused and its neighbour
 *  - 1.0 -> one full card away from center
 *
 * currentPage is the page nearest to center and currentPageOffsetFraction is
 * how far the user has dragged away from it (-0.5..0.5). Together they give
 * a continuous value for every page while scrolling.
 */
@OptIn(ExperimentalFoundationApi::class)
private fun PagerState.distanceToPage(page: Int): Float {
    return abs((currentPage - page) + currentPageOffsetFraction)
}

/** Horizontal padding that centers a card of [cardWidth] on [screenWidth]. */
private fun centeringPadding(screenWidth: Dp, cardWidth: Dp): Dp {
    return ((screenWidth - cardWidth) / 2).coerceAtLeast(0.dp)
}

// ---------------------------------------------------------------------------
// Usage example (delete or move to your screen)
// ---------------------------------------------------------------------------

/** Example item type. Any type works, the carousel doesn't care. */
data class Course(val id: Int, val title: String, val lessons: Int)

@Preview(showBackground = true, backgroundColor = 0xff161616)
@Composable
fun GenericCarouselDemoScreen() {
    val courses = List(8) { Course(id = it, title = "Course ${it + 1}", lessons = 10 + it) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(color = Color(0xff161616))
            .padding(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Image(painter = painterResource(R.drawable.ic_mb_prime), contentDescription = null)
            Text("MB Prime", fontSize = 18.sp, color = Color.White, fontFamily = getFontFamily(weight = FontWeight.Medium))
        }
        Spacer(Modifier.height(12.dp))
        Text(buildAnnotatedString {
            append("Access Exclusive \n")
            withStyle(
                SpanStyle(
                    fontFamily = getFontFamily(weight = FontWeight.SemiBold, fontStyle = FontStyle.Italic), fontSize = 22.sp, brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xff856220),
                            Color(0xfff1ea82),
                            Color(0xffbf923d),
                            Color(0xfff4e683),
                            Color(0xff4e341b),
                        )
                    )
                )
            ) { append("Owner-Listed ") }
            append("Properties")
        }, fontFamily = getFontFamily(), fontSize = 22.sp, lineHeight = 36.sp, color = Color(0xffe8e8e8), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(32.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(60.dp).height(1.dp).background(brush = Brush.linearGradient(colors = listOf(Color.Transparent, Color(0xffffde82)))))
            Spacer(Modifier.width(12.dp))
            Text("Choose a Plan", color = Color(0xffefd899), fontFamily = getFontFamily(), fontSize = 14.sp)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.width(60.dp).height(1.dp).background(brush = Brush.linearGradient(colors = listOf(Color(0xffffde82), Color.Transparent))))
        }

        Spacer(Modifier.height(30.dp))
        FocusCarousel(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 30.dp),
            items = courses,
            key = { it.id },
            cardWidth = 205.dp
            // Optional tweaks:
            // focusedScale = 1.08f
        ) { course, _ ->
            // Your own card design goes here.
            Card(
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                border = BorderStroke(
                    width = 1.dp, brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White, Color.White, Color(0xff737272), Color.White, Color(0xff757575), Color.White
                        )
                    )
                ),
                colors = CardDefaults.cardColors(containerColor = Color(0xff161616)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(255.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, top = 22.dp, bottom = 16.dp, end = 16.dp),
                    verticalArrangement = Arrangement.Top
                ) {
                    Text("Basic", color = Color.White, fontSize = 20.sp, lineHeight = 25.sp, fontFamily = getFontFamily())
                    Text("Validity: 6 months", color = Color(0xffd7d7d7), fontSize = 10.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("₹899", color = Color.White, fontFamily = getFontFamily(weight = FontWeight.SemiBold), fontSize = 26.sp, lineHeight = 30.sp)
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text("₹1,198", color = textColorExtraLight, fontSize = 10.sp, textDecoration = TextDecoration.LineThrough, lineHeight = 13.sp, fontFamily = getFontFamily())
                            Text(
                                "50% off",
                                color = Color(0xffe8e8e8),
                                fontSize = 10.sp,
                                textDecoration = TextDecoration.LineThrough,
                                lineHeight = 13.sp,
                                fontFamily = getFontFamily(weight = FontWeight.SemiBold)
                            )
                        }
                    }
                    Spacer(Modifier.height(13.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(textColorLight)
                                .padding(3.dp), contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.material3.Icon(Icons.Default.Call, contentDescription = null, tint = Color.White)
                        }
                        Spacer(Modifier.width(5.dp))
                        Text("10 Owner contact details", color = Color(0xffd7d7d7), fontSize = 10.sp, lineHeight = 13.sp, fontFamily = getFontFamily(weight = FontWeight.SemiBold))
                    }
                    Spacer(Modifier.width(3.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(textColorLight)
                                .padding(3.dp), contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.material3.Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                        }
                        Spacer(Modifier.width(5.dp))
                        Text("Access to Prime-exclusive listings", color = Color(0xffd7d7d7), fontSize = 10.sp, lineHeight = 13.sp, fontFamily = getFontFamily(weight = FontWeight.SemiBold))
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(color = Color(0xffe8e8e8), shape = RoundedCornerShape(50))
                            .padding(vertical = 10.dp), contentAlignment = Alignment.Center
                    ) {
                        Text("Get Basic at ₹599", fontSize = 11.sp, color = textColorDark, fontFamily = getFontFamily(weight = FontWeight.SemiBold), lineHeight = 14.sp)
                    }
                }
            }
        }
    }
}