package com.hyperdial.app.ui.settings

import android.provider.BlockedNumberContract
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.ui.components.HyperBottomSheetConfirmDialog
import com.hyperdial.app.ui.components.HyperBouncyModalDialog
import com.hyperdial.app.ui.components.HyperBouncySettingsRow
import com.hyperdial.app.ui.components.HyperBouncySwitchRow
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperCardSectionLabel
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Exact HyperOS Call blocklist settings screen matching user's 3 reference screenshots:
 * - Card 1: Block all calls, Block calls from strangers (bottom-sheet red confirm!)
 * - Section "Block calls from strangers" (hidden when master stranger block is ON):
 *     Forwarded calls, Blank numbers
 * - Section "Manage blocklist":
 *     Blocked numbers and regions (hidden when stranger block ON),
 *     Number and region exceptions
 */
@Composable
fun CallBlocklistScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors

    val blockAllCalls by DialerPreferences.blockAllCalls.collectAsState()
    val blockStrangers by DialerPreferences.blockStrangers.collectAsState()
    val blockForwarded by DialerPreferences.blockForwardedCalls.collectAsState()
    val blockBlank by DialerPreferences.blockBlankNumbers.collectAsState()
    val blockedPatterns by DialerPreferences.blockedPatterns.collectAsState()
    val exceptionPatterns by DialerPreferences.exceptionPatterns.collectAsState()

    var systemBlockedCount by remember { mutableIntStateOf(0) }
    var showConfirmStrangers by remember { mutableStateOf(false) }
    var showConfirmBlockAll by remember { mutableStateOf(false) }
    var editingListType by remember { mutableStateOf<String?>(null) } // "blocked" | "exceptions"
    var newPatternInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        systemBlockedCount = withContext(Dispatchers.IO) {
            if (!PermissionsHelper.isDefaultDialer(context)) return@withContext 0
            runCatching {
                context.contentResolver.query(
                    BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                    arrayOf(BlockedNumberContract.BlockedNumbers.COLUMN_ID),
                    null,
                    null,
                    null
                )?.use { it.count } ?: 0
            }.getOrDefault(0)
        }
    }

    val totalBlockedItems = blockedPatterns.size + systemBlockedCount
    val showSubRules = !blockStrangers && !blockAllCalls

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    view.playSystemTapSound()
                    onBack()
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                    contentDescription = "Back",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        Text(
            text = "Call blocklist settings",
            color = colors.textPrimary,
            fontSize = 32.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.4).sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HyperCard(cornerRadius = 18.dp) {
                    HyperBouncySwitchRow(
                        title = "Block all calls",
                        checked = blockAllCalls,
                        onCheckedChange = { enable ->
                            if (enable) {
                                showConfirmBlockAll = true
                            } else {
                                DialerPreferences.setBlockAllCalls(context, false)
                            }
                        }
                    )
                    HyperHairlineDivider()
                    HyperBouncySwitchRow(
                        title = "Block calls from strangers",
                        checked = blockStrangers,
                        onCheckedChange = { enable ->
                            if (enable) {
                                showConfirmStrangers = true
                            } else {
                                DialerPreferences.setBlockStrangers(context, false)
                            }
                        }
                    )
                }
            }

            item {
                AnimatedVisibility(
                    visible = showSubRules,
                    enter = fadeIn() + expandVertically(spring(dampingRatio = 0.72f, stiffness = 380f)),
                    exit = fadeOut() + shrinkVertically(spring(dampingRatio = 0.80f, stiffness = 460f))
                ) {
                    Column {
                        HyperCardSectionLabel(
                            title = "Block calls from strangers",
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                        )
                        HyperCard(cornerRadius = 18.dp) {
                            HyperBouncySwitchRow(
                                title = "Forwarded calls",
                                checked = blockForwarded,
                                onCheckedChange = { DialerPreferences.setBlockForwardedCalls(context, it) }
                            )
                            HyperHairlineDivider()
                            HyperBouncySwitchRow(
                                title = "Blank numbers",
                                checked = blockBlank,
                                onCheckedChange = { DialerPreferences.setBlockBlankNumbers(context, it) }
                            )
                        }
                    }
                }
            }

            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Manage blocklist",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 18.dp) {
                        AnimatedVisibility(
                            visible = showSubRules,
                            enter = fadeIn() + expandVertically(spring(dampingRatio = 0.72f, stiffness = 380f)),
                            exit = fadeOut() + shrinkVertically(spring(dampingRatio = 0.80f, stiffness = 460f))
                        ) {
                            Column {
                                HyperBouncySettingsRow(
                                    title = "Blocked numbers and regions",
                                    subtitle = "Block calls and messages from specific numbers and regions",
                                    valueText = "$totalBlockedItems items",
                                    onClick = {
                                        newPatternInput = ""
                                        editingListType = "blocked"
                                    }
                                )
                                HyperHairlineDivider()
                            }
                        }
                        HyperBouncySettingsRow(
                            title = "Number and region exceptions",
                            subtitle = "Don't block calls and messages from numbers and regions in your exceptions",
                            valueText = "${exceptionPatterns.size} items",
                            onClick = {
                                newPatternInput = ""
                                editingListType = "exceptions"
                            }
                        )
                    }
                }
            }
        }
    }

    if (showConfirmStrangers) {
        HyperBottomSheetConfirmDialog(
            onDismiss = { showConfirmStrangers = false },
            title = "Block calls from strangers?",
            message = "Calls from any number that isn't in your number and region exceptions or contacts will be ended automatically. Block anyway?",
            confirmLabel = "Block",
            confirmColor = colors.accentRed,
            onConfirm = {
                showConfirmStrangers = false
                DialerPreferences.setBlockStrangers(context, true)
            }
        )
    }

    if (showConfirmBlockAll) {
        HyperBottomSheetConfirmDialog(
            onDismiss = { showConfirmBlockAll = false },
            title = "Block all calls?",
            message = "All incoming calls except emergency numbers and your exceptions will be ended automatically. Block anyway?",
            confirmLabel = "Block",
            confirmColor = colors.accentRed,
            onConfirm = {
                showConfirmBlockAll = false
                DialerPreferences.setBlockAllCalls(context, true)
            }
        )
    }

    editingListType?.let { listType ->
        val isBlockedList = listType == "blocked"
        val itemsList = (if (isBlockedList) blockedPatterns else exceptionPatterns).toList().sorted()

        HyperBouncyModalDialog(
            onDismiss = { editingListType = null },
            title = if (isBlockedList) "Blocked numbers & regions" else "Number & region exceptions",
            subtitle = if (isBlockedList) {
                "Enter a full number or area/country prefix (e.g. +140, 140, 080)"
            } else {
                "Calls matching these numbers or prefixes will never be blocked"
            },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPatternInput,
                        onValueChange = { newPatternInput = it },
                        placeholder = { Text("Phone number or prefix") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (isBlockedList && PermissionsHelper.isDefaultDialer(context)) {
                        Text(
                            text = "Open Android system blocklist ($systemBlockedCount saved)",
                            color = colors.accentBlue,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val telecom = context.getSystemService(TelecomManager::class.java)
                                    val intent = runCatching { telecom?.createManageBlockedNumbersIntent() }.getOrNull()
                                    if (intent != null) {
                                        runCatching { context.startActivity(intent) }
                                    } else {
                                        Toast.makeText(context, "System blocklist unavailable", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        )
                    }

                    if (itemsList.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                        ) {
                            items(itemsList, key = { it }) { pattern ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = pattern,
                                        color = colors.textPrimary,
                                        fontSize = 15.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            view.playSystemTapSound()
                                            if (isBlockedList) {
                                                DialerPreferences.removeBlockedPattern(context, pattern)
                                            } else {
                                                DialerPreferences.removeExceptionPattern(context, pattern)
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove $pattern",
                                            tint = colors.accentRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                HyperHairlineDivider(startIndent = 4.dp, endIndent = 4.dp)
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No custom entries yet",
                                color = colors.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            },
            buttons = {
                TextButton(
                    onClick = {
                        view.playSystemTapSound()
                        editingListType = null
                    }
                ) {
                    Text("Done", color = colors.textSecondary)
                }
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = {
                        view.playSystemTapSound()
                        val cleaned = newPatternInput.trim()
                        if (cleaned.isNotEmpty()) {
                            if (isBlockedList) {
                                DialerPreferences.addBlockedPattern(context, cleaned)
                            } else {
                                DialerPreferences.addExceptionPattern(context, cleaned)
                            }
                            newPatternInput = ""
                        }
                    }
                ) {
                    Text("Add", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
