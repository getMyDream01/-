# 烬读天下 · 任务清单（更新于 2026-12-30 晚）

对照范例：HapeLee/legado-with-MD3（模拟器包名 io.legato.kazusa）。
状态：[ ] 未开始 / [~] 进行中 / [x] 已完成 / [!] 待决策或受阻

## 一、本轮新需求（记事本 7 条）

- [x] **1. 空书架去提示**：书库无书时不再显示空态引导提示；搜索无结果提示保留。
  - 落点：App.kt `LibraryPage`，`novels.isEmpty()` 分支已去掉 EmptyHint，仅 `novels.isNotEmpty()` 才渲染列表。

- [ ] **2. 顶部导航滚动联动动画**：tab 页顶部导航风格统一——默认文字占位（"书架"），内容上滑时文字占位缓缓淡出，真正导航栏作为遮罩渐入；文字、按钮、位置都按范例重构。
  - 对照：范例书架顶部大标题 + 右上搜索/三点；滚动时顶栏遮罩渐显。
  - 位置：App.kt 书架标题行（约 1655 起）+ 搜索胶囊绝对定位层。
  - 待办：先截范例滚动过程中标题/遮罩状态变化，再动动画阈值。

- [x] **3. 音乐页"更多"按钮风格统一**：音乐页更多钮由「文字 ⋮ + 阴影 + 渐变底 + 圆描边」改为与书架一致的「pill 形 Jin.card 底 + MoreVert 20dp 图标」，无阴影/渐变/描边。
  - 落点：Music.kt `MoreDot`。

- [ ] **4. 组件对照盘点（出图 + 命名）**：通读自家阅读页/书架/设置全部组件，对照范例逐项截图，标注组件名与现状，形成对照表，供后续逐条提示修改。
  - 产出：组件对照清单（截图 + 组件名 + 对应范例组件 + 差异）。

- [~] **5. 进入书架卡顿优化**
  - [x] 首次使用默认进经典书架（`DeskMode` 默认值 desk → classic）；进入哪台形态由持久化 `deskMode` 决定。
  - [ ] 避免同时渲染 3D 与经典两套：当前 `when` 分支互斥，静态上不双组合；仍需装机复现卡顿，确认是否有哪一侧在后台预烘位图/预排版，再决定懒加载或按需组合。

