package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.GradePreset
import com.example.model.Playlist
import com.example.model.ProfileTab
import com.example.model.VideoKind
import com.example.model.VideoPost
import com.example.model.formatCompactCount
import com.example.model.formatDuration
import com.example.ui.theme.LiquidChampagne
import com.example.ui.theme.SatinBronze

// Pre-allocated static border colors & scrim (zero per-item allocations during scroll!)
private val DarkTileBorder = Color(0x33FFFFFF)
private val LightTileBorder = Color(0x428B95AB)
private val BottomTileScrim = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color(0xB0000000)),
)
private val PinnedBadgeBg = Color(0x88000000)
private val PinnedBadgeBorder = Color(0xB3E9D2A8)
private val ViewPillBg = Color(0x70000000)

@Composable
fun colorFilterForPreset(preset: GradePreset): ColorFilter? {
    return remember(preset) {
        when (preset) {
            GradePreset.NATURAL -> null
            GradePreset.NOIR -> ColorFilter.colorMatrix(
                ColorMatrix().apply { setToSaturation(0f) },
            )
            GradePreset.CINEMA_COOL -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.82f, 0f, 0f, 0f, -10f,
                        0f, 1.04f, 0f, 0f, 6f,
                        0f, 0f, 1.22f, 0f, 16f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
            GradePreset.GOLDEN -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        1.14f, 0f, 0f, 0f, 12f,
                        0f, 1.02f, 0f, 0f, 4f,
                        0f, 0f, 0.80f, 0f, -10f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
    }
}

/**
 * Zero-saveLayer GPU textured Short video tile backed by TextureEngine pre-baked bitmaps.
 */
@Composable
fun VideoGridTile(
    video: VideoPost,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tileShape = RoundedCornerShape(14.dp)
    val borderColor = if (isDarkTheme) DarkTileBorder else LightTileBorder

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(tileShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(width = 0.8.dp, color = borderColor, shape = tileShape)
            .clickable(onClick = onClick)
            .testTag("video_tile_${video.id}"),
    ) {
        val mediaUri = video.mediaUri
        if (mediaUri != null) {
            AsyncImage(
                model = rememberCrispImageRequest(context, mediaUri, 152.dp, 203.dp),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilterForPreset(video.gradePreset),
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val bitmap = remember(video.thumbnailRes, video.gradePreset) {
                TextureEngine.getThumbnail(context, video.thumbnailRes, video.gradePreset, 540)
            }
            Image(
                bitmap = bitmap,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .align(Alignment.BottomCenter)
                .background(BottomTileScrim),
        )

        if (video.isPinned) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PinnedBadgeBg)
                    .border(0.75.dp, PinnedBadgeBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 2.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = stringResource(R.string.content_desc_pinned),
                    tint = LiquidChampagne,
                    modifier = Modifier.size(10.dp),
                )
                Text(
                    text = stringResource(R.string.badge_pinned),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ViewPillBg)
                .padding(horizontal = 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = formatCompactCount(video.viewCount),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

/**
 * Zero-saveLayer YouTube-style 16:9 widescreen Long Video card.
 */
@Composable
fun LongVideoCard(
    video: VideoPost,
    creatorName: String,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(20.dp)
    val thumbShape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(shape = cardShape, isDarkTheme = isDarkTheme, elevated = !isDarkTheme)
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("long_video_card_${video.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(thumbShape)
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            val mediaUri = video.mediaUri
            if (mediaUri != null) {
                AsyncImage(
                    model = rememberCrispImageRequest(context, mediaUri, 420.dp, 236.dp),
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilterForPreset(video.gradePreset),
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val bitmap = remember(video.thumbnailRes, video.gradePreset) {
                    TextureEngine.getThumbnail(context, video.thumbnailRes, video.gradePreset, 720)
                }
                Image(
                    bitmap = bitmap,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xC0000000))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = formatDuration(video.durationSeconds),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                )
            }

            if (video.isPinned) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(PinnedBadgeBg)
                        .border(0.75.dp, PinnedBadgeBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = stringResource(R.string.content_desc_pinned),
                        tint = LiquidChampagne,
                        modifier = Modifier.size(11.dp),
                    )
                    Text(
                        text = stringResource(R.string.badge_pinned),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$creatorName · ${formatCompactCount(video.viewCount)} views · ${video.publishedLabel}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onAddToPlaylistClick,
                modifier = Modifier.testTag("add_to_playlist_${video.id}"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = stringResource(R.string.action_add_to_playlist),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
fun PlaylistCard(
    playlist: Playlist,
    videos: List<VideoPost>,
    canDelete: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(20.dp)
    val coverVideo = videos.firstOrNull()
    val shortsCount = videos.count { it.kind == VideoKind.SHORT }
    val longCount = videos.count { it.kind == VideoKind.LONG }
    val badgeAccent = if (isDarkTheme) LiquidChampagne else SatinBronze

    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(shape = cardShape, isDarkTheme = isDarkTheme, elevated = !isDarkTheme)
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("playlist_card_${playlist.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(104.dp)
                .height(74.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (coverVideo != null) {
                val uri = coverVideo.mediaUri
                if (uri != null) {
                    AsyncImage(
                        model = rememberCrispImageRequest(context, uri, 120.dp, 86.dp),
                        contentDescription = playlist.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val bmp = remember(coverVideo.thumbnailRes, coverVideo.gradePreset) {
                        TextureEngine.getThumbnail(context, coverVideo.thumbnailRes, coverVideo.gradePreset, 540)
                    }
                    Image(
                        bitmap = bmp,
                        contentDescription = playlist.title,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.Medium,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp),
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xC0000000))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "${videos.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (playlist.isCreatorOfficial) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = badgeAccent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (playlist.isCreatorOfficial) {
                    stringResource(R.string.badge_creator_playlist)
                } else {
                    stringResource(R.string.badge_my_playlist)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = badgeAccent,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "$shortsCount Shorts · $longCount Videos",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (canDelete) {
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.content_desc_delete_video),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun CreatePlaylistBanner(
    isAdmin: Boolean,
    isDarkTheme: Boolean,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(16.dp), isDarkTheme = isDarkTheme, elevated = true)
            .clickable(onClick = onCreateClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("create_playlist_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            tint = if (isDarkTheme) LiquidChampagne else SatinBronze,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (isAdmin) {
                stringResource(R.string.action_new_creator_playlist)
            } else {
                stringResource(R.string.action_new_my_playlist)
            },
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
fun PlaylistDetailHeader(
    playlist: Playlist,
    videoCount: Int,
    isDarkTheme: Boolean,
    onBackClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(18.dp), isDarkTheme = isDarkTheme, elevated = true)
            .padding(start = 4.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("playlist_back_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.content_desc_back),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${playlist.description} ($videoCount items)",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ProfileTabEmptyState(
    tab: ProfileTab,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val (icon, titleRes, subtitleRes) = when (tab) {
        ProfileTab.SHORTS -> Triple(
            Icons.Rounded.GridView,
            R.string.empty_videos_title,
            R.string.empty_videos_subtitle,
        )
        ProfileTab.LONG_VIDEOS -> Triple(
            Icons.Rounded.SmartDisplay,
            R.string.empty_long_videos_title,
            R.string.empty_long_videos_subtitle,
        )
        ProfileTab.PLAYLISTS -> Triple(
            Icons.AutoMirrored.Rounded.PlaylistPlay,
            R.string.empty_playlists_title,
            R.string.empty_playlists_subtitle,
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
            .liquidGlass(shape = RoundedCornerShape(24.dp), isDarkTheme = isDarkTheme)
            .padding(horizontal = 24.dp, vertical = 32.dp)
            .testTag("empty_state_${tab.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .liquidGlass(shape = RoundedCornerShape(20.dp), isDarkTheme = isDarkTheme, elevated = true),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(subtitleRes),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
