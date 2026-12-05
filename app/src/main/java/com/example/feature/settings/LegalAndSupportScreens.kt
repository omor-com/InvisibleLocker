package com.example.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.AppLanguage
import com.example.ui.components.AppBrandLogo
import com.example.ui.components.ChipTone
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalMonochromePalette

object ExternalLinks {
    const val SOURCE_CODE_URL = "https://github.com/omor-com/InvisibleLocker"
    const val DONATE_URL = "https://www.supportkori.com/muhammedomor"
    const val DEVELOPER_NAME = "Muhammed Omor"
    const val DEVELOPER_EMAIL = "muhammedomor.dev@gmail.com"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(
    language: AppLanguage,
    onBack: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    val isBn = language == AppLanguage.BENGALI

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(strings.privacyTitle) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("privacy_policy_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.primaryText,
                    navigationIconContentColor = palette.primaryText,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(palette.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    MonochromeCard(elevated = true, accentColor = palette.secondaryAccent) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.PrivacyTip, contentDescription = null, tint = palette.secondaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) "ইনভিজিবল লকার V3 — প্রাইভেসি পলিসি" else "Invisible Locker V3 — Privacy Policy",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "সর্বশেষ আপডেট: ভার্সন ৩.০ • ১০০% অফলাইন এবং ওপেন-সোর্স"
                            } else {
                                "Effective: Version 3.0 • 100% Offline & Open-Source"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.secondaryAccent,
                        )
                    }
                }

                item {
                    LegalSectionCard(
                        title = if (isBn) "১. কোনো ব্যক্তিগত তথ্য সংগ্রহ করা হয় না" else "1. Zero Personal Data Collection",
                        body = if (isBn) {
                            "Invisible Locker সম্পূর্ণভাবে আপনার ডিভাইসের ভেতরেই কাজ করে। কোনো অ্যাকাউন্ট লগইন নেই, কোনো বিজ্ঞাপন নেই, কোনো অ্যানালিটিক্স বা ট্র্যাকিং SDK নেই এবং কোনো সার্ভারে আপনার অ্যাপ ব্যবহারের তথ্য পাঠানো হয় না।"
                        } else {
                            "Invisible Locker runs entirely offline on your device. There are no user accounts, no advertisements, no third-party analytics or crash trackers, and zero data transmitted to external servers."
                        },
                    )
                }

                item {
                    LegalSectionCard(
                        title = if (isBn) "২. অ্যাক্সেসিবিলিটি সার্ভিস ব্যবহারের সীমাবদ্ধতা" else "2. AccessibilityService Disclosure",
                        body = if (isBn) {
                            "সক্রিয় ফোকাস সেশনের সময় শুধুমাত্র কোন অ্যাপটি সামনে খোলা হয়েছে (Window State Changed) তা শনাক্ত করতে অ্যাক্সেসিবিলিটি সার্ভিস ব্যবহৃত হয়। `canRetrieveWindowContent = false` নির্ধারিত থাকায় অ্যাপটি কখনোই আপনার টাইপ করা লেখা, পাসওয়ার্ড, মেসেজ বা স্ক্রিনের বিষয়বস্তু পড়তে বা সংরক্ষণ করতে পারে না।"
                        } else {
                            "AccessibilityService is used strictly to observe foreground app package changes (`TYPE_WINDOW_STATE_CHANGED`) during active focus sessions. With `canRetrieveWindowContent = false`, Invisible Locker never reads, captures, or stores typed text, passwords, messages, or screen pixels."
                        },
                    )
                }

                item {
                    LegalSectionCard(
                        title = if (isBn) "৩. ডিভাইস অ্যাডমিন ও কিপ-অ্যালাইভ সার্ভিস" else "3. Device Admin & Keep-Alive Service",
                        body = if (isBn) {
                            "• Device Admin শুধুমাত্র টাইমার চলাকালীন বা প্রোফাইল সুরক্ষায় ভুলবশত আনইনস্টল হওয়া আটকাতে ব্যবহৃত হয়; এটি কখনোই ফোন রিসেট বা ডেটা মুছে ফেলার জন্য ব্যবহৃত হয় না।\n• Foreground Keep-Alive সার্ভিস শুধুমাত্র চলমান টাইমারের কাউন্টডাউন সক্রিয় রাখতে এবং অ্যাক্সেসিবিলিটি গার্ডকে ব্যাকগ্রাউন্ডে স্থিতিশীল রাখতে কাজ করে।"
                        } else {
                            "• Device Admin is used solely to prevent casual or accidental uninstallation; Invisible Locker never reads personal data or wipes devices.\n• The Keep-Alive foreground service only displays your active timer countdown and maintains background stability until the scheduled deadline completes."
                        },
                    )
                }

                item {
                    LegalSectionCard(
                        title = if (isBn) "৪. লোকাল স্টোরেজ ও যোগাযোগ" else "4. Local Storage & Contact",
                        body = if (isBn) {
                            "আপনার তৈরি ফোকাস প্রোফাইল, অনুমোদিত অ্যাপ তালিকা, টাইমার ডেডলাইন এবং ইতিহাস কেবল অ্যান্ড্রয়েডের এনক্রিপ্টেড/লোকাল Room ও DataStore-এ সংরক্ষিত থাকে। প্রশ্ন থাকলে যোগাযোগ করুন: ${ExternalLinks.DEVELOPER_EMAIL}"
                        } else {
                            "Focus profiles, Allowlist app selections, timer deadlines, and session history remain strictly in local on-device Room and DataStore storage. Privacy inquiries: ${ExternalLinks.DEVELOPER_EMAIL}"
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsAndConditionsScreen(
    language: AppLanguage,
    onBack: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    val isBn = language == AppLanguage.BENGALI

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(strings.termsTitle) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("terms_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.primaryText,
                    navigationIconContentColor = palette.primaryText,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(palette.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    MonochromeCard(elevated = true, accentColor = palette.warningAccent) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = palette.warningAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) "ব্যবহারের শর্তাবলী (V3.0)" else "Terms & Conditions (V3.0)",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "Invisible Locker V3 কঠোর ডিজিটাল ওয়েলবিয়িং নিয়ম অনুসরণ করে। ব্যবহারের পূর্বে নিচের শর্তাবলী জেনে নিন।"
                            } else {
                                "Invisible Locker V3 enforces strict digital-wellbeing rules. By starting a session, you agree to the terms below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                    }
                }

                item {
                    LegalSectionCard(
                        title = if (isBn) "১. অ্যালাউলিস্ট ফোকাস নিয়ম" else "1. Allowlist Focus Behavior",
                        body = if (isBn) {
                            "সেশন চালু থাকাকালীন শুধুমাত্র আপনার প্রোফাইলে নির্বাচিত অনুমোদিত অ্যাপগুলো ব্যবহার করা যাবে। বাকি সকল নন-এসেনশিয়াল অ্যাপ, অ্যান্ড্রয়েড সেটিংস ও অ্যাপ আনইনস্টলার টাইমার শেষ না হওয়া পর্যন্ত ব্লক থাকবে।"
                        } else {
                            "While an active focus session is running, ONLY the apps selected in your profile remain accessible. All other non-essential apps, Android Settings, and Package Installer screens are blocked until the deadline."
                        },
                    )
                }

                item {
                    LegalSectionCard(
                        title = if (isBn) "২. কঠোর টাইমার ও সেটিংস লক" else "2. Non-Cancellable Timers & Mandatory Settings Lock",
                        body = if (isBn) {
                            "• টাইমার একবার শুরু হলে সময় শেষ হওয়ার আগে কোনোভাবেই তা বন্ধ বা বাতিল করা যাবে না।\n• সেশন চলাকালীন সেটিংস লক সর্বদা চালু থাকবে এবং ডিভাইস অ্যাডমিন সক্রিয় না থাকলে সেশন শুরু করা যাবে না।"
                        } else {
                            "• Once started, a timer cannot be paused, cancelled, or shortened before its persisted deadline expires.\n• Android Settings and Uninstaller protection remain locked during every active timer; users are responsible for choosing appropriate durations before confirming."
                        },
                    )
                }

                item {
                    LegalSectionCard(
                        title = if (isBn) "৩. সর্বদা উন্মুক্ত জরুরি সুবিধা" else "3. Always-Accessible Essentials",
                        body = if (isBn) {
                            "ডিফল্ট ফোন কলার/ডায়ালার, জরুরি কল (Emergency), ওয়াই-ফাই, ব্লুটুথ, মোবাইল ডাটা এবং সক্রিয় কীবোর্ড সর্বদা খোলা থাকে যাতে যোগাযোগ বা নেটওয়ার্ক বিচ্ছিন্ন না হয়।"
                        } else {
                            "Default Phone/Dialer calls, Emergency calling, Wi-Fi, Bluetooth, Mobile Data connectivity panels, and active keyboards are permanently exempted by default."
                        },
                    )
                }

                item {
                    LegalSectionCard(
                        title = if (isBn) "৪. অ্যান্ড্রয়েড সিস্টেমের সীমাবদ্ধতা ও দায়মুক্তি" else "4. OS Behavior & Limitation of Liability",
                        body = if (isBn) {
                            "অ্যান্ড্রয়েডের প্রতিটি ডিভাইস নির্মাতার নিজস্ব ব্যাটারি নীতি থাকতে পারে। তাই সেশন শুরুর আগে ব্যাটারি আনরেস্ট্রিক্টেড অনুমতি নেওয়া হয়। অ্যাপটি কোনো ওয়ারেন্টি ছাড়াই 'যেমন আছে' ভিত্তিতে প্রদান করা হয়েছে।"
                        } else {
                            "Invisible Locker uses only legitimate Android APIs without root or Device Owner. Because OEM battery managers vary, Unrestricted Battery permission is verified before session start. Provided AS-IS without warranty under open-source terms."
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeveloperAndSupportScreen(
    language: AppLanguage,
    onBack: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isBn = language == AppLanguage.BENGALI

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(strings.developerSupportTitle) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("developer_support_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.primaryText,
                    navigationIconContentColor = palette.primaryText,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(palette.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    MonochromeCard(elevated = true, accentColor = palette.primaryAccent) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppBrandLogo(size = 56.dp)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Invisible Locker V3.0",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.primaryText,
                                )
                                Text(
                                    text = if (isBn) "ডেভেলপার: ${ExternalLinks.DEVELOPER_NAME}" else "Built by ${ExternalLinks.DEVELOPER_NAME}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primaryAccent,
                                )
                            }
                            StatusChip(
                                label = "Open Source",
                                icon = Icons.Outlined.VerifiedUser,
                                inverted = true,
                                tone = ChipTone.SUCCESS,
                            )
                        }
                    }
                }

                // Developer Contact Card
                item {
                    MonochromeCard(accentColor = palette.secondaryAccent) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Person, contentDescription = null, tint = palette.secondaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) "ডেভেলপার পরিচিতি" else "Developer Details",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Name: ${ExternalLinks.DEVELOPER_NAME}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.primaryText,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Email: ${ExternalLinks.DEVELOPER_EMAIL}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        MonochromeOutlinedButton(
                            text = if (isBn) "ইমেইল পাঠান" else "Email Developer",
                            icon = Icons.Outlined.Email,
                            onClick = {
                                val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:${ExternalLinks.DEVELOPER_EMAIL}")
                                    putExtra(Intent.EXTRA_SUBJECT, "Invisible Locker V3 Feedback")
                                }
                                runCatching { context.startActivity(mailIntent) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("developer_email_button"),
                        )
                    }
                }

                // Donate / SupportKori Card
                item {
                    MonochromeCard(elevated = true, accentColor = palette.supportAccent) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Favorite, contentDescription = null, tint = palette.supportAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) "ডেভেলপমেন্টে সহায়তা (Donate)" else "Support Development",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isBn) {
                                "Invisible Locker সম্পূর্ণ বিজ্ঞাপনমুক্ত ও বিনামূল্যে ব্যবহারযোগ্য। অ্যাপটি আপনার মনোযোগ বাড়াতে সাহায্য করলে SupportKori-তে ডোনেট করে ডেভেলপারকে উৎসাহিত করতে পারেন।"
                            } else {
                                "Invisible Locker is 100% free, offline, and ad-free. If it helps your daily focus, you can voluntarily support ongoing updates via SupportKori."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        MonochromePrimaryButton(
                            text = if (isBn) "ডোনেট করুন (SupportKori)" else "Donate on SupportKori",
                            icon = Icons.Outlined.Favorite,
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ExternalLinks.DONATE_URL)))
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("developer_donate_button"),
                        )
                    }
                }

                // Source Code Card
                item {
                    MonochromeCard(accentColor = palette.primaryAccent) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Code, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) "সোর্স কোড (GitHub)" else "Open-Source Repository",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = ExternalLinks.SOURCE_CODE_URL,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.primaryAccent,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        MonochromeOutlinedButton(
                            text = if (isBn) "GitHub রিপোজিটরি দেখুন" else "View Source on GitHub",
                            icon = Icons.Outlined.Code,
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ExternalLinks.SOURCE_CODE_URL)))
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("developer_source_code_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalSectionCard(
    title: String,
    body: String,
) {
    val palette = LocalMonochromePalette.current
    MonochromeCard {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.primaryText,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText,
        )
    }
}