- [x] **6. 二级页左右滑动异常**：二级面板（目录/书签/笔记/设置等）出现可左右滑动的异常，锁定纵向滚动、禁止横向误触。
  - 已复现：目录浮层打开后，在面板中部左右拖动会穿透到正文翻页层——左滑关闭目录并翻到下一章（简介→第0章），右滑回上一章；书签/搜索/听书板同理。
  - 根因：PagedReader/ContinuousReader 的翻页、滚动手势只认 `panelOpen`（工具条 chrome），目录/书签等浮层打开时 `chrome` 已被收起，手势未锁，水平拖拽未被浮层遮罩消费，落到下层正文。
  - ~~**阻塞（VerifyError）**~~ **已解除（2026-12-31 晚）**：ReaderScreen 寄存器已降到 231（见下"实测结果"），装机点开书/弹菜单均不瞬退。现可继续落地浮层手势锁定：把 `panelUp` 从 ReaderScreen 传给 PagedReader/ContinuousReader。
  - 子组件侧口子已预留：`PagedReader` 加了 `floatingUp: Boolean = false`（默认 false，行为不变），`lock = panelOpen || floatingUp`，点击/拖动条件已留 `!floatingUp`；待 ReaderScreen 解临界后接线。
  - **前置路线**：先按经验把 ReaderScreen 拆分——浮层/动作卡区块抽成独立 @Composable、状态收进 holder 对象，把主方法寄存器与类型冲突压下来；再在调用点传 `floatingUp = panelUp`，并给 ContinuousReader 补对称锁定。未拆完前不要在 ReaderScreen 主闭包加任何 remember/局部 val/实参。
  - **2026-12-31 实测（debug 基线）**：ReaderScreen dexdump `registers=269`。把目录面板 130 行内联代码抽成顶层 `ChaptersPanel` 后仍 `270`，**单抽区块不降寄存器**——印证经验：状态 remember 槽位留在主闭包，抽走 UI 块不释放峰值。
  - **唯一有效路径**：把共享状态收进 `ReaderHolder`（普通类持 MutableState，主方法 `remember(bookId,index){Holder(...)}`），主方法只剩编排 + 调用子组件；effect 群与各大块再拆成小 @Composable。
  - **改名风险点（受控替换时必须排除）**：`page` 既是状态又是多处命名参数名（`page = it`、`page = page`）和 `Read.page / sel.page / localP.page` 字段访问；`seek` 需排除 `Read.seek(...)`；`label` 是死写状态（存了不读，直接删，不进 Holder）；`pull` 是派生 `animateFloatAsState` 结果（留主方法，不进 Holder）；`cur` 基本是状态引用，但注释行不替换。派生局部（chapter/pages/marks/title/bookName/metrics/curFrac/listenBook 等）留在主方法。
  - **验证闭环已打通（2026-12-31 复测）**：样本在 `/sdcard/Download/books/`，经典书架 ⋮ → 添加与书单 → 文件夹（读授权目录）→ USE THIS FOLDER → ALLOW，一次导入 10 本入库。点开书可复测。
  - **2026-12-31 实测确认 VerifyError 复现**：当前源码基线装机后点开书即退回桌面；App 兜底页记录 `java.lang.VerifyError: Verifier rejected class ReaderKt: ReaderScreen(...) [0x4D43] copy1 v115<-v266 type=Reference: MutableState cat=1`，触发点 `App.kt:1276 → 1261`。dexdump 实测 `ReaderKt.ReaderScreen registers=269`（>255 即被拒）。
  - **自家高寄存器方法清单（其余为 material3 库，不动）**：ReaderKt.ReaderScreen 269（必拆）；AppKt$BookGrid$1.invoke 227；AppKt.LibScreen 222；ReaderKt.TtsSettingsSheet 205。目标：ReaderScreen 降到 ≤245。
  - **状态分类（进 Holder / 留主方法 / 删）**：
    - 进 ReaderHolder（跨块共享可变状态）：meta, cur, page, loaded, loadErr, wantLast, pickSel, selClear, titlePick, scrollPick, chrome, sizePx, percent, turnTick, turnDir, markVer, showMarks, showSearch, searchInit, seek, retry, lastRetry, ttsBoard, tip, tipTick, showLinks, showChapters, pullTo, pulling。
    - 删（只写不读死状态）：label（328 声明 + 588 写入）、ttsVoiceList（347）、rateTick（348）。注意 632 `label="pullDown"` 是 animateFloatAsState 命名参数，勿删。
    - 留主方法（派生只读/一次性）：scope, measurer, density, chapter, pages, marks, markedHere, title, bookName, curFrac, listenBook, metrics, edgeNextPage/PrevPage, pageLinks, bgBmp, bgFilter, paper, ink, bgPath, pull(动画派生), pullNeed/pullCap, volumeOn, curS/pageS/pagesS/pctS, uriHandler, pageCache, laidOut, jumpTo。
  - **拆分步骤**：① 删三个死状态；② 建 `ReaderHolder` 普通类持 mutableStateOf 字段，主方法 `remember(bookId,index){Holder(...)}`，引用点改 `h.xxx`；③ 大 UI 块（目录面板/顶栏/底栏/动作卡×3/页眉页脚 Canvas/划线 Canvas/TTS 高亮 Canvas）连块内 remember 抽成子 Composable，参数传 holder + 派生值 + 回调；④ 每步 compileDebugKotlin 过 + dexdump 量寄存器；最后装机点开书验证不瞬退。
  - 备份：会话目录 `Reader.baseline.kt`（当前可编译基线 2393 行）。
  - **2026-12-31 实测（再印证经验）**：删 3 个死状态 269→268；把目录面板 130 行连块内 cnq/cnDesc/hits 抽成顶层 `ReaderChaptersPanel` 后 268→270（不降反升）。纯抽 UI 块无效，状态槽位仍留在主闭包、子组件调用又多传实参槽。**确认唯一路径是状态整体迁入 ReaderHolder**，不能再走纯抽块路线。
  - **主方法内状态引用计数（含定义行，Reader.kt）**：cur 99、page 59、meta 40、loaded 30、chrome 17、tip 16、sizePx 12、loadErr 9、pickSel 9、titlePick 9、scrollPick 8、markVer 8、tipTick 8、wantLast 7、selClear 7、seek 6、retry 6、percent 5、showMarks 5、showSearch 5、showChapters 5、turnDir 5、pullTo 5、turnTick 4、ttsBoard 4、showLinks 4、pulling 4、searchInit 3、lastRetry 3。注意 `page` 兼作 PagedReader/ContinuousReader 命名参数与 `Read.page/sel.page/localP.page` 字段访问，`seek` 排除 `Read.seek(...)`，迁移时逐处核对不可盲替换。
  - **当前停点（2026-12-31 晚，已接入完成并装机验证）**：28 个跨块状态整体迁入 `ReaderHolder`，主方法 `val h = remember(bookId, index) { ReaderHolder(bookId, index, chapters) }`，旧 `var x by remember` 声明全部删除；主方法引用统一 `h.<field>.value`（`loaded` 为 SnapshotStateMap 无 `.value`，直接 `h.loaded[ci]`）。`compileDebugKotlin` / `assembleDebug` 均通过。
  - **实测结果（2026-12-31 晚 dexdump）**：`ReaderKt.ReaderScreen` 寄存器 **269 → 231**（目标 ≤245 达成，留有余量）。其余自家高寄存器方法：AppKt$BookGrid$1 227、AppKt.LibScreen 222、ReaderKt.TtsSettingsSheet 205（均 <255，不阻塞，后续顺手拆）。
  - **装机验证（emulator-5554，debug）**：清掉旧崩溃记录后进书架 → 点开第 1 本（系统任务太难，1/676）正文/页眉页脚正常；点中部调出顶/底栏（目录/听书/设置/夜间/书签）渲染正常；logcat 无 VerifyError/FATAL/AndroidRuntime。瞬退阻塞解除。
  - 待办：剩余 UI 块（顶栏/底栏/动作卡×3/三处 Canvas）可再抽成顶层子组件进一步降寄存器；高寄存器三方法后续顺手拆。
  - **浮层手势锁定已闭环（2026-12-31 复测）**：`panelUp = showChapters||showMarks||showSearch||ttsBoard` 前置到主方法派生区，PagedReader/ContinuousReader 调用均传 `floatingUp = panelUp`；两侧 `locked = panelOpen || floatingUp`：Paged 长按/Move 识别/抬手点按/抬手翻页全判 lock，Continuous `userScrollEnabled=!locked`、点按/长按判 `!locked`，listState 按 bookId 重建。
  - 附带修复：目录/书签/搜索列表项原 `Modifier.clickable` 在快速横滑时中间 Move 事件被批量分发、只收 down/up，落点被当点按误触跳章。抽共享 `Modifier.thresholdTap`（UiKit.kt，默认 24dp 阈值，抬手按落点—抬手位置直接比对，不依赖中间 Move），三处列表项接入。
  - 实测（emulator-5554）：Paged 目录开着遮罩区横滑正文不翻页；列表区横滑不再跳章、正常点按仍能跳转；卷轴模式目录开着遮罩垂直滑正文不滚动不换章。logcat 无 gesture 起手/换章记录。改动后 ReaderScreen 寄存器 **232**（≤245 安全）。

