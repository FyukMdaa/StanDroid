package com.kusamaru.standroid

import androidx.preference.PreferenceManager
import androidx.test.InstrumentationRegistry
import androidx.test.runner.AndroidJUnit4
import com.kusamaru.standroid.nicoapi.login.NicoWebLogin
import com.kusamaru.standroid.tool.hasUserSession
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LoginSessionTest {
    @Test fun webLoginSessionDoesNotRequireSavedPassword() {
        val context = InstrumentationRegistry.getTargetContext()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val old = prefs.all.toMap()
        try {
            prefs.edit().clear().commit()
            assertFalse(hasUserSession(context))
            NicoWebLogin.saveSession(context, "test-session")
            assertFalse(prefs.contains("password"))
            assertTrue(hasUserSession(context))
        } finally {
            val editor = prefs.edit().clear()
            for ((key, value) in old) when (value) {
                is String -> editor.putString(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
            }
            editor.commit()
        }
    }
}
