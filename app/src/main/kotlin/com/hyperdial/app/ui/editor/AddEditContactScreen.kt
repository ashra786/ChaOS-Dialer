package com.hyperdial.app.ui.editor

import android.net.Uri
import android.provider.ContactsContract
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.data.model.SaveContactAccountOption
import com.hyperdial.app.data.model.SaveContactDraft
import com.hyperdial.app.data.model.SaveContactPhoneInput
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.repository.DuplicateContactMatch
import com.hyperdial.app.ui.components.ContactAvatar
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperGreenBright
import com.hyperdial.app.ui.theme.HyperGreenDeep
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PHONE_TYPE_OPTIONS = listOf(
    ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE to "Mobile",
    ContactsContract.CommonDataKinds.Phone.TYPE_HOME to "Home",
    ContactsContract.CommonDataKinds.Phone.TYPE_WORK to "Work",
    ContactsContract.CommonDataKinds.Phone.TYPE_MAIN to "Main",
    ContactsContract.CommonDataKinds.Phone.TYPE_OTHER to "Other"
)

/**
 * Flagship HyperOS OLED New / Edit Contact Screen.
 * Features staggered spring card entrances, ambient radial header glow, live preview title,
 * animated focus borders, expandable phone/email/note rows, bouncy favorite pop, and a
 * sticky saturated emerald Save pill button.
 */