- [~] **7. 3D/经典桌面切换入口改造**
  - [x] 经典书架标题"书架"后加切换图标（GridView），点击 `DeskMode.toDesk()` 切到拟物 3D 桌面，已装机验证可切、无崩溃；3D 桌面保留菜单"回到经典书架"回退。
  - [ ] 上下堆叠切换动画：当前沿用页面淡入+横向滑出；需改成两页上下堆叠过渡（范例无 3D 桌面可对照，按手感定）。
  - [ ] 3D 桌面补一枚对称的切回经典图标（现仅菜单入口）。
  - [x] **Git 远程推送完成**：本地仓库 `E:\dev\NovelDesk`，main 分支，`.gitignore` 排除 build/.gradle/dist/apk/log/ref/local.properties；远程 `origin = https://github.com/getMyDream01/-.git`，3 次提交、136 个源码/素材文件已全部推送，远程根目录 9 项。
    - 过程卡点与处理：① 账号密码被拒（GitHub 不支持密码推送），改用 PAT；② GH007 提交邮箱隐私拦截，历史 author/committer 邮箱已改写为 `96046162+getMyDream01@users.noreply.github.com`；③ 本地 git 配置未留存 token，main 跟踪标准 origin 地址。

- [!] **bug1 换书后首章残留上一本书内容**：冷启动打开 A 后再打开 B，B 的首页/首章显示成 A 的内容。
  - 现象：A→B 切换，阅读页正文（或首屏）残留上一本书；与第三节已知"切书后顶栏残留上一书名 / 双章节页眉叠加"可能同源。
  - 已静态排查（均按 id 隔离，未发现文字层串用）：
    - `Local.kt`：`chapCache` key=`$id#$index`；`idxCache/textCache/legacyBook` 按 id 单值隔离；`chapCache/idxCache/textCache` 无跨书共享。
    - `Covers.map`/`Covers.tint` key=书 id；`Read` 听书单例只存当下 bookId，正文渲染不依赖它。
    - `ReaderScreen`：`meta/cur/page/loaded/seek/retry/percent/markVer` 均 `remember(bookId)`；`pageCache` 按 bookId；正文 `chapter = loaded[cur]`，`pages` 由新 chapter 派生。
    - mobi：`MobiReader→KF8Book/KF6Book` 每次 new，成员实例缓存不跨书；`BookParser` 正文缓冲均局部。
  - 待实机复现确认（当前模拟器书库被清空、debug 阅读页受 VerifyError 阻塞）后重点核：
    1. `App.kt` 调 `ReaderScreen` 未用 `key(bookId)` 包裹，Overlay.Reader 分支复用实例，换书帧是否把旧 `loaded/chapter/pages` 带过来；候选兜底：调用处 `key(bookId)` 强制重建。
    2. [x] 非卷轴模式位图缓存 `PageBitmaps` key 缺 bookId，跨书同章号/页号命中旧位图——已修：`PagedReader.keyBase` 前缀补 `$bookId`，remember 依赖加 bookId（普通/镜像两路键都走 keyBase）。cover/ios/google/fade/slide/parallax 受益；默认 scroll 不走此路。
    3. `ContinuousReader.listState` 为无 key `rememberLazyListState`，换书复用实例时旧滚动位置/旧 item 视图是否残留，待复现确认。
  - **2026-12-31 晚复测（VerifyError 解除后）**：连开三本——系统任务太难（1/676）→ 趁着年轻（1/33）→ 窃命书（1/468），每本扉页/简介/页码均为各自正确内容，**未复现跨书残留**。Holder 随 `remember(bookId,index)` 整体重建 + Paged 位图缓存已按 bookId 隔离。仍未补的保险：① App.kt 调 ReaderScreen 未包 `key(bookId)`；② ContinuousReader.listState 无 key。复测未暴露问题，先观察，真机再核。

