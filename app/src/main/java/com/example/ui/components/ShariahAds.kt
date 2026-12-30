package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.InStreamAdConfig
import com.example.model.VideoPost
import com.example.ui.theme.GlacierPearl
import com.example.ui.theme.LiquidChampagne

/**
 * Shariah-compliant ad category allowlist for video-stream-only placements.
 * Strictly prohibits gambling, alcohol, interest-based finance, adult content,
 * and deceptive promotions.
 */
enum class HalalAdCategory(val label: String) {
    EDUCATION("Education"),
    BOOKS("Books"),
    CHARITY("Charity"),
    HALAL_TECH("Productivity"),
}

/**
 * Supported Shariah-compliant video ad network slots.
 * Neither network publishes a public Maven SDK; plug publisher feed URLs or
 * placement IDs into Firestore (`adConfig/main`) to activate live VAST/JSON feeds.
 */
enum class InStreamAdNetwork(val displayName: String) {
    KAHF_ADS("Kahf Ads"),
    MUSLIM_ADS("Muslim Ads Network"),
}

@Immutable
data class InStreamAdCreative(
    val id: String,
    val network: InStreamAdNetwork,
    val sponsorName: String,
    val headline: String,
    val body: String,
    val ctaLabel: String,
    val category: HalalAdCategory,
    val durationSeconds: Int = 15,
    val placementId: String = "",
    val feedUrl: String = "",
    val streamVideoUrl: String? = null,
)

/**
 * Ready-to-connect video stream ad provider contract.
 * Swap in a VAST/JSON network client here without touching any player UI.
 */
interface InStreamAdProvider {
    fun resolveCreatives(config: InStreamAdConfig): List<InStreamAdCreative>
}

object DefaultHalalStreamAdProvider : InStreamAdProvider {
    private val catalog = listOf(
        InStreamAdCreative(
            id = "kahf_edu_1",
            network = InStreamAdNetwork.KAHF_ADS,
            sponsorName = "Noor Academy",
            headline = "Master Video Editing & Storytelling",
            body = "Family-safe creative courses vetted for ethical, distraction-free learning.",
            ctaLabel = "Learn More",
            category = HalalAdCategory.EDUCATION,
            durationSeconds = 15,
        ),
        InStreamAdCreative(
            id = "muslim_books_1",
            network = InStreamAdNetwork.MUSLIM_ADS,
            sponsorName = "Bayt Books",
            headline = "Curated Digital Library for Creators",
            body = "Inspiring biographies, design craft, and ethical business reads.",
            ctaLabel = "Explore Library",
            category = HalalAdCategory.BOOKS,
            durationSeconds = 15,
        ),
        InStreamAdCreative(
            id = "kahf_tech_2",
            network = InStreamAdNetwork.KAHF_ADS,
            sponsorName = "Qalam Studio",
            headline = "Clean Productivity Tools for Teams",
            body = "Privacy-first planning workflows built for focused creative studios.",
            ctaLabel = "See Details",
            category = HalalAdCategory.HALAL_TECH,
            durationSeconds = 12,
        ),
        InStreamAdCreative(
            id = "muslim_charity_2",
            network = InStreamAdNetwork.MUSLIM_ADS,
            sponsorName = "Rahma Relief",
            headline = "Support Clean Water Initiatives",
            body = "Verified community impact updates with 100% transparent reporting.",
            ctaLabel = "View Impact",
            category = HalalAdCategory.CHARITY,
            durationSeconds = 15,
        ),
    )

    override fun resolveCreatives(config: InStreamAdConfig): List<InStreamAdCreative> {
        if (!config.adsEnabled) return emptyList()
        return catalog.filter { creative ->
            when (creative.network) {
                InStreamAdNetwork.KAHF_ADS -> config.kahfAdsEnabled
                InStreamAdNetwork.MUSLIM_ADS -> config.muslimAdsEnabled
            }
        }.map { creative ->
            when (creative.network) {
                InStreamAdNetwork.KAHF_ADS -> creative.copy(
                    placementId = config.kahfPlacementId,
                    feedUrl = config.kahfFeedUrl,
                )
                InStreamAdNetwork.MUSLIM_ADS -> creative.copy(
                    placementId = config.muslimAdsPlacementId,
                    feedUrl = config.muslimAdsFeedUrl,
                )
            }
        }
    }
}

/**
 * Sealed feed model for the VerticalPager video stream ONLY.
 * Zero ad items are ever emitted outside VideoViewerOverlay.
 */
sealed interface StreamFeedItem {
    val itemKey: String

