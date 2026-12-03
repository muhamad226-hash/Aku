package com.example.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.PrayerStatus
import com.example.model.PrayerTimeSlot
import com.example.model.SchoolConfig
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg
import com.example.ui.theme.StatusYellow
import com.example.ui.theme.StatusYellowBg
import com.example.util.ImageUtils

fun statusColors(status: PrayerStatus): Pair<Color, Color> = when (status) {
    PrayerStatus.BELUM -> StatusRed to StatusRedBg
    PrayerStatus.MENUNGGU -> StatusYellow to StatusYellowBg
    PrayerStatus.TERVERIFIKASI -> StatusBlue to StatusBlueBg
    PrayerStatus.DITOLAK -> StatusRed to StatusRedBg
    PrayerStatus.IZIN -> StatusYellow to StatusYellowBg
}

fun statusForTeacherTable(status: PrayerStatus): Pair<Color, String> = when (status) {
    PrayerStatus.TERVERIFIKASI -> StatusBlue to "Terverifikasi"
    PrayerStatus.MENUNGGU -> StatusYellow to "Menunggu"
    PrayerStatus.IZIN -> StatusGreen to "Izin"
    PrayerStatus.DITOLAK -> StatusRed to "Perbaikan"
    PrayerStatus.BELUM -> StatusRed to "Belum"
}

@Composable
fun StatusBadge(status: PrayerStatus, modifier: Modifier = Modifier) {
    val (fg, bg) = statusColors(status)
    val icon = when (status) {
        PrayerStatus.TERVERIFIKASI -> Icons.Filled.Verified
        PrayerStatus.MENUNGGU -> Icons.Filled.Schedule
        PrayerStatus.IZIN -> Icons.Filled.Info
        PrayerStatus.DITOLAK -> Icons.Filled.Warning
        PrayerStatus.BELUM -> Icons.Filled.Close
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun StatusDotCell(status: PrayerStatus, modifier: Modifier = Modifier) {
    val color = when (status) {
        PrayerStatus.TERVERIFIKASI -> StatusBlue
        PrayerStatus.MENUNGGU -> StatusYellow
        PrayerStatus.IZIN -> StatusGreen
        PrayerStatus.BELUM, PrayerStatus.DITOLAK -> StatusRed
    }
    val short = when (status) {
        PrayerStatus.TERVERIFIKASI -> "✓"
        PrayerStatus.MENUNGGU -> "…"
        PrayerStatus.IZIN -> "I"
        PrayerStatus.DITOLAK -> "!"
        PrayerStatus.BELUM -> "×"
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .border(1.5.dp, color, CircleShape)
            .semantics { contentDescription = status.label }
    ) {
        Text(
            text = short,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StatusLegendRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendDot(StatusGreen, "Sudah Mengisi / Izin")
        LegendDot(StatusYellow, "Menunggu Verifikasi")
        LegendDot(StatusBlue, "Sudah Diverifikasi")
        LegendDot(StatusRed, "Belum Mengisi")
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ProofPhotoThumbnail(
    photoBase64: String?,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(photoBase64) {
        ImageUtils.decodeBase64ToImageBitmap(photoBase64)
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
        )
    }
}

@Composable
fun FullScreenPhotoDialog(
    photoBase64: String?,
    title: String,
    subtitle: String,
    onDismiss: () -> Unit
) {
    val bitmap = remember(photoBase64) {
        ImageUtils.decodeBase64ToImageBitmap(photoBase64)
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color.Black.copy(alpha = 0.92f),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup pratinjau foto",
                            tint = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = "Foto tidak tersedia",
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PrayerProgressBarChart(
    items: List<Pair<String, Int>>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        val barColor = EmeraldPrimary
        val trackColor = EmeraldContainer.copy(alpha = 0.6f)
        val goldColor = GoldAccent
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            val count = items.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.48f).coerceAtMost(44.dp.toPx())
            items.forEachIndexed { index, (_, pct) ->
                val clamped = pct.coerceIn(0, 100) / 100f
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                val barHeight = (size.height * clamped).coerceAtLeast(if (pct > 0) 8f else 0f)
                if (barHeight > 0f) {
                    drawRoundRect(
                        color = if (pct == 100) goldColor else barColor,
                        topLeft = Offset(left, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            items.forEach { (label, pct) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SchoolProfileCard(config: SchoolConfig, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_mosque_banner),
                    contentDescription = "Ilustrasi Sekolah Islami SDN Plosogede 1",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(EmeraldPrimary.copy(alpha = 0.35f))
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Surface(shape = CircleShape, color = GoldContainer) {
                        Icon(
                            imageVector = Icons.Filled.School,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = config.schoolName,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "NPSN ${config.npsn} • Tahun Ajaran ${config.academicYear} (${config.semester})",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfileRow("Alamat Sekolah", config.address)
                ProfileRow("Kepala Sekolah", config.principalName)
                ProfileRow("Wali Kelas 6", config.teacherName)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Jadwal Waktu Salat Acuan",
                    style = MaterialTheme.typography.titleSmall,
                    color = EmeraldPrimary
                )
                PrayerTimeSlot.entries.forEach { slot ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(slot.label, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            config.scheduleFor(slot),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = EmeraldPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun UserGuideCard(isTeacher: Boolean, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Mosque, contentDescription = null, tint = EmeraldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isTeacher) "Panduan Penggunaan Guru / Admin" else "Panduan Penggunaan Siswa Kelas 6",
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldPrimary
                )
            }
            val steps = if (isTeacher) {
                listOf(
                    "1. Kelola Data Siswa: Tambahkan nama siswa kelas 6 satu per satu atau impor massal dari file Excel (.xlsx / .csv) di tab Data Siswa.",
                    "2. Pantau Harian: Lihat statistik kelas dan status 5 waktu salat tiap siswa secara real-time di tab Pemantauan.",
                    "3. Verifikasi & Catatan: Klik nama siswa untuk melihat foto bukti ukuran penuh, memberi status verifikasi, dan menulis catatan pendampingan.",
                    "4. Rekap & Ekspor: Buka tab Rekap untuk memfilter laporan Harian, Mingguan, Bulanan, atau Semester lalu ekspor ke Excel (.xlsx), PDF, atau cetak langsung."
                )
            } else {
                listOf(
                    "1. Masuk dengan Nama Lengkap: Pilih masuk menggunakan Google lalu ketik nama lengkapmu sesuai daftar kelas 6 dari guru.",
                    "2. Isi Absensi 5 Waktu: Pilih kartu Subuh, Zuhur, Asar, Magrib, atau Isya untuk mengirim foto bukti salat dari kamera atau galeri.",
                    "3. Keterangan Izin: Jika sedang berhalangan/sakit, tekan tombol 'Izin' dan pilih alasan agar dapat ditinjau oleh guru.",
                    "4. Catatan Edukasi: Foto bukti membantu guru mendampingi kedisiplinan ibadahmu di rumah — selalu salat dengan niat ikhlas karena Allah SWT."
                )
            }
            steps.forEach { step ->
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = GoldAccent,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = step, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Surface(
                color = EmeraldContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Catatan Pendidikan: Sistem ini digunakan sebagai sarana pembiasaan dan pendampingan karakter Islami siswa SDN Plosogede 1, bukan penilaian mutlak atas sah atau tidaknya ibadah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnEmeraldContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
fun LoadingScreen(message: String = "Memuat data...") {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = EmeraldPrimary)
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun EmptyStateBanner(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_prayer_empty),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .height(130.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
