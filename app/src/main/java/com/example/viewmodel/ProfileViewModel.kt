package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ClipFrameRepository
import com.example.model.GradePreset
import com.example.model.InStreamAdConfig
import com.example.model.Playlist
import com.example.model.ProfileTab
import com.example.model.ProfileUiState
import com.example.model.VideoKind
import com.example.model.VideoPost
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val repository: ClipFrameRepository,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProfileUiState(isAdmin = false),
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private val _likedVideoIds = MutableStateFlow<Set<String>>(emptySet())
    private val _likedCommentIds = MutableStateFlow<Set<String>>(emptySet())
    private val _authRoleReady = MutableStateFlow(false)
    val authRoleReady: StateFlow<Boolean> = _authRoleReady.asStateFlow()

    private var bootstrapJob: Job? = null
    private var observerJobs: MutableList<Job> = mutableListOf()
    private var commentsJob: Job? = null
    private var lastQueriedLikeIds: Set<String> = emptySet()

    init {
        if (currentUserId.isNotBlank()) {
            bootstrapUserAndObservers()
        }
    }

    fun retrySync() {
        if (currentUserId.isBlank()) return
        bootstrapUserAndObservers()
    }

    private fun cancelObservers() {
        bootstrapJob?.cancel()
        observerJobs.forEach { it.cancel() }
        observerJobs.clear()
        lastQueriedLikeIds = emptySet()
    }

    private fun bootstrapUserAndObservers() {
        cancelObservers()
        _authRoleReady.value = false
        _uiState.update {
            it.copy(
                isAdmin = false,
                isRoleResolved = false,
                isProfileLoaded = false,
                isVideosLoaded = false,
                isPlaylistsLoaded = false,
                syncError = null,
            )
        }

        bootstrapJob = viewModelScope.launch {
            val roleResult = repository.ensureUserAndResolveAdmin()
            roleResult.onFailure { err ->
                Log.e(TAG, "Direct Firestore auth/role verification failed", err)
                _uiState.update {
                    it.copy(
                        syncError = "Could not connect to Firestore to verify your session. Please retry.",
                    )
                }
                return@launch
            }

            val resolvedIsAdmin = roleResult.getOrDefault(false)
            _uiState.update {
                it.copy(
                    isAdmin = resolvedIsAdmin,
                    isRoleResolved = true,
                    syncError = null,
                )
            }
            _authRoleReady.value = true

            // Real-time role listener so flipping isAdmin in Firebase Console promotes/demotes live
            observerJobs += viewModelScope.launch {
                repository.observeIsAdmin(currentUserId)
                    .catch { error -> handleStreamError("isAdmin", error) }
                    .collect { liveIsAdmin ->
                        val promoted = liveIsAdmin && !_uiState.value.isAdmin
                        _uiState.update { it.copy(isAdmin = liveIsAdmin) }
                        if (promoted) {
                            viewModelScope.launch {
                                repository.ensureSeedDataIfAdmin(currentUserId)
                            }
                        }
                    }
            }

            // Real-time Creator Profile listener (authoritative Firestore binding)
            observerJobs += viewModelScope.launch {
                repository.observeCreatorProfile(currentUserId)
                    .catch { error ->
                        handleStreamError("creatorProfile", error)
                        _uiState.update {
                            it.copy(
                                syncError = if (!it.isProfileLoaded) {
                                    "Failed to load profile from Firestore."
                                } else {
                                    it.syncError
                                },
                            )
                        }
                    }
                    .collect { remoteProfile ->
                        _uiState.update { state ->
                            if (remoteProfile != null) {
                                state.copy(
                                    profile = remoteProfile,
                                    isProfileLoaded = true,
                                    syncError = null,
                                )
                            } else {
                                state.copy(
                                    isProfileLoaded = true,
                                    syncError = null,
                                )
                            }
                        }
                    }
            }

            // Real-time Follow status listener
            observerJobs += viewModelScope.launch {
                repository.observeIsFollowing(currentUserId)
                    .catch { error -> handleStreamError("isFollowing", error) }
                    .collect { following ->
                        _uiState.update { it.copy(isFollowing = following) }
                    }
            }

            // Real-time Videos listener + server-backed per-user liked status check
            observerJobs += viewModelScope.launch {
                repository.observeVideos(currentUserId)
                    .catch { error -> handleStreamError("videos", error) }
                    .collect { remoteVideos ->
                        val ids = remoteVideos.map { it.id }
                        val newIds = ids.filterNot { it in lastQueriedLikeIds }
                        if (newIds.isNotEmpty()) {
                            lastQueriedLikeIds = lastQueriedLikeIds + newIds
                            viewModelScope.launch {
                                val liked = repository.fetchUserLikedVideoIds(currentUserId, newIds)
                                if (liked.isNotEmpty()) {
                                    _likedVideoIds.update { it + liked }
                                    applyLikedIdsToVideos()
                                }
                            }
                        }
                        val likedSet = _likedVideoIds.value
                        _uiState.update { state ->
                            state.copy(
                                videos = remoteVideos.map { v -> v.copy(isLiked = v.id in likedSet) },
                                isVideosLoaded = true,
                            )
                        }
                    }
            }

            // Real-time Playlists listener (official creator + personal account playlists)
            observerJobs += viewModelScope.launch {
                repository.observePlaylists(currentUserId)
                    .catch { error -> handleStreamError("playlists", error) }
                    .collect { remotePlaylists ->
                        _uiState.update {
                            it.copy(
                                playlists = remotePlaylists,
                                isPlaylistsLoaded = true,
                            )
                        }
                    }
            }

            // Real-time In-Stream Video Ad Config listener (no banner/layout ads anywhere)
            observerJobs += viewModelScope.launch {
                repository.observeAdConfig(currentUserId)
                    .catch { error -> handleStreamError("adConfig", error) }
                    .collect { remoteConfig ->
                        _uiState.update { it.copy(adConfig = remoteConfig) }
                    }
            }
        }
    }

    private fun applyLikedIdsToVideos() {
        val likedSet = _likedVideoIds.value
        _uiState.update { state ->
            state.copy(videos = state.videos.map { v -> v.copy(isLiked = v.id in likedSet) })
        }
    }

    private fun handleStreamError(source: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Stream error on $source: ${root.message}", root)
    }

    fun selectTab(tab: ProfileTab) {
        _uiState.update { it.copy(selectedTab = tab, activePlaylistId = null) }
    }

    fun toggleFollow() {
        val currentlyFollowing = _uiState.value.isFollowing
        val nextFollowing = !currentlyFollowing
        val delta = if (nextFollowing) 1L else -1L
        // Instant optimistic feedback
        _uiState.update { state ->
            state.copy(
                isFollowing = nextFollowing,
                profile = state.profile.copy(
                    followersCount = (state.profile.followersCount + delta).coerceAtLeast(0L),
                ),
            )
        }
        viewModelScope.launch {
            repository.toggleFollow(currentlyFollowing)
                .onFailure {
                    // Revert cleanly if Firestore rejected the batch
                    _uiState.update { state ->
                        state.copy(
                            isFollowing = currentlyFollowing,
                            profile = state.profile.copy(
                                followersCount = (state.profile.followersCount - delta).coerceAtLeast(0L),
                            ),
                            snackbarMessage = "Could not sync follow status",
                        )
                    }
                }
        }
    }

    fun toggleDarkTheme() {
        _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun openVideo(videoId: String) {
        _uiState.update { it.copy(activeVideoId = videoId) }
    }

    fun closeVideo() {
        _uiState.update { it.copy(activeVideoId = null) }
    }

    fun showAdConfigSheet(show: Boolean) {
        if (show && !_uiState.value.isAdmin) return
        _uiState.update { it.copy(showAdConfigSheet = show) }
    }

    fun saveAdConfig(config: InStreamAdConfig) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.updateAdConfig(config)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            adConfig = config,
                            showAdConfigSheet = false,
                            snackbarMessage = "In-stream ad settings saved",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            snackbarMessage = err.message?.takeIf { m -> m.startsWith("Kahf") || m.startsWith("Muslim") }
                                ?: "Could not save ad config",
                        )
                    }
                }
        }
    }

    fun openPlaylist(playlistId: String?) {
        _uiState.update { it.copy(activePlaylistId = playlistId) }
    }

    fun toggleLike(videoId: String) {
        val target = _uiState.value.videoById(videoId) ?: return
        val currentlyLiked = target.isLiked
        val nextLiked = !currentlyLiked
        val delta = if (nextLiked) 1L else -1L

        _likedVideoIds.update { if (nextLiked) it + videoId else it - videoId }
        _uiState.update { state ->
            state.copy(
                videos = state.videos.map { v ->
                    if (v.id == videoId) {
                        v.copy(
                            isLiked = nextLiked,
                            likeCount = (v.likeCount + delta).coerceAtLeast(0L),
                        )
                    } else {
                        v
                    }
                },
                profile = state.profile.copy(
                    totalLikesCount = (state.profile.totalLikesCount + delta).coerceAtLeast(0L),
                ),
            )
        }

        viewModelScope.launch {
            repository.toggleLike(videoId, currentlyLiked)
                .onFailure {
                    // Revert cleanly on error
                    _likedVideoIds.update { if (currentlyLiked) it + videoId else it - videoId }
                    _uiState.update { state ->
                        state.copy(
                            videos = state.videos.map { v ->
                                if (v.id == videoId) {
                                    v.copy(
                                        isLiked = currentlyLiked,
                                        likeCount = (v.likeCount - delta).coerceAtLeast(0L),
                                    )
                                } else {
                                    v
                                }
                            },
                            profile = state.profile.copy(
                                totalLikesCount = (state.profile.totalLikesCount - delta).coerceAtLeast(0L),
                            ),
                            snackbarMessage = "Like sync failed — please retry",
                        )
                    }
                }
        }
    }

    fun openComments(videoId: String?) {
        commentsJob?.cancel()
        _uiState.update { it.copy(commentsVideoId = videoId) }
        if (videoId == null) return

        commentsJob = viewModelScope.launch {
            repository.observeComments(currentUserId, videoId)
                .catch { error -> handleStreamError("comments", error) }
                .collect { remoteComments ->
                    val likedIds = _likedCommentIds.value
                    _uiState.update { state ->
                        val mapped = remoteComments.map { c -> c.copy(isLiked = c.id in likedIds) }
                        state.copy(
                            commentsByVideo = state.commentsByVideo + (videoId to mapped),
                        )
                    }
                }
        }
    }

    fun addComment(videoId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val isAdmin = _uiState.value.isAdmin
        val author = if (isAdmin) _uiState.value.profile.displayName else userDisplayName.ifBlank { "Viewer" }
        viewModelScope.launch {
            repository.addComment(videoId, author, clean, isAdmin)
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Could not post comment") }
                }
        }
    }

    fun toggleCommentLike(videoId: String, commentId: String) {
        val existing = _uiState.value.commentsByVideo[videoId]?.firstOrNull { it.id == commentId } ?: return
        val currentlyLiked = existing.isLiked
        val nextLiked = !currentlyLiked
        _likedCommentIds.update { if (nextLiked) it + commentId else it - commentId }
        val delta = if (nextLiked) 1L else -1L
        _uiState.update { state ->
            val list = state.commentsByVideo[videoId].orEmpty().map { c ->
                if (c.id == commentId) {
                    c.copy(isLiked = nextLiked, likeCount = (c.likeCount + delta).coerceAtLeast(0L))
                } else {
                    c
                }
            }
            state.copy(commentsByVideo = state.commentsByVideo + (videoId to list))
        }
        viewModelScope.launch {
            repository.toggleCommentLike(videoId, commentId, currentlyLiked)
        }
    }

    fun deleteComment(videoId: String, commentId: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.deleteComment(videoId, commentId)
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Comment deleted") }
                }
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Failed to delete comment") }
                }
        }
    }

    fun recordShare(videoId: String) {
        viewModelScope.launch {
            repository.recordShare(videoId)
        }
    }

    fun togglePin(videoId: String) {
        if (!_uiState.value.isAdmin) return
        val target = _uiState.value.videoById(videoId) ?: return
        val nextPinned = !target.isPinned
        viewModelScope.launch {
            repository.togglePinVideo(videoId, nextPinned)
                .onSuccess {
                    _uiState.update {
                        it.copy(snackbarMessage = if (nextPinned) "Pinned to top" else "Unpinned")
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Failed to update pin") }
                }
        }
    }

    fun deleteVideo(videoId: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.deleteVideo(videoId)
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            videos = state.videos.filterNot { it.id == videoId },
                            activeVideoId = if (state.activeVideoId == videoId) null else state.activeVideoId,
                            commentsVideoId = if (state.commentsVideoId == videoId) null else state.commentsVideoId,
                            snackbarMessage = "Video removed",
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Failed to delete video") }
                }
        }
    }

    fun showEditProfileSheet(show: Boolean) {
        if (show && !_uiState.value.isAdmin) return
        _uiState.update { it.copy(showEditProfileSheet = show) }
    }

    fun showUploadSheet(show: Boolean, mediaUri: Uri? = null) {
        if (show && !_uiState.value.isAdmin) return
        _uiState.update {
            it.copy(
                showUploadSheet = show,
                pendingUploadMediaUri = if (show) mediaUri ?: it.pendingUploadMediaUri else null,
            )
        }
    }

    fun setPendingUploadMedia(uri: Uri?) {
        _uiState.update { it.copy(pendingUploadMediaUri = uri) }
    }

    fun showSettingsSheet(show: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = show) }
    }

    fun showCreatePlaylistDialog(show: Boolean) {
        _uiState.update { it.copy(showCreatePlaylistDialog = show) }
    }

    fun openAddToPlaylistSheet(videoId: String?) {
        _uiState.update { it.copy(addToPlaylistVideoId = videoId) }
    }

    fun createPlaylist(title: String, description: String) {
        val cleanTitle = title.trim().ifEmpty { return }
        val isCreator = _uiState.value.isAdmin
        val cleanDesc = description.trim().ifEmpty {
            if (isCreator) "Curated Shorts & Long Videos collection."
            else "Saved in your personal playlist."
        }
        viewModelScope.launch {
            repository.createPlaylist(cleanTitle, cleanDesc, isCreator)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            showCreatePlaylistDialog = false,
                            snackbarMessage = "Playlist \"$cleanTitle\" created",
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Could not create playlist") }
                }
        }
    }

    fun toggleVideoInPlaylist(playlistId: String, videoId: String) {
        val playlist = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val exists = videoId in playlist.videoIds
        val updatedIds = if (exists) playlist.videoIds - videoId else playlist.videoIds + videoId
        viewModelScope.launch {
            repository.updatePlaylistVideos(playlistId, updatedIds)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            snackbarMessage = if (!exists) "Added to ${playlist.title}"
                            else "Removed from ${playlist.title}",
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Could not update playlist") }
                }
        }
    }

    fun deletePlaylist(playlistId: String) {
        val target = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        if (target.ownerIsAdmin != _uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            playlists = state.playlists.filterNot { it.id == playlistId },
                            activePlaylistId = if (state.activePlaylistId == playlistId) null else state.activePlaylistId,
                            snackbarMessage = "Playlist deleted",
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Could not delete playlist") }
                }
        }
    }

    fun updateProfile(
        displayName: String,
        bio: String,
        imageUri: Uri?,
    ) {
        if (!_uiState.value.isAdmin) return
        val cleanName = displayName.trim().ifEmpty { return }
        _uiState.update { state ->
            state.copy(
                profile = state.profile.copy(
                    displayName = cleanName,
                    bio = bio.trim(),
                    profileImageUri = imageUri ?: state.profile.profileImageUri,
                ),
                showEditProfileSheet = false,
            )
        }
        viewModelScope.launch {
            repository.updateCreatorProfile(cleanName, bio.trim())
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Profile updated live") }
                }
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Could not save profile to cloud") }
                }
        }
    }

    fun publishVideo(
        title: String,
        caption: String,
        audioTitle: String,
        kind: VideoKind,
        durationSeconds: Int,
        coverRes: Int = R.drawable.img_thumb_neon_city_1798554800357,
        mediaUri: Uri? = null,
        gradePreset: GradePreset = GradePreset.NATURAL,
    ) {
        if (!_uiState.value.isAdmin) return
        val cleanTitle = title.trim().ifEmpty {
            if (kind == VideoKind.SHORT) "New Studio Short" else "New Long Feature"
        }
        val cleanCaption = caption.trim().ifEmpty { cleanTitle }
        val cleanAudio = audioTitle.trim().ifEmpty { "Original sound · ${_uiState.value.profile.displayName}" }

        viewModelScope.launch {
            repository.publishVideo(
                title = cleanTitle,
                caption = cleanCaption,
                audioTitle = cleanAudio,
                kind = kind,
                durationSeconds = durationSeconds,
                coverRes = coverRes,
                gradePreset = gradePreset,
            ).onSuccess { newId ->
                if (mediaUri != null) {
                    _uiState.update { state ->
                        state.copy(
                            videos = state.videos.map { v ->
                                if (v.id == newId) v.copy(mediaUri = mediaUri) else v
                            },
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        selectedTab = if (kind == VideoKind.SHORT) ProfileTab.SHORTS else ProfileTab.LONG_VIDEOS,
                        showUploadSheet = false,
                        pendingUploadMediaUri = null,
                        snackbarMessage = if (kind == VideoKind.SHORT) "Short published live" else "Long video published live",
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(snackbarMessage = "Failed to publish video") }
            }
        }
    }

    fun accountEmail(): String = userEmail

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    companion object {
        private const val TAG = "ProfileVM"
    }
}
