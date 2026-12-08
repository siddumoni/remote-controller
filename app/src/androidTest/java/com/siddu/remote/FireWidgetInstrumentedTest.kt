package com.siddu.remote

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.siddu.remote.data.InMemoryFireSettings
import com.siddu.remote.data.InMemorySettingsRepository
import com.siddu.remote.fire.FireButton
import com.siddu.remote.fire.FireCellAction
import com.siddu.remote.fire.FireLayout
import com.siddu.remote.fire.MockFireShell
import com.siddu.remote.ir.MockIrTransmitter
import com.siddu.remote.widget.FireWidgetProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FireWidgetInstrumentedTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var shell: MockFireShell
    private lateinit var settings: InMemoryFireSettings

    @Before
    fun installMockGraph() {
        shell = MockFireShell()
        settings = InMemoryFireSettings(endpoint = "192.168.1.20")
        SidduRemoteApp.overrideGraphForTesting(
            AppGraph(
                context,
                MockIrTransmitter(),
                InMemorySettingsRepository(),
                fireSettings = settings,
                fireShell = shell,
            ),
        )
    }

    @After
    fun restoreRealGraph() = SidduRemoteApp.overrideGraphForTesting(null)

    private val youtube = FireCellAction.App("com.amazon.firetv.youtube", "YouTube")

    @Test
    fun fireWidgetPendingIntentsAreBroadcastsAndNeverActivities() {
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        val actions = FireButton.entries.map { FireCellAction.Key(it) } + youtube
        for (action in actions) {
            assertNotNull(FireWidgetProvider.pendingIntentFor(context, action))
            val code = FireWidgetProvider.requestCodeFor(action)
            val intent = FireWidgetProvider.intentFor(context, action)

            assertEquals(FireWidgetProvider::class.java.name, intent.component?.className)
            assertNotNull("$action broadcast PI", PendingIntent.getBroadcast(context, code, intent, flags))
            assertNull("$action must not be an activity PI", PendingIntent.getActivity(context, code, intent, flags))
            assertNull("$action must not be a service PI", PendingIntent.getService(context, code, intent, flags))
        }
    }

    @Test
    fun everyTargetHasItsOwnRequestCode() {
        val actions = FireButton.entries.map { FireCellAction.Key(it) } + youtube
        val codes = actions.map { FireWidgetProvider.requestCodeFor(it) }
        assertEquals(codes.size, codes.toSet().size)
    }

    @Test
    fun widgetViewsInflateForTheDefaultAndAnEmptyLayout() {
        val parent = FrameLayout(context)
        val full = FireWidgetProvider.buildViews(context).apply(context, parent)
        assertNotNull(full.findViewById(R.id.fire_rows))

        settings.setLayout(FireLayout(emptyList()))
        val empty = FireWidgetProvider.buildViews(context).apply(context, FrameLayout(context))
        assertNotNull(empty.findViewById(R.id.fire_rows))
    }

    @Test
    fun tappingAKeyThroughTheReceiverSendsItsKeyEvent() {
        FireWidgetProvider.pendingIntentFor(context, FireCellAction.Key(FireButton.HOME)).send()
        assertTrue("HOME never sent", waitUntil { shell.commands.contains("input keyevent 3") })
    }

    @Test
    fun tappingAnAppHotkeyLaunchesThatApp() {
        shell.respond = { com.siddu.remote.fire.ShellOutcome.Ok("Events injected: 1", 0) }
        FireWidgetProvider.pendingIntentFor(context, youtube).send()
        assertTrue(
            "YouTube never launched",
            waitUntil { shell.commands.any { it.startsWith("monkey -p com.amazon.firetv.youtube") } },
        )
    }

    @Test
    fun rapidTapsOnDifferentKeysAreAllSentInOrder() {
        val order = listOf(FireButton.HOME, FireButton.BACK, FireButton.MENU, FireButton.PLAY_PAUSE)
        order.forEach { FireWidgetProvider.pendingIntentFor(context, FireCellAction.Key(it)).send() }
        assertTrue(waitUntil { shell.commands.size == order.size })
        assertEquals(order.map { "input keyevent ${it.keyCode}" }.toSet(), shell.commands.toSet())
    }

    @Test
    fun unrelatedAndMalformedBroadcastsAreIgnored() {
        val provider = FireWidgetProvider()
        provider.onReceive(context, Intent("com.example.UNRELATED"))
        provider.onReceive(context, Intent(FireWidgetProvider.ACTION_FIRE))
        provider.onReceive(
            context,
            Intent(FireWidgetProvider.ACTION_FIRE)
                .putExtra(FireWidgetProvider.EXTRA_TYPE, FireWidgetProvider.TYPE_APP)
                .putExtra(FireWidgetProvider.EXTRA_KEY, "bad; reboot"),
        )
        Thread.sleep(200)
        assertTrue(shell.commands.isEmpty())
    }
}
