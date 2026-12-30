package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CreatorProfile
import com.example.model.GradePreset
import com.example.model.InStreamAdConfig
import com.example.model.VideoKind
import com.example.model.VideoPost
import com.example.model.formatCompactCount
import com.example.model.formatDuration
import com.example.ui.theme.CrimsonLikeRed
import com.example.ui.theme.GlacierPearl
import com.example.ui.theme.LiquidChampagne
import kotlinx.coroutines.launch

private val ViewerTopScrim = Brush.verticalGradient(
    colors = listOf(Color(0xB8000000), Color.Transparent),
)
private val ViewerBottomScrim = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color(0xE8000000)),
)
private val ViewerRightRailScrim = Brush.horizontalGradient(
    colors = listOf(Color.Transparent, Color(0x9E000000)),
)
private val ScrubberBrush = Brush.horizontalGradient(
    colors = listOf(GlacierPearl, LiquidChampagne),
)
private val LabelTextShadow = Shadow(
    color = Color(0xE6000000),
    offset = Offset(0f, 2f),
    blurRadius = 6f,
)
private val RailDefaultFill = Color(0xBF0A0D16)
private val RailDefaultBorder = Color(0x78FFFFFF)
private val RailLikedFill = Color(0x52E50914)
private val RailLikedBorder = Color(0xE6E50914)
private val RailDeleteTint = Color(0xFFFF6B6B)

/**
 * Full-screen swipeable VerticalPager video feed (TikTok / YouTube Shorts style).
 * Pre-renders 1 adjacent page offscreen backed by TextureEngine RGB_565 bitmaps for
 * instant lag-free scrolling between Shorts & Long Videos.
 */
