package com.smartautoreply.app

import android.app.Application
import android.content.Context
import com.smartautoreply.app.data.ModeController
import com.smartautoreply.app.data.ModeRepository
import com.smartautoreply.app.data.db.AppDatabase
import com.smartautoreply.app.data.settings.SettingsRepository
import com.smartautoreply.app.notifications.AppNotifier
import com.smartautoreply.app.scheduling.AlarmScheduler
import com.smartautoreply.app.service.ReplyEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Simple manual dependency container shared by UI, service and receivers. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val db = AppDatabase.build(appContext)
    val settingsRepo = SettingsRepository(appContext)
    val modeRepo = ModeRepository(db, settingsRepo)
    val notifier = AppNotifier(appContext)
    val scheduler = AlarmScheduler(appContext, modeRepo, settingsRepo)
    val controller = ModeController(modeRepo, settingsRepo, scheduler, notifier)
    val replyEngine = ReplyEngine(appContext, modeRepo, settingsRepo, db.contactRuleDao(), db.replyLogDao(), controller, notifier)
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

class SmartAutoReplyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannels()
        container.appScope.launch {
            container.modeRepo.ensureDefaults()
            container.controller.enforceExpiry()
            container.scheduler.rescheduleAll()
            container.controller.refreshStatusNotification()
        }
    }
}
