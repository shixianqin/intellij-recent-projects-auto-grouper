package recentprojectgroups

import com.intellij.ide.RecentProjectMetaInfo
import com.intellij.ide.RecentProjectsManager
import com.intellij.ide.RecentProjectsManagerBase
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import java.nio.file.Path

class RecentProjectGroupsServiceTest : BasePlatformTestCase() {

    fun testServiceIsDisposable() {
        assertTrue(Disposable::class.java.isAssignableFrom(RecentProjectGroupsService::class.java))
    }

    fun testServiceIsRegistered() {
        assertNotNull(
            ApplicationManager.getApplication().getService(RecentProjectGroupsService::class.java),
        )
    }

    fun testReconcilesGroupsWithoutRecreatingAnUnchangedGroup() {
        val manager = RecentProjectsManager.getInstance() as RecentProjectsManagerBase
        val home = Path.of("/Users/tester").toAbsolutePath()
        val keptGroupName = "~/recent-project-groups-test/kept"
        val oldGroupName = "~/recent-project-groups-test/old"
        val targetGroupName = "~/recent-project-groups-test/new"
        val testPath = home.resolve("recent-project-groups-test").toString()
            .replace(home.fileSystem.separator, "/")
        val keptPaths = listOf(
            "$testPath/kept/a",
            "$testPath/kept/b",
        )
        val movedPath = "$testPath/new/a"
        val addedPath = "$testPath/new/b"
        val removedPath = "$testPath/old/stale"
        val keptGroup = addProjectGroup(manager, keptGroupName, keptPaths)
        val oldGroup = addProjectGroup(
            manager,
            oldGroupName,
            listOf(movedPath, removedPath),
        )
        oldGroup.addProject(keptPaths.first())

        try {
            manager.addRecentPath(removedPath, RecentProjectMetaInfo())
            val groups = manager.groups.associateBy { it.name }
            reconcileGroups(
                manager = manager,
                groups = groups,
                desiredGroups = ProjectGroupSyncPlanner.plan(
                    projectPaths = keptPaths + listOf(movedPath, addedPath, removedPath),
                    existingGroupNames = groups.keys,
                    home = home,
                ),
            )

            val groupsByName = manager.groups.associateBy { it.name }
            assertSame(keptGroup, groupsByName[keptGroupName])
            assertEquals(keptPaths, groupsByName.getValue(keptGroupName).projects)
            assertEquals(
                listOf(movedPath, addedPath),
                groupsByName.getValue(targetGroupName).projects,
            )
            assertFalse(groupsByName.getValue(targetGroupName).isExpanded)
            assertNull(groupsByName[oldGroupName])
            assertTrue(removedPath in manager.getRecentPaths())
        } finally {
            manager.removePath(removedPath)
            manager.groups
                .filter { it.name in setOf(keptGroupName, oldGroupName, targetGroupName) }
                .forEach { group ->
                    group.projects.toList().forEach { projectPath ->
                        manager.removeProjectFromGroup(projectPath, group)
                    }
                    manager.removeGroup(group)
                }
        }
    }

