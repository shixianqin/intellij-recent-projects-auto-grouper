package recentprojectgroups

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.nio.file.Path

class ProjectGroupSyncPlannerTest {
    private val home = Path.of("/Users/tester")
    private val a = "/Users/tester/work/a"
    private val b = "/Users/tester/work/b"

    @Test
    fun `groups only siblings with at least two recent projects`() {
        val c = "/Users/tester/work/nested/c"
        val d = "/Users/tester/work/nested/d"
        val singleton = "/Users/tester/other/singleton"

        assertEquals(
            mapOf("~/work" to setOf(a, b), "~/work/nested" to setOf(c, d)),
            ProjectGroupSyncPlanner.plan(listOf(a, c, b, singleton, d), emptySet(), home),
        )
    }

    @Test
    fun `counts path aliases once and groups all recent entries`() {
        val alias = "/Users/tester/work/./a"

        assertEquals(
            emptyMap<String, Set<String>>(),
            ProjectGroupSyncPlanner.plan(listOf(a, a, alias), emptySet(), home),
        )
        assertEquals(
            mapOf("~/work" to setOf(a, alias, b)),
            ProjectGroupSyncPlanner.plan(listOf(a, a, alias, b), setOf("~/work"), home),
        )
    }

    @Test
    fun `replaces custom and obsolete groups with the desired membership`() {
        val alias = "/Users/tester/work/./a"
        val singleton = "/Users/tester/old/c"

        assertEquals(
            mapOf("~/work" to setOf(alias, b)),
            ProjectGroupSyncPlanner.plan(
                projectPaths = listOf(alias, b, singleton),
                existingGroupNames = setOf("Favorites", "~/old", "~/empty"),
                home = home,
            ),
        )
    }

    @Test
    fun `omits a group when only one member is still recent`() {
        assertEquals(
            emptyMap<String, Set<String>>(),
            ProjectGroupSyncPlanner.plan(listOf(a), setOf("~/work"), home),
        )
    }

    @Test
    fun `reuses a Windows group when recent paths differ in case`() {
        assumeTrue(home.fileSystem.separator == "\\")
        val projects = listOf("D:/WORK/a", "D:/work/b")
        val groupName = "D:/Work"

        assertEquals(
            mapOf(groupName to projects.toSet()),
            ProjectGroupSyncPlanner.plan(projects, setOf(groupName), Path.of("C:/Users/tester")),
        )
    }

    @Test
    fun `migrates a legacy Windows drive group name`() {
        assumeTrue(home.fileSystem.separator == "\\")
        val projects = listOf("D:/work/a", "D:/work/b")
        assertEquals(
            mapOf("D:/work" to projects.toSet()),
            ProjectGroupSyncPlanner.plan(projects, setOf("/D:/work"), Path.of("C:/Users/tester")),
        )
    }
}