    @Immutable
    data class VideoItem(val video: VideoPost) : StreamFeedItem {
        override val itemKey: String = "video_${video.id}"
    }

    @Immutable
    data class InStreamAdItem(
        val slotId: String,
        val creative: InStreamAdCreative,
        val skipDelaySeconds: Int,
    ) : StreamFeedItem {
        override val itemKey: String = "instream_ad_$slotId"
    }
}

/**
 * Inserts full-screen in-stream Shorts ad items strictly inside the vertical video feed
 * after every `config.shortsAdInterval` videos.
 */
fun buildShortsStreamWithInStreamAds(
    videos: List<VideoPost>,
    config: InStreamAdConfig,
    provider: InStreamAdProvider = DefaultHalalStreamAdProvider,
): List<StreamFeedItem> {
    val creatives = provider.resolveCreatives(config)
    val interval = config.shortsAdInterval.coerceIn(1, 20)
    if (creatives.isEmpty() || videos.size < interval) {
        return videos.map { StreamFeedItem.VideoItem(it) }
    }

    val result = ArrayList<StreamFeedItem>(videos.size + (videos.size / interval))
    var adIndex = 0
    videos.forEachIndexed { index, video ->
        result.add(StreamFeedItem.VideoItem(video))
        val position = index + 1
        val shouldInsert = position % interval == 0 && position < videos.size
        if (shouldInsert) {
            val creative = creatives[adIndex % creatives.size]
            result.add(
                StreamFeedItem.InStreamAdItem(
                    slotId = "slot_${position}_${creative.id}",
                    creative = creative,
                    skipDelaySeconds = config.adSkipDelaySeconds.coerceIn(0, 15),
                ),
            )
            adIndex++
        }
    }
    return result
}

private val ShortsAdBackdrop = Brush.verticalGradient(
    colors = listOf(Color(0xFF0A1224), Color(0xFF14213B), Color(0xFF090C14)),
)
private val ShortsAdProgressBrush = Brush.horizontalGradient(
    colors = listOf(LiquidChampagne, GlacierPearl),
)

/**
 * Full-screen in-stream ad page displayed strictly inside the Shorts VerticalPager.
 * Supports vertical swipe-away, tap-to-pause/resume, timed Skip button, and halal network badges.
 */
@Composable
fun InStreamShortsAdPage(
    adItem: StreamFeedItem.InStreamAdItem,
    isActivePage: Boolean,
    onSkipOrComplete: () -> Unit,
    onCloseViewer: () -> Unit,
    onCtaClick: (InStreamAdCreative) -> Unit,
) {
    val creative = adItem.creative
    var isPlaying by remember(adItem.slotId) { mutableStateOf(true) }
    val playActive = isPlaying && isActivePage

    val totalMs = (creative.durationSeconds.coerceAtLeast(5) * 1000)
    val progress = remember(adItem.slotId) { Animatable(0f) }

    LaunchedEffect(adItem.slotId, playActive) {
        if (playActive && progress.value < 1f) {
            val remaining = (1f - progress.value).coerceAtLeast(0.01f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = (totalMs * remaining).toInt().coerceAtLeast(50),
                    easing = LinearEasing,
                ),
            )
            if (progress.value >= 1f) {
                onSkipOrComplete()
            }
        }
    }

    val elapsedSeconds = (progress.value * creative.durationSeconds).toInt()
    val remainingToSkip = (adItem.skipDelaySeconds - elapsedSeconds).coerceAtLeast(0)
    val canSkip = remainingToSkip == 0

    val categoryIcon: ImageVector = when (creative.category) {
        HalalAdCategory.EDUCATION -> Icons.Rounded.AutoAwesome
        HalalAdCategory.BOOKS -> Icons.Rounded.MenuBook
        else -> Icons.Rounded.VerifiedUser
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShortsAdBackdrop)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { isPlaying = !isPlaying },
            )
            .testTag("instream_shorts_ad_${creative.id}"),
    ) {
        // Subtle ambient center glow ring
        Box(
            modifier = Modifier
                .size(220.dp)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(LiquidChampagne.copy(alpha = 0.08f))
                .border(1.dp, LiquidChampagne.copy(alpha = 0.28f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) categoryIcon else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) creative.category.label else "Resume ad",
                tint = LiquidChampagne,
                modifier = Modifier.size(72.dp),
            )
        }

        // Top stream bar: Network label + Close viewer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xBF0A0D16))
                    .border(1.dp, LiquidChampagne.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = LiquidChampagne,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Ad · ${creative.network.displayName}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = LiquidChampagne,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onCloseViewer,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xBF0A0D16))
                    .border(1.25.dp, Color(0x78FFFFFF), CircleShape)
                    .testTag("instream_ad_close_viewer"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close video viewer",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // Bottom sponsor details & Skip button inside stream bounds
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xCC0A0D16))
                    .border(1.dp, Color(0x45FFFFFF), RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = creative.sponsorName,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = LiquidChampagne,
                        maxLines = 1,
                    )
                    Text(
                        text = "· ${creative.category.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = GlacierPearl,
                        maxLines = 1,
                    )
                }
                Text(
                    text = creative.headline,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = creative.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )

                val slotNote = creative.placementId.ifBlank { "Ready for publisher feed URL / ID" }
                Text(
                    text = "Stream Slot: $slotNote",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { onCtaClick(creative) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LiquidChampagne,
                            contentColor = Color(0xFF0E121B),
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("instream_ad_cta_${creative.id}"),
                    ) {
                        Text(
                            text = creative.ctaLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            maxLines = 1,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (canSkip) Color(0x40FFFFFF) else Color(0x22FFFFFF))
                            .border(
                                1.dp,
                                if (canSkip) Color.White.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.25f),
                                RoundedCornerShape(14.dp),
                            )
                            .clickable(enabled = canSkip, onClick = onSkipOrComplete)
                            .padding(horizontal = 14.dp)
                            .testTag("instream_shorts_skip_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (canSkip) "Skip Ad" else "Skip ${remainingToSkip}s",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White.copy(alpha = if (canSkip) 1f else 0.7f),
                            maxLines = 1,
                        )
                        if (canSkip) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Skip ad",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Progress bar inside Shorts stream
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0x45FFFFFF)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = progress.value.coerceIn(0f, 1f)
                        }
                        .background(ShortsAdProgressBrush),
                )
            }
        }
    }
}

