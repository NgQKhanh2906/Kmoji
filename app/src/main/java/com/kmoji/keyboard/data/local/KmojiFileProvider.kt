package com.kmoji.keyboard.data.local

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

class KmojiFileProvider : FileProvider() {

    companion object {
        const val AUTHORITY_SUFFIX: String = ".fileprovider"

        fun authority(context: Context): String {
            return context.packageName + AUTHORITY_SUFFIX
        }

        fun getUriForFile(context: Context, file: File): Uri {
            return FileProvider.getUriForFile(context, authority(context), file)
        }
    }
}
