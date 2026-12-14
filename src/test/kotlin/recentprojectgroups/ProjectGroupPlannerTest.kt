package recentprojectgroups

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.nio.file.FileSystems
import java.nio.file.Path

class ProjectGroupPlannerTest {
    private val home = Path.of("/Users/tester").toAbsolutePath()

    private fun groupName(projectPath: String, home: Path = this.home): String? =
        ProjectGroupPlanner.normalizePath(projectPath, home.fileSystem)?.parent?.let {
            ProjectGroupPlanner.groupName(it, home)
        }

    @Test
    fun `uses parent directories as automatic group names`() {
        assertEquals(
            "~/AI-Playground",
            groupName("/Users/tester/AI-Playground/a"),
        )
        assertEquals(
            "~/AI-Playground/mobile",
            groupName("/Users/tester/AI-Playground/mobile/a"),
        )
        assertEquals("~/", groupName("/Users/tester/a"))
        assertEquals(
            home.root.resolve("Volumes/work/client").toString().replace(home.fileSystem.separator, "/"),
            groupName("/Volumes/work/client/a"),
        )
    }

    @Test
    fun `preserves a literal backslash in a POSIX directory name`() {
        assumeTrue(FileSystems.getDefault().separator == "/")

        assertEquals(
            "~/team\\design",
            groupName("/Users/tester/team\\design/a"),
        )
        assertEquals(
            "~/team/design",
            groupName("/Users/tester/team/design/b"),
        )
    }

    @Test
    fun `leaves invalid or parentless paths ungrouped`() {
        assertNull(groupName("\u0000invalid"))
        assertNull(groupName(""))
        assertNull(groupName(home.root.toString()))
    }

    @Test
    fun `resolves group labels that match a parent directory`() {
        assertEquals(home, ProjectGroupPlanner.groupDirectory("~/", home))
        assertEquals(
            home.resolve("AI-Playground"),
            ProjectGroupPlanner.groupDirectory("~/AI-Playground", home),
        )
        assertNull(ProjectGroupPlanner.groupDirectory("Favorites", home))
    }

    @Test
    fun `uses a native absolute group name for Windows drives and network shares`() {
        assumeTrue(home.fileSystem.separator == "\\")
        val windowsHome = Path.of("C:/Users/tester")

        assertEquals("D:/work", groupName("D:/work/a", windowsHome))
        assertEquals("//server/share/work", groupName("//server/share/work/a", windowsHome))
        assertEquals(Path.of("D:/work"), ProjectGroupPlanner.groupDirectory("D:/work", windowsHome))
        assertNull(ProjectGroupPlanner.groupDirectory("/D:/work", windowsHome))
    }
}
