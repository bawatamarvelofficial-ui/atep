package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppScreen
import com.example.ui.components.CampusSyncLogo
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatarCircle
import com.example.ui.theme.*

@Composable
fun LandingScreen(
    onExplore: () -> Unit,
    onSignIn: () -> Unit,
    onNavigateFeature: (AppScreen) -> Unit
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
            .verticalScroll(scrollState)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Dark Navy Hero Section
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(NavyPrimary)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_campus_hero_1797944421409),
                contentDescription = "Campusync connected ecosystem banner",
                contentScale = ContentScale.Crop,
                alpha = 0.34f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                NavyDeep.copy(alpha = 0.88f),
                                NavyPrimary.copy(alpha = 0.72f),
                                NavyDeep.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Header bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CampusSyncLogo(darkBackground = true, iconSize = 34.dp, showTagline = true)
                    TextButton(
                        onClick = onSignIn,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("landing_topbar_signin")
                    ) {
                        Text(
                            text = "Sign In",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = CyanAccent.copy(alpha = 0.16f),
                    modifier = Modifier.border(
                        1.dp,
                        CyanAccent.copy(alpha = 0.4f),
                        RoundedCornerShape(50)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(CyanAccent)
                        )
                        Text(
                            text = "Jakarta International University (JIU)",
                            color = CyanAccent,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "One Campus.\nOne Connected Experience.",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Stop juggling scattered chats, conflicting timetables, and conflicting document drafts. CAMPUSYNC brings verified course answers, schedule matching, study rooms, and version logs into one crisp workspace.",
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
                    color = Color.White.copy(alpha = 0.80f)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onExplore,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("explore_campusync_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "Explore CAMPUSYNC",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = onSignIn,
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("hero_signin_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyanAccent.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text("Sign In", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Quick trust strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HeroMetricChip("6", "Verified FAQs")
                    HeroMetricChip("100%", "Free Slot Match")
                    HeroMetricChip("V1–V3+", "Draft Logs")
                }

                Spacer(modifier = Modifier.height(18.dp))
            }
        }

        // Core Features Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "CORE CAPABILITIES",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ElectricBlue
                )
                Text(
                    text = "Everything your team needs to deliver",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NavyPrimary
                )
            }

            FeatureHighlightCard(
                badge = "01 · Verified Q&A",
                title = "Smart Course Q&A & FAQ Hub",
                description = "Search official assignment guidelines with strict anti-hallucination protection and source badges.",
                cta = "Find Your Answers",
                icon = Icons.Outlined.QuestionAnswer,
                accentColor = ElectricBlue,
                accentBg = ElectricBlueSoft,
                testTag = "feature_cta_faq",
                onClick = { onNavigateFeature(AppScreen.FAQ_HUB) }
            )

            FeatureHighlightCard(
                badge = "02 · Overlap Engine",
                title = "Timetable Matcher & Schedule Optimizer",
                description = "Toggle Laura, Nata, and Marvel to instantly pinpoint 100% free meeting windows across the week.",
                cta = "Sync Your Schedule",
                icon = Icons.Outlined.CalendarMonth,
                accentColor = CyanDeepText,
                accentBg = CyanSoft,
                testTag = "feature_cta_timetable",
                onClick = { onNavigateFeature(AppScreen.TIMETABLE) }
            )

            FeatureHighlightCard(
                badge = "03 · Study Spaces",
                title = "Smart Classroom Finder",
                description = "Filter rooms by building, capacity, and facilities with simulated live availability and instant booking.",
                cta = "Find Your Space",
                icon = Icons.Outlined.MeetingRoom,
                accentColor = StatusSuccess,
                accentBg = StatusSuccessBg,
                testTag = "feature_cta_rooms",
                onClick = { onNavigateFeature(AppScreen.CLASSROOM_FINDER) }
            )

            FeatureHighlightCard(
                badge = "04 · Version Logs",
                title = "Smart Version Log & Draft Tracker",
                description = "Log manual Google Docs, Drive, and GitHub links with chronological milestones from V1 Draft to Final.",
                cta = "Track Every Progress",
                icon = Icons.Outlined.History,
                accentColor = NavyPrimary,
                accentBg = SurfaceMuted,
                testTag = "feature_cta_versions",
                onClick = { onNavigateFeature(AppScreen.VERSION_TRACKER) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // How It Works Journey: Laura, Nata, Marvel
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "HOW IT WORKS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ElectricBlue
                )
                Text(
                    text = "Laura, Nata & Marvel's journey",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NavyPrimary
                )
                Text(
                    text = "Information System Group Assignment · Seamless from kickoff to final PDF.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            JourneyStepCard(
                stepNumber = "Step 1",
                memberName = "Laura",
                role = "Outline & Requirements",
                detail = "Checks the FAQ Hub to verify the 15-page PDF + GitHub link rule, then logs Version V1 outline.",
                badgeText = "V1 · Draft"
            )
            JourneyStepCard(
                stepNumber = "Step 2",
                memberName = "Nata",
                role = "Sync & Data Visuals",
                detail = "Uses Timetable Matcher to spot Wednesday 14:00–16:00 WIB (100% free), reserves Union Building – Room 204, and uploads V2 graphs.",
                badgeText = "V2 · Ready for Review"
            )
            JourneyStepCard(
                stepNumber = "Step 3",
                memberName = "Marvel",
                role = "QA & Final Submission",
                detail = "Verifies all rubric metrics during the team sync and promotes Version V3 to Final status on the dashboard.",
                badgeText = "V3 · Final"
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Bottom footer CTA banner
            SectionCard(
                containerColor = NavyPrimary,
                borderColor = NavySurface,
                contentPadding = PaddingValues(20.dp)
            ) {
                Text(
                    text = "Ready to sync your semester?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Jump straight into the interactive dashboard pre-loaded with Laura's active group project.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onExplore,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("footer_explore_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanAccent,
                        contentColor = NavyPrimary
                    )
                ) {
                    Text(
                        text = "Explore CAMPUSYNC",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HeroMetricChip(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = CyanAccent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun FeatureHighlightCard(
    badge: String,
    title: String,
    description: String,
    cta: String,
    icon: ImageVector,
    accentColor: Color,
    accentBg: Color,
    testTag: String,
    onClick: () -> Unit
) {
    SectionCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            StatusBadge(text = badge, backgroundColor = accentBg, textColor = accentColor)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = NavyPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = cta,
                style = MaterialTheme.typography.labelLarge,
                color = ElectricBlue
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = ElectricBlue,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun JourneyStepCard(
    stepNumber: String,
    memberName: String,
    role: String,
    detail: String,
    badgeText: String
) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UserAvatarCircle(name = memberName, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$stepNumber · $memberName",
                    style = MaterialTheme.typography.titleMedium,
                    color = NavyPrimary
                )
                Text(
                    text = role,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            StatusBadge(
                text = badgeText,
                backgroundColor = ElectricBlueSoft,
                textColor = ElectricBlue
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}
