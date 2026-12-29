package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppScreen
import com.example.data.CampusSyncUiState
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

private data class GuideLegendDot(
    val color: Color,
    val label: String
)

private data class GuideSection(
    val id: String,
    val title: String,
    val subtitle: String,
    val targetScreen: AppScreen?,
    val ctaLabel: String?,
    val keywords: List<String>,
    val steps: List<String>,
    val legendDots: List<GuideLegendDot> = emptyList(),
    val importantNote: String? = null
)

private data class TroubleshootingItem(
    val id: String,
    val question: String,
    val answer: String,
    val keywords: List<String>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HelpGuideScreen(
    state: CampusSyncUiState,
    onNavigate: (AppScreen) -> Unit,
    onToggleSectionDone: (String) -> Unit,
    onReplayTour: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var expandedId by remember(state.activeGuideSectionId) {
        mutableStateOf(state.activeGuideSectionId ?: "digital_id")
    }

    val sections = remember {
        listOf(
            GuideSection(
                id = "digital_id",
                title = "1. Digital ID & Dual Mode",
                subtitle = "Identitas SIAKAD mahasiswa & perpindahan Personal vs Team Workspace",
                targetScreen = AppScreen.DASHBOARD,
                ctaLabel = "Buka Dashboard",
                keywords = listOf("nim", "id", "angkatan", "jurusan", "personal", "team", "workspace", "mode", "solo"),
                steps = listOf(
                    "Buka 'Dashboard' untuk melihat Digital ID berisi jurusan (kode 01–07) dan Angkatan (mis. '25).",
                    "Gunakan pemilih Workspace di bagian atas untuk beralih antara 'Personal' (studi mandiri) dan 'Team Workspace' (tugas kelompok).",
                    "Pada mode Personal, kamu dapat langsung menyimpan draf sebagai 'Final (Approved)'. Pada Team Workspace, versi Final membutuhkan persetujuan rekan tim."
                ),
                importantNote = "Jangan pernah membagikan NIM lengkap, email kampus, atau kata sandi di kolom catatan publik."
            ),
            GuideSection(
                id = "timetable",
                title = "2. Timetable Matcher & Sinkronisasi Jadwal",
                subtitle = "Cari slot kosong bersama menggunakan Tap-to-Mark, Preset Kode, atau file .ics",
                targetScreen = AppScreen.TIMETABLE,
                ctaLabel = "Buka Timetable Matcher",
                keywords = listOf("jadwal", "timetable", "ics", "kalender", "calendar", "preset", "json", "kosong", "overlap", "batal", "pengumuman", "freshness"),
                steps = listOf(
                    "Option A — Manual Tap-to-Mark: ketuk kotak jam pada grid mingguan untuk menandai 'Busy' atau 'Available'.",
                    "Option B — Class Schedule Preset: tempel kode/JSON jadwal kelas satu angkatan atau muat contoh bawaan.",
                    "Option C — Import .ics: impor file jadwal satu arah (.ics) dari kalender pribadimu tanpa memberikan akses akun Google.",
                    "Gunakan 'Update After Announcement' saat dosen membatalkan atau memindahkan kelas minggu ini saja."
                ),
                importantNote = "Periksa indikator kesegaran jadwal (7 hari). Tekan 'Confirm My Schedule Is Current' agar tim yakin jadwalmu masih berlaku."
            ),
            GuideSection(
                id = "rooms",
                title = "3. Smart Classroom Finder & Anti-Spam",
                subtitle = "Status jujur Union 201–205 & Main 211, jam mulai–selesai WIB, dan laporan ruang",
                targetScreen = AppScreen.CLASSROOM_FINDER,
                ctaLabel = "Buka Classroom Finder",
                keywords = listOf("ruang", "kelas", "room", "union", "main", "check in", "lock", "kunci", "reserved", "occupied", "empty", "report", "flag", "cooldown", "riwayat", "history", "wib"),
                steps = listOf(
                    "Baca label warna dengan teliti sebelum berjalan menuju lantai 2.",
                    "Untuk ruang Available, tekan 'Check In', pilih Solo atau Team, lalu isi jam Mulai & Selesai (WIB). Sesi otomatis lepas saat waktu berakhir.",
                    "Hanya pembuat Check In yang melihat tombol 'End Session Early' untuk melepas ruang lebih awal.",
                    "Jika ruang terkunci atau terpakai tetapi tampak kosong, gunakan 'Report Empty' atau 'Flag to Admin' (tersedia cooldown 5 menit per ruang untuk mencegah spam)."
                ),
                legendDots = listOf(
                    GuideLegendDot(StatusSuccess, "Hijau: Available · Verified by Admin"),
                    GuideLegendDot(TextSecondary, "Abu-abu: Available · No active report (cek saat tiba)"),
                    GuideLegendDot(StatusError, "Merah: Occupied · Student Check-In / Admin"),
                    GuideLegendDot(StatusWarning, "Kuning: Reserved · Official Class / Event"),
                    GuideLegendDot(Color(0xFF37474F), "Gelap: Maintenance / Closed")
                ),
                importantNote = "Kunci resmi kelas atau perawatan dikelola staf kampus. Laporan 'Flag to Admin' hanya mengirim pemberitahuan tanpa membuka kunci secara otomatis."
            ),
            GuideSection(
                id = "faq_analyzer",
                title = "4. FAQ Hub & Assignment Brief Analyzer",
                subtitle = "Cari aturan tugas dwibahasa, unggah PDF/DOCX/TXT, dan cek kesiapan sebelum kumpul",
                targetScreen = AppScreen.FAQ_HUB,
                ctaLabel = "Buka FAQ & Analyzer",
                keywords = listOf("faq", "qa", "tugas", "pdf", "docx", "txt", "rubric", "brief", "deadline", "lupa deadline", "halaman", "turnitin", "pre-check", "readiness", "skor", "score"),
                steps = listOf(
                    "Tab Verified FAQs mendukung pencarian dwibahasa (mis. 'tenggat' = 'deadline', 'batas lembar' = 'page limit').",
                    "Buka tab 'Analyzer' untuk mengunggah brief tugas (.pdf, .docx, .txt, .md) atau menempel instruksi dosen.",
                    "Tanyakan detail tugas langsung dari dokumen yang diunggah; sistem hanya menjawab dengan kutipan teks yang benar-benar ada di brief.",
                    "Jalankan 'Pre-Submission Checker' untuk mendapatkan Readiness Score (%) sebelum mengirim ke LMS atau dosen."
                ),
                importantNote = "Jika dokumen berupa PDF hasil pindai (gambar tanpa teks), tempelkan instruksi secara manual agar analisis tetap akurat."
            ),
            GuideSection(
                id = "tasks_versions",
                title = "5. Project Workspace, Tasks & Version Tracker",
                subtitle = "Pantau progres tugas, log revisi V1–V4, dan persetujuan rekan tim",
                targetScreen = AppScreen.VERSION_TRACKER,
                ctaLabel = "Buka Version Tracker",
                keywords = listOf("task", "tugas", "version", "versi", "v2", "v3", "approve", "approval", "review", "final", "revisi", "workspace", "dokumen"),
                steps = listOf(
                    "Catat setiap perubahan laporan atau kode di Version Tracker lengkap dengan ringkasan, platform, dan tautan.",
                    "Pada proyek kelompok (Team Workspace), draf berstatus 'Ready for Review' membutuhkan 2 persetujuan rekan sebelum menjadi 'Final (Approved)'.",
                    "Kamu juga bisa menekan 'End & Log V...' langsung dari ruang Check In untuk menutup sesi sekaligus mencatat hasil kerja."
                )
            ),
            GuideSection(
                id = "alerts",
                title = "6. Pemberitahuan & Notifikasi Pintar",
                subtitle = "Ikon lonceng, filter ruang favorit, 'Notify When Free', dan pengingat 10 menit",
                targetScreen = AppScreen.CLASSROOM_FINDER,
                ctaLabel = "Atur Alert Ruang",
                keywords = listOf("alert", "notif", "pemberitahuan", "bell", "lonceng", "watch", "notify when free", "mute", "muted", "10 menit", "reminder", "peringatan"),
                steps = listOf(
                    "Tekan ikon lonceng di bilah atas untuk membuka Notification Center berisi kategori Room Lock, Room Opened, Booking Report, Session Ending, dan Team/Version.",
                    "Pada kartu ruang yang sedang terpakai, tekan 'Notify When Free' agar menerima peringatan begitu ruang kosong kembali.",
                    "Pilih cakupan notifikasi: 'All JIU Rooms', 'Watched Rooms Only', atau 'Muted'.",
                    "Gunakan tombol 'Simulate 10m Warning' di Notification Center untuk menguji tampilan pengingat menjelang akhir sesi."
                )
            ),
            GuideSection(
                id = "whatsapp",
                title = "7. Share to WhatsApp Aman (Privacy-First)",
                subtitle = "Kirim ringkasan jadwal, ruang, atau revisi tanpa akses kontak & tanpa PII",
                targetScreen = AppScreen.CLASSROOM_FINDER,
                ctaLabel = "Coba di Classroom Finder",
                keywords = listOf("whatsapp", "wa", "share", "bagikan", "privasi", "privacy", "pii", "nim", "email", "aman"),
                steps = listOf(
                    "Tekan 'Share to WhatsApp' pada kartu ruang aktif, Timetable Matcher, Version Tracker, atau hasil Pre-Check.",
                    "Tinjau dan ubah draf pesan pada dialog pratinjau sebelum membuka WhatsApp.",
                    "Sistem secara otomatis menyamarkan NIM, email, tautan mentah, dan kata sandi sebelum pesan dikirim."
                ),
                importantNote = "Aplikasi tidak pernah membaca daftar kontak atau mengirim pesan di latar belakang."
            )
        )
    }

    val faqs = remember {
        listOf(
            TroubleshootingItem(
                id = "ts-1",
                question = "Kenapa perubahan saya belum muncul di HP teman secara instan?",
                answer = "Mode saat ini berjalan dengan Local Demo Sync (penyimpanan lokal di perangkat). Data tersimpan aman di perangkatmu, tetapi sinkronisasi lintas perangkat memerlukan koneksi cloud server aktif.",
                keywords = listOf("sync", "hp", "teman", "local", "offline", "perangkat", "beda")
            ),
            TroubleshootingItem(
                id = "ts-2",
                question = "Kenapa tombol 'Report Empty' tidak bisa ditekan (Cooldown: 04:xx)?",
                answer = "Setiap ruang memiliki jeda anti-spam selama 5 menit setelah laporan dikirim. Tunggu hingga hitung mundur selesai atau periksa bagian 'Recent History' pada kartu ruang tersebut.",
                keywords = listOf("cooldown", "spam", "report", "flag", "disabled", "mati", "tunggu")
            ),
            TroubleshootingItem(
                id = "ts-3",
                question = "Kenapa tombol 'Check In' terkunci pada Main 211 atau Union 204?",
                answer = "Ruang tersebut sedang terpakai oleh mahasiswa lain atau terkunci untuk jadwal resmi kampus. Gunakan saran 'Smart Conflict Suggestion' di kartu untuk berpindah ke ruang lantai 2 yang kosong.",
                keywords = listOf("lock", "terkunci", "check in", "double booking", "bentrok", "conflict")
            ),
            TroubleshootingItem(
                id = "ts-4",
                question = "Saya lupa mengimpor file .ics — apakah jadwal lama hilang?",
                answer = "Tidak. Impor .ics bersifat satu arah (snapshot) dan hanya memperbarui jadwal pada blok yang diimpor. Kamu selalu bisa menyesuaikan blok secara manual lewat Tap-to-Mark.",
                keywords = listOf("ics", "jadwal", "hilang", "calendar", "kalender", "import")
            ),
            TroubleshootingItem(
                id = "ts-5",
                question = "Bagaimana jika notifikasi HP tidak muncul di layar atas?",
                answer = "Periksa izin notifikasi perangkat di Profile & Settings. Jika izin OS dimatikan atau diblokir, CAMPUSYNC tetap menampilkan banner peringatan di dalam aplikasi dan mencatatnya di Notification Center.",
                keywords = listOf("notifikasi", "alert", "blocked", "diblokir", "hp", "izin", "banner")
            )
        )
    }

    val q = searchQuery.trim().lowercase()
    val filteredSections = remember(q, sections) {
        if (q.isEmpty()) sections
        else sections.filter { s ->
            s.title.lowercase().contains(q) ||
                s.subtitle.lowercase().contains(q) ||
                s.steps.any { it.lowercase().contains(q) } ||
                s.keywords.any { it.contains(q) }
        }
    }
    val filteredFaqs = remember(q, faqs) {
        if (q.isEmpty()) faqs
        else faqs.filter { f ->
            f.question.lowercase().contains(q) ||
                f.answer.lowercase().contains(q) ||
                f.keywords.any { it.contains(q) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Panduan Pengguna (Help Center)",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = NavyPrimary
                            )
                            Text(
                                text = "Bahasa Indonesia ramah mahasiswa dengan istilah tombol asli aplikasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        StatusBadge(
                            text = "${state.completedGuideSections.size}/${sections.size} Paham",
                            backgroundColor = StatusSuccessBg,
                            textColor = StatusSuccess
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = ElectricBlue) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        placeholder = { Text("Cari: 'lupa deadline', 'ics', 'lock', 'whatsapp', 'cooldown', 'pdf'") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guide_search_input")
                    )

                    OutlinedButton(
                        onClick = onReplayTour,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NavyPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("guide_replay_tour_button")
                    ) {
                        Icon(Icons.Outlined.PlayCircle, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Replay Quick Tour (3 Steps)", color = NavyPrimary)
                    }
                }
            }
        }

        if (filteredSections.isEmpty() && filteredFaqs.isEmpty()) {
            item {
                SectionCard {
                    Text(
                        text = "Tidak ada panduan yang cocok dengan \"$searchQuery\". Coba kata kunci: ruang, ics, whatsapp, cooldown, pdf.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        items(filteredSections, key = { it.id }) { section ->
            val isExpanded = expandedId == section.id || q.isNotEmpty()
            val isDone = section.id in state.completedGuideSections

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, if (isDone) StatusSuccess.copy(alpha = 0.45f) else BorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = { expandedId = if (expandedId == section.id) "" else section.id },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = section.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = NavyPrimary
                                )
                                Text(
                                    text = section.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = { onToggleSectionDone(section.id) },
                            modifier = Modifier.testTag("guide_done_${section.id}")
                        ) {
                            Icon(
                                if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = "Tandai Sudah Paham",
                                tint = if (isDone) StatusSuccess else TextMuted
                            )
                        }
                    }

                    if (isExpanded) {
                        HorizontalDivider(color = BorderLight.copy(alpha = 0.7f))
                        section.steps.forEachIndexed { idx, stepText ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                Text(
                                    text = "${idx + 1}.",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ElectricBlue
                                )
                                Text(stepText, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                        }

                        if (section.legendDots.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                section.legendDots.forEach { dot ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(dot.color)
                                        )
                                        Text(dot.label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }
                            }
                        }

                        section.importantNote?.let { note ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusWarningBg,
                                border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(Icons.Outlined.Info, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Catatan Penting: $note",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NavyPrimary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onToggleSectionDone(section.id) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (isDone) StatusSuccess else BorderLight),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.Done,
                                    contentDescription = null,
                                    tint = if (isDone) StatusSuccess else TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isDone) "Sudah Paham" else "Tandai Paham",
                                    color = if (isDone) StatusSuccess else TextSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            if (section.targetScreen != null && section.ctaLabel != null) {
                                Button(
                                    onClick = { onNavigate(section.targetScreen) },
                                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("guide_try_${section.id}")
                                ) {
                                    Text(
                                        text = section.ctaLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filteredFaqs.isNotEmpty()) {
            item {
                Text(
                    text = "Troubleshooting Q&A (${filteredFaqs.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = NavyPrimary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(filteredFaqs, key = { it.id }) { item ->
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = item.question,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = NavyPrimary
                        )
                        Text(
                            text = item.answer,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
