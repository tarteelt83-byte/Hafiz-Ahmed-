package com.example.model

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import com.example.R

enum class ProfileTab {
    SHORTS,
    LONG_VIDEOS,
    PLAYLISTS,
}

enum class VideoKind(val label: String) {
    SHORT("Short"),
    LONG("Long Video"),
}

enum class GradePreset(val label: String) {
    NATURAL("Original"),
    NOIR("Noir"),
    CINEMA_COOL("Cyan"),
    GOLDEN("Warm"),
}

@Immutable
data class CreatorProfile(
    val displayName: String,
    val handle: String,
    val bio: String,
    @param:DrawableRes val profileImageRes: Int,
    val profileImageUri: Uri? = null,
    val followersCount: Long,
    val totalLikesCount: Long,
    val isVerified: Boolean = true,
)

@Immutable
data class VideoPost(
    val id: String,
    val title: String,
    val caption: String,
    val audioTitle: String,
    val viewCount: Long,
    val likeCount: Long,
    val commentCount: Long,
    val shareCount: Long,
    val durationSeconds: Int,
    val publishedLabel: String,
    val kind: VideoKind = VideoKind.SHORT,
    @param:DrawableRes val thumbnailRes: Int,
    val mediaUri: Uri? = null,
    val gradePreset: GradePreset = GradePreset.NATURAL,
    val isPinned: Boolean = false,
    val isLiked: Boolean = false,
)

@Immutable
data class VideoComment(
    val id: String,
    val authorName: String,
    val text: String,
    val timeLabel: String,
    val likeCount: Long = 0L,
    val isLiked: Boolean = false,
    val isCreator: Boolean = false,
)

@Immutable
data class Playlist(
    val id: String,
    val title: String,
    val description: String,
    val ownerIsAdmin: Boolean,
    val isCreatorOfficial: Boolean = false,
    val videoIds: List<String>,
)

@Immutable
data class InStreamAdConfig(
    val adsEnabled: Boolean = true,
    val kahfAdsEnabled: Boolean = true,
    val muslimAdsEnabled: Boolean = true,
    val shortsAdInterval: Int = 3,
    val longVideoMidRollTimestampsSec: List<Int> = listOf(180, 480),
    val adSkipDelaySeconds: Int = 5,
    val kahfFeedUrl: String = "",
    val kahfPlacementId: String = "",
    val muslimAdsFeedUrl: String = "",
    val muslimAdsPlacementId: String = "",
) {
    val hasActiveNetwork: Boolean
        get() = adsEnabled && (kahfAdsEnabled || muslimAdsEnabled)
}

@Immutable
data class ProfileUiState(
    val profile: CreatorProfile = emptyProfile(),
    val videos: List<VideoPost> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val commentsByVideo: Map<String, List<VideoComment>> = emptyMap(),
    val selectedTab: ProfileTab = ProfileTab.SHORTS,
    val isAdmin: Boolean = false,
    val isRoleResolved: Boolean = false,
    val isProfileLoaded: Boolean = false,
    val isVideosLoaded: Boolean = false,
    val isPlaylistsLoaded: Boolean = false,
    val syncError: String? = null,
    val isFollowing: Boolean = false,
    val isDarkTheme: Boolean = true,
    val activeVideoId: String? = null,
    val commentsVideoId: String? = null,
    val activePlaylistId: String? = null,
    val showEditProfileSheet: Boolean = false,
    val showUploadSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showAdConfigSheet: Boolean = false,
    val showCreatePlaylistDialog: Boolean = false,
    val addToPlaylistVideoId: String? = null,
    val pendingUploadMediaUri: Uri? = null,
    val adConfig: InStreamAdConfig = InStreamAdConfig(),
    val snackbarMessage: String? = null,
) {
    val isReady: Boolean
        get() = isRoleResolved && isProfileLoaded

    val activeVideo: VideoPost?
        get() = videos.firstOrNull { it.id == activeVideoId }

    val shorts: List<VideoPost>
        get() = videos
            .filter { it.kind == VideoKind.SHORT }
            .sortedByDescending { it.isPinned }

    val longVideos: List<VideoPost>
        get() = videos
            .filter { it.kind == VideoKind.LONG }
            .sortedByDescending { it.isPinned }

    /**
     * Creator official playlists are visible to everyone.
     * Personal playlists are scoped separately to Admin's account vs Visitor's account.
     */
    val visiblePlaylists: List<Playlist>
        get() = playlists.filter { it.isCreatorOfficial || it.ownerIsAdmin == isAdmin }

    val activePlaylist: Playlist?
        get() = visiblePlaylists.firstOrNull { it.id == activePlaylistId }

    /**
     * Playlists the currently active account is allowed to add/remove items in.
     */
    val editablePlaylists: List<Playlist>
        get() = playlists.filter { it.ownerIsAdmin == isAdmin }

    fun videoById(id: String): VideoPost? = videos.firstOrNull { it.id == id }
}

