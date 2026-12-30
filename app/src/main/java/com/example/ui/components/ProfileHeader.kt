package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CreatorProfile
import com.example.model.formatCompactCount
import com.example.ui.theme.GlacierPearl
import com.example.ui.theme.LiquidChampagne
import com.example.ui.theme.SatinBronze

private val DarkAvatarHalo = Brush.sweepGradient(
    colors = listOf(LiquidChampagne, Color.White, GlacierPearl, LiquidChampagne),
)
private val LightAvatarHalo = Brush.sweepGradient(
    colors = listOf(SatinBronze, Color.White, Color(0xFF6B94BF), SatinBronze),
)

@Composable
fun ProfileHeader(
    profile: CreatorProfile,
    isAdmin: Boolean,
    isDarkTheme: Boolean,
    onAvatarClick: () -> Unit,
    onBioClick: () -> Unit,
    onStatsClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(26.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .liquidGlass(
                shape = cardShape,
                isDarkTheme = isDarkTheme,
                elevated = true,
                borderWidth = 1.dp,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .testTag("profile_header_row"),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Enlarged 116.dp circular focal avatar with instant pre-baked texture
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .border(
                        width = 3.dp,
                        brush = if (isDarkTheme) DarkAvatarHalo else LightAvatarHalo,
                        shape = CircleShape,
                    )
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .then(
                        if (isAdmin) Modifier.clickable(onClick = onAvatarClick)
                        else Modifier,
                    )
                    .testTag("profile_avatar_image"),
                contentAlignment = Alignment.Center,
            ) {
                val pickedUri = profile.profileImageUri
                if (pickedUri != null) {
                    AsyncImage(
                        model = rememberCrispImageRequest(context, pickedUri, 120.dp, 120.dp),
                        contentDescription = stringResource(R.string.content_desc_avatar),
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.Medium,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                    )
                } else {
                    val avatarBitmap = remember(profile.profileImageRes) {
                        TextureEngine.getThumbnail(
                            context = context,
                            resId = profile.profileImageRes,
                            grade = com.example.model.GradePreset.NATURAL,
                            targetWidthPx = 512,
                        )
                    }
                    androidx.compose.foundation.Image(
                        bitmap = avatarBitmap,
                        contentDescription = stringResource(R.string.content_desc_avatar),
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Expanded left-aligned info column with bold high-contrast typography
            Column(
                modifier = Modifier
                    .weight(1f)
                    .testTag("profile_info_column"),
                horizontalAlignment = Alignment.Start,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start,
                ) {
                    Text(
                        text = profile.displayName,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (profile.isVerified) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = stringResource(R.string.content_desc_verified),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Crisp bold bio / description — tappable by Admin only
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (isAdmin) Modifier.clickable(onClick = onBioClick)
                            else Modifier,
                        )
                        .padding(vertical = 2.dp)
                        .testTag("profile_bio_row"),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = profile.bio.ifBlank {
                            if (isAdmin) "Tap to add bio description" else ""
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (profile.bio.isNotBlank()) {
                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.86f)
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isAdmin) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.action_edit_profile),
                            tint = if (isDarkTheme) LiquidChampagne else SatinBronze,
                            modifier = Modifier
                                .padding(top = 3.dp)
                                .size(15.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bold, balanced 2-column Followers & Likes cards
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_stats_row"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EnlargedStatCard(
                        count = formatCompactCount(profile.followersCount),
                        label = stringResource(R.string.label_followers),
                        isDarkTheme = isDarkTheme,
                        onClick = { onStatsClick("${formatCompactCount(profile.followersCount)} followers") },
                        modifier = Modifier.weight(1f),
                    )
                    EnlargedStatCard(
                        count = formatCompactCount(profile.totalLikesCount),
                        label = stringResource(R.string.label_likes),
                        isDarkTheme = isDarkTheme,
                        onClick = { onStatsClick("${formatCompactCount(profile.totalLikesCount)} total likes") },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun EnlargedStatCard(
    count: String,
    label: String,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(14.dp)
    val bgColor = if (isDarkTheme) Color(0x14FFFFFF) else Color(0xB8FFFFFF)
    val strokeColor = if (isDarkTheme) Color(0x30FFFFFF) else Color(0x2811141E)

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(pillShape)
            .background(bgColor)
            .border(width = 1.dp, color = strokeColor, shape = pillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = count,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 19.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