@Composable
fun AddEditContactScreen(
    contactId: Long?,
    prefillPhone: String?,
    contactsRepository: ContactsRepository,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors
    val scope = rememberCoroutineScope()

    val isEditing = contactId != null && contactId > 0L

    var isLoading by remember { mutableStateOf(isEditing) }
    var isSaving by remember { mutableStateOf(false) }
    var cardsVisible by remember { mutableStateOf(false) }

    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    val phones = remember {
        mutableStateListOf(SaveContactPhoneInput(prefillPhone.orEmpty()))
    }
    var email by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var showEmailField by remember { mutableStateOf(false) }
    var showNoteField by remember { mutableStateOf(false) }
    var isStarred by remember { mutableStateOf(false) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var existingPhotoUri by remember { mutableStateOf<String?>(null) }

    var accountOptions by remember { mutableStateOf<List<SaveContactAccountOption>>(emptyList()) }
    var selectedAccount by remember { mutableStateOf<SaveContactAccountOption?>(null) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var duplicateMatch by remember { mutableStateOf<DuplicateContactMatch?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            pickedPhotoUri = uri
        }
    }

    LaunchedEffect(contactId) {
        val options = contactsRepository.getSaveAccountOptions()
        accountOptions = options
        if (selectedAccount == null) {
            selectedAccount = options.firstOrNull()
        }

        if (isEditing) {
            val detail = contactsRepository.getContactDetail(contactId = contactId, fallbackNumber = null)
            val structured = detail.structuredName
            if (structured != null && (structured.givenName.isNotBlank() || structured.familyName.isNotBlank())) {
                firstName = structured.givenName
                lastName = structured.familyName
            } else {
                val parts = detail.displayName.trim().split(Regex("\\s+"), limit = 2)
                firstName = parts.getOrNull(0).orEmpty()
                lastName = parts.getOrNull(1).orEmpty()
            }
            company = detail.organization.orEmpty()
            email = detail.email.orEmpty()
            note = detail.note.orEmpty()
            showEmailField = email.isNotBlank()
            showNoteField = note.isNotBlank()
            isStarred = detail.isStarred
            existingPhotoUri = detail.photoUri
            if (detail.phoneNumbers.isNotEmpty()) {
                phones.clear()
                detail.phoneNumbers.forEach { p ->
                    phones.add(SaveContactPhoneInput(number = p.number, type = p.type))
                }
            }
            isLoading = false
        }
        delay(40)
        cardsVisible = true
    }

    val livePreviewName = remember(firstName, lastName, company) {
        listOf(firstName.trim(), lastName.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifBlank { company.trim().ifBlank { if (isEditing) "Edit contact" else "New contact" } }
    }

    val canSave = (firstName.isNotBlank() || lastName.isNotBlank() || company.isNotBlank() ||
        phones.any { it.number.isNotBlank() }) && !isSaving

    val heartScale by animateFloatAsState(
        targetValue = if (isStarred) 1.24f else 1f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 420f),
        label = "editor_heart_pop"
    )

    fun commitSave(targetContactId: Long?) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        isSaving = true
        scope.launch {
            val existingDetail = if (targetContactId != null && targetContactId != contactId) {
                contactsRepository.getContactDetail(targetContactId, fallbackNumber = null)
            } else {
                null
            }
            val mergedPhones = if (existingDetail != null) {
                (existingDetail.phoneNumbers.map { SaveContactPhoneInput(it.number, it.type) } + phones.toList())
            } else {
                phones.toList()
            }
            val draft = SaveContactDraft(
                contactId = targetContactId,
                firstName = firstName.ifBlank { existingDetail?.structuredName?.givenName.orEmpty() },
                lastName = lastName.ifBlank { existingDetail?.structuredName?.familyName.orEmpty() },
                company = company.ifBlank { existingDetail?.organization.orEmpty() },
                phones = mergedPhones,
                email = email.ifBlank { existingDetail?.email.orEmpty() },
                note = note.ifBlank { existingDetail?.note.orEmpty() },
                isStarred = isStarred || (existingDetail?.isStarred == true),
                accountName = selectedAccount?.accountName,
                accountType = selectedAccount?.accountType,
                photoUri = pickedPhotoUri,
                existingPhotoUri = existingPhotoUri ?: existingDetail?.photoUri
            )
            contactsRepository.saveContact(draft)
                .onSuccess { savedId ->
                    isSaving = false
                    Toast.makeText(
                        context,
                        when {
                            targetContactId != null && targetContactId != contactId -> "Updated existing contact"
                            isEditing -> "Contact updated"
                            else -> "Saved to ${selectedAccount?.label ?: "device"}"
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                    onSaved(savedId)
                }
                .onFailure { err ->
                    isSaving = false
                    Toast.makeText(
                        context,
                        err.message ?: "Unable to save contact",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        }
    }

    fun performSave() {
        if (!canSave) return
        if (!isEditing) {
            scope.launch {
                val matches = contactsRepository.findDuplicateContacts(
                    phones = phones.map { it.number },
                    excludeContactId = null
                )
                val first = matches.firstOrNull()
                if (first != null) {
                    duplicateMatch = first
                } else {
                    commitSave(targetContactId = null)
                }
            }
        } else {
            commitSave(targetContactId = contactId)
        }
    }

    val topGlowColor = lerp(
        colors.background,
        HyperGreen,
        if (colors.isDark) 0.14f else 0.08f
    )
    val circleButtonBg = if (colors.isDark) Color(0x28FFFFFF) else Color(0xFFFFFFFF)
    val circleButtonBorder = if (colors.isDark) Color(0x1EFFFFFF) else Color(0x18000000)
    val pillBg = if (colors.isDark) Color(0xCC1C1C20) else Color(0xFFFFFFFF)
    val pillBorder = if (colors.isDark) Color(0x36FFFFFF) else Color(0x1E000000)
    val readableGreen = if (colors.isDark) HyperGreenBright else HyperGreenDeep

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .background(
                Brush.verticalGradient(
                    listOf(topGlowColor, colors.background, colors.background)
                )
            )
            .imePadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal sleek top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(circleButtonBg)
                        .border(0.7.dp, circleButtonBorder, CircleShape)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancel",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isStarred) colors.accentRedContainer else circleButtonBg
                        )
                        .border(
                            0.7.dp,
                            if (isStarred) colors.accentRed.copy(alpha = 0.25f) else circleButtonBorder,
                            CircleShape
                        )
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            isStarred = !isStarred
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isStarred) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isStarred) colors.accentRed else colors.textPrimary,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer {
                                scaleX = heartScale
                                scaleY = heartScale
                            }
                    )
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = HyperGreen)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 4.dp,
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Hero Avatar + Live Name Preview + Account Pill
                    item {
                        AnimatedVisibility(
                            visible = cardsVisible,
                            enter = fadeIn(tween(260)) + slideInVertically(
                                initialOffsetY = { -28 },
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(106.dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            photoPicker.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(104.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = 1.5.dp,
                                                brush = Brush.linearGradient(
                                                    listOf(HyperGreenBright.copy(alpha = 0.75f), colors.accentBlue.copy(alpha = 0.55f))
                                                ),
                                                shape = CircleShape
                                            )
                                    )
                                    ContactAvatar(
                                        displayName = livePreviewName,
                                        photoUri = pickedPhotoUri?.toString() ?: existingPhotoUri,
                                        size = 94.dp
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(listOf(HyperGreenBright, HyperGreenDeep))
                                            )
                                            .border(2.5.dp, colors.background, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CameraAlt,
                                            contentDescription = "Choose photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                AnimatedContent(
                                    targetState = livePreviewName,
                                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                                    label = "live_name_preview"
                                ) { title ->
                                    Text(
                                        text = title,
                                        color = colors.textPrimary,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (!isEditing && accountOptions.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Box {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(pillBg)
                                                .border(0.75.dp, pillBorder, RoundedCornerShape(20.dp))
                                                .clickable { showAccountMenu = true }
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AccountCircle,
                                                contentDescription = null,
                                                tint = readableGreen,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(modifier = Modifier.width(7.dp))
                                            Text(
                                                text = selectedAccount?.label ?: "Device storage",
                                                color = colors.textPrimary,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = null,
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }

                                        DropdownMenu(
                                            expanded = showAccountMenu,
                                            onDismissRequest = { showAccountMenu = false },
                                            containerColor = colors.cardElevated
                                        ) {
                                            accountOptions.forEach { option ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            option.label,
                                                            color = if (selectedAccount == option) {
                                                                readableGreen
                                                            } else {
                                                                colors.textPrimary
                                                            }
                                                        )
                                                    },
                                                    onClick = {
                                                        selectedAccount = option
                                                        showAccountMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Identity Fields (First / Last / Company)
                    item {
                        AnimatedVisibility(
                            visible = cardsVisible,
                            enter = fadeIn(tween(280, delayMillis = 60)) + slideInVertically(
                                initialOffsetY = { 48 },
                                animationSpec = spring(dampingRatio = 0.80f, stiffness = 310f)
                            )
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                EditorCardField(
                                    icon = Icons.Rounded.Person,
                                    value = firstName,
                                    placeholder = "First name",
                                    accentColor = colors.accentBlue,
                                    capitalization = KeyboardCapitalization.Words,
                                    onValueChange = { firstName = it }
                                )
                                EditorCardField(
                                    icon = Icons.Rounded.Person,
                                    value = lastName,
                                    placeholder = "Last name",
                                    accentColor = colors.accentBlue,
                                    capitalization = KeyboardCapitalization.Words,
                                    onValueChange = { lastName = it }
                                )
                                EditorCardField(
                                    icon = Icons.Rounded.Business,
                                    value = company,
                                    placeholder = "Company (optional)",
                                    accentColor = colors.accentBlue,
                                    capitalization = KeyboardCapitalization.Words,
                                    onValueChange = { company = it }
                                )
                            }
                        }
                    }

                    // Phone Numbers Section with animated add/remove rows
                    item {
                        AnimatedVisibility(
                            visible = cardsVisible,
                            enter = fadeIn(tween(300, delayMillis = 120)) + slideInVertically(
                                initialOffsetY = { 64 },
                                animationSpec = spring(dampingRatio = 0.80f, stiffness = 300f)
                            )
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                phones.forEachIndexed { index, phoneInput ->
                                    AnimatedPhoneCard(
                                        phoneInput = phoneInput,
                                        showRemove = phones.size > 1,
                                        onNumberChange = { updated ->
                                            phones[index] = phoneInput.copy(number = updated)
                                        },
                                        onTypeChange = { newType ->
                                            phones[index] = phoneInput.copy(type = newType)
                                        },
                                        onRemove = {
                                            if (phones.size > 1) {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                phones.removeAt(index)
                                            }
                                        }
                                    )
                                }

                                // Vibrant emerald pill button to add extra phone numbers
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(colors.accentGreenContainer)
                                        .border(
                                            0.7.dp,
                                            HyperGreen.copy(alpha = 0.45f),
                                            RoundedCornerShape(18.dp)
                                        )
                                        .clickable {
                                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                            phones.add(SaveContactPhoneInput(""))
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = readableGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Add another number",
                                        color = readableGreen,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // Expandable Email & Note chips -> animated cards
                    item {
                        AnimatedVisibility(
                            visible = cardsVisible,
                            enter = fadeIn(tween(320, delayMillis = 160)) + slideInVertically(
                                initialOffsetY = { 76 },
                                animationSpec = spring(dampingRatio = 0.80f, stiffness = 290f)
                            )
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (!showEmailField || !showNoteField) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (!showEmailField) {
                                            QuickAddChip(
                                                icon = Icons.Rounded.Email,
                                                label = "Add email",
                                                onClick = { showEmailField = true }
                                            )
                                        }
                                        if (!showNoteField) {
                                            QuickAddChip(
                                                icon = Icons.AutoMirrored.Rounded.Notes,
                                                label = "Add note",
                                                onClick = { showNoteField = true }
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(
                                    visible = showEmailField,
                                    enter = expandVertically(spring(dampingRatio = 0.82f)) + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    EditorCardField(
                                        icon = Icons.Rounded.Email,
                                        value = email,
                                        placeholder = "Email address",
                                        accentColor = colors.accentBlue,
                                        keyboardType = KeyboardType.Email,
                                        onValueChange = { email = it }
                                    )
                                }

                                AnimatedVisibility(
                                    visible = showNoteField,
                                    enter = expandVertically(spring(dampingRatio = 0.82f)) + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    EditorCardField(
                                        icon = Icons.AutoMirrored.Rounded.Notes,
                                        value = note,
                                        placeholder = "Add a note...",
                                        accentColor = colors.accentBlue,
                                        capitalization = KeyboardCapitalization.Sentences,
                                        singleLine = false,
                                        onValueChange = { note = it }
                                    )
                                }
                            }
                        }
                    }
                }

                // Sticky Floating High-Contrast Saturated Green Save Button
                val saveInteraction = remember { MutableInteractionSource() }
                val savePressed by saveInteraction.collectIsPressedAsState()
                val saveScale = animateFloatAsState(
                    targetValue = if (savePressed) 0.96f else 1f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                    label = "save_btn_scale"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .graphicsLayer {
                                val s = saveScale.value
                                scaleX = s
                                scaleY = s
                            }
                            .clip(RoundedCornerShape(27.dp))
                            .background(
                                if (canSave) {
                                    Brush.linearGradient(listOf(HyperGreenBright, HyperGreen, HyperGreenDeep))
                                } else {
                                    val disabledBg = if (colors.isDark) Color(0xFF28282C) else Color(0xFFE0E0E6)
                                    Brush.linearGradient(listOf(disabledBg, disabledBg))
                                }
                            )
                            .clickable(
                                enabled = canSave,
                                interactionSource = saveInteraction,
                                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.25f)),
                                onClick = ::performSave
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = if (canSave) Color.White else colors.textTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isEditing) "Save changes" else "Save contact",
                                    color = if (canSave) Color.White else colors.textTertiary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    duplicateMatch?.let { match ->
        AlertDialog(
            onDismissRequest = { duplicateMatch = null },
            containerColor = colors.cardElevated,
            title = { Text("Contact already exists", color = colors.textPrimary) },
            text = {
                Text(
                    "${match.displayName} (${match.matchedNumber}) is already saved in your contacts. Update that contact instead of creating a duplicate?",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        duplicateMatch = null
                        commitSave(targetContactId = match.contactId)
                    }
                ) {
                    Text("Update existing", color = HyperGreen, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            duplicateMatch = null
                            onSaved(match.contactId)
                        }
                    ) {
                        Text("Open", color = colors.accentBlue)
                    }
                    TextButton(onClick = { duplicateMatch = null }) {
                        Text("Cancel", color = colors.textSecondary)
                    }
                }
            }
        )
    }
}

@Composable
private fun EditorCardField(
    icon: ImageVector,
    value: String,
    placeholder: String,
    accentColor: Color,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    singleLine: Boolean = true,
    onValueChange: (String) -> Unit
) {
    val colors = HyperTheme.colors
    var focused by remember { mutableStateOf(false) }
    val cardBg = if (colors.isDark) Color(0xFF17171A) else colors.card
    val restingBorder = if (colors.isDark) Color(0x24FFFFFF) else Color(0x18000000)
    val borderColor by animateColorAsState(
        targetValue = if (focused) accentColor.copy(alpha = 0.85f) else restingBorder,
        animationSpec = tween(180),
        label = "field_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (focused) accentColor else colors.textSecondary,
        animationSpec = tween(180),
        label = "field_icon"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(if (focused) 1.2.dp else 0.7.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(placeholder, color = colors.textTertiary, fontSize = 16.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = if (singleLine) 1 else 4,
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType,
                    capitalization = capitalization
                ),
                cursorBrush = SolidColor(accentColor),
                textStyle = TextStyle(color = colors.textPrimary, fontSize = 16.sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
    }
}

@Composable
private fun AnimatedPhoneCard(
    phoneInput: SaveContactPhoneInput,
    showRemove: Boolean,
    onNumberChange: (String) -> Unit,
    onTypeChange: (Int) -> Unit,
    onRemove: () -> Unit
) {
    val colors = HyperTheme.colors
    var focused by remember { mutableStateOf(false) }
    var showTypeMenu by remember { mutableStateOf(false) }
    val typeLabel = remember(phoneInput.type) {
        PHONE_TYPE_OPTIONS.firstOrNull { it.first == phoneInput.type }?.second ?: "Mobile"
    }
    val cardBg = if (colors.isDark) Color(0xFF17171A) else colors.card
    val restingBorder = if (colors.isDark) Color(0x24FFFFFF) else Color(0x18000000)
    val badgeBg = if (colors.isDark) Color(0xFF26262B) else colors.accentGreenContainer
    val readableGreen = if (colors.isDark) HyperGreenBright else HyperGreenDeep
    val borderColor by animateColorAsState(
        targetValue = if (focused) HyperGreen.copy(alpha = 0.9f) else restingBorder,
        animationSpec = tween(180),
        label = "phone_border"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(if (focused) 1.2.dp else 0.7.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Phone,
            contentDescription = null,
            tint = readableGreen,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (phoneInput.number.isEmpty()) {
                Text("Phone number", color = colors.textTertiary, fontSize = 16.sp)
            }
            BasicTextField(
                value = phoneInput.number,
                onValueChange = onNumberChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                cursorBrush = SolidColor(HyperGreen),
                textStyle = TextStyle(color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box {
            Surface(
                onClick = { showTypeMenu = true },
                shape = RoundedCornerShape(10.dp),
                color = badgeBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = typeLabel,
                        color = readableGreen,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = readableGreen,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = showTypeMenu,
                onDismissRequest = { showTypeMenu = false },
                containerColor = colors.cardElevated
            ) {
                PHONE_TYPE_OPTIONS.forEach { (typeInt, label) ->
                    DropdownMenuItem(
                        text = { Text(label, color = colors.textPrimary) },
                        onClick = {
                            onTypeChange(typeInt)
                            showTypeMenu = false
                        }
                    )
                }
            }
        }
        if (showRemove) {
            IconButton(onClick = onRemove, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.RemoveCircleOutline,
                    contentDescription = "Remove",
                    tint = colors.accentRed,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickAddChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val chipBg = if (colors.isDark) Color(0xFF17171A) else colors.card
    val chipBorder = if (colors.isDark) Color(0x2EFFFFFF) else Color(0x18000000)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(chipBg)
            .border(0.7.dp, chipBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accentBlue,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
