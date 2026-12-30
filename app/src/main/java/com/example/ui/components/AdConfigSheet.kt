package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.InStreamAdConfig
import com.example.model.formatDuration

/**
 * Admin-only bottom sheet for configuring Firestore-backed video-stream-only ad networks
 * (Kahf Ads & Muslim Ads Network). Zero banner or layout ads are supported.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdConfigSheet(
    currentConfig: InStreamAdConfig,
    isDarkTheme: Boolean,
    onSave: (InStreamAdConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var adsEnabled by remember(currentConfig) { mutableStateOf(currentConfig.adsEnabled) }
    var kahfEnabled by remember(currentConfig) { mutableStateOf(currentConfig.kahfAdsEnabled) }
    var muslimEnabled by remember(currentConfig) { mutableStateOf(currentConfig.muslimAdsEnabled) }
    var shortsInterval by remember(currentConfig) { mutableIntStateOf(currentConfig.shortsAdInterval) }
    var skipDelay by remember(currentConfig) { mutableIntStateOf(currentConfig.adSkipDelaySeconds) }
    var midRollInput by remember(currentConfig) {
        mutableStateOf(currentConfig.longVideoMidRollTimestampsSec.joinToString(", "))
    }
    var kahfFeedUrl by remember(currentConfig) { mutableStateOf(currentConfig.kahfFeedUrl) }
    var kahfPlacementId by remember(currentConfig) { mutableStateOf(currentConfig.kahfPlacementId) }
    var muslimFeedUrl by remember(currentConfig) { mutableStateOf(currentConfig.muslimAdsFeedUrl) }
    var muslimPlacementId by remember(currentConfig) { mutableStateOf(currentConfig.muslimAdsPlacementId) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedTimestamps = remember(midRollInput) {
        midRollInput.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it >= 10 }
            .distinct()
            .sorted()
            .take(12)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = "In-Stream Video Ads",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Text(
                text = "Video player streams only — banners, popups, and layout ads are disabled app-wide.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Master switch
            AdConfigToggleRow(
                title = "Enable In-Stream Ads",
                subtitle = "Shorts feed intervals & Long-Form mid-rolls",
                checked = adsEnabled,
                isDarkTheme = isDarkTheme,
                testTag = "ad_config_master_switch",
                onCheckedChange = { adsEnabled = it },
            )

            // Shorts interval stepper
            AdConfigStepperRow(
                title = "Shorts Ad Interval",
                valueLabel = "Every $shortsInterval ${if (shortsInterval == 1) "video" else "videos"}",
                isDarkTheme = isDarkTheme,
                decrementEnabled = shortsInterval > 1,
                incrementEnabled = shortsInterval < 20,
                onDecrement = { shortsInterval = (shortsInterval - 1).coerceAtLeast(1) },
                onIncrement = { shortsInterval = (shortsInterval + 1).coerceAtMost(20) },
                testTagPrefix = "ad_config_shorts_interval",
            )

            // Skip delay stepper
            AdConfigStepperRow(
                title = "Skip Button Countdown",
                valueLabel = if (skipDelay == 0) "Instant skip" else "${skipDelay}s delay",
                isDarkTheme = isDarkTheme,
                decrementEnabled = skipDelay > 0,
                incrementEnabled = skipDelay < 15,
                onDecrement = { skipDelay = (skipDelay - 1).coerceAtLeast(0) },
                onIncrement = { skipDelay = (skipDelay + 1).coerceAtMost(15) },
                testTagPrefix = "ad_config_skip_delay",
            )

            // Long-form mid-roll timestamps
            OutlinedTextField(
                value = midRollInput,
                onValueChange = { midRollInput = it },
                label = { Text("Long-Form Mid-Roll Timestamps (seconds)") },
                supportingText = {
                    val preview = if (parsedTimestamps.isEmpty()) "No mid-rolls configured"
                    else parsedTimestamps.joinToString(" · ") { formatDuration(it) }
                    Text("Breaks at: $preview")
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ad_config_midroll_input"),
            )

            // Kahf Ads toggle + feed slots
            AdConfigToggleRow(
                title = "Kahf Ads",
                subtitle = "Halal-filtered video stream network",
                checked = kahfEnabled,
                isDarkTheme = isDarkTheme,
                testTag = "ad_config_kahf_switch",
                onCheckedChange = { kahfEnabled = it },
            )
            OutlinedTextField(
                value = kahfPlacementId,
                onValueChange = { kahfPlacementId = it },
                label = { Text("Kahf Ads Placement ID (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = kahfFeedUrl,
                onValueChange = {
                    kahfFeedUrl = it
                    validationError = null
                },
                label = { Text("Kahf Ads Feed URL (https://)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Muslim Ads Network toggle + feed slots
            AdConfigToggleRow(
                title = "Muslim Ads Network",
                subtitle = "Shariah-compliant video stream network",
                checked = muslimEnabled,
                isDarkTheme = isDarkTheme,
                testTag = "ad_config_muslim_switch",
                onCheckedChange = { muslimEnabled = it },
            )
            OutlinedTextField(
                value = muslimPlacementId,
                onValueChange = { muslimPlacementId = it },
                label = { Text("Muslim Ads Placement ID (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = muslimFeedUrl,
                onValueChange = {
                    muslimFeedUrl = it
                    validationError = null
                },
                label = { Text("Muslim Ads Feed URL (https://)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            validationError?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    val cleanKahf = kahfFeedUrl.trim()
                    val cleanMuslim = muslimFeedUrl.trim()
                    if (cleanKahf.isNotEmpty() && !cleanKahf.startsWith("https://")) {
                        validationError = "Kahf Ads Feed URL must start with https://"
                        return@Button
                    }
                    if (cleanMuslim.isNotEmpty() && !cleanMuslim.startsWith("https://")) {
                        validationError = "Muslim Ads Feed URL must start with https://"
                        return@Button
                    }
                    onSave(
                        InStreamAdConfig(
                            adsEnabled = adsEnabled,
                            kahfAdsEnabled = kahfEnabled,
                            muslimAdsEnabled = muslimEnabled,
                            shortsAdInterval = shortsInterval,
                            longVideoMidRollTimestampsSec = parsedTimestamps,
                            adSkipDelaySeconds = skipDelay,
                            kahfFeedUrl = cleanKahf,
                            kahfPlacementId = kahfPlacementId.trim(),
                            muslimAdsFeedUrl = cleanMuslim,
                            muslimAdsPlacementId = muslimPlacementId.trim(),
                        ),
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ad_config_save_button"),
            ) {
                Text(
                    text = "Save Stream Ad Settings",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                )
            }
        }
    }
}

@Composable
private fun AdConfigToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    isDarkTheme: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(16.dp), isDarkTheme = isDarkTheme, elevated = true)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun AdConfigStepperRow(
    title: String,
    valueLabel: String,
    isDarkTheme: Boolean,
    decrementEnabled: Boolean,
    incrementEnabled: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    testTagPrefix: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(16.dp), isDarkTheme = isDarkTheme, elevated = true)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        IconButton(
            onClick = onDecrement,
            enabled = decrementEnabled,
            modifier = Modifier.testTag("${testTagPrefix}_dec"),
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Decrease $title")
        }
        Spacer(Modifier.width(2.dp))
        IconButton(
            onClick = onIncrement,
            enabled = incrementEnabled,
            modifier = Modifier.testTag("${testTagPrefix}_inc"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Increase $title")
        }
    }
}
