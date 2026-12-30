package com.glassous.khavit

import android.app.Application
import com.glassous.khavit.data.JmapClient
import com.glassous.khavit.data.SecurePrefs

class KhavitApp : Application() {
    lateinit var prefs: SecurePrefs
        private set
    lateinit var jmapClient: JmapClient
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = SecurePrefs(this)
        jmapClient = JmapClient(prefs)
    }
}
