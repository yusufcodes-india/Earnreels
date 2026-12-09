package com.earnreels.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.earnreels.app.blocking.LiteBlockerService
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.worker.MidnightResetWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver {
    constructor() : super()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            MidnightResetWorker.scheduleMidnightReset(context)
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val settings = UserPreferences(context.applicationContext).appSettingsFlow.first()
                    LiteBlockerService.syncState(context.applicationContext, settings)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
