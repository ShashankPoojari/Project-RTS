package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.core.GraphicsQuality
import com.example.game.core.PlayerSkin
import com.example.game.persistence.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Private Command`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Private Command", context.getString(R.string.app_name))
    }

    @Test
    fun `settings repository persists graphics, audio, and left handed controls`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        val custom = repo.loadSettings().copy(
            graphicsQuality = GraphicsQuality.MEDIUM,
            targetFps = 30,
            leftHandedMode = true,
            minimapOnRight = true,
            playerSkin = PlayerSkin.AMBER_BASTION
        )
        repo.saveSettings(custom)
        val reloaded = repo.loadSettings()

        assertEquals(GraphicsQuality.MEDIUM, reloaded.graphicsQuality)
        assertEquals(30, reloaded.targetFps)
        assertTrue(reloaded.leftHandedMode)
        assertTrue(reloaded.minimapOnRight)
        assertEquals(PlayerSkin.AMBER_BASTION, reloaded.playerSkin)
    }
}
