package com.omnislate.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.BuildConfig

private data class ThirdPartyLicenseEntry(
    val name: String,
    val copyright: String,
    val licenseName: String,
    val projectUrl: String,
    val licenseBody: String
)

private val APACHE_2_NOTICE = """
Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
""".trimIndent()

private val WEBRTC_BSD_3_NOTICE = """
Stream WebRTC Android wrapper: Apache License 2.0 (Stream.io Inc.)
Underlying WebRTC native library: BSD 3-Clause License (The WebRTC project authors).

Redistribution and use in source and binary forms, with or without modification,
are permitted provided that the following conditions are met:
1. Redistributions of source code must retain the above copyright notice,
   this list of conditions and the following disclaimer.
2. Redistributions in binary form must reproduce the above copyright notice,
   this list of conditions and the following disclaimer in the documentation
   and/or other materials provided with the distribution.
3. Neither the name of Google nor the names of its contributors may be used
   to endorse or promote products derived from this software without specific
   prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
ARE DISCLAIMED.
""".trimIndent()

private val GOOGLE_PLAY_SERVICES_NOTICE = """
Google Mobile Ads SDK and Google User Messaging Platform (UMP) SDK are
provided by Google LLC and governed by the Android Software Development Kit
License Agreement and Google APIs Terms of Service:

    https://developer.android.com/studio/terms
    https://developers.google.com/terms
""".trimIndent()

private fun buildThirdPartyLicenseEntries(): List<ThirdPartyLicenseEntry> = buildList {
    add(
        ThirdPartyLicenseEntry(
            name = "AndroidX & Jetpack Compose (UI, Material 3, Activity, Lifecycle, Core KTX)",
            copyright = "Copyright (c) The Android Open Source Project",
            licenseName = "Apache-2.0",
            projectUrl = "https://developer.android.com/jetpack",
            licenseBody = APACHE_2_NOTICE
        )
    )
    add(
        ThirdPartyLicenseEntry(
            name = "AndroidX Room",
            copyright = "Copyright (c) The Android Open Source Project",
            licenseName = "Apache-2.0",
            projectUrl = "https://developer.android.com/training/data-storage/room",
            licenseBody = APACHE_2_NOTICE
        )
    )
    add(
        ThirdPartyLicenseEntry(
            name = "Kotlin Standard Library & Kotlinx Serialization",
            copyright = "Copyright (c) JetBrains s.r.o. and Kotlin contributors",
            licenseName = "Apache-2.0",
            projectUrl = "https://github.com/Kotlin/kotlinx.serialization",
            licenseBody = APACHE_2_NOTICE
        )
    )
    add(
        ThirdPartyLicenseEntry(
            name = "Ktor Client",
            copyright = "Copyright (c) JetBrains s.r.o.",
            licenseName = "Apache-2.0",
            projectUrl = "https://ktor.io",
            licenseBody = APACHE_2_NOTICE
        )
    )
    add(
        ThirdPartyLicenseEntry(
            name = "OkHttp",
            copyright = "Copyright (c) Square, Inc.",
            licenseName = "Apache-2.0",
            projectUrl = "https://square.github.io/okhttp/",
            licenseBody = APACHE_2_NOTICE
        )
    )
    add(
        ThirdPartyLicenseEntry(
            name = "Coil 3 (Compose & OkHttp Network Fetcher)",
            copyright = "Copyright (c) Coil Contributors",
            licenseName = "Apache-2.0",
            projectUrl = "https://coil-kt.github.io/coil/",
            licenseBody = APACHE_2_NOTICE
        )
    )
    add(
        ThirdPartyLicenseEntry(
            name = "Stream WebRTC Android & WebRTC",
            copyright = "Copyright (c) Stream.io Inc. & The WebRTC project authors",
            licenseName = "Apache-2.0 / BSD-3-Clause",
            projectUrl = "https://github.com/GetStream/webrtc-android",
            licenseBody = WEBRTC_BSD_3_NOTICE
        )
    )
    if (BuildConfig.ADS_ENABLED) {
        add(
            ThirdPartyLicenseEntry(
                name = "Google Mobile Ads SDK & User Messaging Platform (UMP)",
                copyright = "Copyright (c) Google LLC",
                licenseName = "Android SDK / Google APIs Terms",
                projectUrl = "https://developers.google.com/admob/android/quick-start",
                licenseBody = GOOGLE_PLAY_SERVICES_NOTICE
            )
        )
    }
}

@Composable
fun OpenSourceLicensesDialog(
    onDismiss: () -> Unit
) {
    val entries = remember { buildThirdPartyLicenseEntries() }
    var expandedKey by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Open-Source Licenses",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Tap any library below to view its license notice",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = ArenaIcons.Close,
                            contentDescription = "Close licenses"
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "omnislate_notice") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "OmniSlate — Copyright (c) 2026 Pete-19 (All Rights Reserved)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Card data and imagery provided via Scryfall (scryfall.com). OmniSlate is an independent, unofficial fan project and is not affiliated with or endorsed by Wizards of the Coast.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(entries, key = { it.name }) { entry ->
                        val isExpanded = expandedKey == entry.name
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                if (isExpanded) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedKey = if (isExpanded) null else entry.name
                                }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entry.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (isExpanded) ArenaIcons.ChevronUp else ArenaIcons.ChevronDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${entry.licenseName} • ${entry.copyright}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = entry.projectUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AnimatedVisibility(visible = isExpanded) {
                                    Column {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = entry.licenseBody,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                lineHeight = 15.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
