package com.daji.filemgr

import android.os.Bundle
import android.window.OnBackInvokedDispatcher
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.OnBackInvokedDefaultInput
import androidx.navigationevent.setViewTreeNavigationEventDispatcherOwner

/**
 * The root navigation-event dispatcher COUI components register their back handlers with
 * (`NavigationBackHandler` inside the search bar, dialogs and sheets).
 */
private class ActivityNavigationOwner(
    onBackInvokedDispatcher: OnBackInvokedDispatcher,
) : NavigationEventDispatcherOwner {
    override val navigationEventDispatcher: NavigationEventDispatcher =
        NavigationEventDispatcher().apply {
            addInput(OnBackInvokedDefaultInput(onBackInvokedDispatcher))
        }
}

class MainActivity : ComponentActivity() {

    private val navigationOwner by lazy {
        ActivityNavigationOwner(onBackInvokedDispatcher)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // Lets LocalNavigationEventDispatcherOwner resolve the owner through the view tree.
        window.decorView.setViewTreeNavigationEventDispatcherOwner(navigationOwner)
        setContent {
            FileManagerApp()
        }
    }
}
