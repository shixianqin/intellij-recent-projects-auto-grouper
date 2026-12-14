# Repository Guidelines

## 项目结构

这是一个 IntelliJ IDEA 平台插件，会按父目录自动整理 Welcome Screen 的 Recent Projects。核心 Kotlin 代码在 `src/main/kotlin/recentprojectgroups/`：`ProjectGroupPlanner` 负责路径分组，`ProjectGroupSyncPlanner` 生成同步计划，`RecentProjectGroupsService` 监听并执行同步。`src/main/java/recentprojectgroups/RecentProjectActions.java` 是跨 IDE 版本 API 调用桥；插件注册在 `src/main/resources/META-INF/plugin.xml`。对应的单元测试位于 `src/test/kotlin/recentprojectgroups/`，文件名与被测类一致并以 `Test` 结尾。构建配置集中在 `build.gradle.kts`、`gradle.properties` 和 Gradle Wrapper 文件中。

## 构建、测试与本地运行

- `./gradlew build`：编译、运行测试并生成插件 JAR（`build/libs/`）。
- `./gradlew test`：仅运行 JUnit 单元测试；提交前必须执行。
- `./gradlew runIde`：启动安装本插件的沙箱 IDEA，用于验证欢迎页分组行为。
- `./gradlew verifyPlugin`：执行插件兼容性校验，发布前运行。

建议使用 JDK 17；Gradle 的 Foojay resolver 可在缺少匹配 JDK 时下载工具链。

## 编码风格

沿用现有 Kotlin 与 Java 风格：四个空格缩进、无制表符、包名使用全小写 `recentprojectgroups`。Kotlin 优先使用 `internal`、空安全类型和小型纯函数；类和对象用 PascalCase，函数与变量用 camelCase。保持跨版本 IntelliJ API 访问集中在 `RecentProjectActions.java`，不要将内部 API 扩散到业务代码。仓库未配置 formatter 或 linter，修改时应与相邻代码的导入顺序、尾随逗号和换行习惯一致。

## 测试要求

为每项分组规则或同步计划变更补充聚焦的 JUnit 4 测试。Kotlin 测试使用 `@Test` 和反引号中的行为描述，例如 ``fun `leaves invalid paths ungrouped`()``。继承 IntelliJ `BasePlatformTestCase` 的平台集成测试遵循其 JUnit 3 `test...` 方法命名约定。优先测试纯规划逻辑；涉及 IDEA 生命周期或最近项目 API 的改动，另以 `runIde` 进行手动验证。

## 提交与 Pull Request

现有历史使用简短的 Conventional Commit 前缀，例如 `fix: restore recent project grouping implementation`；继续使用 `feat:`、`fix:`、`test:` 或 `docs:` 加简洁说明。PR 应说明用户可见行为、列出已执行的 Gradle 命令，并关联相关 issue。改动欢迎页或分组逻辑时，附上运行截图或明确的手动验证步骤；避免提交 `build/`、IDE 沙箱或本地配置文件。
