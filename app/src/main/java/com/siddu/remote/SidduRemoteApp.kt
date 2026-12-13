package com.siddu.remote

import android.app.Application
import android.content.Context
import com.siddu.remote.data.FireSettings
import com.siddu.remote.data.SettingsRepository
import com.siddu.remote.data.SharedPrefsFireSettings
import com.siddu.remote.data.SharedPrefsSettingsRepository
import com.siddu.remote.fire.AdbFireShell
import com.siddu.remote.fire.FireController
import com.siddu.remote.fire.FireShell
import com.siddu.remote.ir.ConsumerIrTransmitter
import com.siddu.remote.ir.IrTransmitter
import com.siddu.remote.ir.profiles.SharpProfiles
import com.siddu.remote.remote.CommandRegistry
import com.siddu.remote.remote.RemoteController
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Manual dependency graph shared by the activity and the widget receiver. It is created lazily from
 * the Application, so a widget tap that arrives in a freshly started process rebuilds everything it
 * needs without the activity ever existing.
 */
class AppGraph(
    context: Context,
    val transmitter: IrTransmitter = ConsumerIrTransmitter(context),
    val settings: SettingsRepository = SharedPrefsSettingsRepository(context),
    executor: Executor = newTransmitExecutor("ir-transmit"),
    val fireSettings: FireSettings = SharedPrefsFireSettings(context),
    fireShell: FireShell = AdbFireShell(context),
    fireExecutor: Executor = newTransmitExecutor("fire-adb"),
    fireLightning: com.siddu.remote.fire.LightningApi = com.siddu.remote.fire.HttpLightningApi(),
) {
    val registry = CommandRegistry(SharpProfiles.all, SharpProfiles.DEFAULT)
    val controller = RemoteController(transmitter, registry, settings, executor)
    val fireController = FireController(fireShell, fireSettings, fireExecutor, fireLightning, newTransmitExecutor("fire-lightning"), com.siddu.remote.fire.FireDiscovery::scan)

    companion object {
        fun newTransmitExecutor(name: String): Executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, name).apply { isDaemon = true }
        }
    }
}

class SidduRemoteApp : Application() {

    val graph: AppGraph by lazy { AppGraph(this) }

    override fun onCreate() {
        super.onCreate()
        com.siddu.remote.fire.WifiBinder.start(this)
    }

    companion object {
        @Volatile
        private var testGraph: AppGraph? = null

        fun graph(context: Context): AppGraph =
            testGraph ?: (context.applicationContext as SidduRemoteApp).graph

        /** Instrumentation tests install a graph with a mock transmitter; pass null to restore the real one. */
        fun overrideGraphForTesting(graph: AppGraph?) {
            testGraph = graph
        }
    }
}
