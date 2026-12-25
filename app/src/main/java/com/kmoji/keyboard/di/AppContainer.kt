package com.kmoji.keyboard.di

import android.content.Context
import com.kmoji.keyboard.data.local.KmojiPreferences

class AppContainer(context: Context) {

    val applicationContext: Context = context.applicationContext

    val preferences: KmojiPreferences by lazy {
        KmojiPreferences.create(applicationContext)
    }
}
