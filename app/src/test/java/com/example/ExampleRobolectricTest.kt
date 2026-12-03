package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.util.ExcelXlsxHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name and firestore database id are configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Absensi Salat 5 Waktu", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `xlsx export and import round trip parses student roster cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bytes = ExcelXlsxHelper.writeXlsxBytes(
            sheetTitle = "Siswa Kelas 6",
            headers = listOf("No", "Nama Siswa", "NISN", "Kelas"),
            rows = listOf(
                listOf("1", "Ahmad Fauzi", "0123456789", "Kelas 6"),
                listOf("2", "Siti Aisyah", "0123456790", "Kelas 6")
            )
        )
        val tmp = File(context.cacheDir, "test_students.xlsx")
        tmp.writeBytes(bytes)

        val imported = ExcelXlsxHelper.importStudentsFromUri(context, Uri.fromFile(tmp)).getOrThrow()
        assertEquals(2, imported.size)
        assertEquals("Ahmad Fauzi", imported[0].name)
        assertEquals("Siti Aisyah", imported[1].name)
        assertEquals("0123456789", imported[0].nisn)
    }
}
