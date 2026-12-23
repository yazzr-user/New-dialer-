package com.sonic.dialer2

import android.app.Application
import com.sonic.dialer2.data.AssetManager
import com.sonic.dialer2.data.BlockListStore
import com.sonic.dialer2.data.LayoutStorage
import com.sonic.dialer2.data.ThemePackageManager
import com.sonic.dialer2.gaming.GamingModeManager
import com.sonic.dialer2.notifications.CallNotificationManager
import com.sonic.dialer2.project.ProjectWorkspaceManager
import com.sonic.dialer2.telecom.CentralSimRouter
import com.sonic.dialer2.telecom.SoundHapticManager

class DialerApplication : Application() {

    lateinit var layoutStorage: LayoutStorage
        private set

    lateinit var assetManager: AssetManager
        private set

    lateinit var themeManager: ThemePackageManager
        private set

    lateinit var simRouter: CentralSimRouter
        private set

    lateinit var soundHaptic: SoundHapticManager
        private set

    lateinit var callNotifications: CallNotificationManager
        private set

    lateinit var gamingMode: GamingModeManager
        private set

    lateinit var projectWorkspace: ProjectWorkspaceManager
        private set

    lateinit var blockList: BlockListStore
        private set

    override fun onCreate() {
        super.onCreate()
        layoutStorage = LayoutStorage(this)
        assetManager = AssetManager(this)
        themeManager = ThemePackageManager(this, assetManager)
        simRouter = CentralSimRouter(this)
        soundHaptic = SoundHapticManager(this)
        callNotifications = CallNotificationManager(this)
        gamingMode = GamingModeManager(this)
        projectWorkspace = ProjectWorkspaceManager(this)
        blockList = BlockListStore(this)
        callNotifications.ensureChannels()
    }

    override fun onTerminate() {
        soundHaptic.release()
        super.onTerminate()
    }
}
