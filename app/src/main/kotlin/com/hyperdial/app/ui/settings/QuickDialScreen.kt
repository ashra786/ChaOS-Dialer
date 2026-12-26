package com.hyperdial.app.ui.settings

import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.QuickDialEntry
import com.hyperdial.app.ui.components.HyperBouncyModalDialog
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.HyperMotion
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme

/**
 * Exact HyperOS 3×3 Quick Dial grid matching the user's reference screenshot:
 * - Blue `<` back arrow + large blue `Quick dial` header
 * - Full-width 3×3 grid with thin internal hairline dividers only
 * - Key 1 fixed to Voicemail, keys 2–9 show thin `+` or assigned contact name
 * - Helper caption below the grid
 */
@Composable
fun QuickDialScreen(
    contactsRepository: ContactsRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors
    val quickDialMap by DialerPreferences.quickDialMap.collectAsState()
    val hideSavedNumbers by DialerPreferences.hideSavedContactNumbers.collectAsState()

    var pickingDigit by remember { mutableStateOf<String?>(null) }
    var allContacts by remember { mutableStateOf<List<ContactSummary>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var manualNumber by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        allContacts = runCatching { contactsRepository.getContacts() }.getOrDefault(emptyList())
    }

    val surfaceBg = if (colors.isDark) Color.Black else Color.White
    val gridDivider = if (colors.isDark) Color(0xFF262629) else Color(0xFFEAEAEF)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaceBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Blue `<` back chevron matching screenshot
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    view.playSystemTapSound()
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onBack()
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                    contentDescription = "Back",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Large blue Quick dial title
        Text(
            text = "Quick dial",
            color = colors.accentBlue,
            fontSize = 35.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.4).sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Full-width 3×3 Grid separated by thin hairlines
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9")
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { rowIndex, rowDigits ->
                if (rowIndex > 0) {
                    HorizontalDivider(thickness = 0.7.dp, color = gridDivider)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                ) {
                    rowDigits.forEachIndexed { colIndex, digit ->
                        if (colIndex > 0) {
                            Box(
                                modifier = Modifier
                                    .width(0.7.dp)
                                    .fillMaxHeight()
                                    .background(gridDivider)
                            )
                        }
                        QuickDialGridCell(
                            digit = digit,
                            isVoicemail = digit == "1",
                            entry = quickDialMap[digit],
                            hideNumber = hideSavedNumbers,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = {
                                view.playSystemTapSound()
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                if (digit == "1") {
                                    Toast.makeText(
                                        context,
                                        "Key 1 is reserved for carrier Voicemail",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    searchQuery = ""
                                    manualNumber = quickDialMap[digit]?.number.orEmpty()
                                    pickingDigit = digit
                                }
                            }
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 0.7.dp, color = gridDivider)
        }

        // Exact helper caption below the grid
        Text(
            text = "Tap a button to assign or remove a quick dial number. Press and hold the button with an assigned number to dial.",
            color = colors.textSecondary,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
        )
    }

    pickingDigit?.let { digit ->
        val existing = quickDialMap[digit]
        val filteredContacts = remember(allContacts, searchQuery) {
            val q = searchQuery.trim()
            if (q.isEmpty()) {
                allContacts.filter { !it.primaryNumber.isNullOrBlank() }.take(80)
            } else {
                allContacts.filter { c ->
                    !c.primaryNumber.isNullOrBlank() && (
                        c.displayName.contains(q, ignoreCase = true) ||
                            c.phoneNumbers.any { it.contains(q, ignoreCase = true) }
                        )
                }.take(80)
            }
        }

        HyperBouncyModalDialog(
            onDismiss = { pickingDigit = null },
            title = if (existing != null) "Edit key $digit" else "Assign key $digit",
            subtitle = existing?.let { "Currently set to ${it.name}" },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search contacts") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (filteredContacts.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                        ) {
                            items(filteredContacts, key = { it.id }) { contact ->
                                val num = contact.primaryNumber ?: return@items
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            view.playSystemTapSound()
                                            DialerPreferences.setQuickDial(
                                                context = context,
                                                digit = digit,
                                                name = contact.displayName,
                                                number = num
                                            )
                                            pickingDigit = null
                                        }
                                        .padding(vertical = 10.dp, horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.displayName,
                                            color = colors.textPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!hideSavedNumbers) {
                                            Text(
                                                text = num,
                                                color = colors.textSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                HyperHairlineDivider(startIndent = 6.dp, endIndent = 6.dp)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = manualNumber,
                        onValueChange = { manualNumber = it },
                        placeholder = { Text("Or enter phone number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            buttons = {
                if (existing != null) {
                    TextButton(
                        onClick = {
                            view.playSystemTapSound()
                            DialerPreferences.clearQuickDial(context, digit)
                            pickingDigit = null
                        }
                    ) {
                        Text("Remove", color = colors.accentRed, fontWeight = FontWeight.Medium)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
                TextButton(
                    onClick = {
                        view.playSystemTapSound()
                        pickingDigit = null
                    }
                ) {
                    Text("Cancel", color = colors.textSecondary)
                }
                TextButton(
                    onClick = {
                        view.playSystemTapSound()
                        val cleaned = manualNumber.trim()
                        if (cleaned.isNotEmpty()) {
                            DialerPreferences.setQuickDial(
                                context = context,
                                digit = digit,
                                name = cleaned,
                                number = cleaned
                            )
                        }
                        pickingDigit = null
                    }
                ) {
                    Text("Save", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun QuickDialGridCell(
    digit: String,
    isVoicemail: Boolean,
    entry: QuickDialEntry?,
    hideNumber: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = HyperMotion.PressSpring,
        label = "qd_cell_scale"
    )
    val mutedDigitColor = if (colors.isDark) Color(0xFF7A7A80) else Color(0xFFB3B3B8)
    val plusColor = if (colors.isDark) Color(0xFF4A4A50) else Color(0xFFE0E0E5)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = ripple(
                    color = if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
                ),
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = digit,
                color = if (entry != null) colors.accentBlue else mutedDigitColor,
                fontSize = 31.sp,
                fontWeight = FontWeight.Light,
                lineHeight = 34.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            when {
                isVoicemail -> {
                    Text(
                        text = "Voicemail",
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
                entry != null -> {
                    Text(
                        text = entry.name,
                        color = colors.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!hideNumber && entry.name != entry.number) {
                        Text(
                            text = entry.number,
                            color = colors.textSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                else -> {
                    // Thin minimalist '+' matching reference screenshot exactly
                    Canvas(modifier = Modifier.size(30.dp)) {
                        val stroke = 2.dp.toPx()
                        val midX = size.width / 2f
                        val midY = size.height / 2f
                        drawLine(
                            color = plusColor,
                            start = Offset(midX, 2f),
                            end = Offset(midX, size.height - 2f),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = plusColor,
                            start = Offset(2f, midY),
                            end = Offset(size.width - 2f, midY),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}