fun formatCompactCount(value: Long): String {
    return when {
        value >= 1_000_000L -> {
            val formatted = value / 1_000_000.0
            if (formatted >= 10.0) String.format(java.util.Locale.US, "%.0fM", formatted)
            else String.format(java.util.Locale.US, "%.1fM", formatted).removeSuffix(".0M")
                .let { if (it.endsWith("M")) it else "${it}M" }
        }
        value >= 1_000L -> {
            val formatted = value / 1_000.0
            if (formatted >= 100.0) String.format(java.util.Locale.US, "%.0fK", formatted)
            else String.format(java.util.Locale.US, "%.1fK", formatted).removeSuffix(".0K")
                .let { if (it.endsWith("K")) it else "${it}K" }
        }
        else -> value.toString()
    }
}

fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(1)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(java.util.Locale.US, "%d:%02d", mins, secs)
}

fun emptyProfile(): CreatorProfile = CreatorProfile(
    displayName = "",
    handle = "",
    bio = "",
    profileImageRes = R.drawable.img_creator_avatar_1798554800249,
    followersCount = 0L,
    totalLikesCount = 0L,
    isVerified = false,
)

fun defaultProfile(): CreatorProfile = CreatorProfile(
    displayName = "Marcus Vance",
    handle = "@marcusframes",
    bio = "Cinematographer & night-street visualist. Shooting 4K stories in motion.",
    profileImageRes = R.drawable.img_creator_avatar_1798554800249,
    followersCount = 128_400L,
    totalLikesCount = 2_140_000L,
    isVerified = true,
)