- [~] **8. 按压玻璃球减薄（用户纠正：厚指按压球观感，不是胶囊高度）**
  - 误区纠正：第一轮误把胶囊整体压扁（DockBarH 64→56、图标 24→22、文字收紧、底距 12→10），已全部回调回首版 64/24/11sp/12dp。
  - 真实诉求：按住当前选中格凸起的那颗玻璃球，看着像一块奶白厚磨砂；要做成轻盈、通透的液态玻璃。
  - 落点 Md3.kt `pill` 装饰层（对照范例 LiquidBottomTabs：按压表面只 3% 明暗、一道轮廓细高光 + 折光 + 色散，不填白、无内壁亮环/径向白晕/顶部椭圆斑）：
    - 球底填白 0.05p → 改为极淡明暗（浅 3% 黑 / 深 3% 白），不填奶白；
    - 外圈柔影 5 圈 → 3 圈，alpha 0.075 起降到 0.05 起；
    - 删掉内壁 2dp 粗亮环、径向白晕 0.16p；
    - 顶部椭圆高光（0.10+0.45p 白斑）删除；斜向反光压到 0.05+0.07p；按压底边内阴影 0.10p→0.05p；外沿细边按压档 0.55p→0.35p；
    - 按压胀开倍数最终按 A.md 草稿统一为原生 78/56 × 14/15，横竖同比例（见第 9 条）。
  - 未动：球壁 bumpBandPx 42/bumpPullPx 28、色散 chromaticScale 1、activeBlur=0、空闲旁路、只选中格凸起、弹簧归位、背景实时采样。
  - 已装机：用 input motionevent DOWN/UP 分步抓到按压中途帧。书架素背景 + 音乐页浅卡背景下，球体比旧版透、彩边保留；松手回弹到选中格、无残留白晕/彩边。深封面背景因书库空 + 阅读页 VerifyError 打不开，待真机复核。

