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
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.hyperdial.app.data.util.LocalAppStrings
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.PowerFeaturesStore
import com.hyperdial.app.telecom.InternationalCallDispatch
import com.hyperdial.app.telecom.PowerFeatureScheduler
import com.hyperdial.app.telecom.voip.VoipCallController
import com.hyperdial.app.telecom.voip.VoipCallPhase
import com.hyperdial.app.ui.components.FloatingGlassBottomBar
import com.hyperdial.app.ui.components.HyperAnimatedMoreButton
import com.hyperdial.app.ui.components.HyperGlassPopupHost
import com.hyperdial.app.ui.components.HyperMenuMorphContent
import com.hyperdial.app.ui.components.HyperPopupOptionRow
import com.hyperdial.app.ui.components.InternationalCallSheet
import com.hyperdial.app.ui.components.T9DialpadSheet
import com.hyperdial.app.ui.contacts.ContactsScreen
import com.hyperdial.app.ui.contacts.ContactsViewModel
import com.hyperdial.app.ui.details.ContactDetailsScreen
import com.hyperdial.app.ui.details.ContactDetailsViewModel
import com.hyperdial.app.ui.editor.AddEditContactScreen
import com.hyperdial.app.ui.onboarding.OnboardingScreen
import com.hyperdial.app.ui.recents.BlockedCallsScreen
import com.hyperdial.app.ui.recents.RecentsScreen
import com.hyperdial.app.ui.recents.RecentsViewModel
import com.hyperdial.app.ui.settings.AdvancedSettingsScreen
import com.hyperdial.app.ui.settings.AutoAnswerSettingsScreen
import com.hyperdial.app.ui.settings.CallBlocklistScreen
import com.hyperdial.app.ui.settings.CallForwardingScreen
import com.hyperdial.app.ui.settings.CallSettingsScreen
import com.hyperdial.app.ui.settings.CallWaitingScreen
import com.hyperdial.app.ui.settings.IncomingCallSettingsScreen
import com.hyperdial.app.ui.settings.LocationSettingsScreen
import com.hyperdial.app.ui.settings.MoreFeaturesScreen
import com.hyperdial.app.ui.settings.PowerFeaturesScreen
import com.hyperdial.app.ui.settings.QuickDialScreen
import com.hyperdial.app.ui.settings.QuickResponsesScreen
import com.hyperdial.app.ui.settings.VoipSettingsScreen
import com.hyperdial.app.ui.incall.VoipInCallOverlay
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

