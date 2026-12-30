package com.hyperdial.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.data.util.CountryDialingHelper
import com.hyperdial.app.data.util.ExternalCallAppsHelper
import com.hyperdial.app.data.util.LocalAppStrings
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.telecom.InternationalCallRequest
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperTheme

@Composable
fun InternationalCallSheet(
    request: InternationalCallRequest,
    onCallViaSim: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors
    val strings = LocalAppStrings.current
    val decision = request.decision

    val countryName = remember(decision.destinationCountryIso) {
        CountryDialingHelper.resolveCountryName(decision.destinationCountryIso)
    }
    val formattedNumber = remember(decision.rawNumber) {
        PhoneNumberHelper.formatDisplayNumber(decision.rawNumber)
    }
    val installedApps = remember(decision.destinationCountryIso) {
        ExternalCallAppsHelper.getInstalledAppsForDestination(
            context = context,
            destinationCountryIso = decision.destinationCountryIso
        )
    }

    val destinationBadge = remember(countryName, decision.destinationCallingCode) {
        when {
            countryName.isNotBlank() && decision.destinationCallingCode.isNotBlank() ->
                "$countryName (+${decision.destinationCallingCode})"
            decision.destinationCallingCode.isNotBlank() ->
                "International (+${decision.destinationCallingCode})"
            else -> strings.internationalNumberFallback
        }
    }

    HyperBouncyModalDialog(
        onDismiss = onDismiss,
        title = strings.internationalCallTitle,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = formattedNumber,
                        color = colors.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = destinationBadge,
                        color = colors.accentBlue,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (installedApps.isNotEmpty()) {
                    Text(
                        text = strings.freeOverInternet,
                        color = colors.textSecondary,
                        fontSize = 12.5.sp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        installedApps.take(5).forEach { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(HyperGreen.copy(alpha = 0.12f))
                                    .clickable {
                                        view.playSystemTapSound()
                                        val ok = ExternalCallAppsHelper.launchAppForNumber(
                                            context = context,
                                            option = app,
                                            internationalDigits = decision.internationalDigits
                                        )
                                        if (!ok) {
                                            Toast.makeText(
                                                context,
                                                "Unable to open ${app.label}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        onDismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(HyperGreen.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = HyperGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = String.format(strings.callViaAppFmt, app.label),
                                        color = colors.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    app.regionTag?.let { tag ->
                                        val localizedTag = when (tag) {
                                            "Recommended in China" -> strings.regionChinaTag
                                            "Popular in Asia" -> strings.regionAsiaTag
                                            "Popular in Korea" -> strings.regionKoreaTag
                                            "China" -> strings.regionChinaSub
                                            else -> tag
                                        }
                                        Text(
                                            text = localizedTag,
                                            color = HyperGreen,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = if (decision.destinationCountryIso == "CN") {
                            strings.noFreeAppsChina
                        } else {
                            strings.noFreeAppsGlobal
                        },
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.card)
                        .clickable {
                            view.playSystemTapSound()
                            onCallViaSim()
                        }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.accentBlue.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.callViaSim,
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = strings.carrierRatesApply,
                            color = colors.textSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        },
        buttons = {
            TextButton(
                onClick = {
                    view.playSystemTapSound()
                    onDismiss()
                }
            ) {
                Text(strings.cancel, color = colors.textSecondary)
            }
        }
    )
}
