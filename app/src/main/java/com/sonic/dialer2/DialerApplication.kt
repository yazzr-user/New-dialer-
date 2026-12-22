package com.sonic.dialer2

import android.app.Application
import com.sonic.dialer2.data.LayoutStorage
import com.sonic.dialer2.notifications.CallNotificationManager
import com.sonic.dialer2.telecom.CentralSimRouter

class DialerApplication : Application() {

    lateinit var layoutStorage: LayoutStorage
        private set

    lateinit var simRouter: CentralSimRouter
        private set

    lateinit var callNotifications: CallNotificationManager
        private set

    override fun onCreate() {
        super.onCreate()
        layoutStorage = LayoutStorage(this)
        simRouter = CentralSimRouter(this)
        callNotifications = CallNotificationManager(this)
        callNotifications.ensureChannels()
    }
}
