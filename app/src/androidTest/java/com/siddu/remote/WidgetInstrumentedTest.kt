package com.siddu.remote

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.siddu.remote.data.InMemorySettingsRepository
import com.siddu.remote.ir.MockIrTransmitter
import com.siddu.remote.ir.profiles.SharpProfiles
import com.siddu.remote.ir.protocol.IrSignal
import com.siddu.remote.remote.RemoteCommand
import com.siddu.remote.widget.RemoteWidgetProvider
import com.siddu.remote.widget.WidgetButtons
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WidgetInstrumentedTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var mock: MockIrTransmitter

    private fun aquosSettings() = InMemorySettingsRepository().apply { setSelectedProfileId(SharpProfiles.AQUOS_NEC_EXT.id) }

    @Before
    fun installMockGraph() {
        mock = MockIrTransmitter()
        SidduRemoteApp.overrideGraphForTesting(AppGraph(context, mock, aquosSettings()))
    }

    @After
    fun restoreRealGraph() = SidduRemoteApp.overrideGraphForTesting(null)

    private fun expectedSignal(command: RemoteCommand): IrSignal? =
        SharpProfiles.AQUOS_NEC_EXT.codes[command]?.encode()

    @Test
    fun commandIntentsAreExplicitBroadcastsToTheProvider() {
        for (command in RemoteCommand.entries) {
            val intent = RemoteWidgetProvider.commandIntent(context, command)
            assertEquals(RemoteWidgetProvider::class.java.name, intent.component?.className)
            assertEquals(context.packageName, intent.component?.packageName)
            assertEquals(RemoteWidgetProvider.ACTION_SEND_COMMAND, intent.action)
            assertEquals(command.name, intent.getStringExtra(RemoteWidgetProvider.EXTRA_COMMAND))
        }
    }

    @Test
    fun widgetPendingIntentsAreBroadcastsAndNeverActivities() {
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        for (command in RemoteCommand.entries) {
            assertNotNull(RemoteWidgetProvider.pendingIntentFor(context, command))
            val requestCode = command.ordinal + 1
            val intent = RemoteWidgetProvider.commandIntent(context, command)

            assertNotNull("$command broadcast PI", PendingIntent.getBroadcast(context, requestCode, intent, flags))
            assertNull("$command must not be an activity PI", PendingIntent.getActivity(context, requestCode, intent, flags))
            assertNull("$command must not be a service PI", PendingIntent.getService(context, requestCode, intent, flags))
        }
    }

    @Test
    fun everyCommandHasItsOwnPendingIntent() {
        val distinct = RemoteCommand.entries
            .map { RemoteWidgetProvider.pendingIntentFor(context, it) }
            .toSet()
        assertEquals(RemoteCommand.entries.size, distinct.size)
    }

    @Test
    fun widgetLayoutInflatesWithAClickTargetForEveryButton() {
        val parent = android.widget.FrameLayout(context)
        val view = RemoteWidgetProvider.buildViews(context).apply(context, parent)
        for (entry in WidgetButtons.all) {
            assertNotNull("missing view for ${entry.command}", view.findViewById(entry.viewId))
        }
    }

    @Test
    fun tappingEveryButtonTransmitsItsCommandThroughTheReceiver() {
        for (entry in WidgetButtons.all) {
            val expected = expectedSignal(entry.command)
            val before = mock.sent.size

            RemoteWidgetProvider.pendingIntentFor(context, entry.command).send()

            if (expected != null) {
                assertTrue("${entry.command} never transmitted", waitUntil { mock.sent.size == before + 1 })
                assertEquals("${entry.command} sent the wrong signal", expected, mock.sent.last())
            } else {
                // Unmapped buttons (Settings, Play/Pause on the default profile) must not transmit anything.
                Thread.sleep(300)
                assertEquals("${entry.command} is unmapped and must not transmit", before, mock.sent.size)
            }
            Thread.sleep(80) // stay clear of the identical-press debounce window between iterations
        }
    }

    @Test
    fun rapidPressesOfDifferentButtonsAreAllHandled() {
        val commands = listOf(
            RemoteCommand.VOLUME_UP, RemoteCommand.VOLUME_DOWN, RemoteCommand.UP,
            RemoteCommand.DOWN, RemoteCommand.LEFT, RemoteCommand.RIGHT,
        )

        commands.forEach { RemoteWidgetProvider.pendingIntentFor(context, it).send() }

        assertTrue("not all presses arrived", waitUntil { mock.sent.size == commands.size })
        assertEquals(commands.mapNotNull { expectedSignal(it) }.toSet(), mock.sent.toSet())
    }

    @Test
    fun rapidDoubleTapOnTheSameButtonIsDebounced() {
        val pending = RemoteWidgetProvider.pendingIntentFor(context, RemoteCommand.POWER)
        pending.send()
        pending.send()
        pending.send()

        assertTrue(waitUntil { mock.sent.isNotEmpty() })
        Thread.sleep(300)
        assertTrue("expected the burst to collapse, got ${mock.sent.size}", mock.sent.size in 1..2)
    }

    @Test
    fun widgetKeepsWorkingAfterProcessRecreation() {
        RemoteWidgetProvider.pendingIntentFor(context, RemoteCommand.POWER).send()
        assertTrue(waitUntil { mock.sent.size == 1 })

        // Simulate the process being killed and restarted: everything in memory is rebuilt from scratch.
        val afterRestart = MockIrTransmitter()
        SidduRemoteApp.overrideGraphForTesting(AppGraph(context, afterRestart, aquosSettings()))
        Thread.sleep(100)

        // The PendingIntents the launcher still holds must keep working against the new graph.
        RemoteWidgetProvider.pendingIntentFor(context, RemoteCommand.MENU).send()
        assertTrue(waitUntil { afterRestart.sent.size == 1 })
        assertEquals(expectedSignal(RemoteCommand.MENU), afterRestart.sent.single())
    }

    @Test
    fun unrelatedBroadcastsAreIgnoredWithoutCrashing() {
        RemoteWidgetProvider().onReceive(context, Intent("com.example.UNRELATED"))
        RemoteWidgetProvider().onReceive(
            context,
            Intent(RemoteWidgetProvider.ACTION_SEND_COMMAND).putExtra(RemoteWidgetProvider.EXTRA_COMMAND, "NOT_A_COMMAND"),
        )
        assertTrue(mock.sent.isEmpty())
    }
}
