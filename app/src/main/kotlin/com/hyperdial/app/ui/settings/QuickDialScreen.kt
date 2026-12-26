package com.hyperdial.app.ui.settings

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Voicemail
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.QuickDialEntry
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme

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
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    view.playSystemTapSound()
                    onBack()
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.textPrimary
                )
            }
        }

        Text(
            text = "Quick dial",
            color = colors.textPrimary,
            fontSize = 32.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.4).sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )
        Text(
            text = "Press and hold a number key on the dialpad to call that person immediately.",
            color = colors.textSecondary,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HyperCard(cornerRadius = 18.dp) {
                    // Key 1 is reserved for carrier Voicemail
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.textSecondary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "1",
                                color = colors.textSecondary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Voicemail",
                                color = colors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Default carrier shortcut",
                                color = colors.textSecondary,
                                fontSize = 12.5.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Voicemail,
                            contentDescription = null,
                            tint = colors.textTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DialerPreferences.QUICK_DIAL_SLOTS.forEach { digit ->
                        HyperHairlineDivider(startIndent = 68.dp)
                        QuickDialSlotRow(
                            digit = digit,
                            entry = quickDialMap[digit],
                            hideNumber = hideSavedNumbers,
                            onSelect = {
                                view.playSystemTapSound()
                                searchQuery = ""
                                manualNumber = quickDialMap[digit]?.number.orEmpty()
                                pickingDigit = digit
                            },
                            onClear = {
                                view.playSystemTapSound()
                                DialerPreferences.clearQuickDial(context, digit)
                            }
                        )
                    }
                }
            }
        }
    }

    pickingDigit?.let { digit ->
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

        AlertDialog(
            onDismissRequest = { pickingDigit = null },
            containerColor = colors.cardElevated,
            title = {
                Text(
                    text = "Assign key $digit",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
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
                                .heightIn(max = 260.dp)
                        ) {
                            items(filteredContacts, key = { it.id }) { contact ->
                                val num = contact.primaryNumber ?: return@items
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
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
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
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
                                HyperHairlineDivider()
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
            confirmButton = {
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
                    Text("Save number", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingDigit = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun QuickDialSlotRow(
    digit: String,
    entry: QuickDialEntry?,
    hideNumber: Boolean,
    onSelect: () -> Unit,
    onClear: () -> Unit
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (entry != null) colors.accentGreen.copy(alpha = 0.16f)
                    else colors.accentBlue.copy(alpha = 0.12f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = digit,
                color = if (entry != null) colors.accentGreen else colors.accentBlue,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry?.name ?: "Assign contact",
                color = if (entry != null) colors.textPrimary else colors.textSecondary,
                fontSize = 16.sp,
                fontWeight = if (entry != null) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = when {
                entry == null -> "Tap to choose who key $digit calls"
                hideNumber -> "Press & hold key $digit to call"
                entry.name != entry.number -> entry.number
                else -> "Press & hold key $digit to call"
            }
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (entry != null) {
            IconButton(onClick = onClear) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove quick dial $digit",
                    tint = colors.accentRed,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            IconButton(onClick = onSelect) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Assign quick dial $digit",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
