package com.siddu.remote

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.siddu.remote.data.SharedPrefsSettingsRepository
import com.siddu.remote.ir.MockIrTransmitter
import com.siddu.remote.ir.profiles.SharpProfiles
import com.siddu.remote.ir.protocol.NecCode
import com.siddu.remote.ir.protocol.SharpEncoder
import com.siddu.remote.remote.RemoteCommand
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsPersistenceInstrumentedTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun clearPrefs() {
        context.getSharedPreferences(SharedPrefsSettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Before
    fun setUp() = clearPrefs()

    @After
    fun tearDown() = clearPrefs()

    @Test
    fun selectedProfileSurvivesANewRepositoryInstance() {
        assertNull(SharedPrefsSettingsRepository(context).selectedProfileId())

        SharedPrefsSettingsRepository(context).setSelectedProfileId(SharpProfiles.ROKU_NEC.id)

        assertEquals(SharpProfiles.ROKU_NEC.id, SharedPrefsSettingsRepository(context).selectedProfileId())
    }

    @Test
    fun overridesAreStoredPerProfileAndCanBeCleared() {
        val repo = SharedPrefsSettingsRepository(context)
        val code = NecCode(0x007F, 0x11, extended = true)

        repo.setOverride(SharpProfiles.AQUOS_NEC_EXT.id, RemoteCommand.SETTINGS, code)

        val reloaded = SharedPrefsSettingsRepository(context)
        assertEquals(code, reloaded.overrideFor(SharpProfiles.AQUOS_NEC_EXT.id, RemoteCommand.SETTINGS))
        assertNull(reloaded.overrideFor(SharpProfiles.ROKU_NEC.id, RemoteCommand.SETTINGS))
        assertNull(reloaded.overrideFor(SharpProfiles.AQUOS_NEC_EXT.id, RemoteCommand.PLAY_PAUSE))

        reloaded.setOverride(SharpProfiles.AQUOS_NEC_EXT.id, RemoteCommand.SETTINGS, null)
        assertNull(SharedPrefsSettingsRepository(context).overrideFor(SharpProfiles.AQUOS_NEC_EXT.id, RemoteCommand.SETTINGS))
    }

    @Test
    fun aFreshGraphAfterProcessRecreationUsesThePersistedProfile() {
        SharedPrefsSettingsRepository(context).setSelectedProfileId(SharpProfiles.LEGACY_SHARP_15BIT.id)

        // A brand-new graph models a process that was killed and restarted: no state survives except storage.
        val mock = MockIrTransmitter()
        val recreated = AppGraph(context, mock, SharedPrefsSettingsRepository(context))
        recreated.controller.sendBlocking(RemoteCommand.POWER)

        assertEquals(listOf(SharpEncoder.encode(1, 22)), mock.sent)
    }
}
