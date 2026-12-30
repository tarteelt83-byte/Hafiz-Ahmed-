package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserAccountDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    @get:PropertyName("isAdmin") @PropertyName("isAdmin") val isAdmin: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CreatorProfileDoc(
    @DocumentId val id: String = "",
    val displayName: String = "Marcus Vance",
    val bio: String = "Cinematographer & night-street visualist. Shooting 4K stories in motion.",
    val profileImageKey: String = "avatar_default",
    val profileImageUrl: String? = null,
    val followersCount: Long = 0L,
    val totalLikesCount: Long = 0L,
    val verified: Boolean = true,
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VideoDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val caption: String = "",
    val audioTitle: String = "",
    val kind: String = "SHORT",
    val gradePreset: String = "NATURAL",
    val thumbnailKey: String = "neon_city",
    val mediaUrl: String? = null,
    val durationSeconds: Long = 30L,
    val publishedLabel: String = "Just now",
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val shareCount: Long = 0L,
    val pinned: Boolean = false,
    val published: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CommentDoc(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val text: String = "",
    val likeCount: Long = 0L,
    val creatorBadge: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PlaylistDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val ownerUid: String = "",
    val creatorOfficial: Boolean = false,
    val videoIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdConfigDoc(
    @DocumentId val id: String = "",
    val adsEnabled: Boolean = true,
    val kahfAdsEnabled: Boolean = true,
    val muslimAdsEnabled: Boolean = true,
    val shortsAdInterval: Long = 3L,
    val longVideoMidRollTimestampsSec: List<Long> = listOf(180L, 480L),
    val adSkipDelaySeconds: Long = 5L,
    val kahfFeedUrl: String = "",
    val kahfPlacementId: String = "",
    val muslimAdsFeedUrl: String = "",
    val muslimAdsPlacementId: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

