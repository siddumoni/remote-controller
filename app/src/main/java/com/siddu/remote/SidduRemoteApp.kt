package com.siddu.remote

import android.app.Application
import android.content.Context
import com.siddu.remote.data.SettingsRepository
import com.siddu.remote.data.SharedPrefsSettingsRepository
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
    executor: Executor = newTransmitExecutor(),
) {
    val registry = CommandRegistry(SharpProfiles.all, SharpProfiles.DEFAULT)
    val controller = RemoteController(transmitter, registry, settings, executor)

    companion object {
        fun newTransmitExecutor(): Executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "ir-transmit").apply { isDaemon = true }
        }
    }
}

class SidduRemoteApp : Application() {

    val graph: AppGraph by lazy { AppGraph(this) }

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
