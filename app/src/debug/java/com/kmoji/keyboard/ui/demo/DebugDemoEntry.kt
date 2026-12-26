package com.kmoji.keyboard.ui.demo

import android.content.Context
import android.content.Intent

object DebugDemoEntry {
    const val IS_AVAILABLE: Boolean = true

    fun launchDemoHub(context: Context) {
        context.startActivity(Intent(context, UiDemoActivity::class.java))
    }
}
