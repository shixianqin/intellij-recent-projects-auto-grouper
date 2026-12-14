package recentprojectgroups

import com.intellij.ide.AppLifecycleListener
import com.intellij.ide.plugins.DynamicPluginListener
import com.intellij.ide.plugins.IdeaPluginDescriptor
import com.intellij.openapi.extensions.PluginId
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy
import javax.xml.parsers.DocumentBuilderFactory

class RecentProjectGroupsStartupListenerTest {

    @Test
    fun `syncs after application startup`() {
        var syncCount = 0
        val listener = RecentProjectGroupsStartupListener { syncCount++ }

        listener.appFrameCreated(emptyList())

        assertEquals(1, syncCount)
    }

    @Test
    fun `syncs when this plugin is loaded dynamically`() {
        var syncCount = 0
        val listener = RecentProjectGroupsStartupListener { syncCount++ }

        listener.pluginLoaded(pluginDescriptor("recent-project-groups"))
        listener.pluginLoaded(pluginDescriptor("another-plugin"))

        assertEquals(1, syncCount)
    }

    @Test
    fun `registers startup and dynamic plugin listeners`() {
        val pluginXml = requireNotNull(
            javaClass.classLoader.getResourceAsStream("META-INF/plugin.xml"),
        )
        val document = pluginXml.use { input ->
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(input)
        }
        val listeners = document.getElementsByTagName("listener")
        val topics = (0 until listeners.length).map { index ->
            listeners.item(index).attributes.getNamedItem("topic").nodeValue
        }

        assertEquals(
            setOf(
                AppLifecycleListener::class.java.name,
                DynamicPluginListener::class.java.name,
            ),
            topics.toSet(),
        )
    }

    private fun pluginDescriptor(id: String): IdeaPluginDescriptor =
        Proxy.newProxyInstance(
            IdeaPluginDescriptor::class.java.classLoader,
            arrayOf(IdeaPluginDescriptor::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getPluginId" -> PluginId.getId(id)
                else -> error("Unexpected IdeaPluginDescriptor call: ${method.name}")
            }
        } as IdeaPluginDescriptor
}
