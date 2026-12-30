package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.ProfileTab
import com.example.model.ProfileUiState
import com.example.model.VideoKind
import com.example.model.VideoPost
import com.example.ui.components.AdConfigSheet
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.CommentsSheet
import com.example.ui.components.CreatePlaylistBanner
import com.example.ui.components.CreatePlaylistSheet
import com.example.ui.components.CreatorControlsSheet
import com.example.ui.components.EditProfileSheet
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LongVideoCard
import com.example.ui.components.PlaylistCard
import com.example.ui.components.PlaylistDetailHeader
import com.example.ui.components.ProfileActionButtons
import com.example.ui.components.ProfileHeader
import com.example.ui.components.ProfileTabEmptyState
import com.example.ui.components.ProfileTabStrip
import com.example.ui.components.UploadVideoSheet
import com.example.ui.components.VideoGridTile
import com.example.ui.components.VideoViewerOverlay
import com.example.ui.components.liquidGlass
import com.example.viewmodel.ProfileViewModel

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onSignOutClick: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var tempAvatarUri by remember { mutableStateOf<Uri?>(null) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) tempAvatarUri = uri
    }

    val uploadMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.setPendingUploadMedia(uri)
    }

    BackHandler(enabled = uiState.activePlaylistId != null && uiState.activeVideoId == null) {
        viewModel.openPlaylist(null)
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    val shareProfile: () -> Unit = {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Check out ${uiState.profile.displayName} on Hafiz Ahmed — ${uiState.profile.bio}",
            )
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.action_share)))
        }.onFailure {
            viewModel.showMessage("Could not open share menu")
        }
    }

    val shareVideo: (String, String) -> Unit = { videoId, title ->
        viewModel.recordShare(videoId)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "$title — via ${uiState.profile.displayName} on Hafiz Ahmed")
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.action_share)))
        }.onFailure {
            viewModel.showMessage("Could not open share menu")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Zero-lag GPU-cached Liquid Glass aurora background
        LiquidGlassBackground(isDarkTheme = uiState.isDarkTheme)

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f),
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        shape = RoundedCornerShape(16.dp),
                    )
                }
            },
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxSize()
                        .testTag("profile_480_container"),
                ) {
                    when {
                        uiState.syncError != null && !uiState.isReady -> {
                            FirestoreSyncStatusCard(
                                errorMessage = uiState.syncError,
                                isDarkTheme = uiState.isDarkTheme,
                                onRetryClick = { viewModel.retrySync() },
                                onSignOutClick = onSignOutClick,
                            )
                        }

                        !uiState.isReady -> {
                            FirestoreSyncStatusCard(
                                errorMessage = null,
                                isDarkTheme = uiState.isDarkTheme,
                                onRetryClick = { viewModel.retrySync() },
                                onSignOutClick = onSignOutClick,
                            )
                        }

                        else -> {
                            ProfileLazyContent(
                                uiState = uiState,
                                onSettingsClick = { viewModel.showSettingsSheet(true) },
                                onEditProfileClick = {
                                    if (uiState.isAdmin) {
                                        tempAvatarUri = null
                                        viewModel.showEditProfileSheet(true)
                                    }
                                },
                                onStatsClick = { viewModel.showMessage(it) },
                                onFollowClick = { viewModel.toggleFollow() },
                                onShareClick = shareProfile,
                                onUploadVideoClick = { viewModel.showUploadSheet(true) },
                                onTabSelected = { viewModel.selectTab(it) },
                                onVideoClick = { viewModel.openVideo(it) },
                                onAddToPlaylistClick = { viewModel.openAddToPlaylistSheet(it) },
                                onOpenPlaylist = { viewModel.openPlaylist(it) },
                                onCreatePlaylistClick = { viewModel.showCreatePlaylistDialog(true) },
                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                            )
                        }
                    }
                }
            }
        }

        // Instant zero-alpha-fade swipeable vertical video feed (TikTok / Shorts style!)
        val activeVideo = uiState.activeVideo
        if (activeVideo != null) {
            val activePlaylist = uiState.activePlaylist
            val feedVideos = remember(
                uiState.videos,
                uiState.selectedTab,
                activePlaylist?.id,
                activePlaylist?.videoIds,
                activeVideo.id,
            ) {
                val baseList = when {
                    activePlaylist != null -> activePlaylist.videoIds.mapNotNull { uiState.videoById(it) }
                    uiState.selectedTab == ProfileTab.LONG_VIDEOS -> uiState.longVideos
                    else -> uiState.shorts
                }
                if (baseList.any { it.id == activeVideo.id }) baseList else uiState.videos
            }
            VideoViewerOverlay(
                videos = feedVideos,
                activeVideoId = activeVideo.id,
                profile = uiState.profile,
                isAdmin = uiState.isAdmin,
                adConfig = uiState.adConfig,
                isShortsStream = (activeVideo.kind == VideoKind.SHORT),
                onActiveVideoChanged = { newId -> viewModel.openVideo(newId) },
                onClose = { viewModel.closeVideo() },
                onLikeClick = { id -> viewModel.toggleLike(id) },
                onCommentClick = { id -> viewModel.openComments(id) },
                onAddToPlaylistClick = { id -> viewModel.openAddToPlaylistSheet(id) },
                onShareClick = { video -> shareVideo(video.id, video.title) },
                onPinClick = { id -> viewModel.togglePin(id) },
                onDeleteClick = { id -> viewModel.deleteVideo(id) },
                onAdCtaClick = { creative ->
                    viewModel.showMessage("In-stream slot ready: ${creative.network.displayName} · ${creative.sponsorName}")
                },
            )
        }

        val commentsVideo = uiState.commentsVideoId?.let { uiState.videoById(it) }
        if (commentsVideo != null) {
            CommentsSheet(
                videoTitle = commentsVideo.title,
                totalCommentCount = commentsVideo.commentCount,
                comments = uiState.commentsByVideo[commentsVideo.id].orEmpty(),
                isAdmin = uiState.isAdmin,
                isDarkTheme = uiState.isDarkTheme,
                onAddComment = { text -> viewModel.addComment(commentsVideo.id, text) },
                onToggleCommentLike = { commentId ->
                    viewModel.toggleCommentLike(commentsVideo.id, commentId)
                },
                onDeleteComment = { commentId ->
                    viewModel.deleteComment(commentsVideo.id, commentId)
                },
                onDismiss = { viewModel.openComments(null) },
            )
        }

        if (uiState.showEditProfileSheet && uiState.isAdmin) {
            EditProfileSheet(
                profile = uiState.profile,
                pickedAvatarUri = tempAvatarUri,
                onDismiss = {
                    tempAvatarUri = null
                    viewModel.showEditProfileSheet(false)
                },
                onPickAvatar = {
                    avatarPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                onSave = { name, bio ->
                    viewModel.updateProfile(name, bio, tempAvatarUri)
                    tempAvatarUri = null
                },
            )
        }

        if (uiState.showUploadSheet && uiState.isAdmin) {
            UploadVideoSheet(
                pendingMediaUri = uiState.pendingUploadMediaUri,
                onDismiss = { viewModel.showUploadSheet(false) },
                onPickMedia = {
                    uploadMediaLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                onPublish = { title, caption, audioTitle, kind, durationSeconds, coverRes, grade ->
                    viewModel.publishVideo(
                        title = title,
                        caption = caption,
                        audioTitle = audioTitle,
                        kind = kind,
                        durationSeconds = durationSeconds,
                        coverRes = coverRes,
                        mediaUri = uiState.pendingUploadMediaUri,
                        gradePreset = grade,
                    )
                },
            )
        }

        if (uiState.showCreatePlaylistDialog) {
            CreatePlaylistSheet(
                isAdmin = uiState.isAdmin,
                onDismiss = { viewModel.showCreatePlaylistDialog(false) },
                onCreate = { title, description -> viewModel.createPlaylist(title, description) },
            )
        }

        val addToPlaylistVideoId = uiState.addToPlaylistVideoId
        if (addToPlaylistVideoId != null) {
            AddToPlaylistSheet(
                videoId = addToPlaylistVideoId,
                editablePlaylists = uiState.editablePlaylists,
                isDarkTheme = uiState.isDarkTheme,
                onToggleInPlaylist = { plId ->
                    viewModel.toggleVideoInPlaylist(plId, addToPlaylistVideoId)
                },
                onCreateNewPlaylistClick = {
                    viewModel.openAddToPlaylistSheet(null)
                    viewModel.showCreatePlaylistDialog(true)
                },
                onDismiss = { viewModel.openAddToPlaylistSheet(null) },
            )
        }

        if (uiState.showSettingsSheet) {
            CreatorControlsSheet(
                isAdmin = uiState.isAdmin,
                userEmail = viewModel.accountEmail(),
                isDarkTheme = uiState.isDarkTheme,
                onToggleDarkTheme = { viewModel.toggleDarkTheme() },
                onOpenAdConfigClick = { viewModel.showAdConfigSheet(true) },
                onSignOutClick = onSignOutClick,
                onDismiss = { viewModel.showSettingsSheet(false) },
            )
        }

        if (uiState.showAdConfigSheet && uiState.isAdmin) {
            AdConfigSheet(
                currentConfig = uiState.adConfig,
                isDarkTheme = uiState.isDarkTheme,
                onSave = { config -> viewModel.saveAdConfig(config) },
                onDismiss = { viewModel.showAdConfigSheet(false) },
            )
        }
    }
}

