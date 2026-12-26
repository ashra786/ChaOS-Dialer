package com.hyperdial.app.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import com.hyperdial.app.ui.theme.HyperGreenBright
import com.hyperdial.app.ui.theme.HyperGreenDeep
import kotlinx.coroutines.delay
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hyperdial.app.data.model.RecentsFilter
import com.hyperdial.app.data.repository.CallLogRepository
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.ui.components.FloatingGlassBottomBar
import com.hyperdial.app.ui.components.HyperAnimatedMoreButton
import com.hyperdial.app.ui.components.HyperGlassPopupHost
import com.hyperdial.app.ui.components.HyperMenuMorphContent
import com.hyperdial.app.ui.components.HyperPopupOptionRow
import com.hyperdial.app.ui.components.T9DialpadSheet
import com.hyperdial.app.ui.contacts.ContactsScreen
import com.hyperdial.app.ui.contacts.ContactsViewModel
import com.hyperdial.app.ui.details.ContactDetailsScreen
import com.hyperdial.app.ui.details.ContactDetailsViewModel
import com.hyperdial.app.ui.editor.AddEditContactScreen
import com.hyperdial.app.ui.onboarding.OnboardingScreen
import com.hyperdial.app.ui.recents.RecentsScreen
import com.hyperdial.app.ui.recents.RecentsViewModel
import com.hyperdial.app.ui.settings.AdvancedFeaturesScreen
import com.hyperdial.app.ui.settings.CallBlocklistScreen
import com.hyperdial.app.ui.settings.CallSettingsScreen
import com.hyperdial.app.ui.settings.QuickDialScreen
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

object HyperDialRoutes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ADVANCED_FEATURES = "advanced_features"
    const val CALL_BLOCKLIST = "call_blocklist"
    const val QUICK_DIAL = "quick_dial"
    const val CONTACT_DETAILS = "contact_details?contactId={contactId}&phoneNumber={phoneNumber}"
    const val ADD_EDIT_CONTACT = "add_edit_contact?contactId={contactId}&phoneNumber={phoneNumber}"

    fun contactDetails(contactId: Long?, phoneNumber: String?): String {
        val safeId = contactId ?: -1L
        val encodedNumber = Uri.encode(phoneNumber.orEmpty())
        return "contact_details?contactId=$safeId&phoneNumber=$encodedNumber"
    }

    fun addEditContact(contactId: Long? = null, phoneNumber: String? = null): String {
        val safeId = contactId ?: -1L
        val encodedNumber = Uri.encode(phoneNumber.orEmpty())
        return "add_edit_contact?contactId=$safeId&phoneNumber=$encodedNumber"
    }
}

