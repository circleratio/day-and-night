package io.github.circleratio.dayandnight

import android.Manifest
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class AppConfigTest {
    @Test fun versionIsTheWebVersion() {
        val json = File(System.getProperty("web.dir")!!, "package.json").readText()
        val version = Regex("\"version\"\\s*:\\s*\"([^\"]+)\"").find(json)!!.groupValues[1]
        assertEquals(version, BuildConfig.VERSION_NAME)
        val (major, minor, patch) = version.split(".").map(String::toInt)
        assertEquals(major * 10000 + minor * 100 + patch, BuildConfig.VERSION_CODE)
    }

    @Test fun noInternetPermission() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = info.requestedPermissions?.toList() ?: emptyList()
        assertFalse(permissions.toString(), Manifest.permission.INTERNET in permissions)
    }
}