    fun testTakesOverCustomGroupAfterRecentProjectsChange() {
        val manager = RecentProjectsManager.getInstance() as RecentProjectsManagerBase
        val home = Path.of(System.getProperty("user.home")).toAbsolutePath()
        val directory = home.resolve("recent-project-groups-alias-test").toString()
            .replace(home.fileSystem.separator, "/")
        val customGroupName = "Recent Project Groups Test Favorites"
        val groupName = "~/recent-project-groups-alias-test"
        val original = "$directory/a"
        val alias = "$directory/./a"
        val sibling = "$directory/b"
        RecentProjectGroupsService.getInstance()

        val changeTopic = ApplicationManager.getApplication().messageBus
            .syncPublisher(RecentProjectsManager.RECENT_PROJECTS_CHANGE_TOPIC)
        try {
            manager.addRecentPath(original, RecentProjectMetaInfo())
            manager.addRecentPath(alias, RecentProjectMetaInfo())
            addProjectGroup(manager, customGroupName, listOf(original, alias))
            changeTopic.change()
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
            assertFalse(manager.groups.any { it.name == customGroupName })
            assertFalse(manager.groups.any { it.name == groupName })
            assertTrue(manager.getRecentPaths().containsAll(listOf(original, alias)))

            manager.addRecentPath(sibling, RecentProjectMetaInfo())
            addProjectGroup(manager, customGroupName, listOf(sibling))
            changeTopic.change()
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
            assertFalse(manager.groups.any { it.name == customGroupName })
            val members = manager.groups.single { it.name == groupName }.projects
            assertEquals(setOf(original, alias, sibling), members.toSet())
            assertTrue(manager.getRecentPaths().containsAll(listOf(original, alias, sibling)))

            manager.removePath(sibling)
            changeTopic.change()
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
            assertFalse(manager.groups.any { it.name == groupName })
            assertTrue(manager.getRecentPaths().containsAll(listOf(original, alias)))
        } finally {
            listOf(original, alias, sibling).forEach(manager::removePath)
            changeTopic.change()
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
        }
    }

    fun testPreservesExpandedStateWhenMigratingLegacyDriveGroup() {
        val manager = RecentProjectsManager.getInstance()
        val legacyName = "/D:/recent-project-groups-test"
        val groupName = "D:/recent-project-groups-test"
        val paths = listOf("$groupName/a", "$groupName/b")
        addProjectGroup(manager, legacyName, paths).setExpanded(true)

        try {
            reconcileGroups(
                manager = manager,
                groups = manager.groups.associateBy { it.name },
                desiredGroups = mapOf(groupName to paths.toSet()),
            )

            assertFalse(manager.groups.any { it.name == legacyName })
            val group = manager.groups.single { it.name == groupName }
            assertEquals(paths, group.projects)
            assertTrue(group.isExpanded)
        } finally {
            manager.groups.filter { it.name == groupName || it.name == legacyName }.forEach { group ->
                group.projects.toList().forEach { manager.removeProjectFromGroup(it, group) }
                manager.removeGroup(group)
            }
        }
    }

    fun testKeepsExistingTargetGroupCollapsedWhileClearingIncorrectMemberships() {
        val manager = RecentProjectsManager.getInstance()
        val groupName = "/tmp/recent-project-groups-test/existing-target"
        val otherName = "/tmp/recent-project-groups-test/other"
        val existingPath = "$groupName/a"
        val movedPath = "$groupName/b"
        val otherPaths = listOf("$otherName/a", "$otherName/b")
        val group = addProjectGroup(manager, groupName, listOf(existingPath))
        group.setExpanded(false)
        val other = addProjectGroup(manager, otherName, otherPaths + movedPath)
        other.addProject(existingPath)
        other.addProject("$otherName/stale")

        try {
            reconcileGroups(
                manager = manager,
                groups = manager.groups.associateBy { it.name },
                desiredGroups = mapOf(
                    groupName to setOf(movedPath, existingPath),
                    otherName to otherPaths.toSet(),
                ),
            )

            val resultingGroup = manager.groups.single { it.name == groupName }
            assertSame(group, resultingGroup)
            assertEquals(listOf(existingPath, movedPath), resultingGroup.projects)
            assertFalse(resultingGroup.isExpanded)
            assertSame(other, manager.groups.single { it.name == otherName })
            assertEquals(otherPaths, other.projects)
        } finally {
            manager.groups
                .filter { it.name == groupName || it.name == otherName }
                .forEach { existingGroup ->
                    existingGroup.projects.toList().forEach { projectPath ->
                        manager.removeProjectFromGroup(projectPath, existingGroup)
                    }
                    manager.removeGroup(existingGroup)
                }
        }
    }
}

private fun addProjectGroup(
    manager: RecentProjectsManager,
    name: String,
    paths: List<String>,
) = com.intellij.ide.ProjectGroup(name).also { group ->
    manager.addGroup(group)
    paths.forEach { manager.moveProjectToGroup(it, group) }
}
