package com.lagradost.cloudstream3.ui.home

import android.app.Activity
import androidx.core.view.isVisible
import androidx.navigation.NavOptions
import com.google.android.material.navigation.NavigationBarView
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.utils.UIHelper.navigate

/**
 * Nonton Indo: small navigation helpers for the new layout, where Settings left the
 * bottom bar (it opens from the avatar on Home) and History became a tab.
 */
object NkNav {
    /** The options the bottom bar uses, so back / re-selecting Beranda keep working */
    private fun tabOptions(): NavOptions = NavOptions.Builder()
        .setLaunchSingleTop(true)
        .setRestoreState(true)
        .setEnterAnim(R.anim.enter_anim)
        .setExitAnim(R.anim.exit_anim)
        .setPopEnterAnim(R.anim.pop_enter)
        .setPopExitAnim(R.anim.pop_exit)
        .setPopUpTo(R.id.navigation_home, inclusive = false, saveState = true)
        .build()

    fun openSettings(activity: Activity?) {
        activity?.navigate(R.id.navigation_settings, null, tabOptions())
    }

    /** Switch tab as if the user pressed it in the bottom bar / rail */
    fun selectTab(activity: Activity?, id: Int) {
        if (activity == null) return
        val bar = activity.findViewById<NavigationBarView?>(R.id.nav_view)?.takeIf { it.isVisible }
            ?: activity.findViewById<NavigationBarView?>(R.id.nav_rail_view)?.takeIf { it.isVisible }
        if (bar != null && bar.menu.findItem(id) != null) {
            bar.selectedItemId = id
        } else {
            activity.navigate(id, null, tabOptions())
        }
    }
}
