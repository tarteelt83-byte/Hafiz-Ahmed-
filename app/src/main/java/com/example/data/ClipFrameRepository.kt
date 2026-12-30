package com.example.data

import android.content.Context
import androidx.annotation.DrawableRes
import com.example.R
import com.example.auth.ADMIN_EMAIL
import com.example.model.CreatorProfile
import com.example.model.GradePreset
import com.example.model.InStreamAdConfig
import com.example.model.Playlist
import com.example.model.VideoComment
import com.example.model.VideoKind
import com.example.model.VideoPost
import com.example.model.defaultComments
import com.example.model.defaultPlaylists
import com.example.model.defaultProfile
import com.example.model.defaultVideos
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ClipFrameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun thumbnailKeyForRes(@DrawableRes resId: Int): String = when (resId) {
        R.drawable.img_thumb_coastal_sunset_1798554802081 -> "coastal_sunset"
        R.drawable.img_thumb_studio_craft_1798554802510 -> "studio_craft"
        else -> "neon_city"
    }

    @DrawableRes
    private fun thumbnailResForKey(key: String): Int = when (key) {
        "coastal_sunset" -> R.drawable.img_thumb_coastal_sunset_1798554802081
        "studio_craft" -> R.drawable.img_thumb_studio_craft_1798554802510
        else -> R.drawable.img_thumb_neon_city_1798554800357
    }

    /**
     * Registers or updates the signed-in user's account doc and returns true if this user is an Admin.
     * Checks three server-authoritative sources (never cached):
     * 1. Verified email matching ADMIN_EMAIL
     * 2. Trusted /admins/{uid} document
     * 3. Console-set /users/{uid}.isAdmin == true
     */
    suspend fun ensureUserAndResolveAdmin(): Result<Boolean> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("No authenticated Firebase session."))
        val uid = user.uid
        return try {
            // Best-effort Auth backend refresh so email_verified stays fresh without failing offline hiccups
            try {
                user.reload().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep existing authenticated user snapshot
            }
            val refreshedUser = auth.currentUser ?: user
            val isVerifiedAdminEmail =
                refreshedUser.email.equals(ADMIN_EMAIL, ignoreCase = true) && refreshedUser.isEmailVerified
            val hasAdminDoc = try {
                db.collection("admins").document(uid).get(Source.SERVER).await().exists()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }

            val userRef = db.collection("users").document(uid)
            val existing = userRef.get(Source.SERVER).await()
            val hasUserDocAdmin = existing.exists() && existing.getBoolean("isAdmin") == true
            val isAdmin = isVerifiedAdminEmail || hasAdminDoc || hasUserDocAdmin

            val displayName = (refreshedUser.displayName?.takeIf { it.isNotBlank() } ?: "Hafiz Ahmed User").take(80)
            val photoUrl = refreshedUser.photoUrl?.toString()?.take(600)
            val email = refreshedUser.email?.take(200)

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "photoUrl" to photoUrl,
                    "isAdmin" to isAdmin,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                userRef.set(payload).await()
            } else {
                // Never overwrite server-managed isAdmin; safely sync basic profile fields
                try {
                    val updates = mapOf(
                        "displayName" to displayName,
                        "email" to email,
                        "photoUrl" to photoUrl,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    userRef.update(updates).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Console-edited user docs remain readable even if optional metadata differs
                }
            }

            if (isAdmin) {
                ensureSeedDataIfAdmin(uid)
            }

            Result.success(isAdmin)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    /**
     * Real-time listener for /users/{uid}.isAdmin combined with verified email & /admins/{uid}.
     * Flipping isAdmin in Firebase Console promotes the user live without restarting the app.
     */
    fun observeIsAdmin(currentUserId: String): Flow<Boolean> = flow {
        if (currentUserId.isBlank()) return@flow
        val path = "users/$currentUserId"
        val user = auth.currentUser
        val isVerifiedAdminEmail =
            user?.email.equals(ADMIN_EMAIL, ignoreCase = true) && (user?.isEmailVerified == true)
        val hasAdminDoc = try {
            db.collection("admins").document(currentUserId).get(Source.SERVER).await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

        emitAll(
            db.collection("users").document(currentUserId)
                .snapshots()
                .map { snapshot ->
                    val userDocAdmin = snapshot.exists() && snapshot.getBoolean("isAdmin") == true
                    isVerifiedAdminEmail || hasAdminDoc || userDocAdmin
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    emit(isVerifiedAdminEmail || hasAdminDoc)
                },
        )
    }

    suspend fun ensureSeedDataIfAdmin(adminUid: String) {
        try {
            seedInitialDataIfMissing(adminUid)
            seedAdConfigIfMissing(adminUid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "creatorProfiles/$CREATOR_PROFILE_ID")
        }
    }

    /**
     * One-time idempotent starter catalog seed run strictly by the Admin on an empty database.
     */
    private suspend fun seedInitialDataIfMissing(adminUid: String) {
        val profileRef = db.collection("creatorProfiles").document(CREATOR_PROFILE_ID)
        val snap = profileRef.get(Source.SERVER).await()
        if (snap.exists()) return

        val batch = db.batch()
        val defProfile = defaultProfile()
        batch.set(
            profileRef,
            mapOf(
                "displayName" to defProfile.displayName,
                "bio" to defProfile.bio,
                "profileImageKey" to "avatar_default",
                "followersCount" to defProfile.followersCount,
                "totalLikesCount" to defProfile.totalLikesCount,
                "verified" to true,
                "updatedByUid" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )

        defaultVideos().forEach { v ->
            val vRef = db.collection("videos").document(v.id)
            batch.set(
                vRef,
                mapOf(
                    "title" to v.title,
                    "caption" to v.caption,
                    "audioTitle" to v.audioTitle,
                    "kind" to v.kind.name,
                    "gradePreset" to v.gradePreset.name,
                    "thumbnailKey" to thumbnailKeyForRes(v.thumbnailRes),
                    "durationSeconds" to v.durationSeconds.toLong(),
                    "publishedLabel" to v.publishedLabel,
                    "viewCount" to v.viewCount,
                    "likeCount" to v.likeCount,
                    "commentCount" to v.commentCount,
                    "shareCount" to v.shareCount,
                    "pinned" to v.isPinned,
                    "published" to true,
                    "createdByUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }

        defaultPlaylists().filter { it.isCreatorOfficial }.forEach { pl ->
            val pRef = db.collection("playlists").document(pl.id)
            batch.set(
                pRef,
                mapOf(
                    "title" to pl.title,
                    "description" to pl.description,
                    "ownerUid" to adminUid,
                    "creatorOfficial" to true,
                    "videoIds" to pl.videoIds,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }

        defaultComments().forEach { (videoId, list) ->
            list.forEach { c ->
                val cRef = db.collection("videos").document(videoId).collection("comments").document(c.id)
                batch.set(
                    cRef,
                    mapOf(
                        "videoId" to videoId,
                        "userId" to adminUid,
                        "authorName" to c.authorName,
                        "text" to c.text,
                        "likeCount" to 0L,
                        "creatorBadge" to c.isCreator,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
        }

        batch.commit().await()
    }

    /**
     * Ensures adConfig/main exists so Admin can manage video-stream-only ads remotely.
     */
    private suspend fun seedAdConfigIfMissing(adminUid: String) {
        val configRef = db.collection("adConfig").document(AD_CONFIG_ID)
        val snap = configRef.get(Source.SERVER).await()
        if (snap.exists()) return
        val defaults = InStreamAdConfig()
        configRef.set(
            mapOf(
                "adsEnabled" to defaults.adsEnabled,
                "kahfAdsEnabled" to defaults.kahfAdsEnabled,
                "muslimAdsEnabled" to defaults.muslimAdsEnabled,
                "shortsAdInterval" to defaults.shortsAdInterval.toLong(),
                "longVideoMidRollTimestampsSec" to defaults.longVideoMidRollTimestampsSec.map { it.toLong() },
                "adSkipDelaySeconds" to defaults.adSkipDelaySeconds.toLong(),
                "kahfFeedUrl" to defaults.kahfFeedUrl,
                "kahfPlacementId" to defaults.kahfPlacementId,
                "muslimAdsFeedUrl" to defaults.muslimAdsFeedUrl,
                "muslimAdsPlacementId" to defaults.muslimAdsPlacementId,
                "updatedByUid" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    fun observeAdConfig(currentUserId: String): Flow<InStreamAdConfig> = flow {
        if (currentUserId.isBlank()) return@flow
        val path = "adConfig/$AD_CONFIG_ID"
        emitAll(
            db.collection("adConfig").document(AD_CONFIG_ID)
                .snapshots()
                .map { snapshot ->
                    val doc = snapshot.toObject(
                        AdConfigDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ) ?: return@map InStreamAdConfig()
                    InStreamAdConfig(
                        adsEnabled = doc.adsEnabled,
                        kahfAdsEnabled = doc.kahfAdsEnabled,
                        muslimAdsEnabled = doc.muslimAdsEnabled,
                        shortsAdInterval = doc.shortsAdInterval.toInt().coerceIn(1, 20),
                        longVideoMidRollTimestampsSec = doc.longVideoMidRollTimestampsSec
                            .map { it.toInt() }
                            .filter { it >= 10 }
                            .distinct()
                            .sorted()
                            .take(12),
                        adSkipDelaySeconds = doc.adSkipDelaySeconds.toInt().coerceIn(0, 15),
                        kahfFeedUrl = doc.kahfFeedUrl.trim(),
                        kahfPlacementId = doc.kahfPlacementId.trim(),
                        muslimAdsFeedUrl = doc.muslimAdsFeedUrl.trim(),
                        muslimAdsPlacementId = doc.muslimAdsPlacementId.trim(),
                    )
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    emit(InStreamAdConfig())
                },
        )
    }

    suspend fun updateAdConfig(config: InStreamAdConfig): Result<Unit> {
        val path = "adConfig/$AD_CONFIG_ID"
        return try {
            val uid = requireUserId()
            val cleanKahfUrl = config.kahfFeedUrl.trim().take(500)
            val cleanMuslimUrl = config.muslimAdsFeedUrl.trim().take(500)
            require(cleanKahfUrl.isEmpty() || cleanKahfUrl.startsWith("https://")) {
                "Kahf Ads feed URL must start with https://"
            }
            require(cleanMuslimUrl.isEmpty() || cleanMuslimUrl.startsWith("https://")) {
                "Muslim Ads Network feed URL must start with https://"
            }
            val cleanMidRolls = config.longVideoMidRollTimestampsSec
                .filter { it >= 10 }
                .distinct()
                .sorted()
                .take(12)
                .map { it.toLong() }

            db.collection("adConfig").document(AD_CONFIG_ID)
                .set(
                    mapOf(
                        "adsEnabled" to config.adsEnabled,
                        "kahfAdsEnabled" to config.kahfAdsEnabled,
                        "muslimAdsEnabled" to config.muslimAdsEnabled,
                        "shortsAdInterval" to config.shortsAdInterval.coerceIn(1, 20).toLong(),
                        "longVideoMidRollTimestampsSec" to cleanMidRolls,
                        "adSkipDelaySeconds" to config.adSkipDelaySeconds.coerceIn(0, 15).toLong(),
                        "kahfFeedUrl" to cleanKahfUrl,
                        "kahfPlacementId" to config.kahfPlacementId.trim().take(120),
                        "muslimAdsFeedUrl" to cleanMuslimUrl,
                        "muslimAdsPlacementId" to config.muslimAdsPlacementId.trim().take(120),
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeCreatorProfile(currentUserId: String): Flow<CreatorProfile?> = flow {
        if (currentUserId.isBlank()) return@flow
        val path = "creatorProfiles/$CREATOR_PROFILE_ID"
        emitAll(
            db.collection("creatorProfiles").document(CREATOR_PROFILE_ID)
                .snapshots()
                .map { snapshot ->
                    val doc = snapshot.toObject(
                        CreatorProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ) ?: return@map null
                    CreatorProfile(
                        displayName = doc.displayName,
                        handle = "",
                        bio = doc.bio,
                        profileImageRes = R.drawable.img_creator_avatar_1798554800249,
                        profileImageUri = null,
                        followersCount = doc.followersCount,
                        totalLikesCount = doc.totalLikesCount,
                        isVerified = doc.verified,
                    )
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    fun observeIsFollowing(currentUserId: String): Flow<Boolean> = flow {
        if (currentUserId.isBlank()) return@flow
        val path = "creatorProfiles/$CREATOR_PROFILE_ID/followers/$currentUserId"
        emitAll(
            db.collection("creatorProfiles").document(CREATOR_PROFILE_ID)
                .collection("followers").document(currentUserId)
                .snapshots()
                .map { it.exists() }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    fun observeVideos(currentUserId: String): Flow<List<VideoPost>> = flow {
        if (currentUserId.isBlank()) return@flow
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VideoDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).map { doc ->
                        val kind = enumValues<VideoKind>().firstOrNull { it.name == doc.kind } ?: VideoKind.SHORT
                        val grade = enumValues<GradePreset>().firstOrNull { it.name == doc.gradePreset } ?: GradePreset.NATURAL
                        VideoPost(
                            id = doc.id,
                            title = doc.title,
                            caption = doc.caption,
                            audioTitle = doc.audioTitle,
                            viewCount = doc.viewCount,
                            likeCount = doc.likeCount,
                            commentCount = doc.commentCount,
                            shareCount = doc.shareCount,
                            durationSeconds = doc.durationSeconds.toInt().coerceAtLeast(1),
                            publishedLabel = doc.publishedLabel,
                            kind = kind,
                            thumbnailRes = thumbnailResForKey(doc.thumbnailKey),
                            gradePreset = grade,
                            isPinned = doc.pinned,
                            isLiked = false,
                        )
                    }.sortedWith(
                        compareByDescending<VideoPost> { it.isPinned }
                            .thenByDescending { it.viewCount },
                    )
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun fetchUserLikedVideoIds(currentUserId: String, videoIds: List<String>): Set<String> {
        if (currentUserId.isBlank() || videoIds.isEmpty()) return emptySet()
        return try {
            coroutineScope {
                videoIds.map { videoId ->
                    async {
                        val exists = db.collection("videos").document(videoId)
                            .collection("likes").document(currentUserId)
                            .get(Source.SERVER).await().exists()
                        if (exists) videoId else null
                    }
                }.awaitAll().filterNotNull().toSet()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "videos/*/likes/$currentUserId")
            emptySet()
        }
    }

    fun observePlaylists(currentUserId: String): Flow<List<Playlist>> = flow {
        if (currentUserId.isBlank()) return@flow
        val officialFlow = db.collection("playlists")
            .whereEqualTo("creatorOfficial", true)
            .snapshots()
            .map { snap -> snap.toObjects(PlaylistDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val mineFlow = db.collection("playlists")
            .whereEqualTo("ownerUid", currentUserId)
            .snapshots()
            .map { snap -> snap.toObjects(PlaylistDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        emitAll(
            combine(officialFlow, mineFlow) { official, mine ->
                (official + mine)
                    .distinctBy { it.id }
                    .map { doc ->
                        Playlist(
                            id = doc.id,
                            title = doc.title,
                            description = doc.description,
                            ownerIsAdmin = doc.creatorOfficial,
                            isCreatorOfficial = doc.creatorOfficial,
                            videoIds = doc.videoIds,
                        )
                    }
            }.catch { error ->
                val fe = unwrapFirestoreError(error)
                if (fe == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == currentUserId) {
                    handleFirestoreError(fe ?: error, OperationType.LIST, "playlists")
                }
                throw error
            },
        )
    }

    fun observeComments(currentUserId: String, videoId: String): Flow<List<VideoComment>> = flow {
        if (currentUserId.isBlank() || videoId.isBlank()) return@flow
        val path = "videos/$videoId/comments"
        emitAll(
            db.collection("videos").document(videoId)
                .collection("comments")
                .whereEqualTo("videoId", videoId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CommentDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                        .map { doc ->
                            VideoComment(
                                id = doc.id,
                                authorName = doc.authorName,
                                text = doc.text,
                                timeLabel = "Live",
                                likeCount = doc.likeCount,
                                isLiked = false,
                                isCreator = doc.creatorBadge,
                            )
                        }
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    // --- Atomic Real-Time Mutations ---

    suspend fun toggleFollow(currentlyFollowing: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val profileRef = db.collection("creatorProfiles").document(CREATOR_PROFILE_ID)
        val followerRef = profileRef.collection("followers").document(uid)
        val path = profileRef.path
        return try {
            val delta = if (currentlyFollowing) -1L else 1L
            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(followerRef)
            } else {
                batch.set(
                    followerRef,
                    mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp()),
                )
            }
            batch.update(
                profileRef,
                mapOf(
                    "followersCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(!currentlyFollowing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(videoId: String, currentlyLiked: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val videoRef = db.collection("videos").document(videoId)
        val likeRef = videoRef.collection("likes").document(uid)
        val profileRef = db.collection("creatorProfiles").document(CREATOR_PROFILE_ID)
        return try {
            val delta = if (currentlyLiked) -1L else 1L
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
            } else {
                batch.set(
                    likeRef,
                    mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp()),
                )
            }
            batch.update(
                videoRef,
                mapOf(
                    "likeCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                profileRef,
                mapOf(
                    "totalLikesCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(!currentlyLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, videoRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateCreatorProfile(displayName: String, bio: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val profileRef = db.collection("creatorProfiles").document(CREATOR_PROFILE_ID)
            profileRef.update(
                mapOf(
                    "displayName" to displayName.trim().take(80),
                    "bio" to bio.trim().take(300),
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "creatorProfiles/$CREATOR_PROFILE_ID")
            Result.failure(e)
        }
    }

    suspend fun publishVideo(
        title: String,
        caption: String,
        audioTitle: String,
        kind: VideoKind,
        durationSeconds: Int,
        @DrawableRes coverRes: Int,
        gradePreset: GradePreset,
    ): Result<String> {
        val id = "vid_${UUID.randomUUID().toString().take(8)}"
        return try {
            val uid = requireUserId()
            val videoRef = db.collection("videos").document(id)
            videoRef.set(
                mapOf(
                    "title" to title.trim().take(140),
                    "caption" to caption.trim().take(500),
                    "audioTitle" to audioTitle.trim().take(120),
                    "kind" to kind.name,
                    "gradePreset" to gradePreset.name,
                    "thumbnailKey" to thumbnailKeyForRes(coverRes),
                    "durationSeconds" to durationSeconds.coerceIn(1, 86400).toLong(),
                    "publishedLabel" to "Just now",
                    "viewCount" to 1L,
                    "likeCount" to 0L,
                    "commentCount" to 0L,
                    "shareCount" to 0L,
                    "pinned" to false,
                    "published" to true,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "videos/$id")
            Result.failure(e)
        }
    }

    suspend fun togglePinVideo(videoId: String, newPinned: Boolean): Result<Unit> {
        return try {
            requireUserId()
            db.collection("videos").document(videoId)
                .update(
                    mapOf(
                        "pinned" to newPinned,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId")
            Result.failure(e)
        }
    }

    suspend fun deleteVideo(videoId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("videos").document(videoId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "videos/$videoId")
            Result.failure(e)
        }
    }

    suspend fun recordShare(videoId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("videos").document(videoId)
                .update(
                    mapOf(
                        "shareCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId")
            Result.failure(e)
        }
    }

    suspend fun addComment(
        videoId: String,
        authorName: String,
        text: String,
        isAdmin: Boolean,
    ): Result<Unit> {
        val commentId = "cmt_${UUID.randomUUID().toString().take(8)}"
        return try {
            val uid = requireUserId()
            val videoRef = db.collection("videos").document(videoId)
            val commentRef = videoRef.collection("comments").document(commentId)
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "videoId" to videoId,
                    "userId" to uid,
                    "authorName" to authorName.trim().ifEmpty { "Viewer" }.take(80),
                    "text" to text.trim().take(500),
                    "likeCount" to 0L,
                    "creatorBadge" to isAdmin,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                videoRef,
                mapOf(
                    "commentCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "videos/$videoId/comments/$commentId")
            Result.failure(e)
        }
    }

    suspend fun toggleCommentLike(
        videoId: String,
        commentId: String,
        currentlyLiked: Boolean,
    ): Result<Unit> {
        return try {
            requireUserId()
            val delta = if (currentlyLiked) -1L else 1L
            db.collection("videos").document(videoId)
                .collection("comments").document(commentId)
                .update(
                    mapOf(
                        "likeCount" to FieldValue.increment(delta),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId/comments/$commentId")
            Result.failure(e)
        }
    }

    suspend fun deleteComment(videoId: String, commentId: String): Result<Unit> {
        return try {
            requireUserId()
            val videoRef = db.collection("videos").document(videoId)
            val commentRef = videoRef.collection("comments").document(commentId)
            val batch = db.batch()
            batch.delete(commentRef)
            batch.update(
                videoRef,
                mapOf(
                    "commentCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "videos/$videoId/comments/$commentId")
            Result.failure(e)
        }
    }

    suspend fun createPlaylist(
        title: String,
        description: String,
        isAdmin: Boolean,
    ): Result<String> {
        val plId = "pl_${UUID.randomUUID().toString().take(8)}"
        return try {
            val uid = requireUserId()
            db.collection("playlists").document(plId)
                .set(
                    mapOf(
                        "title" to title.trim().take(80),
                        "description" to description.trim().take(300),
                        "ownerUid" to uid,
                        "creatorOfficial" to isAdmin,
                        "videoIds" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(plId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "playlists/$plId")
            Result.failure(e)
        }
    }

    suspend fun updatePlaylistVideos(playlistId: String, videoIds: List<String>): Result<Unit> {
        return try {
            requireUserId()
            db.collection("playlists").document(playlistId)
                .update(
                    mapOf(
                        "videoIds" to videoIds.take(100),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "playlists/$playlistId")
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("playlists").document(playlistId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "playlists/$playlistId")
            Result.failure(e)
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    companion object {
        const val CREATOR_PROFILE_ID = "main"
        const val AD_CONFIG_ID = "main"
    }
}
