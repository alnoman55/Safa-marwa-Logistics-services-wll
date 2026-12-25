package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.Courier
import com.example.data.DailyRecord
import com.example.data.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name and firestore database id from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Safa Marwa Driver", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `daily record net salary deducts salary advance`() {
        val record = DailyRecord(
            id = "rec_1",
            courierId = "SM101",
            courierName = "Ahmed Ali",
            date = "2026-12-12",
            orders = 25L,
            salary = 50.0,
            salaryAdvance = 12.5,
        )
        assertEquals(37.5, record.netSalary, 0.001)
    }

    @Test
    fun `courier password salt and hashing round trip`() {
        val salt = SecurityUtils.generateSaltHex()
        val hash = SecurityUtils.hashCourierPassword(salt, "pass1234")
        assertEquals(64, hash.length)
        assertEquals(hash, SecurityUtils.hashCourierPassword(salt, "pass1234"))
        assertFalse(hash == SecurityUtils.hashCourierPassword(salt, "wrong"))
        val courier = Courier(id = "SM101", idNumber = "SM101", name = "Ahmed Ali", passwordSalt = salt, passwordHash = hash)
        assertTrue(courier.activeStatus)
    }

    @Test
    fun `admin email check enforces verified status and authorized email`() {
        assertTrue(SecurityUtils.isBootstrappedAdminEmail("safamarwa.logistics@gmail.com", true))
        assertTrue(SecurityUtils.isBootstrappedAdminEmail(" SafaMarwa.Logistics@gmail.com ", true))
        assertTrue(SecurityUtils.isBootstrappedAdminEmail("safamorwa.logistics@gmail.com", true))
        assertFalse(SecurityUtils.isBootstrappedAdminEmail("safamarwa.logistics@gmail.com", false))
        assertFalse(SecurityUtils.isBootstrappedAdminEmail("random@example.com", true))
    }
}
