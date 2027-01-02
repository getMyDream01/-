# 悦听 · NovelDesk

一款自用的 Android 本地小说阅读器，Kotlin Multiplatform + Compose Multiplatform 实现。
主打纯阅读体验：多格式本地书导入、按需解析、书架分组与阅读排版、听书与离线词典，不做编辑、草稿与写回。

> 应用名「悦听」，包名 `com.king.novels`；当前版本 `3.42.45`（versionCode 252）。

## 功能特性

- **多格式本地书**：txt / md / epub / mobi / azw / azw3 / prc / pdb / docx / fb2 / html / rtf / pdf / cbz。
- **懒加载导入**：原文件留在磁盘，导入时只解析目录骨架，章节按需从原文件解析；分组/改名/移书只做目录映射，不复制书籍、不碰外部目录。
- **书架**：网格 / 列表 / 3D 桌面三种形态，分组映射、搜索、编辑；封面一本一本并行拉取。
- **阅读排版**：分页位图与卷轴两种渲染，纸色主题、字体、字号、行距、页眉页脚可自定义；目录、书签、笔记、划线、书内链接与锚点跳转。
- **听书**：TTS 朗读、独立音乐播放，可拖拽吸附的悬浮迷你胶囊。
- **工具**：阅读统计、离线词典（下载成品词包）、应用锁与私密书架。
- **本地同步**：配套 `:server` Ktor 服务，提供本机/局域网内的书籍枚举、封面、章节读取与导入上传。

## 技术栈

| 项 | 版本 / 说明 |
|---|---|
| Kotlin | 2.4.20，JVM Target 17 |
| Compose Multiplatform | 1.13.0（runtime / foundation / material3 / animation / material-icons-extended） |
| Android Gradle Plugin | 9.5.3，minSdk 26，targetSdk 35，compileSdk 37 |
| 协程 / 序列化 / 时间 | kotlinx-coroutines 1.10.2，kotlinx-serialization-json 1.13.0，kotlinx-datetime 0.7.1 |
| Ktor | 3.6.3（client 与 server Netty） |
| HTML 解析 | jsoup 1.16.2（androidMain，DOM 遍历富文本与样式） |

## 模块结构

```
NovelDesk/
├── shared/                 # :shared 共享模块
│   └── src/
│       ├── commonMain/     # 阅读器 UI、解析、状态、数据模型（与平台无关）
│       │   └── kotlin/com/king/novels/
│       │       ├── mobi/  # mobi/azw3 解析、解压（HUFF/CDIC）与实体处理
│       │       └── …       # App/Reader/Paged/书架/主题/听书/笔记/音乐/统计等
│       └── androidMain/    # 平台实现：jsoup DOM、缓存、平台资源与字体/主题
├── androidApp/             # :androidApp Android 应用壳：Manifest、启动图标、打包入口
├── server/                 # :server Ktor Netty 本地 HTTP 服务（健康检查/枚举/封面/章节/导入）
├── dict/                   # 离线词典成品 JSON（zh-common / zh-ci / en-zh）
├── tools/dict/             # 词典词包转换、统计脚本与流程说明（README.md）
├── design/                 # 界面设计稿截图
└── sample/                 # 测试样本
```

## 构建运行

```bash
# Debug 安装包
./gradlew :androidApp:assembleDebug

# Release 混淆包（R8 + shrinkResources，复用 debug 签名供自测）
./gradlew :androidApp:assembleRelease

# 本地同步服务（默认 0.0.0.0:8090，可由环境变量覆盖端口与书根目录）
./gradlew :server:run
```

产物目录：`androidApp/build/outputs/apk/`。

## 词典与数据协议

离线词包由 `tools/dict/` 脚本把上游开源词典转成成品 JSON，App 端只下载成品并按 `dictCatalog()` 回填的地址、大小、词条数安装。

- 汉语常用词：[mapull/chinese-dictionary](https://github.com/mapull/chinese-dictionary)（MIT）、[pwxcoo/chinese-xinhua](https://github.com/pwxcoo/chinese-xinhua)（MIT）
- 英汉词典：[skywind3000/ECDICT](https://github.com/b40yd/ECDICT)（CC-BY-4.0）

转换流程、字段约定与回填步骤见 [tools/dict/README.md](tools/dict/README.md)。

## 说明

- 本项目为个人自用学习项目，**不内置、不分发任何书籍**，请自行准备合法可读的文本文件。
- UI 与解析链路参考了 Legado、Lumi 等开源阅读器的实现范式；具体设计对照以工程内台账 `TASKS.md` 为准。
