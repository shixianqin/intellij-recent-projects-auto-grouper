package recentprojectgroups

import java.io.IOError
import java.nio.file.FileSystem
import java.nio.file.InvalidPathException
import java.nio.file.Path

internal object ProjectGroupPlanner {
    fun normalizePath(path: String, fileSystem: FileSystem): Path? {
        if (path.isBlank()) return null
        return try {
            parsePath(path, fileSystem)?.toAbsolutePath()?.normalize()
        } catch (_: IOError) {
            null
        }
    }

    fun groupName(parent: Path, home: Path): String =
        if (parent.startsWith(home)) {
            "~/" + pathString(home.relativize(parent))
        } else {
            pathString(parent)
        }

    fun groupDirectory(name: String, home: Path): Path? {
        val directory = if (name.startsWith("~/")) {
            parsePath(name.removePrefix("~/"), home.fileSystem)?.let(home::resolve)
        } else {
            parsePath(name, home.fileSystem)?.takeIf { it.isAbsolute }
        }?.normalize() ?: return null
        return directory.takeIf { groupName(it, home) == name }
    }

    private fun parsePath(path: String, fileSystem: FileSystem): Path? =
        try {
            fileSystem.getPath(path)
        } catch (_: InvalidPathException) {
            null
        }

    private fun pathString(path: Path): String = path.toString().replace(path.fileSystem.separator, "/")
}