- [~] **9. 按 A.md 草稿落地一套液态 Dock 镜头**（与既有 Kyant 镜头并列）
  - 新增：`commonMain/LiquidDock.kt`（规格常量 + LiquidDockSpec + expect）、`androidMain/LiquidDock.android.kt`（AGSL 草稿 shader + RuntimeShader 绑定）、`desktopMain/LiquidDock.desktop.kt`（降级 null）。
  - 照搬草稿：椭圆 SDF 凸起、椭圆法线、UV 折射（bumpHeight·saturate(-dist)·12）、R/G/B 三路色散（1.0/0.5/0.0）、菲涅尔高光 `pow(1-dot(normal,(0,-1)),3)`·edge·0.75、`isIdle` 早退旁路。参数：band 42dp / pull 28dp / chromatic 1 / activeBlur 0 / border 1.2dp / 缩减系数 14/15。
  - 接入：Md3 按压球镜头 `liquidDockEffect(...)`，新镜头不可用回退旧 Kyant 镜头；取景 drawLayer(pageBackdrop)、弹簧归位、只选中格凸起沿用既有。
  - 坑：RuntimeShader 无 `setBooleanUniform`，bool uniform 改 `setIntUniform` 0/1。
  - 已装机：无 shader 编译/绑定报错（日志无 liquid 失败记录），按压态可见菲涅尔底光椭圆边，松手回弹无残留白晕/彩边。浅/素背景下折射色散偏弱；深封面背景待真机复核。
  - 第二轮补齐：idleBlur=24px 作为空闲基底模糊基准接入（模糊强度滑块 0.5~1.0 缩放、半径滑块作倍率）；按压球 activeBlur=0 引用 `LIQUID_ACTIVE_BLUR_PX`；缩放 sx/sy 统一为原生 78/56 × 草稿缩减系数 14/15（`LIQUID_SCALE_REDUCE`），横竖同比例。待真机复核：椭圆半轴与球尺寸匹配、折射系数 12、菲涅尔 0.75、三路色散倍率在深封面背景下的观感。

## 二、翻页方式对齐范例

- [x] **选项与顺序对齐范例**：覆盖 / 滑动 / 仿真 / iOS 仿真 / Google 仿真 / 视差 / 滚动 / 渐变 / 无动画；速度 4 档（极速/快速/适中/优雅）保持一致。
  - 落点：ReadSheet.kt `AnimPage` modes 顺序；UiCommon.kt `pagemodeName` 去重并对齐命名；Paged.kt `google` 复用 iOS 横卷分支（无倾角）。
  - 已装机核对：9 项胶囊顺序/名称与范例截图一致，切到 Google 仿真不崩。
  - [!] Google 仿真暂复用 iOS 横卷近似效果；若要独立形变（Google 风格翻页曲面），后续单独做。