/**
 * In-player mid-roll video ad overlay displayed strictly inside the 16:9 Long-Form Video frame.
 * Pauses the parent video stream until skipped or finished.
 */
@Composable
fun LongFormMidRollAdOverlay(
    creative: InStreamAdCreative,
    skipDelaySeconds: Int,
    isActive: Boolean,
    onFinishOrSkip: () -> Unit,
    onCtaClick: (InStreamAdCreative) -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalMs = creative.durationSeconds.coerceAtLeast(5) * 1000
    val progress = remember(creative.id) { Animatable(0f) }

    LaunchedEffect(creative.id, isActive) {
        if (isActive && progress.value < 1f) {
            val remaining = (1f - progress.value).coerceAtLeast(0.01f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = (totalMs * remaining).toInt().coerceAtLeast(50),
                    easing = LinearEasing,
                ),
            )
            if (progress.value >= 1f) {
                onFinishOrSkip()
            }
        }
    }

    val elapsedSeconds = (progress.value * creative.durationSeconds).toInt()
    val remainingToSkip = (skipDelaySeconds - elapsedSeconds).coerceAtLeast(0)
    val canSkip = remainingToSkip == 0

    Box(
        modifier = modifier
            .background(Color(0xEE090E1B))
            .testTag("long_midroll_ad_overlay"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LiquidChampagne.copy(alpha = 0.2f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = LiquidChampagne,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "Mid-Roll · ${creative.network.displayName}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = LiquidChampagne,
                        maxLines = 1,
                    )
                }

                Text(
                    text = "${(creative.durationSeconds - elapsedSeconds).coerceAtLeast(0)}s left",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.85f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = creative.sponsorName,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = GlacierPearl,
                    maxLines = 1,
                )
                Text(
                    text = creative.headline,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LiquidChampagne)
                            .clickable { onCtaClick(creative) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("midroll_ad_cta"),
                    ) {
                        Text(
                            text = creative.ctaLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color(0xFF0E121B),
                            maxLines = 1,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (canSkip) Color(0x45FFFFFF) else Color(0x24FFFFFF))
                            .border(
                                1.dp,
                                if (canSkip) Color.White.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.25f),
                                RoundedCornerShape(10.dp),
                            )
                            .clickable(enabled = canSkip, onClick = onFinishOrSkip)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("midroll_ad_skip_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (canSkip) "Skip Ad" else "Skip ${remainingToSkip}s",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White.copy(alpha = if (canSkip) 1f else 0.7f),
                            maxLines = 1,
                        )
                        if (canSkip) {
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Skip mid-roll ad",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x45FFFFFF)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                scaleX = progress.value.coerceIn(0f, 1f)
                            }
                            .background(ShortsAdProgressBrush),
                    )
                }
            }
        }
    }
}