fun defaultVideos(): List<VideoPost> = listOf(
    // --- SHORTS (Vertical 3:4 grid) ---
    VideoPost(
        id = "short_1",
        title = "Shinjuku Rain 2AM",
        caption = "Shinjuku rain at 2 AM — handheld 35mm anamorphic test #nightcinema #tokyo",
        audioTitle = "Original sound · Midnight Rain Tape",
        viewCount = 1_420_000L,
        likeCount = 184_200L,
        commentCount = 2_940L,
        shareCount = 11_800L,
        durationSeconds = 24,
        publishedLabel = "2 days ago",
        kind = VideoKind.SHORT,
        thumbnailRes = R.drawable.img_thumb_neon_city_1798554800357,
        gradePreset = GradePreset.NATURAL,
        isPinned = true,
        isLiked = true,
    ),
    VideoPost(
        id = "short_2",
        title = "Volcanic Coast Dusk",
        caption = "Golden hour tide break over black volcanic sand. No LUT on the sky.",
        audioTitle = "Original sound · Salt & Horizon",
        viewCount = 892_500L,
        likeCount = 96_400L,
        commentCount = 1_120L,
        shareCount = 6_430L,
        durationSeconds = 31,
        publishedLabel = "4 days ago",
        kind = VideoKind.SHORT,
        thumbnailRes = R.drawable.img_thumb_coastal_sunset_1798554802081,
        gradePreset = GradePreset.NATURAL,
        isPinned = true,
        isLiked = true,
    ),
    VideoPost(
        id = "short_3",
        title = "Morning Rig & Coffee",
        caption = "5-minute pour-over & desk rig setup before editing the new reel.",
        audioTitle = "Original sound · Studio Tungsten",
        viewCount = 418_200L,
        likeCount = 42_100L,
        commentCount = 584L,
        shareCount = 2_310L,
        durationSeconds = 19,
        publishedLabel = "1 week ago",
        kind = VideoKind.SHORT,
        thumbnailRes = R.drawable.img_thumb_studio_craft_1798554802510,
        gradePreset = GradePreset.NATURAL,
    ),
    VideoPost(
        id = "short_4",
        title = "Monochrome Alley",
        caption = "Monochrome cut: how shadow contrast shifts the entire mood of a street shot.",
        audioTitle = "Original sound · Silver Halide Beat",
        viewCount = 264_900L,
        likeCount = 28_600L,
        commentCount = 412L,
        shareCount = 1_890L,
        durationSeconds = 22,
        publishedLabel = "1 week ago",
        kind = VideoKind.SHORT,
        thumbnailRes = R.drawable.img_thumb_neon_city_1798554800357,
        gradePreset = GradePreset.NOIR,
    ),
    VideoPost(
        id = "short_5",
        title = "Tungsten Key Light",
        caption = "Warm tungsten breakdown for tiny home studios — single key light trick.",
        audioTitle = "Original sound · Low-Key Ambient",
        viewCount = 319_000L,
        likeCount = 34_800L,
        commentCount = 690L,
        shareCount = 3_420L,
        durationSeconds = 38,
        publishedLabel = "2 weeks ago",
        kind = VideoKind.SHORT,
        thumbnailRes = R.drawable.img_thumb_studio_craft_1798554802510,
        gradePreset = GradePreset.GOLDEN,
        isLiked = true,
    ),
    VideoPost(
        id = "short_6",
        title = "Basalt Cliff Drift",
        caption = "High-altitude drift along the basalt ridge right before fog rolled in.",
        audioTitle = "Original sound · Ocean Drift",
        viewCount = 196_400L,
        likeCount = 19_200L,
        commentCount = 248L,
        shareCount = 1_120L,
        durationSeconds = 27,
        publishedLabel = "3 weeks ago",
        kind = VideoKind.SHORT,
        thumbnailRes = R.drawable.img_thumb_coastal_sunset_1798554802081,
        gradePreset = GradePreset.CINEMA_COOL,
    ),
    VideoPost(
        id = "short_7",
        title = "Neon Reflection Run",
        caption = "Neon reflection tracking shot — gimbal settings in the breakdown.",
        audioTitle = "Original sound · Neon Pulse",
        viewCount = 528_700L,
        likeCount = 61_300L,
        commentCount = 1_045L,
        shareCount = 4_910L,
        durationSeconds = 16,
        publishedLabel = "1 month ago",
        kind = VideoKind.SHORT,
        thumbnailRes = R.drawable.img_thumb_neon_city_1798554800357,
        gradePreset = GradePreset.CINEMA_COOL,
    ),
    VideoPost(
        id = "short_8",
        title = "Evening Tide Audio",
        caption = "Evening coast soundscape recorded straight into a shotgun mic.",
        audioTitle = "Original sound · Coastal Dusk",
        viewCount = 143_800L,
        likeCount = 15_400L,
        commentCount = 198L,
        shareCount = 820L,
        durationSeconds = 42,
        publishedLabel = "1 month ago",
        kind = VideoKind.SHORT,
        thumbnailRes = R.drawable.img_thumb_coastal_sunset_1798554802081,
        gradePreset = GradePreset.GOLDEN,
    ),
    VideoPost(
        id = "short_9",
        title = "f/1.4 Glass Test",
        caption = "Black & white lens test on the walnut desk. Sharpness at f/1.4 is unreal.",
        audioTitle = "Original sound · Analog Shutter",
        viewCount = 207_300L,
        likeCount = 22_900L,
        commentCount = 310L,
        shareCount = 1_450L,
        durationSeconds = 21,
        publishedLabel = "2 months ago",
        kind = VideoKind.SHORT,
        thumbnailRes = R.drawable.img_thumb_studio_craft_1798554802510,
        gradePreset = GradePreset.NOIR,
    ),

    // --- LONG VIDEOS (YouTube-style 16:9 widescreen feed) ---
    VideoPost(
        id = "long_1",
        title = "How I Shoot Rainy Night Cinema in Tokyo (Full Color Grading Breakdown)",
        caption = "Complete camera setup, ISO strategy, anamorphic lens notes, and DaVinci Resolve node tree from our 3-night shoot in Shinjuku.",
        audioTitle = "Studio Commentary · 4K Master",
        viewCount = 612_400L,
        likeCount = 48_900L,
        commentCount = 1_840L,
        shareCount = 9_210L,
        durationSeconds = 768,
        publishedLabel = "5 days ago",
        kind = VideoKind.LONG,
        thumbnailRes = R.drawable.img_thumb_neon_city_1798554800357,
        gradePreset = GradePreset.NATURAL,
        isPinned = true,
    ),
    VideoPost(
        id = "long_2",
        title = "Chasing Golden Hour on Volcanic Cliffs — Drone Filmmaking Masterclass",
        caption = "From flight path planning in heavy coastal wind to capturing natural highlights without clipping the ocean reflections.",
        audioTitle = "Field Audio + Ambient Score",
        viewCount = 384_900L,
        likeCount = 31_200L,
        commentCount = 912L,
        shareCount = 5_180L,
        durationSeconds = 942,
        publishedLabel = "2 weeks ago",
        kind = VideoKind.LONG,
        thumbnailRes = R.drawable.img_thumb_coastal_sunset_1798554802081,
        gradePreset = GradePreset.GOLDEN,
        isLiked = true,
    ),
    VideoPost(
        id = "long_3",
        title = "My Minimalist Desk Rig & Warm Tungsten Lighting Setup for Solo Creators",
        caption = "A practical walkthrough of my daily cinema camera build, coffee corner aesthetic, and fast editing workflow.",
        audioTitle = "Studio Voiceover · Hi-Res Audio",
        viewCount = 249_600L,
        likeCount = 21_400L,
        commentCount = 640L,
        shareCount = 3_950L,
        durationSeconds = 614,
        publishedLabel = "1 month ago",
        kind = VideoKind.LONG,
        thumbnailRes = R.drawable.img_thumb_studio_craft_1798554802510,
        gradePreset = GradePreset.NATURAL,
    ),
    VideoPost(
        id = "long_4",
        title = "Noir vs Cyan Color Grade — Side-by-Side Street Film Study",
        caption = "Testing how two contrasting color palettes transform identical handheld shots from Tokyo alleys.",
        audioTitle = "Original sound · Grade Session",
        viewCount = 178_300L,
        likeCount = 14_700L,
        commentCount = 425L,
        shareCount = 2_190L,
        durationSeconds = 515,
        publishedLabel = "2 months ago",
        kind = VideoKind.LONG,
        thumbnailRes = R.drawable.img_thumb_neon_city_1798554800357,
        gradePreset = GradePreset.CINEMA_COOL,
    ),
)