## 三、上一轮遗留（未做）

- [ ] **Baseline Profile**：需新增 benchmark 模块跑启动轨迹生成 profile；本轮先靠 release 混淆 + 首帧异步提速，未接入。
- [ ] **多格式扉页裸露**：mobi/azw3/pdf 扉页仍把书名/作者/出版社排成正文；封面章对齐目前只覆盖 epub 封面资源。
- [ ] **真机未复现问题**：阅读页正文区深黄色块；切书后顶栏残留上一书名 / 双章节页眉叠加。模拟器未复现，待真机截图再定位。

- [ ] **富文本/正文插图/书内链接能力缺口**（对照 legado EpubFile）：当前 `BookParser.plainText` 把 epub/mobi 正文 HTML 整体剥成纯文本段落，自研 Paged/卷轴排版只跑纯串。三块缺失：
  - 正文插图/扉页插画：`<img>` 无提取分支，资源不落盘、章节内无图可显（封面 coverBytes 单独通道已显）。
  - 内部样式：`<style>/<head>` 删除，`<b>/<i>/<em>/<span>/<center>/<font>` 被 679 行 `(?s)<[^>]+>` 清空；粗斜/字号/颜色/居中/缩进全丢。
  - 书内锚点链接：`<a href="#.../相对章节">` 651-670 只留文字、目标 href 丢弃；正文段落不可点跳转。epub 内嵌目录（NCX）已解析成自家章节列表可点，缺的是正文内超链接。
  - 三层改造：① 解析净化后保留语义标记（粗斜/对齐/图片占位/锚点），图片资源落盘 `images/`、src 换本地路径；② 存储 body.txt → 富文本段模型/轻量 HTML，图片按章归档（旧书需重新导入）；③ 渲染 AnnotatedString SpanStyle + 内联图片组件（Paged 自研排版与卷轴 LazyColumn 两条路径），锚点点击跳章/定位。
  - 分期：先正文插图 → 基础内联样式（粗斜/居中/引用缩进）→ 书内锚点跳转；完整 CSS 全量兼容成本高，先覆盖常用语义标签，不全量复刻 CSS。

- [ ] **导入改懒加载：只取目录，不再导入时全量解析落盘（对照 legado）**：范例 epub/mobi/txt 全部留盘原文件，导入只解析目录，章节按需从原文件解析/截取；现状文字书却是导入时全量解析所有章、拼整本 `body.txt` 写盘、读取按字符偏移。
  - 目标链路：① 导入把原文件整体留盘 `books/<id>/src.<ext>`；② 只解析目录（epub NCX/spine：标题+href/锚点；mobi 内嵌骨架；txt 扫描记录字节 start/end），目录条目存盘；③ 阅读时按章从留盘原文件解压/截取那一章并解析，缓存当前+相邻章；④ 源文件丢失时阅读页提示"源文件已删除"。
  - 代码拆分：BookParser 拆成「目录解析」（导入时跑，返回标题+定位+封面，不出正文）与「章节解析」（读取时跑，按定位取一章转段模型）；**章节解析器保留，不能删光**，否则没有正文可读。
  - 模型改动：ChapterMeta 用定位字段替代 body.txt 字符偏移（epub href/锚点；txt 字节 start/end；mobi 记录范围）；LibBook 加源文件相对路径；读取 `Local.chapter` 本地分支从留盘文件按需取章，替代 `localText`/body.txt 偏移；删除 `writeLocal`/body.txt 落盘链路与导入时全量 `parse` 落盘。
  - 旧书兼容：**已确认清库后全部重导**——旧 body.txt 读取路径一并删掉，改造后书架清空，所有书按新懒加载格式重新导入，不保留旧兜底。
  - 顺手：plainText 正则预编译为顶层常量、去掉每章重复 `decodeBookText(raw)`；导入已在 `Dispatchers.Default`，不卡主线程。
  - **本轮进展（2026-12-31）**：epub / txt / docx / html / rtf / fb2 / mobi / azw3 / azw / prc / pdb 懒加载链路已落地并装机验证。
    - 模型：`ChapterMeta.href` 存定位——epub 相对路径+锚点、mobi `idx:原始序号`、文本类 `txt:章节序号`；`LibBook.srcRel` 存留盘原文件相对路径。
    - 解析：`parseTocEpub` / `parseTocMobi` / `parseTocTextLike` 只取目录+封面，不出正文；章节正文由 `epubChapterText` / `mobiTocChapter` / 文本类整本解析缓存按需取。
    - 读取：`Local.chapter` 按 href 前缀分派；epub zip / mobi Out / 文本解析结果各按书缓存，切书/清缓存时放掉；留盘原文件 `src.<ext>`，无 body.txt。
    - 实测：epub 319 章、txt 73 章、azw3 40 章目录/封面/正文对话均正常，留盘核验无 body.txt。
    - **待做**：旧 body.txt 链路与 writeLocal 暂保留给骨架解析失败回退（mobi KF6 兜底路径）；跨书搜索/另存 txt 暂跳过懒加载书（bookText 为空）；文本类目前是"读取时整本解析结果按书缓存"，未做按章字节偏移截取；批注弹窗、富文本/插图/内联样式/锚点跳转另见下条。

