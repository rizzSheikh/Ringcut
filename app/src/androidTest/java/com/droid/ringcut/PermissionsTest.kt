package com.droid.ringcut

import android.content.pm.PackageManager
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionsTest {
    @Test
    fun libraries_add_no_permissions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val requested = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()
            .filter { it.startsWith("android.permission.") }
        // WRITE_EXTERNAL_STORAGE is maxSdkVersion 28; REORDER_TASKS comes from the test APK's merge.
        val own = setOf("android.permission.WRITE_SETTINGS", "android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.POST_NOTIFICATIONS")
        assertEquals(emptyList<String>(), requested.filterNot { it in own || it == "android.permission.REORDER_TASKS" })
    }
}
