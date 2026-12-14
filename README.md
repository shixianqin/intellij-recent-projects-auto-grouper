# Recent Projects Auto Grouper

IntelliJ IDEA 插件：把欢迎页 **Recent Projects**（最近打开项目）列表按文件夹**自动分组**。

## 原理

不修改欢迎页 UI。IDEA 自 2020.2 起欢迎页原生支持 **Project Group**（数据持久化在
`recentProjects.xml`）。启用后，插件接管欢迎页的所有最近项目分组，包括手动创建的组。

- 按项目目录的**直接父目录**分组。主目录内显示为 `~/...`，主目录外显示为绝对路径，例如 Windows 上的 `D:/work`。
- 同一父目录至少有两个不同项目时才保留分组。规范化后相同的路径只计一次，已有的各条记录都归入同一组。
- 每次最近项目变化都会增量检查：正确的自动组保持不动，只移动未分组或归属错误的项目；
- 同步会解散与规则不符的组。项目按父目录重新归组，单独的项目留在未分组列表。
- 同步保留已有组的展开或折叠状态，新建自动组默认折叠；
- 不检查或移除失效项目，所有最近项目记录都参与分组计算。

## 使用到的公开 API（对照 intellij-community master 源码核实）

| API | 用途 |
|---|---|
| `com.intellij.ide.RecentProjectsManager#getInstance()` | 入口 |
| `RecentProjectsManager#addGroup(ProjectGroup)` / `moveProjectToGroup(path, group)` / `removeProjectFromGroup(path, group)` / `removeGroup(group)` | 增量维护自动组 |
| `RecentProjectsManager.RECENT_PROJECTS_CHANGE_TOPIC` | 监听最近项目变化（EDT 回调） |
| `com.intellij.ide.ProjectGroup` | `ProjectGroup(name)` |
| `com.intellij.ide.ReopenProjectAction#getProjectPath()` | 从 `RecentProjectListActionProvider#getActions(false, false)` 提取项目路径 |

## 工程结构

```text
src/main/
├── kotlin/recentprojectgroups/
│   ├── ProjectGroupPlanner.kt        # 路径规范化与组名转换
│   ├── ProjectGroupSyncPlanner.kt    # 根据两项目门槛计算目标分组
│   ├── RecentProjectGroupsService.kt # 核心：监听变更并增量同步自动组
│   ├── RecentProjectGroupsStartupListener.kt # 应用启动后的首次同步
│   └── SyncRequestCoalescer.kt       # 合并连续同步请求
├── java/recentprojectgroups/
│   └── RecentProjectActions.java     # 最近项目 API 的跨版本调用桥
└── resources/META-INF/plugin.xml     # 插件注册（应用生命周期监听器）
```

构建骨架取自官方 [intellij-platform-plugin-template](https://github.com/JetBrains/intellij-platform-plugin-template)
main 分支：Kotlin 2.1.20、`org.jetbrains.intellij.platform` Gradle 插件 2.16.0、Gradle 9.5.0、
目标 IDE `intellijIdeaCommunity("2025.2.6.2")`、`sinceBuild = 243`（IDEA 2024.3+）。

## 构建 / 运行

需要 JDK（建议 17；项目配置了 foojay resolver，未装 JDK 时 Gradle 会自动下载）：

```bash
./gradlew build          # 构建插件（产出 build/libs/*.jar）
./gradlew runIde         # 启动一个带本插件的 IDE 沙箱实例
./gradlew verifyPlugin   # 插件市场兼容性校验
```

装好后打开欢迎页 → 左下角 **Welcome options**，确认分组已出现；可在 **Settings → Appearance
& Behavior → System Settings** 的 recent projects 列表中核对 `recentProjects.xml` 中生成的组。

## 自定义分组规则

默认按**父目录路径**分组（`ProjectGroupPlanner#groupName`）。例如
`~/AI-Playground/a` 和 `~/AI-Playground/b` 会归入 `~/AI-Playground`。想改成按路径第 N 级、
git remote 组织名等，只需替换 `groupName()` 的实现。

## 已知限制

- 2025.x 新版欢迎页项目树（`welcomeScreen.recentProjects`）为 `@Internal` API，本插件刻意不依赖。
