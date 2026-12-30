package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ProfileTab
import com.example.ui.theme.ChampagneIvory
import com.example.ui.theme.LiquidChampagne
import com.example.ui.theme.LiquidChampagneRich
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.SatinBronze
import com.example.ui.theme.SatinObsidian
import com.example.ui.theme.SatinObsidianMid

private val DarkMetallicBrush = Brush.linearGradient(
    colors = listOf(LiquidChampagneRich, LiquidChampagne, Color(0xFFF7EEDA), LiquidChampagne),
)
private val LightMetallicBrush = Brush.linearGradient(
    colors = listOf(SatinObsidian, SatinObsidianMid, Color(0xFF333B52)),
)
private val LightActiveTabBrush = Brush.horizontalGradient(
    colors = listOf(SatinObsidian, SatinObsidianMid),
)

/**
 * Instant zero-lag role-separated controls with bold, crisp typography:
 * - Admin: Edit Profile + Share + flagship Upload Video studio card
 * - Visitor: full-width Follow / Following button in the exact Upload Video slot
 */
@Composable
fun ProfileActionButtons(
    isAdmin: Boolean,
    isFollowing: Boolean,
    isDarkTheme: Boolean,
    onFollowClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onShareClick: () -> Unit,
    onUploadVideoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttonShape = RoundedCornerShape(16.dp)
    val uploadCardShape = RoundedCornerShape(20.dp)

    if (isAdmin) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Admin-only Edit Profile & Share row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .liquidGlass(
                            shape = buttonShape,
                            isDarkTheme = isDarkTheme,
                            elevated = true,
                        )
                        .clickable(onClick = onEditProfileClick)
                        .testTag("edit_profile_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = stringResource(R.string.action_edit_profile),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .height(50.dp)
                        .liquidGlass(
                            shape = buttonShape,
                            isDarkTheme = isDarkTheme,
                            elevated = true,
                        )
                        .clickable(onClick = onShareClick)
                        .padding(horizontal = 22.dp)
                        .testTag("share_profile_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.content_desc_share),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = stringResource(R.string.action_share),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Upgraded flagship Upload Video Creator Studio button (Admin only)
            val uploadInk = if (isDarkTheme) ObsidianDeep else ChampagneIvory
            val badgeBg = if (isDarkTheme) ObsidianDeep.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.16f)
            val borderStroke = if (isDarkTheme) Color.White.copy(alpha = 0.45f) else ChampagneIvory.copy(alpha = 0.25f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(uploadCardShape)
                    .background(if (isDarkTheme) DarkMetallicBrush else LightMetallicBrush)
                    .border(width = 1.dp, color = borderStroke, shape = uploadCardShape)
                    .clickable(onClick = onUploadVideoClick)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("upload_video_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoCall,
                        contentDescription = stringResource(R.string.content_desc_upload),
                        tint = uploadInk,
                        modifier = Modifier.size(26.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.action_upload_video),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = uploadInk,
                        maxLines = 1,
                    )
                    Text(
                        text = "Short (9:16) or Long Video (16:9)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = uploadInk.copy(alpha = 0.80f),
                        maxLines = 1,
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = uploadInk,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    } else {
        // Visitor view: prominent full-width Follow / Following button in exact Upload Video slot
        val followInk = if (isFollowing) {
            MaterialTheme.colorScheme.onBackground
        } else if (isDarkTheme) {
            ObsidianDeep
        } else {
            ChampagneIvory
        }

        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(54.dp)
                .then(
                    if (isFollowing) {
                        Modifier.liquidGlass(
                            shape = buttonShape,
                            isDarkTheme = isDarkTheme,
                            elevated = true,
                        )
                    } else {
                        Modifier
                            .clip(buttonShape)
                            .background(if (isDarkTheme) DarkMetallicBrush else LightMetallicBrush)
                    },
                )
                .clickable(onClick = onFollowClick)
                .testTag("follow_button"),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (isFollowing) Icons.Rounded.Check else Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    tint = followInk,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (isFollowing) R.string.action_following else R.string.action_follow,
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = followInk,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun ProfileTabStrip(
    selectedTab: ProfileTab,
    isDarkTheme: Boolean,
    onTabSelected: (ProfileTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackShape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .liquidGlass(
                shape = trackShape,
                isDarkTheme = isDarkTheme,
                elevated = false,
                borderWidth = 1.dp,
            )
            .padding(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ProfileTabItem(
                icon = if (selectedTab == ProfileTab.SHORTS) Icons.Rounded.GridView else Icons.Outlined.GridView,
                label = stringResource(R.string.tab_shorts),
                contentDescription = stringResource(R.string.content_desc_tab_shorts),
                isSelected = selectedTab == ProfileTab.SHORTS,
                isDarkTheme = isDarkTheme,
                testTag = "tab_shorts",
                onClick = { onTabSelected(ProfileTab.SHORTS) },
                modifier = Modifier.weight(1f),
            )
            ProfileTabItem(
                icon = if (selectedTab == ProfileTab.LONG_VIDEOS) Icons.Rounded.SmartDisplay else Icons.Outlined.SmartDisplay,
                label = stringResource(R.string.tab_videos),
                contentDescription = stringResource(R.string.content_desc_tab_long_videos),
                isSelected = selectedTab == ProfileTab.LONG_VIDEOS,
                isDarkTheme = isDarkTheme,
                testTag = "tab_long_videos",
                onClick = { onTabSelected(ProfileTab.LONG_VIDEOS) },
                modifier = Modifier.weight(1f),
            )
            ProfileTabItem(
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                label = stringResource(R.string.tab_playlists),
                contentDescription = stringResource(R.string.content_desc_tab_playlists),
                isSelected = selectedTab == ProfileTab.PLAYLISTS,
                isDarkTheme = isDarkTheme,
                testTag = "tab_playlists",
                onClick = { onTabSelected(ProfileTab.PLAYLISTS) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ProfileTabItem(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    isSelected: Boolean,
    isDarkTheme: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColor = if (isDarkTheme) LiquidChampagne else ChampagneIvory
    val inactiveColor = if (isDarkTheme) {
        Color(0xFFD0D6E4)
    } else {
        SatinBronze
    }
    val pillShape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .height(48.dp)
            .then(
                if (isSelected) {
                    if (isDarkTheme) {
                        Modifier.liquidGlass(
                            shape = pillShape,
                            isDarkTheme = true,
                            elevated = true,
                            borderWidth = 1.dp,
                        )
                    } else {
                        Modifier
                            .clip(pillShape)
                            .background(LightActiveTabBrush)
                    }
                } else {
                    Modifier.clip(pillShape)
                },
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isSelected) activeColor else inactiveColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (isSelected) activeColor else inactiveColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
