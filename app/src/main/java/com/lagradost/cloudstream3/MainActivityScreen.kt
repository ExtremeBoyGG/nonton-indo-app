package com.lagradost.cloudstream3

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.ui.settings.ApkUpdater
import com.lagradost.cloudstream3.ui.settings.GithubReleases
import com.lagradost.cloudstream3.ui.settings.NkUpdatePage
import com.lagradost.cloudstream4.viewmodels.GithubFile
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.lagradost.cloudstream3.ui.settings.GithubReleases.APK_CONTENT_TYPE
import com.lagradost.cloudstream3.ui.settings.GithubReleases.APK_PRERELEASE
import com.lagradost.cloudstream3.ui.settings.GithubReleases.APK_REPOSITORY
import com.lagradost.cloudstream3.ui.settings.GithubReleases.APK_USERNAME
import com.lagradost.cloudstream3.utils.GitInfo.currentCommitHash
import com.lagradost.cloudstream4.compose.Screen
import com.lagradost.cloudstream4.rememberAppSettings
import com.lagradost.cloudstream4.viewmodels.GithubAction
import com.lagradost.cloudstream4.viewmodels.GithubAction.AutoSearchForUpdate
import com.lagradost.cloudstream4.viewmodels.GithubState
import com.lagradost.cloudstream4.viewmodels.GithubUpdateDialogState
import com.lagradost.cloudstream4.viewmodels.GithubViewModel

object MainActivityScreen : Screen {
    private var hasSearchedForUpdate: Boolean = false

    @Composable
    fun githubViewModel(): GithubViewModel? {
        // By having the ComponentActivity as the owner we can have a singleton viewmodel
        val activity = LocalActivity.current as? ComponentActivity ?: return null
        val settings = rememberAppSettings()
        return viewModel(viewModelStoreOwner = activity) {
            GithubViewModel(
                remoteUserName = APK_USERNAME,
                remoteRepository = APK_REPOSITORY,
                remotePrereleaseTag = APK_PRERELEASE,
                remoteContentType = APK_CONTENT_TYPE,
                versionName = BuildConfig.VERSION_NAME,
                isPrerelease = BuildConfig.FLAVOR == "prerelease",
                isDebug = BuildConfig.DEBUG,
                buildSha = activity.currentCommitHash(),
                settings = settings,
                updater = ApkUpdater,
                repository = GithubReleases,
            ).apply {
                /** Only search once per session when not in safe mode */
                if (!hasSearchedForUpdate && !PluginManager.isSafeMode()) {
                    hasSearchedForUpdate = true
                    onAction(AutoSearchForUpdate)
                }
            }
        }
    }

    @Composable
    override fun Content() {
        GithubView()
    }

    @Composable
    fun GithubView() {
        val updateViewModel = githubViewModel() ?: return
        val state by updateViewModel.state.collectAsState()
        GithubState(state, updateViewModel::onAction)
    }

    @Composable
    fun GithubState(updaterState: GithubState, onAction: (GithubAction) -> Unit) {
        // Nonton Indo: remember which release is being offered or downloaded, the progress
        // and error states only carry byte counts / the exception
        var lastFile by remember { mutableStateOf<GithubFile?>(null) }
        val dialog = updaterState.dialog ?: return

        // Nonton Indo: every step uses our full-screen update page instead of the dialogs below
        val pageState = dialog.state
        when (pageState) {
            GithubUpdateDialogState.Loading -> lastFile = null
            is GithubUpdateDialogState.UpdateFound -> lastFile = pageState.file
            else -> {}
        }
        // Checking and "no update" only show when the user asked; errors also show when a
        // download the user started fails
        val show = when (pageState) {
            GithubUpdateDialogState.Loading, GithubUpdateDialogState.NoUpdateFound -> dialog.isFromUser
            is GithubUpdateDialogState.Error -> dialog.isFromUser || lastFile != null
            else -> true
        }
        if (!show) return
        NkUpdatePage(pageState, lastFile, BuildConfig.VERSION_NAME, onAction)
    }
}