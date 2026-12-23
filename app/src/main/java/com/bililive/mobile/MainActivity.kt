package com.bililive.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bililive.mobile.data.AppSessionStore
import com.bililive.mobile.ui.BiliLiveApp

class MainActivity : ComponentActivity() {
    private lateinit var sessionStore: AppSessionStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        sessionStore = AppSessionStore(applicationContext)
        setContent {
            BiliLiveApp(store = sessionStore)
        }
    }
}