@Composable
fun VideoViewerOverlay(
    videos: List<VideoPost>,
    activeVideoId: String,
    profile: CreatorProfile,
    isAdmin: Boolean,
    adConfig: InStreamAdConfig,
    isShortsStream: Boolean,
    onActiveVideoChanged: (String) -> Unit,
    onClose: () -> Unit,
    onLikeClick: (String) -> Unit,
    onCommentClick: (String) -> Unit,
    onAddToPlaylistClick: (String) -> Unit,
    onShareClick: (VideoPost) -> Unit,
    onPinClick: (String) -> Unit,
    onDeleteClick: (String) -> Unit,
    onAdCtaClick: (InStreamAdCreative) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)
    if (videos.isEmpty()) return

    val feedItems = remember(videos, adConfig, isShortsStream) {
        if (isShortsStream) {
            buildShortsStreamWithInStreamAds(videos, adConfig)
        } else {
            videos.map { StreamFeedItem.VideoItem(it) }
        }
    }
    val scope = rememberCoroutineScope()

    val initialPage = remember(feedItems.size) {
        feedItems.indexOfFirst {
            it is StreamFeedItem.VideoItem && it.video.id == activeVideoId
        }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { feedItems.size },
    )

    // Keep ViewModel activeVideoId in sync when the user swipes to another video item
    LaunchedEffect(pagerState.settledPage, feedItems.size) {
        val current = feedItems.getOrNull(pagerState.settledPage)
        if (current is StreamFeedItem.VideoItem && current.video.id != activeVideoId) {
            onActiveVideoChanged(current.video.id)
        }
    }

    val midRollCreatives = remember(adConfig) {
        DefaultHalalStreamAdProvider.resolveCreatives(adConfig)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF05070E))
            .testTag("video_viewer_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        VerticalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { index -> feedItems[index].itemKey },
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .testTag("video_vertical_pager"),
        ) { page ->
            when (val item = feedItems[page]) {
                is StreamFeedItem.InStreamAdItem -> {
                    InStreamShortsAdPage(
                        adItem = item,
                        isActivePage = (page == pagerState.settledPage),
                        onSkipOrComplete = {
                            val nextPage = (page + 1).coerceAtMost(feedItems.lastIndex)
                            if (nextPage != page) {
                                scope.launch { pagerState.animateScrollToPage(nextPage) }
                            } else {
                                onClose()
                            }
                        },
                        onCloseViewer = onClose,
                        onCtaClick = onAdCtaClick,
                    )
                }

                is StreamFeedItem.VideoItem -> {
                    val video = item.video
                    val videoOrdinal = remember(video.id, videos) {
                        videos.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
                    }
                    VideoFeedPage(
                        video = video,
                        pageIndex = videoOrdinal,
                        totalPages = videos.size,
                        isActivePage = (page == pagerState.settledPage),
                        profile = profile,
                        isAdmin = isAdmin,
                        adConfig = adConfig,
                        midRollCreatives = midRollCreatives,
                        onAdCtaClick = onAdCtaClick,
                        onClose = onClose,
                        onLikeClick = { onLikeClick(video.id) },
                        onCommentClick = { onCommentClick(video.id) },
                        onAddToPlaylistClick = { onAddToPlaylistClick(video.id) },
                        onShareClick = { onShareClick(video) },
                        onPinClick = { onPinClick(video.id) },
                        onDeleteClick = { onDeleteClick(video.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoFeedPage(
    video: VideoPost,
    pageIndex: Int,
    totalPages: Int,
    isActivePage: Boolean,
    profile: CreatorProfile,
    isAdmin: Boolean,
    adConfig: InStreamAdConfig,
    midRollCreatives: List<InStreamAdCreative>,
    onAdCtaClick: (InStreamAdCreative) -> Unit,
    onClose: () -> Unit,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onShareClick: () -> Unit,
    onPinClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val context = LocalContext.current
    val isLong = video.kind == VideoKind.LONG

    var isPlaying by remember(video.id) { mutableStateOf(true) }
    var activeMidRollAd by remember(video.id) { mutableStateOf<InStreamAdCreative?>(null) }
    var triggeredMidRolls by remember(video.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var midRollSlotIndex by remember(video.id) { mutableStateOf(0) }

    val configuredMidRolls = remember(video.id, video.durationSeconds, adConfig.longVideoMidRollTimestampsSec, midRollCreatives.size) {
        if (!isLong || midRollCreatives.isEmpty()) {
            emptyList()
        } else {
            adConfig.longVideoMidRollTimestampsSec.filter { it in 10 until video.durationSeconds }
        }
    }

    val playActive = isPlaying && isActivePage && activeMidRollAd == null

    val mediaUri = video.mediaUri
    val mainImageRequest = if (mediaUri != null) {
        rememberCrispImageRequest(
            context = context,
            model = mediaUri,
            widthDp = if (isLong) 460.dp else 440.dp,
            heightDp = if (isLong) 260.dp else 780.dp,
        )
    } else {
        null
    }
    val avatarUri = profile.profileImageUri
    val avatarRequest = if (avatarUri != null) {
        rememberCrispImageRequest(
            context = context,
            model = avatarUri,
            widthDp = 50.dp,
            heightDp = 50.dp,
        )
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { isPlaying = !isPlaying },
            ),
    ) {
        if (isLong) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Color(0x45FFFFFF), RoundedCornerShape(18.dp)),
                ) {
                    if (mediaUri != null) {
                        AsyncImage(
                            model = mainImageRequest,
                            contentDescription = video.title,
                            contentScale = ContentScale.Crop,
                            colorFilter = colorFilterForPreset(video.gradePreset),
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        val bmp = remember(video.thumbnailRes, video.gradePreset) {
                            TextureEngine.getThumbnail(context, video.thumbnailRes, video.gradePreset, 720)
                        }
                        Image(
                            bitmap = bmp,
                            contentDescription = video.title,
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // In-player mid-roll ad overlay strictly inside the 16:9 Long-Form Video frame
                    val midRoll = activeMidRollAd
                    if (midRoll != null) {
                        LongFormMidRollAdOverlay(
                            creative = midRoll,
                            skipDelaySeconds = adConfig.adSkipDelaySeconds,
                            isActive = isActivePage,
                            onFinishOrSkip = { activeMidRollAd = null },
                            onCtaClick = onAdCtaClick,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        } else {
            if (mediaUri != null) {
                AsyncImage(
                    model = mainImageRequest,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilterForPreset(video.gradePreset),
                    filterQuality = FilterQuality.High,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val bmp = remember(video.thumbnailRes, video.gradePreset) {
                    TextureEngine.getThumbnail(context, video.thumbnailRes, video.gradePreset, 720)
                }
                Image(
                    bitmap = bmp,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Crisp dark edge scrims so every icon and text stays legible over bright frames
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
                .align(Alignment.TopCenter)
                .background(ViewerTopScrim),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(276.dp)
                .align(Alignment.BottomCenter)
                .background(ViewerBottomScrim),
        )
        Box(
            modifier = Modifier
                .width(96.dp)
                .fillMaxHeight()
                .align(Alignment.CenterEnd)
                .background(ViewerRightRailScrim),
        )

        if (!isPlaying) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(Color(0xC80A0D16))
                    .border(1.5.dp, Color(0x88FFFFFF), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.content_desc_play_pause),
                    tint = Color.White,
                    modifier = Modifier.size(48.dp),
                )
            }
        }

        // Top bar with position indicator so users clearly see they can swipe up/down
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(RailDefaultFill)
                    .border(1.dp, RailDefaultBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "${video.kind.label} ${pageIndex + 1}/$totalPages · ${formatDuration(video.durationSeconds)} · ${formatCompactCount(video.viewCount)} views",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 1,
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(RailDefaultFill)
                    .border(1.25.dp, RailDefaultBorder, CircleShape)
                    .testTag("viewer_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.content_desc_close),
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // Right interaction rail — bold filled high-contrast icons with distinct actions
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 10.dp, bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val avatarMod = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .border(2.dp, LiquidChampagne, CircleShape)
                .clickable(onClick = onClose)
                .testTag("viewer_creator_avatar")
            if (avatarUri != null) {
                AsyncImage(
                    model = avatarRequest,
                    contentDescription = stringResource(R.string.content_desc_avatar),
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    modifier = avatarMod,
                )
            } else {
                val avatarBmp = remember(profile.profileImageRes) {
                    TextureEngine.getThumbnail(context, profile.profileImageRes, GradePreset.NATURAL, 512)
                }
                Image(
                    bitmap = avatarBmp,
                    contentDescription = stringResource(R.string.content_desc_avatar),
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    modifier = avatarMod,
                )
            }

            ViewerRailAction(
                icon = if (video.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                count = formatCompactCount(video.likeCount),
                iconTint = if (video.isLiked) CrimsonLikeRed else Color.White,
                bgColor = if (video.isLiked) RailLikedFill else RailDefaultFill,
                borderColor = if (video.isLiked) RailLikedBorder else RailDefaultBorder,
                contentDescription = stringResource(R.string.content_desc_like),
                testTag = "viewer_like_button",
                onClick = onLikeClick,
            )

            ViewerRailAction(
                icon = Icons.Rounded.ChatBubble,
                count = formatCompactCount(video.commentCount),
                iconTint = Color.White,
                contentDescription = stringResource(R.string.content_desc_comment),
                testTag = "viewer_comment_button",
                onClick = onCommentClick,
            )

            ViewerRailAction(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                count = stringResource(R.string.label_playlist),
                iconTint = GlacierPearl,
                contentDescription = stringResource(R.string.action_add_to_playlist),
                testTag = "viewer_playlist_button",
                onClick = onAddToPlaylistClick,
            )

            ViewerRailAction(
                icon = Icons.Rounded.Share,
                count = formatCompactCount(video.shareCount),
                iconTint = Color.White,
                contentDescription = stringResource(R.string.content_desc_share),
                testTag = "viewer_share_button",
                onClick = onShareClick,
            )

            if (isAdmin) {
                ViewerRailAction(
                    icon = Icons.Rounded.PushPin,
                    count = if (video.isPinned) "Pinned" else "Pin",
                    iconTint = if (video.isPinned) LiquidChampagne else Color.White,
                    contentDescription = stringResource(R.string.content_desc_pin_video),
                    testTag = "viewer_pin_button",
                    onClick = onPinClick,
                )
                ViewerRailAction(
                    icon = Icons.Rounded.Delete,
                    count = "Delete",
                    iconTint = RailDeleteTint,
                    contentDescription = stringResource(R.string.content_desc_delete_video),
                    testTag = "viewer_delete_button",
                    onClick = onDeleteClick,
                )
            }
        }

        // Bottom metadata card
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(start = 14.dp, end = 86.dp, bottom = 32.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xB80A0D16))
                .border(1.dp, Color(0x4AFFFFFF), RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = LiquidChampagne,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = video.caption,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Color.White.copy(alpha = 0.96f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = GlacierPearl,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = video.audioTitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Isolated leaf scrubber bar (triggers mid-rolls cleanly on configured Long-Form timestamps)
        IsolatedPlaybackBar(
            videoId = video.id,
            durationSeconds = video.durationSeconds,
            isPlaying = playActive,
            midRollTimestampsSec = configuredMidRolls,
            onMidRollReached = { markSec ->
                if (markSec !in triggeredMidRolls && midRollCreatives.isNotEmpty()) {
                    triggeredMidRolls = triggeredMidRolls + markSec
                    val creative = midRollCreatives[midRollSlotIndex % midRollCreatives.size]
                    midRollSlotIndex++
                    activeMidRollAd = creative
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun IsolatedPlaybackBar(
    videoId: String,
    durationSeconds: Int,
    isPlaying: Boolean,
    midRollTimestampsSec: List<Int> = emptyList(),
    onMidRollReached: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val safeDuration = durationSeconds.coerceAtLeast(10)
    val progress = remember(videoId) { Animatable(0f) }

    LaunchedEffect(videoId, isPlaying) {
        while (isPlaying) {
            val currentSec = progress.value * safeDuration
            val nextMark = midRollTimestampsSec.firstOrNull { it > currentSec + 0.2f }
            val targetSec = nextMark?.toFloat() ?: safeDuration.toFloat()
            val targetFraction = (targetSec / safeDuration).coerceIn(0f, 1f)
            val remainingFraction = (targetFraction - progress.value).coerceAtLeast(0.001f)
            val durationMs = (safeDuration * 1000f * remainingFraction).toInt().coerceAtLeast(16)

            progress.animateTo(
                targetValue = targetFraction,
                animationSpec = tween(
                    durationMillis = durationMs,
                    easing = LinearEasing,
                ),
            )
            if (nextMark != null) {
                onMidRollReached(nextMark)
                // Pause loop here until parent sets isPlaying = true after ad completes/skips
                return@LaunchedEffect
            }
            if (progress.value >= 1f) {
                progress.snapTo(0f)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0x52FFFFFF)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    scaleX = progress.value.coerceIn(0f, 1f)
                }
                .background(ScrubberBrush),
        )
        // Subtle mid-roll break markers along the long-form progress bar
        midRollTimestampsSec.forEach { sec ->
            val fraction = (sec.toFloat() / safeDuration).coerceIn(0.02f, 0.98f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(LiquidChampagne),
                )
            }
        }
    }
}

@Composable
private fun ViewerRailAction(
    icon: ImageVector,
    count: String,
    iconTint: Color,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    bgColor: Color = RailDefaultFill,
    borderColor: Color = RailDefaultBorder,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(bgColor)
                .border(1.25.dp, borderColor, CircleShape)
                .testTag(testTag),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(27.dp),
            )
        }
        Text(
            text = count,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                shadow = LabelTextShadow,
            ),
            color = Color.White,
            maxLines = 1,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}
