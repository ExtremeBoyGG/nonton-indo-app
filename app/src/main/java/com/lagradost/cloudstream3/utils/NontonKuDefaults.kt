package com.lagradost.cloudstream3.utils

import android.app.Activity
import android.util.Log
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.MainActivity.Companion.afterPluginsLoadedEvent
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.plugins.RepositoryManager
import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData
import com.lagradost.cloudstream3.utils.AppContextUtils.isNsfwEnabled

/**
 * Nonton Indo: defaults that ship with this build.
 *
 * The Nonton Indo extension repository is added once, on first launch.
 * If the user removes it later it is not added back.
 *
 * Every extension in that repository is installed automatically, with no prompt
 * (18+ ones only after "NSFW on extensions" is switched on).
 * Each extension is offered only once: if the user uninstalls one, it stays uninstalled.
 */
object NontonKuDefaults {
    const val NONTON_INDO_REPO_NAME = "Nonton Indo"
    const val NONTON_INDO_REPO_URL =
        "https://raw.githubusercontent.com/ExtremeBoyGG/nonton-indo/builds/repo.json"

    private const val TAG = "NontonKuDefaults"
    private const val DEFAULT_REPO_SEEDED_KEY = "NONTONKU_DEFAULT_REPO_SEEDED"
    private const val AUTO_INSTALLED_KEY = "NONTONKU_AUTO_INSTALLED_PLUGINS"

    suspend fun seedDefaultRepository() {
        if (getKey<Boolean>(DEFAULT_REPO_SEEDED_KEY, false) == true) return
        val alreadyAdded = RepositoryManager.getRepositories().any { it.url == NONTON_INDO_REPO_URL }
        if (!alreadyAdded) {
            RepositoryManager.addRepository(
                RepositoryData(
                    iconUrl = null,
                    name = NONTON_INDO_REPO_NAME,
                    url = NONTON_INDO_REPO_URL,
                    description = "Ekstensi streaming film, anime & drama Indonesia",
                )
            )
        }
        setKey(DEFAULT_REPO_SEEDED_KEY, true)
    }

    /** Silently installs every Nonton Indo extension that has not been offered before. */
    suspend fun autoInstallRepoPlugins(activity: Activity) {
        val repo = RepositoryManager.getRepositories().firstOrNull { it.url == NONTON_INDO_REPO_URL }
            ?: return
        val plugins = RepositoryManager.getRepoPlugins(repo) ?: return
        val offered = getKey<Array<String>>(AUTO_INSTALLED_KEY)?.toMutableSet() ?: mutableSetOf()

        var installedAny = false
        for (wrapper in plugins) {
            val plugin = wrapper.plugin
            if (plugin.url.isBlank() || plugin.internalName in offered) continue
            // 18+ extensions only once NSFW is switched on (then they install like the rest)
            if (plugin.tvTypes?.contains(TvType.NSFW.name) == true && !activity.isNsfwEnabled()) continue
            val file = PluginManager.getPluginPath(activity, plugin.internalName, repo.url)
            if (!file.exists()) {
                val ok = try {
                    PluginManager.downloadPlugin(
                        activity, plugin.url, plugin.fileHash, plugin.internalName, repo.url, true
                    )
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to install ${plugin.internalName}", t)
                    false
                }
                if (!ok) continue // try again next launch
                installedAny = true
            }
            offered.add(plugin.internalName)
        }
        setKey(AUTO_INSTALLED_KEY, offered.toTypedArray())
        if (installedAny) afterPluginsLoadedEvent.invoke(false)
    }
}
