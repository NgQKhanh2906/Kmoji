package com.kmoji.keyboard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.ui.demo.DebugDemoEntry
import com.kmoji.keyboard.ui.theme.KmojiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KmojiTheme {
                BootstrapScreen()
            }
        }
    }
}

@Composable
private fun BootstrapScreen() {
    val context = LocalContext.current
    val colors = KmojiTheme.colors

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.appBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Kmoji Bootstrap",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.appTextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "100% Kotlin + Jetpack Compose",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.appTextSecondary
            )
            if (BuildConfig.DEBUG && DebugDemoEntry.IS_AVAILABLE) {
                Spacer(modifier = Modifier.height(24.dp))
                DebugDemoEntrySection(onLaunch = { DebugDemoEntry.launchDemoHub(context) })
            }
        }
    }
}

@Composable
private fun DebugDemoEntrySection(onLaunch: () -> Unit) {
    val colors = KmojiTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Button(
            onClick = onLaunch,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("open_demo_hub_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.imeAccent,
                contentColor = colors.imeKeyActionOn
            )
        ) {
            Text(
                text = "Mở Interactive UI Demo Hub",
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Nút này chỉ hiển thị trong bản Debug để duyệt UI/UX trên thiết bị thật.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.appTextSecondary,
            textAlign = TextAlign.Center
        )
    }
}