/**
 * True flat recycled LazyColumn — every Short row, Long Video card, and Playlist card
 * is its own individual lazy item so scrolling & tab switching run at instant native speed.
 */
@Composable
private fun ProfileLazyContent(
    uiState: ProfileUiState,
    onSettingsClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onStatsClick: (String) -> Unit,
    onFollowClick: () -> Unit,
    onShareClick: () -> Unit,
    onUploadVideoClick: () -> Unit,
    onTabSelected: (ProfileTab) -> Unit,
    onVideoClick: (String) -> Unit,
    onAddToPlaylistClick: (String) -> Unit,
    onOpenPlaylist: (String?) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onDeletePlaylist: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val shorts = remember(uiState.videos) { uiState.shorts }
    val shortRows = remember(shorts) { shorts.chunked(3) }
    val longVideos = remember(uiState.videos) { uiState.longVideos }
    val visiblePlaylists = remember(uiState.playlists, uiState.isAdmin) { uiState.visiblePlaylists }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_content_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "top_bar", contentType = "top_bar") {
            ProfileTopBar(
                isAdmin = uiState.isAdmin,
                isDarkTheme = uiState.isDarkTheme,
                onSettingsClick = onSettingsClick,
            )
        }

        item(key = "profile_header", contentType = "header") {
            ProfileHeader(
                profile = uiState.profile,
                isAdmin = uiState.isAdmin,
                isDarkTheme = uiState.isDarkTheme,
                onAvatarClick = onEditProfileClick,
                onBioClick = onEditProfileClick,
                onStatsClick = onStatsClick,
            )
        }

        item(key = "profile_actions", contentType = "actions") {
            ProfileActionButtons(
                isAdmin = uiState.isAdmin,
                isFollowing = uiState.isFollowing,
                isDarkTheme = uiState.isDarkTheme,
                onFollowClick = onFollowClick,
                onEditProfileClick = onEditProfileClick,
                onShareClick = onShareClick,
                onUploadVideoClick = onUploadVideoClick,
            )
        }

        item(key = "profile_tabs", contentType = "tabs") {
            ProfileTabStrip(
                selectedTab = uiState.selectedTab,
                isDarkTheme = uiState.isDarkTheme,
                onTabSelected = onTabSelected,
            )
        }

        when (uiState.selectedTab) {
            ProfileTab.SHORTS -> {
                if (shortRows.isEmpty()) {
                    item(key = "empty_shorts", contentType = "empty") {
                        ProfileTabEmptyState(tab = ProfileTab.SHORTS, isDarkTheme = uiState.isDarkTheme)
                    }
                } else {
                    items(
                        items = shortRows,
                        key = { row -> "row_${row.first().id}" },
                        contentType = { "short_row" },
                    ) { rowItems ->
                        ShortVideoRow(
                            rowItems = rowItems,
                            isDarkTheme = uiState.isDarkTheme,
                            onVideoClick = onVideoClick,
                        )
                    }
                }
            }

            ProfileTab.LONG_VIDEOS -> {
                if (longVideos.isEmpty()) {
                    item(key = "empty_long", contentType = "empty") {
                        ProfileTabEmptyState(tab = ProfileTab.LONG_VIDEOS, isDarkTheme = uiState.isDarkTheme)
                    }
                } else {
                    items(
                        items = longVideos,
                        key = { it.id },
                        contentType = { "long_video" },
                    ) { video ->
                        LongVideoCard(
                            video = video,
                            creatorName = uiState.profile.displayName,
                            isDarkTheme = uiState.isDarkTheme,
                            onClick = { onVideoClick(video.id) },
                            onAddToPlaylistClick = { onAddToPlaylistClick(video.id) },
                        )
                    }
                }
            }

            ProfileTab.PLAYLISTS -> {
                val activePlaylist = visiblePlaylists.firstOrNull { it.id == uiState.activePlaylistId }
                if (activePlaylist != null) {
                    val playlistVideos = activePlaylist.videoIds.mapNotNull { uiState.videoById(it) }
                    item(key = "pl_header_${activePlaylist.id}", contentType = "pl_header") {
                        PlaylistDetailHeader(
                            playlist = activePlaylist,
                            videoCount = playlistVideos.size,
                            isDarkTheme = uiState.isDarkTheme,
                            onBackClick = { onOpenPlaylist(null) },
                        )
                    }
                    val plLong = playlistVideos.filter { it.kind == VideoKind.LONG }
                    val plShortRows = playlistVideos.filter { it.kind == VideoKind.SHORT }.chunked(3)
                    if (playlistVideos.isEmpty()) {
                        item(key = "pl_empty", contentType = "empty") {
                            Text(
                                text = "Open any Short or Long Video and tap Playlist to add it here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp),
                            )
                        }
                    } else {
                        items(
                            items = plLong,
                            key = { "pl_long_${it.id}" },
                            contentType = { "long_video" },
                        ) { video ->
                            LongVideoCard(
                                video = video,
                                creatorName = uiState.profile.displayName,
                                isDarkTheme = uiState.isDarkTheme,
                                onClick = { onVideoClick(video.id) },
                                onAddToPlaylistClick = { onAddToPlaylistClick(video.id) },
                            )
                        }
                        items(
                            items = plShortRows,
                            key = { row -> "pl_srow_${row.first().id}" },
                            contentType = { "short_row" },
                        ) { rowItems ->
                            ShortVideoRow(
                                rowItems = rowItems,
                                isDarkTheme = uiState.isDarkTheme,
                                onVideoClick = onVideoClick,
                            )
                        }
                    }
                } else {
                    item(key = "create_pl_banner", contentType = "banner") {
                        CreatePlaylistBanner(
                            isAdmin = uiState.isAdmin,
                            isDarkTheme = uiState.isDarkTheme,
                            onCreateClick = onCreatePlaylistClick,
                        )
                    }
                    if (visiblePlaylists.isEmpty()) {
                        item(key = "empty_pl", contentType = "empty") {
                            ProfileTabEmptyState(tab = ProfileTab.PLAYLISTS, isDarkTheme = uiState.isDarkTheme)
                        }
                    } else {
                        items(
                            items = visiblePlaylists,
                            key = { it.id },
                            contentType = { "playlist_card" },
                        ) { playlist ->
                            val plVideos = playlist.videoIds.mapNotNull { uiState.videoById(it) }
                            PlaylistCard(
                                playlist = playlist,
                                videos = plVideos,
                                canDelete = playlist.ownerIsAdmin == uiState.isAdmin,
                                isDarkTheme = uiState.isDarkTheme,
                                onClick = { onOpenPlaylist(playlist.id) },
                                onDeleteClick = { onDeletePlaylist(playlist.id) },
                            )
                        }
                    }
                }
            }
        }

        item(key = "bottom_inset", contentType = "spacer") {
            Spacer(
                modifier = Modifier
                    .height(12.dp)
                    .navigationBarsPadding(),
            )
        }
    }
}

