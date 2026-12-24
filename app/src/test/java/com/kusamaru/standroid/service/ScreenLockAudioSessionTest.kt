package com.kusamaru.standroid.service

import androidx.media3.exoplayer.ExoPlayer
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class ScreenLockAudioSessionTest {
    private fun player(): ExoPlayer = Proxy.newProxyInstance(ExoPlayer::class.java.classLoader, arrayOf(ExoPlayer::class.java)) { _, _, _ -> null } as ExoPlayer

    @Test fun onlyTheHeldPlayerCanBeDetachedWithoutRelease() {
        val held = player()
        val another = player()
        try {
            ScreenLockAudioSession.player = held
            ScreenLockAudioSession.ownerAttached = true
            ScreenLockAudioSession.stoppedByUser = false
            assertFalse(ScreenLockAudioSession.detachOwner(another))
            assertTrue(ScreenLockAudioSession.ownerAttached)
            assertTrue(ScreenLockAudioSession.detachOwner(held))
            assertFalse(ScreenLockAudioSession.ownerAttached)
            assertSame(held, ScreenLockAudioSession.player)
            ScreenLockAudioSession.stoppedByUser = true
            assertFalse(ScreenLockAudioSession.detachOwner(held))
            assertNull(ScreenLockAudioSession.player)
        } finally {
            ScreenLockAudioSession.player = null
            ScreenLockAudioSession.state = null
            ScreenLockAudioSession.stoppedByUser = false
        }
    }
}
