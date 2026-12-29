package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.*

private data class OnboardingStep(
    val number: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val bullets: List<String>
)

@Composable
fun OnboardingTourDialog(
    onFinish: () -> Unit,
    onOpenFullGuide: () -> Unit
) {
    val steps = remember {
        listOf(
            OnboardingStep(
                number = "1/3",
                title = "Digital ID & Mode Belajar",
                subtitle = "Kenali identitas kampus & pindah mode Personal vs Tim kapan saja.",
                icon = Icons.Outlined.Badge,
                accent = NavyPrimary,
                bullets = listOf(
                    "Digital ID menampilkan jurusan (01–07) & Angkatan (contoh: '25) dari NIM kamu.",
                    "Gunakan 'Personal' untuk catatan/tugas mandiri dan 'Team Workspace' untuk proyek kelompok.",
                    "Semua perubahan tersimpan otomatis di perangkat ini (local demo sync)."
                )
            ),
            OnboardingStep(
                number = "2/3",
                title = "Ruang Kelas, Jadwal & Anti-Spam",
                subtitle = "Cek status Union 201–205 & Main 211 secara jujur sebelum berangkat.",
                icon = Icons.Outlined.MeetingRoom,
                accent = ElectricBlue,
                bullets = listOf(
                    "Hijau terverifikasi = dikonfirmasi staf kampus; abu-abu = belum ada laporan aktif (cek saat tiba).",
                    "Kunci resmi kelas/perawatan dikelola staf kampus. Saat Check In, isi jam mulai & selesai (WIB).",
                    "Gunakan 'Report Empty' atau 'Flag to Admin' jika ruang tampak kosong (cooldown 5 menit per ruang)."
                )
            ),
            OnboardingStep(
                number = "3/3",
                title = "Pemberitahuan & WhatsApp Aman",
                subtitle = "Pantau ruang favorit dan koordinasi cepat tanpa membocorkan data pribadi.",
                icon = Icons.Outlined.NotificationsActive,
                accent = StatusSuccess,
                bullets = listOf(
                    "Tekan 'Notify When Free' pada ruang penuh agar langsung diberi tahu saat kosong kembali.",
                    "Pengingat otomatis muncul ~10 menit sebelum sesi berakhir. Atur filter di ikon lonceng.",
                    "Tombol 'Share to WhatsApp' selalu menampilkan pratinjau tanpa NIM, email, atau kata sandi."
                )
            )
        )
    }

    var currentIndex by remember { mutableStateOf(0) }
    val step = steps[currentIndex]

    AlertDialog(
        onDismissRequest = onFinish,
        containerColor = CardWhite,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(step.accent.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(step.icon, contentDescription = null, tint = step.accent, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        StatusBadge(
                            text = "Quick Tour · ${step.number}",
                            backgroundColor = ElectricBlueSoft,
                            textColor = ElectricBlue
                        )
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = NavyPrimary
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = step.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextSecondary
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    step.bullets.forEach { bullet ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(step.accent)
                            )
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }

                // Step progress dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.indices.forEach { idx ->
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(6.dp)
                                .width(if (idx == currentIndex) 22.dp else 6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (idx == currentIndex) NavyPrimary else BorderLight)
                        )
                    }
                }

                if (currentIndex == steps.lastIndex) {
                    OutlinedButton(
                        onClick = onOpenFullGuide,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ElectricBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_open_full_guide")
                    ) {
                        Icon(Icons.Outlined.MenuBook, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Full Feature Guide", color = ElectricBlue)
                    }
                }
            }
        },
        confirmButton = {
            if (currentIndex < steps.lastIndex) {
                Button(
                    onClick = { currentIndex++ },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("onboarding_next_button")
                ) {
                    Text("Next")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            } else {
                Button(
                    onClick = onFinish,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("onboarding_finish_button")
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Finish")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (currentIndex > 0) {
                    TextButton(
                        onClick = { currentIndex-- },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Back")
                    }
                } else {
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_skip_button")
                    ) {
                        Text("Skip for Now", color = TextSecondary)
                    }
                }
            }
        }
    )
}
