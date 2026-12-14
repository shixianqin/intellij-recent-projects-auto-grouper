package recentprojectgroups

import com.intellij.ide.ProjectGroup
import com.intellij.ide.RecentProjectsManager
import com.intellij.ide.ReopenProjectAction
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean

/** 按父目录增量调整欢迎页的所有最近项目分组。 */
class RecentProjectGroupsService : Disposable {

    private val home = Path.of(System.getProperty("user.home"))
    private val disposed = AtomicBoolean(false)
    private val syncRequests = SyncRequestCoalescer(
        schedule = { task ->
            ApplicationManager.getApplication().invokeLater(Runnable {
                if (!disposed.get()) task()
            })
        },
        sync = ::doSync,
    )

    init {
        ApplicationManager.getApplication().messageBus
            .connect(this)
            .subscribe(
                RecentProjectsManager.RECENT_PROJECTS_CHANGE_TOPIC,
                object : RecentProjectsManager.RecentProjectsChange {
                    override fun change() {
                        sync()
                    }
                },
            )
    }

    /** 触发一次自动分组；连续请求会合并为一次 EDT 同步。 */
    fun sync() {
        syncRequests.request()
    }

    override fun dispose() {
        disposed.set(true)
    }

    private fun doSync() {
        val manager = RecentProjectsManager.getInstance()
        val projectPaths = RecentProjectActions.get()
            .filterIsInstance<ReopenProjectAction>()
            .map { it.projectPath }
        val groups = manager.groups.associateBy { it.name }
        val desiredGroups = ProjectGroupSyncPlanner.plan(
            projectPaths = projectPaths,
            existingGroupNames = groups.keys,
            home = home,
        )
        reconcileGroups(manager, groups, desiredGroups)
    }

    companion object {
        @JvmStatic
        fun getInstance(): RecentProjectGroupsService =
            ApplicationManager.getApplication().getService(RecentProjectGroupsService::class.java)
    }
}

internal fun reconcileGroups(
    manager: RecentProjectsManager,
    groups: Map<String, ProjectGroup>,
    desiredGroups: Map<String, Set<String>>,
) {
    for ((name, paths) in desiredGroups) {
        val existing = groups[name]
        val pathsToMove = paths - existing?.projects.orEmpty().toSet()
        if (pathsToMove.isEmpty()) continue

        // 旧的 Windows 盘符组名带有前导斜杠，迁移时沿用其展开状态。
        val previous = existing ?: groups.entries.firstOrNull { (oldName, _) ->
            name.getOrNull(1) == ':' && oldName !in desiredGroups && oldName.equals("/$name", ignoreCase = true)
        }?.value
        val wasExpanded = previous?.isExpanded == true
        val target = existing ?: ProjectGroup(name).also(manager::addGroup)
        pathsToMove.forEach { manager.moveProjectToGroup(it, target) }
        // 平台移动项目时会展开目标组。
        if (!wasExpanded) target.setExpanded(false)
    }

    // 移动可能已从其他组移出项目，只清理移动后仍多出的成员。
    for ((name, group) in groups) {
        val desiredPaths = desiredGroups[name]
        for (path in group.projects.toList()) {
            if (path !in desiredPaths.orEmpty()) manager.removeProjectFromGroup(path, group)
        }
        // 清空组后再删除，保留其中项目的最近记录。
        if (desiredPaths == null) manager.removeGroup(group)
    }
}
