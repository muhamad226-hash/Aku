package com.example.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AdminUser
import com.example.model.SchoolConfig
import com.example.model.TeacherInvite
import com.example.model.UserAccount
import com.example.ui.common.SchoolProfileCard
import com.example.ui.common.UserGuideCard
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.StatusRed

@Composable
fun TeacherSettingsTab(
    account: UserAccount,
    schoolConfig: SchoolConfig,
    adminUsers: List<AdminUser>,
    teacherInvites: List<TeacherInvite>,
    isBusy: Boolean,
    onSaveSchoolConfig: (SchoolConfig) -> Unit,
    onInviteTeacher: (String) -> Unit,
    onRemoveInvite: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var inviteEmail by remember { mutableStateOf("") }

    var schoolName by remember(schoolConfig) { mutableStateOf(schoolConfig.schoolName) }
    var npsn by remember(schoolConfig) { mutableStateOf(schoolConfig.npsn) }
    var address by remember(schoolConfig) { mutableStateOf(schoolConfig.address) }
    var principalName by remember(schoolConfig) { mutableStateOf(schoolConfig.principalName) }
    var teacherName by remember(schoolConfig) { mutableStateOf(schoolConfig.teacherName) }
    var academicYear by remember(schoolConfig) { mutableStateOf(schoolConfig.academicYear) }
    var semester by remember(schoolConfig) { mutableStateOf(schoolConfig.semester) }
    var subuhTime by remember(schoolConfig) { mutableStateOf(schoolConfig.subuhTime) }
    var zuhurTime by remember(schoolConfig) { mutableStateOf(schoolConfig.zuhurTime) }
    var asarTime by remember(schoolConfig) { mutableStateOf(schoolConfig.asarTime) }
    var magribTime by remember(schoolConfig) { mutableStateOf(schoolConfig.magribTime) }
    var isyaTime by remember(schoolConfig) { mutableStateOf(schoolConfig.isyaTime) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 42.dp, start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Pengaturan & Profil Sekolah",
                style = MaterialTheme.typography.headlineMedium,
                color = EmeraldPrimary
            )
        }

        // Admin Account Info & Teacher Invites
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pengaturan Akun Administrator",
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldPrimary
                        )
                    }
                    Surface(
                        color = EmeraldContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(account.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(account.email, style = MaterialTheme.typography.bodySmall)
                            Text("Peran: Guru / Administrator Aktif", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                        }
                    }

                    Text(
                        text = "Tambah Email Guru / Admin Lain",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inviteEmail,
                            onValueChange = { inviteEmail = it },
                            placeholder = { Text("emailguru@guru.sd.belajar.id") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onInviteTeacher(inviteEmail)
                                inviteEmail = ""
                            },
                            enabled = !isBusy && inviteEmail.contains("@")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = "Tambah Guru")
                        }
                    }

                    if (teacherInvites.isNotEmpty()) {
                        Text("Daftar Email Guru Terundang:", style = MaterialTheme.typography.labelMedium)
                        teacherInvites.forEach { inv ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(inv.email, style = MaterialTheme.typography.bodySmall)
                                IconButton(onClick = { onRemoveInvite(inv.email) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Hapus undangan", tint = StatusRed)
                                }
                            }
                        }
                    }

                    if (adminUsers.isNotEmpty()) {
                        Text("Admin Terdaftar (${adminUsers.size}):", style = MaterialTheme.typography.labelMedium)
                        adminUsers.forEach { adm ->
                            Text("• ${adm.displayName} (${adm.email})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // School Profile & Prayer Schedule Editor
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Edit Profil Sekolah & Jadwal Salat",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPrimary
                    )
                    OutlinedTextField(value = schoolName, onValueChange = { schoolName = it }, label = { Text("Nama Sekolah") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = npsn, onValueChange = { npsn = it }, label = { Text("NPSN") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Alamat Sekolah") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = principalName, onValueChange = { principalName = it }, label = { Text("Kepala Sekolah") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = teacherName, onValueChange = { teacherName = it }, label = { Text("Nama Wali Kelas 6") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = academicYear, onValueChange = { academicYear = it }, label = { Text("Tahun Ajaran") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = semester, onValueChange = { semester = it }, label = { Text("Semester") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = subuhTime, onValueChange = { subuhTime = it }, label = { Text("Subuh") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = zuhurTime, onValueChange = { zuhurTime = it }, label = { Text("Zuhur") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = asarTime, onValueChange = { asarTime = it }, label = { Text("Asar") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = magribTime, onValueChange = { magribTime = it }, label = { Text("Magrib") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = isyaTime, onValueChange = { isyaTime = it }, label = { Text("Isya") }, modifier = Modifier.fillMaxWidth())

                    Button(
                        onClick = {
                            onSaveSchoolConfig(
                                schoolConfig.copy(
                                    schoolName = schoolName,
                                    npsn = npsn,
                                    address = address,
                                    principalName = principalName,
                                    teacherName = teacherName,
                                    academicYear = academicYear,
                                    semester = semester,
                                    subuhTime = subuhTime,
                                    zuhurTime = zuhurTime,
                                    asarTime = asarTime,
                                    magribTime = magribTime,
                                    isyaTime = isyaTime
                                )
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simpan Pengaturan Sekolah")
                    }
                }
            }
        }

        item { SchoolProfileCard(config = schoolConfig) }
        item { UserGuideCard(isTeacher = true) }

        item {
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Keluar Akun Guru / Admin")
            }
        }
    }
}
