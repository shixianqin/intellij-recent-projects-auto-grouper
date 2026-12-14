package recentprojectgroups

import java.nio.file.Path

internal object ProjectGroupSyncPlanner {
    fun plan(
        projectPaths: List<String>,
        existingGroupNames: Set<String>,
        home: Path,
    ): Map<String, Set<String>> {
        val normalizedHome = home.toAbsolutePath().normalize()
        val existingNamesByParent = existingGroupNames.mapNotNull { name ->
            ProjectGroupPlanner.groupDirectory(name, normalizedHome)?.let { it to name }
        }.toMap()

        val aliasesByPath = projectPaths.asSequence()
            .mapNotNull { projectPath ->
                val path = ProjectGroupPlanner.normalizePath(projectPath, normalizedHome.fileSystem)
                path?.takeIf { it.parent != null }?.let { it to projectPath }
            }
            .groupBy({ it.first }, { it.second })

        return buildMap {
            for ((parent, projects) in aliasesByPath.entries.groupBy { it.key.parent }) {
                if (projects.size < 2) continue
                val name = existingNamesByParent[parent] ?: ProjectGroupPlanner.groupName(parent, normalizedHome)
                // IDEA 按原始路径匹配组成员，已存在的每条记录都要归组。
                put(name, projects.flatMapTo(linkedSetOf()) { it.value })
            }
        }
    }
}
