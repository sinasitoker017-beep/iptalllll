package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.security.configureAppCheck
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppCheckConfigTest {

    @Test
    fun recaptchaSiteKeyResource_isPresentAndNonBlank() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resId = context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)
        assertTrue("Expected recaptcha_site_key string resource to exist", resId != 0)
        val siteKey = context.getString(resId)
        assertFalse("Expected recaptcha_site_key to be non-blank", siteKey.isBlank())
    }

    @Test
    fun configureAppCheck_initializesFirebaseAppAndPersistsDebugSecretSynchronously() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testToken = "00000000-0000-4000-8000-000000000001"
        val launchIntent = Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", testToken)

        configureAppCheck(context, launchIntent)

        val app = FirebaseApp.getInstance()
        assertNotNull(app)
        assertEquals("gen-lang-client-0102572766", app.options.projectId)

        val prefs = context.getSharedPreferences(
            "com.google.firebase.appcheck.debug.store.${app.persistenceKey}",
            Context.MODE_PRIVATE
        )
        assertEquals(testToken, prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null))
    }
}
