package recentprojectgroups

import com.intellij.ide.AppLifecycleListener
import com.intellij.ide.plugins.DynamicPluginListener
import com.intellij.ide.plugins.IdeaPluginDescriptor

class RecentProjectGroupsStartupListener internal constructor(
    private val sync: () -> Unit = { RecentProjectGroupsService.getInstance().sync() },
) : AppLifecycleListener, DynamicPluginListener {
    override fun appFrameCreated(commandLineArgs: List<String>) {
        sync()
    }

    override fun pluginLoaded(pluginDescriptor: IdeaPluginDescriptor) {
        if (pluginDescriptor.pluginId.idString == PLUGIN_ID) sync()
    }

    private companion object {
        const val PLUGIN_ID = "recent-project-groups"
    }
}
