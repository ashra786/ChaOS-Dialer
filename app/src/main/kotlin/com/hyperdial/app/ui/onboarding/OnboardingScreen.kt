package com.hyperdial.app.ui.onboarding

import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hyperdial.app.R
import com.hyperdial.app.data.util.OemFamily
import com.hyperdial.app.data.util.OemSetupHelper
import com.hyperdial.app.data.util.OsTier
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.theme.HyperTheme

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val colors = HyperTheme.colors

    val detectedOem = remember { OemSetupHelper.detectOem() }
    val detectedOsTier = remember { OemSetupHelper.osTierForSdk() }
    var selectedOem by remember { mutableStateOf(detectedOem) }
    var selectedOsTier by remember { mutableStateOf(detectedOsTier) }
    var hasPermissions by remember { mutableStateOf(PermissionsHelper.hasAllCorePermissions(context)) }
    var isDefaultDialer by remember { mutableStateOf(PermissionsHelper.isDefaultDialer(context)) }
    // Auto-expand tailored setup guide for every Android brand & OS version until set as default
    var showRoleFallbackHint by remember { mutableStateOf(!PermissionsHelper.isDefaultDialer(context)) }

    fun refreshStatus() {
        hasPermissions = PermissionsHelper.hasAllCorePermissions(context)
        isDefaultDialer = PermissionsHelper.isDefaultDialer(context)
        if (isDefaultDialer) showRoleFallbackHint = false
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isDefaultDialer = result.resultCode == Activity.RESULT_OK ||
            PermissionsHelper.isDefaultDialer(context)
        if (hasPermissions && isDefaultDialer) {
            showRoleFallbackHint = false
            onFinish()
        } else if (!isDefaultDialer) {
            showRoleFallbackHint = true
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshStatus()
        if (!isDefaultDialer) {
            val roleIntent = PermissionsHelper.createDefaultDialerIntent(context)
            if (roleIntent != null) {
                runCatching { roleLauncher.launch(roleIntent) }
                    .onFailure { showRoleFallbackHint = true }
            } else {
                showRoleFallbackHint = true
            }
        } else if (hasPermissions) {
            onFinish()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(28.dp))

        Image(
            painter = painterResource(id = R.drawable.ic_launcher_art),
            contentDescription = "ChaOS Dialer icon",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(88.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = colors.accentGreen.copy(alpha = 0.4f),
                    spotColor = colors.accentGreen.copy(alpha = 0.4f)
                )
                .clip(RoundedCornerShape(24.dp))
        )

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "Welcome to ChaOS Dialer",
            color = colors.textPrimary,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "OLED clone of Xiaomi HyperOS Dialer — grouped recents, instant T9 search, calling wallpapers, custom ringtones, and zero call recording.",
            color = colors.textSecondary,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(28.dp))

        HyperCard(cornerRadius = 20.dp) {
            OnboardingStepRow(
                icon = Icons.Rounded.Contacts,
                iconTint = colors.accentBlue,
                title = "Contacts & Call Log",
                subtitle = "Group each caller once at the top of Recents and view per-contact call history.",
                isCompleted = hasPermissions
            )
            HyperHairlineDivider(startIndent = 64.dp)
            OnboardingStepRow(
                icon = Icons.Rounded.PhoneInTalk,
                iconTint = colors.accentGreen,
                title = "Default Phone App",
                subtitle = "Route incoming and outgoing calls through ChaOS Dialer's Telecom InCallService.",
                isCompleted = isDefaultDialer
            )
            HyperHairlineDivider(startIndent = 64.dp)
            OnboardingStepRow(
                icon = Icons.Rounded.NotificationsActive,
                iconTint = colors.accentOrange,
                title = "Call Alerts",
                subtitle = "Show high-priority incoming call heads-up notifications on lock screen.",
                isCompleted = hasPermissions
            )
            HyperHairlineDivider(startIndent = 64.dp)
            OnboardingStepRow(
                icon = Icons.Rounded.Security,
                iconTint = colors.textSecondary,
                title = "Private by Design",
                subtitle = "No audio capture, no call recording, no accessibility services — everything stays on-device.",
                isCompleted = true
            )
        }

        Spacer(modifier = Modifier.weight(1f, fill = true))
        Spacer(modifier = Modifier.height(28.dp))

        val ctaLabel = when {
            !hasPermissions -> "Grant Permissions & Set Default"
            !isDefaultDialer -> "Set as Default Phone App"
            else -> "Open ChaOS Dialer"
        }

        Button(
            onClick = {
                when {
                    !hasPermissions -> {
                        permissionsLauncher.launch(PermissionsHelper.requiredRuntimePermissions)
                    }
                    !isDefaultDialer -> {
                        val roleIntent = PermissionsHelper.createDefaultDialerIntent(context)
                        if (roleIntent != null) {
                            runCatching { roleLauncher.launch(roleIntent) }
                                .onFailure {
                                    showRoleFallbackHint = true
                                    runCatching {
                                        context.startActivity(PermissionsHelper.createDefaultAppsSettingsIntent())
                                    }
                                }
                        } else {
                            showRoleFallbackHint = true
                            runCatching {
                                context.startActivity(PermissionsHelper.createDefaultAppsSettingsIntent())
                            }
                        }
                    }
                    else -> onFinish()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isDefaultDialer && hasPermissions) {
                    colors.accentGreen
                } else {
                    colors.accentBlue
                },
                contentColor = Color.White
            )
        ) {
            Text(
                text = ctaLabel,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (!isDefaultDialer) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showRoleFallbackHint = !showRoleFallbackHint }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (showRoleFallbackHint) {
                        "Hide setup guide (${selectedOem.chipLabel} · ${selectedOsTier.chipLabel})"
                    } else {
                        "Setup guide for ${detectedOem.chipLabel} · ${OemSetupHelper.androidVersionLabel()}"
                    },
                    color = colors.accentBlue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (showRoleFallbackHint) {
                        Icons.Rounded.KeyboardArrowUp
                    } else {
                        Icons.Rounded.KeyboardArrowDown
                    },
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = showRoleFallbackHint && !isDefaultDialer,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            val effectiveSdk = if (selectedOsTier == detectedOsTier) {
                Build.VERSION.SDK_INT
            } else {
                selectedOsTier.sampleSdkInt
            }
            val guide = OemSetupHelper.guideFor(
                oem = selectedOem,
                detectedOem = detectedOem,
                sdkInt = effectiveSdk,
                osTier = selectedOsTier
            )
            Column(modifier = Modifier.padding(top = 8.dp)) {
                HyperCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentBlue.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = guide.badgeTitle,
                                    color = colors.textPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = guide.whereLabel,
                                    color = colors.textSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Brand switcher so testers can check steps for any phone
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OemFamily.entries.forEach { family ->
                                val selected = family == selectedOem
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (selected) {
                                                colors.accentBlue
                                            } else {
                                                colors.textSecondary.copy(alpha = 0.12f)
                                            }
                                        )
                                        .clickable { selectedOem = family }
                                        .padding(horizontal = 11.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = family.chipLabel,
                                        color = if (selected) Color.White else colors.textPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Android OS version switcher so guides adapt to both brand and OS version
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OsTier.entries.forEach { tier ->
                                val selected = tier == selectedOsTier
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) {
                                                colors.accentGreen.copy(alpha = 0.22f)
                                            } else {
                                                colors.textSecondary.copy(alpha = 0.09f)
                                            }
                                        )
                                        .border(
                                            width = if (selected) 0.8.dp else 0.dp,
                                            color = if (selected) colors.accentGreen else Color.Transparent,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { selectedOsTier = tier }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = if (tier == detectedOsTier) "${tier.chipLabel} (This phone)" else tier.chipLabel,
                                        color = if (selected) colors.accentGreen else colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        AnimatedContent(
                            targetState = guide,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "oem_steps_transition"
                        ) { activeGuide ->
                            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                activeGuide.steps.forEachIndexed { index, stepText ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 1.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(colors.accentBlue.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${index + 1}",
                                                color = colors.accentBlue,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(9.dp))
                                        Text(
                                            text = stepText,
                                            color = colors.textPrimary,
                                            fontSize = 12.5.sp,
                                            lineHeight = 17.5.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                // Tip box specifically for phones where "Allow restricted settings" is missing
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.accentOrange.copy(alpha = 0.12f))
                                        .border(
                                            0.6.dp,
                                            colors.accentOrange.copy(alpha = 0.35f),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = colors.accentOrange,
                                        modifier = Modifier
                                            .padding(top = 1.dp)
                                            .size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = activeGuide.missingOptionTip,
                                        color = colors.textPrimary,
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(PermissionsHelper.createDefaultAppsSettingsIntent())
                                    }
                                }
                            ) {
                                Text("Default apps", color = colors.accentBlue, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(PermissionsHelper.createAppDetailsSettingsIntent(context))
                                    }
                                }
                            ) {
                                Text("App info", color = colors.accentBlue, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (guide.showSecuritySettingsButton) {
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(PermissionsHelper.createSecuritySettingsIntent())
                                        }.onFailure {
                                            runCatching {
                                                context.startActivity(PermissionsHelper.createAppDetailsSettingsIntent(context))
                                            }
                                        }
                                    }
                                ) {
                                    Text("Security", color = colors.accentOrange, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (!(hasPermissions && isDefaultDialer)) {
            TextButton(onClick = onFinish) {
                Text(
                    text = "Skip for now",
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun OnboardingStepRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    isCompleted: Boolean
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
        if (isCompleted) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Ready",
                tint = colors.accentGreen,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
        }
    }
}