- [ ] **epub 内嵌段评/批注弹窗（样本：还木筏求生呢？我幽灵船上吃烤肉-弥山月.epub，906 章 / 18537 条段评）**：
  - 样本结构（XHTML + epub:type）：正文段尾嵌引用标记 `<a class="comment-noteref comment-marker cm-inside" epub:type="noteref" id="comment-ref-N" href="#comment-note-N"><img class="cm-icon" src="images/cm-X.svg" alt="段评 N 条"/></a>`；本章末尾 `<aside epub:type="footnote" role="doc-footnote" id="comment-note-N">`，内含 `<h3>段评N（原始段索引：X）</h3>`、若干 `<p class="no-indent">昵称 · 点赞 数</p>` + `<p class="comment-text">评论文字</p>` + 可选 `<img src="images/cmt00xx.jpg/webp">`，末尾 `<a role="doc-backlink" href="#comment-ref-N">返回正文 ↑</a>`。标记形态：svg 计数图标（alt 文案"段评 N 条"）；CSS 另留文字角标 `.cm-count/.cm-top_right/.cm-bottom_right` 形态（本样本未用）。
  - 现状缺口：`plainText` 把 noteref 标记、aside 批注区连同标签一起剥成纯文本/丢弃，标记不可点、批注图未存、无弹窗。
  - 改造分层：① 解析：按 `comment-noteref` 抽段内标记（锚点 id、条数、图标/角标），按 `aside[epub:type=footnote]` 抽批注组（标题、楼层列表：昵称/点赞/文字/批注图），批注图落盘 `images/`；② 存储：章模型挂 `段评标记[]` 与 `批注组[]`（与正文段对齐，backlink 回正文段）；③ 渲染：正文标记内联可点（角标/小图标），点击弹底部面板按"段评 N"分组树形展开楼层（昵称+点赞+文字+图），可返回正文对应位置。与上方富文本/内联图片/锚点项共用段模型与图片通道。
  - 形态已定：**分组折叠**——按「段评 N」分组，每组可展开/收起，组内楼层按昵称+点赞+文字+图排列；批注图可点开放大。
  - 待确认：是否兼容 mobi/azw3 内嵌批注（样本仅 epub）。

## 四、已完成（本轮前）

- [x] 跨书排版缓存隔离：pageCache `remember(bookId)`，跨书不串首页内容。
- [x] epub 封面章：封面资源独立成章，整页铺封面大图，不裸露书名/作者/分类；不弹排版中/无正文提示。
- [x] 冷启动：书目/设置后台协程回填；release R8 混淆 + 资源压缩 + dex 关闭 legacy 打包。
- [x] 版本号 223 / 3.42.14；dist 只留近 5 个 apk。
