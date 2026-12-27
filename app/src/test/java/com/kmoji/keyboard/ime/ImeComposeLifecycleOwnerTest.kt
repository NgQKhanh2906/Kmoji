package com.kmoji.keyboard.ime

import android.graphics.Rect
import android.os.Build
import android.view.View
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.ime.host.ImeComposeLifecycleOwner
import com.kmoji.keyboard.ime.redmi.GestureExclusionHelper
import com.kmoji.keyboard.ime.redmi.HyperOsInsetsHelper
import com.kmoji.keyboard.ime.redmi.XiaomiDeviceDetector
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

class TrackingTestViewModel : ViewModel() {
    var cleared: Boolean = false
        private set

    override fun onCleared() {
        cleared = true
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImeComposeLifecycleOwnerTest {

    @Test
    fun fiftyConsecutiveShowHideCyclesTransitionCleanlyAndDestroyClearsViewModelStore() {
        val owner = ImeComposeLifecycleOwner()
        owner.onCreate()
        assertThat(owner.lifecycle.currentState).isEqualTo(Lifecycle.State.CREATED)

        val viewModel = ViewModelProvider(owner)[TrackingTestViewModel::class.java]
        assertThat(viewModel.cleared).isFalse()

        repeat(50) {
            owner.onWindowShown()
            assertThat(owner.lifecycle.currentState).isEqualTo(Lifecycle.State.RESUMED)

            owner.onWindowHidden()
            assertThat(owner.lifecycle.currentState).isEqualTo(Lifecycle.State.CREATED)
        }

        assertThat(viewModel.cleared).isFalse()

        owner.onDestroy()
        assertThat(owner.lifecycle.currentState).isEqualTo(Lifecycle.State.DESTROYED)
        assertThat(viewModel.cleared).isTrue()

        val recreatedViewModel = ViewModelProvider(owner)[TrackingTestViewModel::class.java]
        assertThat(recreatedViewModel).isNotSameInstanceAs(viewModel)

        // Repeated lifecycle calls after destruction must remain safe no-ops.
        owner.onWindowShown()
        owner.onWindowHidden()
        owner.onDestroy()
        assertThat(owner.lifecycle.currentState).isEqualTo(Lifecycle.State.DESTROYED)
    }

    @Test
    fun attachAndDetachViewTreeOwnersWorksCleanly() {
        val context = RuntimeEnvironment.getApplication()
        val view = View(context)
        val owner = ImeComposeLifecycleOwner()

        owner.attachToView(view)
        assertThat(view.findViewTreeLifecycleOwner()).isSameInstanceAs(owner)
        assertThat(view.findViewTreeViewModelStoreOwner()).isSameInstanceAs(owner)
        assertThat(view.findViewTreeSavedStateRegistryOwner()).isSameInstanceAs(owner)

        owner.detachFromView(view)
        assertThat(view.findViewTreeLifecycleOwner()).isNull()
        assertThat(view.findViewTreeViewModelStoreOwner()).isNull()
        assertThat(view.findViewTreeSavedStateRegistryOwner()).isNull()
    }

    @Test
    fun destroyFromInitializedTransitionsSafelyToDestroyed() {
        val owner = ImeComposeLifecycleOwner()
        owner.onDestroy()
        assertThat(owner.lifecycle.currentState).isEqualTo(Lifecycle.State.DESTROYED)
    }

    @Test
    fun xiaomiDeviceDetectorClassifiesHyperOsAndLegacyMiui() {
        val hyperOsRedmi = XiaomiDeviceDetector(
            manufacturer = "Xiaomi",
            brand = "Redmi",
            systemPropertyProvider = { key ->
                when (key) {
                    XiaomiDeviceDetector.PROP_HYPER_OS_VERSION -> "OS1.0"
                    XiaomiDeviceDetector.PROP_MIUI_VERSION -> "V816"
                    else -> null
                }
            }
        )
        assertThat(hyperOsRedmi.isXiaomiFamily()).isTrue()
        assertThat(hyperOsRedmi.isHyperOs()).isTrue()
        assertThat(hyperOsRedmi.isMiui()).isFalse()
        assertThat(hyperOsRedmi.osVersionLabel()).isEqualTo("HyperOS OS1.0")

        val hyperOsViaV816 = XiaomiDeviceDetector(
            manufacturer = "Xiaomi",
            brand = "POCO",
            systemPropertyProvider = { key ->
                if (key == XiaomiDeviceDetector.PROP_MIUI_VERSION) "V816" else null
            }
        )
        assertThat(hyperOsViaV816.isXiaomiFamily()).isTrue()
        assertThat(hyperOsViaV816.isHyperOs()).isTrue()
        assertThat(hyperOsViaV816.isMiui()).isFalse()
        assertThat(hyperOsViaV816.osVersionLabel()).isEqualTo("HyperOS (V816)")

        val legacyMiui = XiaomiDeviceDetector(
            manufacturer = "Xiaomi",
            brand = "Redmi",
            systemPropertyProvider = { key ->
                if (key == XiaomiDeviceDetector.PROP_MIUI_VERSION) "V140" else null
            }
        )
        assertThat(legacyMiui.isXiaomiFamily()).isTrue()
        assertThat(legacyMiui.isHyperOs()).isFalse()
        assertThat(legacyMiui.isMiui()).isTrue()
        assertThat(legacyMiui.osVersionLabel()).isEqualTo("MIUI V140")
    }

    @Test
    fun xiaomiDeviceDetectorClassifiesPocoAospAndNonXiaomi() {
        val pocoAosp = XiaomiDeviceDetector(
            manufacturer = "Xiaomi",
            brand = "POCO",
            systemPropertyProvider = { null }
        )
        assertThat(pocoAosp.isXiaomiFamily()).isTrue()
        assertThat(pocoAosp.isHyperOs()).isFalse()
        assertThat(pocoAosp.isMiui()).isFalse()
        assertThat(pocoAosp.osVersionLabel()).isEqualTo("Xiaomi Android")

        val pixel = XiaomiDeviceDetector(
            manufacturer = "Google",
            brand = "google",
            systemPropertyProvider = { null }
        )
        assertThat(pixel.isXiaomiFamily()).isFalse()
        assertThat(pixel.isHyperOs()).isFalse()
        assertThat(pixel.isMiui()).isFalse()
        assertThat(pixel.osVersionLabel()).isEqualTo("Android")
    }

    @Test
    fun hyperOsInsetsHelperComputesNavigationBarBottomAndClampedHorizontalPadding() {
        val gestureBarInsets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 72))
            .build()
        val gestureSpec = HyperOsInsetsHelper.extractInsets(
            insets = gestureBarInsets,
            horizontalMarginDp = 6,
            density = 3.0f
        )
        assertThat(gestureSpec.bottomInsetPx).isEqualTo(72)
        assertThat(gestureSpec.bottomInsetDp).isEqualTo(24)
        assertThat(gestureSpec.horizontalPaddingPx).isEqualTo(18)
        assertThat(gestureSpec.horizontalPaddingDp).isEqualTo(6)

        val threeButtonInsets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 144))
            .build()
        val threeButtonSpec = HyperOsInsetsHelper.extractInsets(
            insets = threeButtonInsets,
            horizontalMarginDp = 25,
            density = 3.0f
        )
        assertThat(threeButtonSpec.bottomInsetPx).isEqualTo(144)
        assertThat(threeButtonSpec.bottomInsetDp).isEqualTo(48)
        assertThat(threeButtonSpec.horizontalPaddingDp).isEqualTo(12)
        assertThat(threeButtonSpec.horizontalPaddingPx).isEqualTo(36)

        val clampedNegative = HyperOsInsetsHelper.calculateInsets(
            navigationBarBottomPx = -20,
            horizontalMarginDp = -5,
            density = 0f
        )
        assertThat(clampedNegative.bottomInsetPx).isEqualTo(0)
        assertThat(clampedNegative.horizontalPaddingPx).isEqualTo(0)
    }

    @Test
    fun gestureExclusionHelperClampsHeightTo200DpAndRespectsApi29Guard() {
        val clampedRects = GestureExclusionHelper.computeExclusionRects(
            viewWidthPx = 1080,
            viewHeightPx = 900,
            density = 3.0f
        )
        assertThat(clampedRects).containsExactly(
            Rect(0, 150, 72, 750),
            Rect(1008, 150, 1080, 750)
        ).inOrder()
        assertThat(clampedRects[0].height()).isEqualTo(600)

        val shortViewRects = GestureExclusionHelper.computeExclusionRects(
            viewWidthPx = 1080,
            viewHeightPx = 450,
            density = 3.0f
        )
        assertThat(shortViewRects).containsExactly(
            Rect(0, 0, 72, 450),
            Rect(1008, 0, 1080, 450)
        ).inOrder()

        assertThat(
            GestureExclusionHelper.computeExclusionRects(
                viewWidthPx = 0,
                viewHeightPx = 450,
                density = 3.0f
            )
        ).isEmpty()

        val context = RuntimeEnvironment.getApplication()
        val view = View(context).apply {
            layout(0, 0, 1080, 900)
        }
        val preQResult = GestureExclusionHelper.applyToView(
            view = view,
            sdkInt = Build.VERSION_CODES.P
        )
        assertThat(preQResult).isEmpty()

        val qResult = GestureExclusionHelper.applyToView(
            view = view,
            sdkInt = Build.VERSION_CODES.Q
        )
        assertThat(qResult).hasSize(2)
        assertThat(ViewCompat.getSystemGestureExclusionRects(view)).hasSize(2)

        GestureExclusionHelper.clearFromView(view = view, sdkInt = Build.VERSION_CODES.Q)
        assertThat(ViewCompat.getSystemGestureExclusionRects(view)).isEmpty()
    }
}