@Composable
private fun ShortVideoRow(
    rowItems: List<VideoPost>,
    isDarkTheme: Boolean,
    onVideoClick: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rowItems.forEach { video ->
            VideoGridTile(
                video = video,
                isDarkTheme = isDarkTheme,
                onClick = { onVideoClick(video.id) },
                modifier = Modifier.weight(1f),
            )
        }
        repeat(3 - rowItems.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun FirestoreSyncStatusCard(
    errorMessage: String?,
    isDarkTheme: Boolean,
    onRetryClick: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(24.dp),
                    isDarkTheme = isDarkTheme,
                    elevated = true,
                    borderWidth = 1.dp,
                )
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .testTag("firestore_sync_status_card"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (errorMessage == null) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp),
                )
                Text(
                    text = "Connecting to Firestore…",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Verifying your live session and role directly from the server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "Sync Unavailable",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onRetryClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("firestore_retry_button"),
                ) {
                    Text("Retry", fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    onClick = onSignOutClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("firestore_error_sign_out_button"),
                ) {
                    Text(stringResource(R.string.action_sign_out), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ProfileTopBar(
    isAdmin: Boolean,
    isDarkTheme: Boolean,
    onSettingsClick: () -> Unit,
) {
    val barShape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = barShape,
                isDarkTheme = isDarkTheme,
                elevated = true,
                borderWidth = 1.dp,
            )
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // App logo intentionally removed from header layout — show live role badge & controls only
        Spacer(modifier = Modifier.weight(1f))

        // Read-only server-verified role badge (Admin vs Viewer)
        Box(
            modifier = Modifier
                .liquidGlass(
                    shape = RoundedCornerShape(16.dp),
                    isDarkTheme = isDarkTheme,
                    elevated = isAdmin,
                    borderWidth = 1.dp,
                )
                .clip(RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("admin_mode_chip"),
            contentAlignment = Alignment.Center,
        ) {
            val activeTint = if (isDarkTheme) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = if (isAdmin) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Visibility,
                    contentDescription = if (isAdmin) "Verified Admin role" else "Viewer role",
                    tint = if (isAdmin) activeTint else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (isAdmin) "Admin" else "Viewer",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (isAdmin) activeTint else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier.testTag("profile_settings_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.content_desc_settings),
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