fun defaultPlaylists(): List<Playlist> = listOf(
    Playlist(
        id = "pl_official_night",
        title = "Night Cinema Essentials",
        description = "Official creator picks combining rain-soaked Tokyo shorts & the full 4K grading breakdown.",
        ownerIsAdmin = true,
        isCreatorOfficial = true,
        videoIds = listOf("short_1", "short_4", "short_7", "long_1", "long_4"),
    ),
    Playlist(
        id = "pl_official_coast",
        title = "Coast & Studio Stories",
        description = "Golden-hour drone films, coastal soundscapes, and behind-the-scenes desk setups.",
        ownerIsAdmin = true,
        isCreatorOfficial = true,
        videoIds = listOf("short_2", "short_3", "short_5", "long_2", "long_3"),
    ),
    Playlist(
        id = "pl_visitor_default",
        title = "Watch Later",
        description = "Your personal queue of Shorts & Long Videos saved on this account.",
        ownerIsAdmin = false,
        isCreatorOfficial = false,
        videoIds = listOf("short_1", "long_2"),
    ),
)

fun defaultComments(): Map<String, List<VideoComment>> = mapOf(
    "short_1" to listOf(
        VideoComment(
            id = "c1",
            authorName = "Rafi Ahmed",
            text = "Rain reflections look unreal! Pure cinema vibes.",
            timeLabel = "1h ago",
            likeCount = 128L,
        ),
        VideoComment(
            id = "c2",
            authorName = "Marcus Vance",
            text = "Shot handheld at 1/50 shutter speed with a mist filter.",
            timeLabel = "45m ago",
            likeCount = 94L,
            isCreator = true,
        ),
        VideoComment(
            id = "c3",
            authorName = "Nadia Islam",
            text = "The color grading here is seriously next level.",
            timeLabel = "12m ago",
            likeCount = 41L,
        ),
    ),
    "short_2" to listOf(
        VideoComment(
            id = "c4",
            authorName = "Tariq Hasan",
            text = "That sky color with zero LUT is incredible.",
            timeLabel = "3h ago",
            likeCount = 67L,
        ),
        VideoComment(
            id = "c5",
            authorName = "Sadia Karim",
            text = "Feels like a movie trailer on the coast!",
            timeLabel = "2h ago",
            likeCount = 32L,
        ),
    ),
    "long_1" to listOf(
        VideoComment(
            id = "c6",
            authorName = "Imran Khan",
            text = "Best breakdown I have watched all week. Thanks for sharing the node tree!",
            timeLabel = "1d ago",
            likeCount = 214L,
        ),
        VideoComment(
            id = "c7",
            authorName = "Marcus Vance",
            text = "Glad it helped! Full preset notes coming in the next upload.",
            timeLabel = "20h ago",
            likeCount = 112L,
            isCreator = true,
        ),
    ),
)