object HyperDialRoutes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ADVANCED_FEATURES = "advanced_features"
    const val CALL_FORWARDING = "call_forwarding"
    const val CALL_WAITING = "call_waiting"
    const val INCOMING_CALL_SETTINGS = "incoming_call_settings"
    const val LOCATION_SETTINGS = "location_settings"
    const val AUTO_ANSWER = "auto_answer"
    const val QUICK_RESPONSES = "quick_responses"
    const val MORE_FEATURES = "more_features"
    const val POWER_FEATURES = "power_features"
    const val CALL_BLOCKLIST = "call_blocklist"
    const val BLOCKED_CALLS = "blocked_calls"
    const val QUICK_DIAL = "quick_dial"
    const val VOIP_SETTINGS = "voip_settings"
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

    val pendingInternationalCall by InternationalCallDispatch.pendingRequest.collectAsState()
    val voipCallState by VoipCallController.uiState.collectAsState()
    val rootContext = LocalContext.current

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
            val strings = LocalAppStrings.current
            val density = LocalDensity.current
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
            val recentsState by recentsViewModel.uiState.collectAsState()
            val contactsState by contactsViewModel.uiState.collectAsState()

            var recentsCollapse by remember { mutableFloatStateOf(0f) }
            var contactsCollapse by remember { mutableFloatStateOf(0f) }
            var showOverflowMenu by remember { mutableStateOf(false) }
            var recentsFilterExpanded by remember { mutableStateOf(false) }
            var contactsFilterExpanded by remember { mutableStateOf(false) }

            // Choreographed 120fps pure-GPU signature animation:
            // 3D perspective flip + curved arc + squash-stretch + staggered diagonal key cascade + emerald shockwave
            val startExpanded = remember { recentsState.isDialpadExpanded }
            val dialpadReveal = remember {
                Animatable(if (startExpanded) 1f else 0f, visibilityThreshold = 0.001f)
            }
            val cardAlpha = remember { Animatable(if (startExpanded) 1f else 0f, visibilityThreshold = 0.002f) }
            val shockwave = remember { Animatable(0f, visibilityThreshold = 0.002f) }
            var hasToggledOnce by remember { mutableStateOf(startExpanded) }
            var didRenderInitialDialpadState by remember { mutableStateOf(false) }

            LaunchedEffect(recentsState.isDialpadExpanded) {
                if (!didRenderInitialDialpadState) {
                    didRenderInitialDialpadState = true
                    if (recentsState.isDialpadExpanded) {
                        dialpadReveal.snapTo(1f)
                        cardAlpha.snapTo(1f)
                        shockwave.snapTo(0f)
                        return@LaunchedEffect
                    }
                }
                if (recentsState.isDialpadExpanded) {
                    hasToggledOnce = true
                    launch {
                        cardAlpha.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(80, easing = FastOutSlowInEasing)
                        )
                    }
                    launch {
                        shockwave.snapTo(0f)
                        shockwave.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(420, easing = CubicBezierEasing(0.16f, 1f, 0.30f, 1f))
                        )
                        shockwave.snapTo(0f)
                    }
                    dialpadReveal.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f, visibilityThreshold = 0.001f)
                    )
                } else if (hasToggledOnce) {
                    // Stay crisp and opaque until nearly tucked inside the FAB (eliminates ghosty text bleed!)
                    launch {
                        cardAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(235, easing = CubicBezierEasing(0.84f, 0f, 1f, 0.6f))
                        )
                    }
                    shockwave.snapTo(0f)
                    dialpadReveal.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = 250,
                            easing = CubicBezierEasing(0.42f, -0.10f, 0.86f, 0.24f)
                        )
                    )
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
                            text = if (activeIsContacts) strings.contacts else strings.recents,
                            color = colors.accentBlue,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .graphicsLayer { alpha = safeCollapse }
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
                                text = strings.recents,
                                color = colors.accentBlue,
                                fontSize = 35.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.5).sp,
                                modifier = Modifier.graphicsLayer {
                                    alpha = ((1f - safeCollapse) * (1f - pagePosition * 1.4f)).coerceIn(0f, 1f)
                                }
                            )
                            Text(
                                text = strings.contacts,
                                color = colors.accentBlue,
                                fontSize = 35.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.5).sp,
                                modifier = Modifier.graphicsLayer {
                                    alpha = ((1f - safeCollapse) * ((pagePosition - 0.3f) * 1.4f)).coerceIn(0f, 1f)
                                }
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
                                onOpenBlockedCalls = {
                                    navController.navigate(HyperDialRoutes.BLOCKED_CALLS)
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

                // 4. Ultra-light tap-to-dismiss scrim + expanding emerald FAB shockwave ring
                val fabOffsetXPx = with(density) { 99.dp.toPx() }
                val fabCenterFromBottomPx = with(density) { 39.5.dp.toPx() }
                val arcRiseYPx = with(density) { 72.dp.toPx() }
                val ringStartRadiusPx = with(density) { 26.dp.toPx() }
                val ringEndRadiusPx = with(density) { 225.dp.toPx() }
                val ringMaxStrokePx = with(density) { 9.dp.toPx() }
                val ringOuterMaxStrokePx = with(density) { 3.5.dp.toPx() }
                val isDialpadShown by remember {
                    androidx.compose.runtime.derivedStateOf {
                        dialpadReveal.value > 0.005f || cardAlpha.value > 0.005f || recentsState.isDialpadExpanded
                    }
                }
                val isShockwaveVisible by remember {
                    androidx.compose.runtime.derivedStateOf {
                        shockwave.value in 0.005f..0.995f
                    }
                }
                if (isDialpadShown) {
                    if (recentsState.isDialpadExpanded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = cardAlpha.value.coerceIn(0f, 1f)
                                }
                                .background(Color.Black.copy(alpha = 0.045f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = recentsViewModel::collapseDialpad
                                )
                        )
                    }

                    // Dual concentric emerald shockwave rings radiating outward from the FAB on open
                    if (isShockwaveVisible) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .navigationBarsPadding()
                        ) {
                            val t = shockwave.value.coerceIn(0f, 1f)
                            val origin = Offset(
                                x = size.width / 2f + fabOffsetXPx,
                                y = size.height - fabCenterFromBottomPx
                            )
                            val primaryRadius = ringStartRadiusPx + (ringEndRadiusPx - ringStartRadiusPx) * t
                            val primaryAlpha = ((1f - t) * (1f - t) * 0.72f).coerceIn(0f, 1f)
                            drawCircle(
                                color = HyperGreenBright.copy(alpha = primaryAlpha),
                                radius = primaryRadius,
                                center = origin,
                                style = Stroke(width = (ringMaxStrokePx * (1f - t * 0.82f)).coerceAtLeast(1.2f))
                            )
                            val t2 = ((t - 0.10f) / 0.90f).coerceIn(0f, 1f)
                            if (t2 > 0f) {
                                val haloRadius = ringStartRadiusPx + (ringEndRadiusPx * 1.28f - ringStartRadiusPx) * t2
                                val haloAlpha = ((1f - t2) * 0.42f).coerceIn(0f, 1f)
                                drawCircle(
                                    color = HyperGreen.copy(alpha = haloAlpha),
                                    radius = haloRadius,
                                    center = origin,
                                    style = Stroke(width = (ringOuterMaxStrokePx * (1f - t2 * 0.6f)).coerceAtLeast(1f))
                                )
                            }
                        }
                    }

                    // 5. Locked-120fps 3D Flip-Unfold + Squash-Stretch + Curved Arc (ZERO recompositions!)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 82.dp)
                            .graphicsLayer {
                                val p = dialpadReveal.value
                                val a = cardAlpha.value.coerceIn(0f, 1f)
                                val clamped = p.coerceIn(0f, 1f)
                                val flight = kotlin.math.sin(clamped * Math.PI.toFloat())
                                val inverse = 1f - p

                                transformOrigin = TransformOrigin(0.5f, 0.92f)
                                cameraDistance = 14f

                                // Symmetrical 3D perspective tilt unfolding upright as the card arcs out of the FAB
                                rotationX = (inverse * 28f).coerceIn(-6f, 34f)
                                rotationZ = (inverse * 5.5f).coerceIn(-2f, 7f)

                                // Refined squash & stretch peaking mid-flight (capped so card never clips screen edges!)
                                val pVisual = p.coerceAtMost(1.038f)
                                val baseScale = (0.26f + 0.74f * pVisual).coerceAtLeast(0.14f)
                                scaleX = (baseScale - flight * 0.050f).coerceIn(0.12f, 1.032f)
                                scaleY = (baseScale + flight * 0.062f).coerceIn(0.12f, 1.035f)

                                // Curved launch trajectory from exact FAB center (+99dp, +72dp) to resting bottom-center
                                val xCurve = inverse * inverse * if (inverse >= 0f) 1f else -1f
                                translationX = (0.45f * inverse + 0.55f * xCurve) * fabOffsetXPx
                                translationY = (inverse * arcRiseYPx).coerceAtLeast(-10.dp.toPx())
                                // Flatten card + keys into one GPU texture only while fading alpha (zero key bleed!)
                                compositingStrategy = if (a < 0.999f) {
                                    CompositingStrategy.Offscreen
                                } else {
                                    CompositingStrategy.Auto
                                }
                                alpha = a
                            }
                    ) {
                        val hideSavedNumbers by DialerPreferences.hideSavedContactNumbers.collectAsState()
                        val dialpadTonesEnabled by DialerPreferences.dialpadTonesEnabled.collectAsState()
                        val t9InputMode by DialerPreferences.t9InputMode.collectAsState()
                        val quickDialMap by DialerPreferences.quickDialMap.collectAsState()
                        val ghostModeEnabled by DialerPreferences.ghostCallModeEnabled.collectAsState()
                        val simAccounts = remember(recentsState.isDialpadExpanded) {
                            PermissionsHelper.getActiveSimAccounts(context)
                        }
                        var ghostArmed by remember(recentsState.dialQuery) { mutableStateOf(false) }
                        T9DialpadSheet(
                            query = recentsState.dialQuery,
                            matches = recentsState.t9Matches,
                            hideSavedNumbers = hideSavedNumbers,
                            dialpadTonesEnabled = dialpadTonesEnabled,
                            t9InputMode = t9InputMode,
                            quickDialMap = quickDialMap,
                            ghostModeAvailable = ghostModeEnabled,
                            ghostCallArmed = ghostArmed,
                            onToggleGhostCall = { ghostArmed = !ghostArmed },
                            revealProgress = { dialpadReveal.value },
                            onQuickDialCall = { entry ->
                                android.widget.Toast.makeText(
                                    context,
                                    "Quick dialing ${entry.name}…",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                                InternationalCallDispatch.requestCall(context, entry.number)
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
                            onQueryChange = recentsViewModel::setDialQuery,
                            onCallClick = {
                                val number = recentsState.dialQuery.trim()
                                if (number.isNotEmpty()) {
                                    if (ghostModeEnabled && ghostArmed) {
                                        val exp = PowerFeaturesStore.markGhostCall(context, number)
                                        if (exp > 0L) PowerFeatureScheduler.scheduleGhostCleanup(context, exp)
                                        ghostArmed = false
                                    }
                                    InternationalCallDispatch.requestCall(context, number)
                                } else {
                                    val last = recentsViewModel.getLastDialedNumber()
                                    if (!last.isNullOrBlank()) {
                                        recentsViewModel.expandDialpadWithNumber(last)
                                    }
                                }
                            },
                            simAccounts = simAccounts,
                            onCallWithSim = { handle ->
                                val number = recentsState.dialQuery.trim()
                                if (number.isNotEmpty()) {
                                    if (ghostModeEnabled && ghostArmed) {
                                        val exp = PowerFeaturesStore.markGhostCall(context, number)
                                        if (exp > 0L) PowerFeatureScheduler.scheduleGhostCleanup(context, exp)
                                        ghostArmed = false
                                    }
                                    InternationalCallDispatch.requestCall(
                                        context = context,
                                        rawNumber = number,
                                        phoneAccountHandle = handle
                                    )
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
                            onMatchCallClick = { num -> InternationalCallDispatch.requestCall(context, num) },
                            onMatchDetailsClick = { contactId, num ->
                                navController.navigate(HyperDialRoutes.contactDetails(contactId, num))
                            },
                            onPasteNumber = { pasted ->
                                recentsViewModel.expandDialpadWithNumber(pasted)
                            }
                        )
                    }
                }

                // 6. Floating Glass Bottom Bar (stays stationary; glass pill slides + drags pager 1:1!)
                FloatingGlassBottomBar(
                    pagePosition = pagePosition,
                    isDialpadExpanded = recentsState.isDialpadExpanded,
                    hideRecentsFabDuringFlight = false,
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

                // 7. Stationary Shared Overflow Popup (zero-jank spring morph!)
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
                        val filterLabel: (RecentsFilter) -> String = { f ->
                            when (f) {
                                RecentsFilter.ALL -> strings.filterAll
                                RecentsFilter.MISSED -> strings.filterMissed
                                RecentsFilter.OUTGOING -> strings.filterOutgoing
                                RecentsFilter.ANSWERED -> strings.filterAnswered
                                RecentsFilter.INTERNATIONAL -> strings.filterInternational
                                RecentsFilter.UNKNOWN -> strings.filterUnknown
                            }
                        }
                        HyperMenuMorphContent(
                            filterTitle = strings.filter,
                            activeSubtitle = filterLabel(recentsState.filter),
                            filterExpanded = recentsFilterExpanded,
                            onToggleFilter = { recentsFilterExpanded = !recentsFilterExpanded },
                            filterOptionsContent = {
                                RecentsFilter.entries.forEach { option ->
                                    HyperPopupOptionRow(
                                        title = filterLabel(option),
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
                                    title = strings.settings,
                                    onClick = {
                                        showOverflowMenu = false
                                        navController.navigate(HyperDialRoutes.SETTINGS)
                                    }
                                )
                            }
                        )
                    } else {
                        HyperMenuMorphContent(
                            filterTitle = strings.filter,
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
                                    title = strings.syncGoogleContacts,
                                    onClick = {
                                        showOverflowMenu = false
                                        contactsViewModel.openSyncSheet()
                                    }
                                )
                                HyperPopupOptionRow(
                                    title = strings.settings,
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
                    animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f)
                )
            },
            exitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f),
                    targetOffset = { it / 4 }
                ) + fadeOut(tween(180), targetAlpha = 0.65f)
            },
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f),
                    initialOffset = { it / 4 }
                ) + fadeIn(tween(180), initialAlpha = 0.65f)
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f)
                )
            }
        ) {
            CallSettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenCallForwarding = { navController.navigate(HyperDialRoutes.CALL_FORWARDING) },
                onOpenCallWaiting = { navController.navigate(HyperDialRoutes.CALL_WAITING) },
                onOpenIncomingCallSettings = { navController.navigate(HyperDialRoutes.INCOMING_CALL_SETTINGS) },
                onOpenCallBlocklist = { navController.navigate(HyperDialRoutes.CALL_BLOCKLIST) },
                onOpenLocationSettings = { navController.navigate(HyperDialRoutes.LOCATION_SETTINGS) },
                onOpenAutoAnswer = { navController.navigate(HyperDialRoutes.AUTO_ANSWER) },
                onOpenAdvancedSettings = { navController.navigate(HyperDialRoutes.ADVANCED_FEATURES) },
                onOpenVoipSettings = { navController.navigate(HyperDialRoutes.VOIP_SETTINGS) }
            )
        }

        composable(
            route = HyperDialRoutes.VOIP_SETTINGS,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f)
                )
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f)
                )
            }
        ) {
            VoipSettingsScreen(
                onBack = { navController.popBackStack() }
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
            CallBlocklistScreen(
                contactsRepository = contactsRepository,
                callLogRepository = callLogRepository,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = HyperDialRoutes.BLOCKED_CALLS,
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
            BlockedCallsScreen(
                callLogRepository = callLogRepository,
                onBack = { navController.popBackStack() },
                onOpenContactDetails = { contactId, phoneNumber ->
                    navController.navigate(HyperDialRoutes.contactDetails(contactId, phoneNumber))
                }
            )
        }

        composable(
            route = HyperDialRoutes.ADVANCED_FEATURES,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f)
                )
            },
            exitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f),
                    targetOffset = { it / 4 }
                ) + fadeOut(tween(180), targetAlpha = 0.65f)
            },
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f),
                    initialOffset = { it / 4 }
                ) + fadeIn(tween(180), initialAlpha = 0.65f)
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f)
                )
            }
        ) {
            AdvancedSettingsScreen(
                onOpenQuickDial = { navController.navigate(HyperDialRoutes.QUICK_DIAL) },
                onOpenQuickResponses = { navController.navigate(HyperDialRoutes.QUICK_RESPONSES) },
                onOpenPowerFeatures = { navController.navigate(HyperDialRoutes.POWER_FEATURES) },
                onOpenMoreFeatures = { navController.navigate(HyperDialRoutes.MORE_FEATURES) },
                onBack = { navController.popBackStack() }
            )
        }

        val settingsSlideEnter: androidx.compose.animation.AnimatedContentTransitionScope<*>.() -> androidx.compose.animation.EnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f)
            )
        }
        val settingsSlidePopExit: androidx.compose.animation.AnimatedContentTransitionScope<*>.() -> androidx.compose.animation.ExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = spring(dampingRatio = 0.89f, stiffness = 400f)
            )
        }

        composable(
            route = HyperDialRoutes.CALL_FORWARDING,
            enterTransition = settingsSlideEnter,
            popExitTransition = settingsSlidePopExit
        ) {
            CallForwardingScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = HyperDialRoutes.CALL_WAITING,
            enterTransition = settingsSlideEnter,
            popExitTransition = settingsSlidePopExit
        ) {
            CallWaitingScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = HyperDialRoutes.INCOMING_CALL_SETTINGS,
            enterTransition = settingsSlideEnter,
            popExitTransition = settingsSlidePopExit
        ) {
            IncomingCallSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = HyperDialRoutes.LOCATION_SETTINGS,
            enterTransition = settingsSlideEnter,
            popExitTransition = settingsSlidePopExit
        ) {
            LocationSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = HyperDialRoutes.AUTO_ANSWER,
            enterTransition = settingsSlideEnter,
            popExitTransition = settingsSlidePopExit
        ) {
            AutoAnswerSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = HyperDialRoutes.QUICK_RESPONSES,
            enterTransition = settingsSlideEnter,
            popExitTransition = settingsSlidePopExit
        ) {
            QuickResponsesScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = HyperDialRoutes.POWER_FEATURES,
            enterTransition = settingsSlideEnter,
            popExitTransition = settingsSlidePopExit
        ) {
            PowerFeaturesScreen(
                contactsRepository = contactsRepository,
                onOpenContactDetails = { cId, num ->
                    navController.navigate(HyperDialRoutes.contactDetails(cId, num))
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = HyperDialRoutes.MORE_FEATURES,
            enterTransition = settingsSlideEnter,
            popExitTransition = settingsSlidePopExit
        ) {
            MoreFeaturesScreen(
                onOpenCallBlocklist = { navController.navigate(HyperDialRoutes.CALL_BLOCKLIST) },
                onOpenPermissions = { navController.navigate(HyperDialRoutes.ONBOARDING) },
                onSyncGoogleContacts = { contactsViewModel.syncGoogleContacts() },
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

    pendingInternationalCall?.let { request ->
        InternationalCallSheet(
            request = request,
            onCallViaSim = {
                InternationalCallDispatch.proceedWithSim(rootContext, request)
            },
            onDismiss = InternationalCallDispatch::dismiss
        )
    }

    if (voipCallState.phase != VoipCallPhase.IDLE) {
        VoipInCallOverlay(state = voipCallState)
    }
}