@Composable
fun HyperDialNavHost(
    startOnOnboarding: Boolean,
    pendingDialNumber: String?,
    onConsumeDialNumber: () -> Unit,
    pendingContactOpen: Pair<Long?, String?>?,
    onConsumeContactOpen: () -> Unit,
    onOnboardingCompleted: () -> Unit,
    callLogRepository: CallLogRepository,
    contactsRepository: ContactsRepository
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    val recentsViewModel: RecentsViewModel = viewModel(
        factory = remember(callLogRepository, contactsRepository) {
            RecentsViewModel.Factory(callLogRepository, contactsRepository)
        }
    )
    val contactsViewModel: ContactsViewModel = viewModel(
        factory = remember(contactsRepository) {
            ContactsViewModel.Factory(contactsRepository)
        }
    )

    val startDestination = remember {
        if (startOnOnboarding) HyperDialRoutes.ONBOARDING else HyperDialRoutes.HOME
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = Modifier.fillMaxSize(),
        enterTransition = { fadeIn(tween(200)) },
        exitTransition = { fadeOut(tween(180)) }
    ) {
        composable(HyperDialRoutes.ONBOARDING) {
            OnboardingScreen(
                onFinish = {
                    onOnboardingCompleted()
                    recentsViewModel.refresh(force = true)
                    contactsViewModel.refresh(force = true)
                    navController.navigate(HyperDialRoutes.HOME) {
                        popUpTo(HyperDialRoutes.ONBOARDING) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(HyperDialRoutes.HOME) {
            val context = LocalContext.current
            val colors = HyperTheme.colors
            val density = LocalDensity.current
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
            val recentsState by recentsViewModel.uiState.collectAsState()
            val contactsState by contactsViewModel.uiState.collectAsState()

            var recentsCollapse by remember { mutableFloatStateOf(0f) }
            var contactsCollapse by remember { mutableFloatStateOf(0f) }
            var showOverflowMenu by remember { mutableStateOf(false) }
            var recentsFilterExpanded by remember { mutableStateOf(false) }
            var contactsFilterExpanded by remember { mutableStateOf(false) }

            // Start directly open when Recents opens with dialpad expanded by default
            val startExpanded = remember { recentsState.isDialpadExpanded }
            val cardProgress = remember { Animatable(if (startExpanded) 1f else 0f) }
            val cardAlpha = remember { Animatable(if (startExpanded) 1f else 0f) }
            val orbProgress = remember { Animatable(0f) } // 0 = docked, 1 = popped/expanded
            val orbBgAlpha = remember { Animatable(0f) }
            val orbIconAlpha = remember { Animatable(0f) }
            var orbInFlight by remember { mutableStateOf(false) }
            var orbIsClosing by remember { mutableStateOf(false) }
            var hasToggledOnce by remember { mutableStateOf(startExpanded) }
            var didRenderInitialDialpadState by remember { mutableStateOf(false) }

            LaunchedEffect(recentsState.isDialpadExpanded) {
                if (!didRenderInitialDialpadState) {
                    didRenderInitialDialpadState = true
                    if (recentsState.isDialpadExpanded) {
                        cardProgress.snapTo(1f)
                        cardAlpha.snapTo(1f)
                        orbInFlight = false
                        return@LaunchedEffect
                    }
                }
                if (recentsState.isDialpadExpanded) {
                    // Exact stock HyperOS OPEN morph (st_zoom_open.png f85 -> f98):
                    // Green orb with white 9-dot icon pops UP clearly ABOVE the dock, stays on
                    // top as a crisp popup while the white dialpad blooms RIGHT FROM BEHIND IT!
                    hasToggledOnce = true
                    orbIsClosing = false
                    orbInFlight = true
                    orbProgress.snapTo(0f)
                    orbBgAlpha.snapTo(1f)
                    orbIconAlpha.snapTo(1f)
                    cardProgress.snapTo(0.18f)
                    cardAlpha.snapTo(0f)

                    val orbPopJob = launch {
                        orbProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.64f, stiffness = 360f)
                        )
                    }
                    val orbBgFadeJob = launch {
                        delay(45)
                        orbBgAlpha.animateTo(0f, tween(135, easing = FastOutSlowInEasing))
                    }
                    val orbIconFadeJob = launch {
                        delay(65)
                        orbIconAlpha.animateTo(0f, tween(125, easing = FastOutSlowInEasing))
                    }
                    delay(45)
                    val cardFadeJob = launch {
                        cardAlpha.animateTo(1f, tween(80, easing = FastOutSlowInEasing))
                    }
                    cardProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.60f, stiffness = 240f)
                    )
                    orbPopJob.join()
                    orbBgFadeJob.join()
                    orbIconFadeJob.join()
                    cardFadeJob.join()
                    orbInFlight = false
                } else if (hasToggledOnce) {
                    // Exact stock HyperOS CLOSE morph (st_zoom_close.png f5 -> f22):
                    // Dialpad shrinks translucent; RIGHT OVER it the large pale-green circle &
                    // white 9-dot icon pop in (~2.05x) and smoothly shrink & settle opacity back
                    // down into the solid green dock FAB!
                    orbIsClosing = true
                    orbInFlight = true
                    val closeCardScale = launch {
                        cardProgress.animateTo(
                            targetValue = 0.18f,
                            animationSpec = tween(175, easing = CubicBezierEasing(0.32f, 0.0f, 0.22f, 1.0f))
                        )
                    }
                    val closeCardFade = launch {
                        delay(20)
                        cardAlpha.animateTo(0f, tween(155, easing = FastOutSlowInEasing))
                    }
                    delay(45)
                    orbProgress.snapTo(1f)
                    orbBgAlpha.snapTo(0.0f)
                    orbIconAlpha.snapTo(0.0f)
                    // White 9-dot icon & translucent halo pop in cleanly over the vanishing card
                    val popHaloIn = launch {
                        orbBgAlpha.animateTo(0.26f, tween(80, easing = FastOutSlowInEasing))
                    }
                    val popIconIn = launch {
                        orbIconAlpha.animateTo(0.95f, tween(85, easing = FastOutSlowInEasing))
                    }
                    delay(75)
                    popHaloIn.join()
                    popIconIn.join()
                    val dropJob = launch {
                        orbProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.68f, stiffness = 310f)
                        )
                    }
                    val solidifyJob = launch {
                        orbBgAlpha.animateTo(1f, tween(210, easing = FastOutSlowInEasing))
                    }
                    val iconSettleJob = launch {
                        orbIconAlpha.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
                    }
                    closeCardScale.join()
                    closeCardFade.join()
                    cardProgress.snapTo(0f)
                    dropJob.join()
                    solidifyJob.join()
                    iconSettleJob.join()
                    orbBgAlpha.snapTo(0f)
                    orbIconAlpha.snapTo(0f)
                    orbInFlight = false
                }
            }

            LaunchedEffect(pendingDialNumber) {
                if (pendingDialNumber != null) {
                    recentsViewModel.expandDialpadWithNumber(pendingDialNumber.trim())
                    pagerState.animateScrollToPage(0)
                    onConsumeDialNumber()
                }
            }

            LaunchedEffect(pendingContactOpen) {
                if (pendingContactOpen != null) {
                    val (cId, phone) = pendingContactOpen
                    navController.navigate(HyperDialRoutes.contactDetails(cId, phone)) {
                        launchSingleTop = true
                    }
                    onConsumeContactOpen()
                }
            }

            LaunchedEffect(pagerState.currentPage) {
                if (pagerState.currentPage == 1 && recentsState.isDialpadExpanded) {
                    recentsViewModel.collapseDialpad()
                }
                showOverflowMenu = false
            }

            val pagePosition = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                .coerceIn(0f, 1f)
            val activeIsContacts = pagePosition >= 0.5f
            val safeCollapse = (recentsCollapse * (1f - pagePosition) + contactsCollapse * pagePosition)
                .coerceIn(0f, 1f)
            val extraTopOffset = (26f * (1f - safeCollapse)).coerceAtLeast(0f).dp
            val titleHeight = (46f * (1f - safeCollapse)).coerceAtLeast(0f).dp

            var pagerWidthPx by remember { mutableIntStateOf(1080) }
            var lastDockFrac by remember { mutableFloatStateOf(pagePosition) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    // 1. STATIONARY Top Chrome (⋮ stays fixed; small title crossfades in place on scroll)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = extraTopOffset)
                            .height(48.dp)
                            .background(
                                if (safeCollapse > 0.2f) {
                                    colors.background.copy(alpha = 0.96f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = if (activeIsContacts) "Contacts" else "Recents",
                            color = colors.accentBlue,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .alpha(safeCollapse)
                        )

                        HyperAnimatedMoreButton(
                            expanded = showOverflowMenu,
                            onClick = {
                                recentsFilterExpanded = false
                                contactsFilterExpanded = false
                                showOverflowMenu = true
                            },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }

                    // 2. STATIONARY Large Title (Recents ↔ Contacts switches in place, matching video 9.36s!)
                    if (titleHeight > 0.5.dp) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(titleHeight)
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "Recents",
                                color = colors.accentBlue,
                                fontSize = 35.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.5).sp,
                                modifier = Modifier.alpha(
                                    ((1f - safeCollapse) * (1f - pagePosition * 1.4f)).coerceIn(0f, 1f)
                                )
                            )
                            Text(
                                text = "Contacts",
                                color = colors.accentBlue,
                                fontSize = 35.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.5).sp,
                                modifier = Modifier.alpha(
                                    ((1f - safeCollapse) * ((pagePosition - 0.3f) * 1.4f)).coerceIn(0f, 1f)
                                )
                            )
                        }
                    }

                    // 3. ONLY Content Below Title Slides Horizontally (matches video 9.44s & 10.00s!)
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        pageSpacing = 12.dp,
                        userScrollEnabled = !recentsState.isDialpadExpanded,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onSizeChanged { if (it.width > 0) pagerWidthPx = it.width }
                    ) { page ->
                        if (page == 0) {
                            RecentsScreen(
                                viewModel = recentsViewModel,
                                onOpenContactDetails = { contactId, phoneNumber ->
                                    navController.navigate(
                                        HyperDialRoutes.contactDetails(contactId, phoneNumber)
                                    )
                                },
                                onAddContactWithNumber = { number ->
                                    navController.navigate(
                                        HyperDialRoutes.addEditContact(phoneNumber = number)
                                    )
                                },
                                onOpenSettings = {
                                    navController.navigate(HyperDialRoutes.SETTINGS)
                                },
                                onOpenOnboarding = {
                                    navController.navigate(HyperDialRoutes.ONBOARDING)
                                },
                                onCollapseFractionChanged = { recentsCollapse = it },
                                showTopChrome = false
                            )
                        } else {
                            ContactsScreen(
                                viewModel = contactsViewModel,
                                onOpenContactDetails = { contactId, phoneNumber ->
                                    navController.navigate(
                                        HyperDialRoutes.contactDetails(contactId, phoneNumber)
                                    )
                                },
                                onOpenSettings = {
                                    navController.navigate(HyperDialRoutes.SETTINGS)
                                },
                                onCollapseFractionChanged = { contactsCollapse = it },
                                showTopChrome = false
                            )
                        }
                    }
                }

                // 4. Ultra-light tap-to-dismiss scrim keeping Recents list bright & razor sharp
                val cp = cardProgress.value
                val ca = cardAlpha.value.coerceIn(0f, 1f)
                val shiftXMaxPx = with(density) { 12.dp.toPx() }
                val shiftYMaxPx = with(density) { 18.dp.toPx() }
                val isDialpadShown = cp > 0.01f || ca > 0.01f || recentsState.isDialpadExpanded
                if (isDialpadShown) {
                    if (recentsState.isDialpadExpanded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.04f * ca))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = recentsViewModel::collapseDialpad
                                )
                        )
                    }

                    // 5. Pure 120fps Hardware-Accelerated Dialpad Morph (allows elastic overshoot past 1.0x!)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 78.dp)
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                                transformOrigin = TransformOrigin(0.92f, 0.98f)
                                val sc = (0.28f + 0.72f * cp).coerceAtLeast(0.22f)
                                scaleX = sc
                                scaleY = sc
                                translationX = (1f - cp) * shiftXMaxPx
                                translationY = (1f - cp) * shiftYMaxPx
                                alpha = ca
                            }
                    ) {
                        val hideSavedNumbers by DialerPreferences.hideSavedContactNumbers.collectAsState()
                        val dialpadTonesEnabled by DialerPreferences.dialpadTonesEnabled.collectAsState()
                        val t9InputMode by DialerPreferences.t9InputMode.collectAsState()
                        val quickDialMap by DialerPreferences.quickDialMap.collectAsState()
                        T9DialpadSheet(
                            query = recentsState.dialQuery,
                            matches = recentsState.t9Matches,
                            hideSavedNumbers = hideSavedNumbers,
                            dialpadTonesEnabled = dialpadTonesEnabled,
                            t9InputMode = t9InputMode,
                            quickDialMap = quickDialMap,
                            onQuickDialCall = { entry ->
                                android.widget.Toast.makeText(
                                    context,
                                    "Quick dialing ${entry.name}…",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                                PermissionsHelper.placeCall(context, entry.number)
                            },
                            onQuickDialUnassigned = { digit ->
                                android.widget.Toast.makeText(
                                    context,
                                    "Assign Quick dial for key $digit in Settings",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            onDigitPress = recentsViewModel::appendDialDigit,
                            onBackspace = recentsViewModel::backspaceDialDigit,
                            onClearQuery = recentsViewModel::clearDialQuery,
                            onCallClick = {
                                val number = recentsState.dialQuery.trim()
                                if (number.isNotEmpty()) {
                                    PermissionsHelper.placeCall(context, number)
                                } else {
                                    val last = recentsViewModel.getLastDialedNumber()
                                    if (!last.isNullOrBlank()) {
                                        recentsViewModel.expandDialpadWithNumber(last)
                                    }
                                }
                            },
                            onVoicemailClick = { PermissionsHelper.openVoicemail(context) },
                            onSmsClick = { num -> PermissionsHelper.openSms(context, num) },
                            onAddContactClick = { num ->
                                recentsViewModel.collapseDialpad()
                                navController.navigate(HyperDialRoutes.addEditContact(phoneNumber = num))
                            },
                            onMatchCallClick = { num -> PermissionsHelper.placeCall(context, num) },
                            onMatchDetailsClick = { contactId, num ->
                                navController.navigate(HyperDialRoutes.contactDetails(contactId, num))
                            }
                        )
                    }
                }

                // 6. Floating Glass Bottom Bar (stays stationary; glass pill slides + drags pager 1:1!)
                FloatingGlassBottomBar(
                    pagePosition = pagePosition,
                    isDialpadExpanded = recentsState.isDialpadExpanded,
                    hideRecentsFabDuringFlight = orbInFlight,
                    onSelectRecents = {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                page = 0,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 480f
                                )
                            )
                        }
                    },
                    onSelectContacts = {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                page = 1,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 480f
                                )
                            )
                        }
                    },
                    onDockScrubStart = {
                        // Capture starting resting position without jumping the pager!
                        lastDockFrac = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                            .coerceIn(0f, 1f)
                    },
                    onDockScrub = { frac ->
                        if (recentsState.isDialpadExpanded && frac > 0.12f) {
                            recentsViewModel.collapseDialpad()
                        }
                        val deltaPx = (frac - lastDockFrac) * pagerWidthPx
                        if (deltaPx != 0f) {
                            pagerState.dispatchRawDelta(deltaPx)
                        }
                        lastDockFrac = frac
                    },
                    onDockScrubEnd = { endFrac, startPage ->
                        // Stable hysteresis: only flip tab after an intentional drag (>= 35% of travel)
                        val snapPage = if (startPage == 0) {
                            if (endFrac >= 0.35f) 1 else 0
                        } else {
                            if (endFrac <= 0.65f) 0 else 1
                        }
                        scope.launch {
                            pagerState.animateScrollToPage(
                                page = snapPage,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 440f
                                )
                            )
                        }
                    },
                    onActionClick = {
                        if (pagerState.currentPage == 0) {
                            recentsViewModel.toggleDialpad()
                        } else {
                            navController.navigate(HyperDialRoutes.addEditContact())
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                )

                // 6b. Flying Green Shared-Element Orb with crisp White 9-Dot Popup Icon!
                val bgA = orbBgAlpha.value.coerceIn(0f, 1f)
                val iconA = orbIconAlpha.value.coerceIn(0f, 1f)
                val op = orbProgress.value
                if (orbInFlight && (bgA > 0.01f || iconA > 0.01f) && !activeIsContacts) {
                    val maxDx = if (orbIsClosing) -30f else -10f
                    val maxDy = if (orbIsClosing) -66f else -36f
                    val scaleGain = if (orbIsClosing) 1.05f else 0.18f
                    val orbDxPx = with(density) { (maxDx * op).dp.toPx() }
                    val orbDyPx = with(density) { (maxDy * op).dp.toPx() }
                    val orbScale = (1f + scaleGain * op).coerceAtLeast(0.9f)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 12.dp, start = 200.dp)
                            .size(60.dp)
                            .graphicsLayer {
                                translationX = orbDxPx
                                translationY = orbDyPx
                                scaleX = orbScale
                                scaleY = orbScale
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = bgA }
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(HyperGreenBright, HyperGreen, HyperGreenDeep))
                                )
                        )
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .size(25.dp)
                                .graphicsLayer { alpha = iconA }
                        )
                    }
                }

                // 7. Stationary Shared Overflow Popup (exact HyperOS morph + Filter swap!)
                val activeFilterExpanded = if (!activeIsContacts) recentsFilterExpanded else contactsFilterExpanded
                HyperGlassPopupHost(
                    expanded = showOverflowMenu,
                    onDismiss = {
                        showOverflowMenu = false
                        recentsFilterExpanded = false
                        contactsFilterExpanded = false
                    },
                    filterExpanded = activeFilterExpanded,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = extraTopOffset + 4.dp, end = 6.dp)
                ) {
                    if (!activeIsContacts) {
                        HyperMenuMorphContent(
                            filterTitle = "Filter",
                            activeSubtitle = recentsState.filter.label,
                            filterExpanded = recentsFilterExpanded,
                            onToggleFilter = { recentsFilterExpanded = !recentsFilterExpanded },
                            filterOptionsContent = {
                                RecentsFilter.entries.forEach { option ->
                                    HyperPopupOptionRow(
                                        title = option.label,
                                        selected = recentsState.filter == option,
                                        onClick = {
                                            recentsViewModel.setFilter(option)
                                            showOverflowMenu = false
                                            recentsFilterExpanded = false
                                        }
                                    )
                                }
                            },
                            secondaryContent = {
                                HyperPopupOptionRow(
                                    title = "Settings",
                                    onClick = {
                                        showOverflowMenu = false
                                        navController.navigate(HyperDialRoutes.SETTINGS)
                                    }
                                )
                            }
                        )
                    } else {
                        HyperMenuMorphContent(
                            filterTitle = "Filter",
                            activeSubtitle = contactsState.selectedAccountLabel,
                            filterExpanded = contactsFilterExpanded,
                            onToggleFilter = { contactsFilterExpanded = !contactsFilterExpanded },
                            filterOptionsContent = {
                                Column(
                                    modifier = Modifier
                                        .heightIn(max = 300.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    contactsState.accountBuckets.forEach { bucket ->
                                        HyperPopupOptionRow(
                                            title = bucket.label,
                                            subtitle = if (bucket.key == ContactsRepository.ACCOUNT_FILTER_ALL) {
                                                null
                                            } else {
                                                bucket.subtitle
                                            },
                                            selected = contactsState.selectedAccountKey == bucket.key,
                                            onClick = {
                                                contactsViewModel.selectAccountBucket(bucket.key)
                                                showOverflowMenu = false
                                                contactsFilterExpanded = false
                                            }
                                        )
                                    }
                                }
                            },
                            secondaryContent = {
                                HyperPopupOptionRow(
                                    title = "Sync Google contacts",
                                    onClick = {
                                        showOverflowMenu = false
                                        contactsViewModel.openSyncSheet()
                                    }
                                )
                                HyperPopupOptionRow(
                                    title = "Settings",
                                    onClick = {
                                        showOverflowMenu = false
                                        navController.navigate(HyperDialRoutes.SETTINGS)
                                    }
                                )
                            }
                        )
                    }
                }
            }
        }

        // In-App New / Edit Contact Screen
        composable(
            route = HyperDialRoutes.ADD_EDIT_CONTACT,
            arguments = listOf(
                navArgument("contactId") {
                    type = NavType.LongType
                    defaultValue = -1L
                },
                navArgument("phoneNumber") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            ),
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Up,
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 340f)
                ) + fadeIn(tween(180))
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Down,
                    animationSpec = tween(220)
                ) + fadeOut(tween(150))
            }
        ) { entry ->
            val rawId = entry.arguments?.getLong("contactId") ?: -1L
            val contactId = rawId.takeIf { it > 0L }
            val prefillPhone = Uri.decode(entry.arguments?.getString("phoneNumber").orEmpty())
                .takeIf { it.isNotBlank() }

            AddEditContactScreen(
                contactId = contactId,
                prefillPhone = prefillPhone,
                contactsRepository = contactsRepository,
                onBack = { navController.popBackStack() },
                onSaved = { savedId ->
                    recentsViewModel.refresh(force = true)
                    contactsViewModel.refresh(force = true)
                    navController.popBackStack()
                    if (contactId == null && savedId > 0L) {
                        navController.navigate(HyperDialRoutes.contactDetails(savedId, prefillPhone)) {
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        composable(
            route = HyperDialRoutes.SETTINGS,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                )
            },
            exitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 340f),
                    targetOffset = { it / 4 }
                ) + fadeOut(tween(180), targetAlpha = 0.65f)
            },
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 340f),
                    initialOffset = { it / 4 }
                ) + fadeIn(tween(180), initialAlpha = 0.65f)
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                )
            }
        ) {
            CallSettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenPermissions = { navController.navigate(HyperDialRoutes.ONBOARDING) },
                onOpenAdvancedFeatures = { navController.navigate(HyperDialRoutes.ADVANCED_FEATURES) },
                onOpenCallBlocklist = { navController.navigate(HyperDialRoutes.CALL_BLOCKLIST) },
                onSyncGoogleContacts = { contactsViewModel.syncGoogleContacts() }
            )
        }

        composable(
            route = HyperDialRoutes.CALL_BLOCKLIST,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                )
            },
            exitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 340f),
                    targetOffset = { it / 4 }
                ) + fadeOut(tween(180), targetAlpha = 0.65f)
            },
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 340f),
                    initialOffset = { it / 4 }
                ) + fadeIn(tween(180), initialAlpha = 0.65f)
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                )
            }
        ) {
            CallBlocklistScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = HyperDialRoutes.ADVANCED_FEATURES,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                )
            },
            exitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 340f),
                    targetOffset = { it / 4 }
                ) + fadeOut(tween(180), targetAlpha = 0.65f)
            },
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 340f),
                    initialOffset = { it / 4 }
                ) + fadeIn(tween(180), initialAlpha = 0.65f)
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                )
            }
        ) {
            AdvancedFeaturesScreen(
                onOpenQuickDial = { navController.navigate(HyperDialRoutes.QUICK_DIAL) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = HyperDialRoutes.QUICK_DIAL,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                )
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                )
            }
        ) {
            QuickDialScreen(
                contactsRepository = contactsRepository,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = HyperDialRoutes.CONTACT_DETAILS,
            arguments = listOf(
                navArgument("contactId") {
                    type = NavType.LongType
                    defaultValue = -1L
                },
                navArgument("phoneNumber") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            ),
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(180))
            },
            exitTransition = { fadeOut(tween(150)) },
            popEnterTransition = { fadeIn(tween(160)) },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut(tween(150))
            }
        ) { entry ->
            val rawId = entry.arguments?.getLong("contactId") ?: -1L
            val contactId = rawId.takeIf { it > 0L }
            val encodedPhone = entry.arguments?.getString("phoneNumber").orEmpty()
            val phoneNumber = Uri.decode(encodedPhone).takeIf { it.isNotBlank() }

            val detailsViewModel: ContactDetailsViewModel = viewModel(
                key = "details_${contactId}_${phoneNumber}",
                factory = remember(contactId, phoneNumber) {
                    ContactDetailsViewModel.Factory(
                        contactId = contactId,
                        phoneNumber = phoneNumber,
                        contactsRepository = contactsRepository,
                        callLogRepository = callLogRepository
                    )
                }
            )

            // Refresh contact details cleanly when returning from Add/Edit Contact
            val savedStateHandle = entry.savedStateHandle
            LaunchedEffect(savedStateHandle) {
                detailsViewModel.loadAll()
            }

            ContactDetailsScreen(
                viewModel = detailsViewModel,
                onEditContact = { editId, num ->
                    navController.navigate(HyperDialRoutes.addEditContact(editId, num))
                },
                onBack = {
                    navController.popBackStack()
                    recentsViewModel.refresh(force = false)
                    contactsViewModel.refresh(force = false)
                }
            )
        }
    }
}
