# Modular Routers for Minecraft 1.7.10

[Modular Routers](https://github.com/desht/ModularRouters) 1.12.2-3.3.0-33 的非官方 1.7.10 移植版（由GPT-6.2-Astra Ultra Fast 移植）。

物品路由器：一个方块 + 一组可插拔模块，按顺序对相邻容器、世界方块和玩家背包做物品/流体搬运。
支持抽取、发送（Mk1–Mk3）、分拣、虚空、放掷、放置、破坏、销毁、检测、投掷、玩家背包、造桥、流体、接收等模块，
以及速度 / 堆叠 / 范围 / 安全 / 伪装 / 同步 / 流体传输 / 消声 / 爆炸升级与批量物品、Mod 分拣、正则、检测过滤器。

- modid：`modularrouters`
- 版本：`1.7.10-1.1.0`
- 依赖：无硬依赖；可选 Waila、NEI（配方页）

## 构建

需要 JDK 17 及以上启动 Gradle，JDK 8 用于编译（rfGradle 自动安装 toolchain 已关闭）：

```powershell
# 方式一：环境变量 + 脚本
$env:GRADLE_EXE   = 'D:\path\to\gradle-8.14.5\bin\gradle.bat'
$env:JAVA8_HOME   = 'D:\path\to\jdk8'
$env:JAVA17_HOME  = 'D:\path\to\jdk17'
pwsh tools\Build.ps1
```

```bash
# 方式二：直接调用 Gradle
JAVA_HOME=/path/to/jdk-17 JAVA8_HOME=/path/to/jdk-8 \
  gradle -Porg.gradle.java.installations.fromEnv=JAVA8_HOME,JAVA17_HOME reobfJar
```

产物在 `build/libs/modular-routers-1.7.10-1.1.0.jar`。

## 目录

| 路径 | 说明 |
|---|---|
| `src/main/java/me/desht/modularrouters/legacy` | 主体实现（方块、TE、GUI、模块、升级、过滤器、配方、Waila/NEI 适配） |
| `src/compileOnlyWaila` | 仅编译期使用的 Waila 描述符，运行期由 Waila 提供 API |
| `src/main/resources` | 语言文件、贴图、音效、`mcmod.info` 与许可证文本 |
| `tools` | 构建脚本与集成测试探针（专用服务器 smoke、客户端 GUI 探针、配方查看探针） |

## 许可证

MIT，与上游相同，全文见 [LICENSE](LICENSE)。指南书实现源自 Guide-API（MIT，© TehNut），
许可证文本见 `src/main/resources/LICENSE-GuideAPI.txt`。原模组作者：Des Herriott。
