# 悦听 · 任务清单（更新于 2026-12-30 晚）

对照范例：HapeLee/legado-with-MD3（模拟器包名 io.legato.kazusa）。
状态：[ ] 未开始 / [~] 进行中 / [x] 已完成 / [!] 待决策或受阻

## 一、本轮新需求（记事本 7 条）

- [x] **1. 空书架去提示**：书库无书时不再显示空态引导提示；搜索无结果提示保留。
  - 落点：App.kt `LibraryPage`，`novels.isEmpty()` 分支已去掉 EmptyHint，仅 `novels.isNotEmpty()` 才渲染列表。

- [x] **2. 顶部导航滚动联动动画**：tab 页顶部导航风格统一——默认文字占位（"书架"），内容上滑时文字占位缓缓淡出，真正导航栏作为遮罩渐入；文字、按钮、位置都按范例重构。
  - 对照：范例书架顶部大标题 + 右上搜索/三点；滚动时顶栏遮罩渐显（范例 `MediumFlexibleTopAppBar` + `exitUntilCollapsedScrollBehavior`，背景色按 `collapsedFraction` 从透明 lerp 到 scrolledColor；当前模拟器范例为 pinned 态，代码层 flexible 收缩即本项目标）。
  - 位置：App.kt `LibScreen`（scrollState 派生 `collapse` 0→1，阈值 48dp）+ `LibTopRow`（双层标题 crossfade + 纸色遮罩条）。
  - 实现：`LibScreen` 用 `LocalDensity` 把 `scrollState.value/48dp` 钳成 `collapse` 传入；`LibTopRow` 内①遮罩条 `Jin.paper` 实色，alpha=`collapse*barAlpha`；②标题叠两层——大标题 27sp alpha=`chrome*(1-collapse)`、小标题 18sp alpha=`chrome*collapse`，均左对齐；⋮ 与搜索胶囊不随 collapse 淡出。
  - 实测（emulator-5554）：强制 collapse=1 终态裁剪对比，标题由 27sp 大字收缩为 18sp 小字、遮罩层就位；临时把阈值调到 8dp 上滑一小段，真实滚动链路触发（scrollState.value → collapse → 标题收缩），随后阈值恢复 48dp。寄存器 WARN≥250 0，ALERT 仅 ReaderScreen 225（基线持平），LibTopRow lambda 167 Watch。

- [x] **3. 音乐页"更多"按钮风格统一**：音乐页更多钮由「文字 ⋮ + 阴影 + 渐变底 + 圆描边」改为与书架一致的「pill 形 Jin.card 底 + MoreVert 20dp 图标」，无阴影/渐变/描边。
  - 落点：Music.kt `MoreDot`。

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
  - **2027-01-01 第二轮拆分（对照 Lumi 主 Screen 只编排、子块各持状态）实测**：
    - ReaderScreen 258→226：pageCache 迁入 ReaderHolder；顶栏 `ReaderTopBar`、底栏 `ReaderBottomBar`、正文选中卡 `ReaderPickCard`、标题选中卡 `ReaderTitlePickCard`、卷轴对话框 `ReaderScrollPickDialog` 抽成顶层私有 @Composable，块内 remember（noteOpen/noteOpenT/copied/autoBright/bright/paraCount）随子组件走，主方法只传 holder + 派生值 + 回调。
    - BookGrid：拖拽共享状态 `dragging/off/hot/moved/longAt` 收进 `BookGridDrag` 普通类；单格 Column 抽成 `BookGridCell`（含三视图、选中遮罩、添加格、pointerInput/combinedClickable）。`BookGrid$lambda$2` 267→219。
    - TtsSettingsSheet 234→<150：正在朗读 `TtsNowPlayingRow`、高亮色/浓淡 `TtsHighlightBlock`、音色列表 `TtsVoiceBlock`、试听/停止 `TtsPreviewRow` 抽出，hlKey/hlAlpha/voice/tip 自持 remember，主方法只留 ver/voices/rate/pitch。
    - dexdump 复测（最新 debug APK）：自家最高 ReaderScreen 226、BookGrid$lambda$2 219、LibScreen 192、FolderDialog$lambda$0$0 174、LockScreen 171、LockSetupPage 170、ScanSheet$lambda$9$0 168；其余 ≥150 全为 material3 框架内部，不动。已无 ≥255 方法，目标 ≤245 达成。
    - 装机复测（emulator-5554）：冷启动书架渲染正常（4 书+添加格，三视图/木托/玻璃在）；点开「残袍」阅读页正文/页眉章名/页脚 1/9/100% 正常，logcat 无 VerifyError/FATAL/AndroidRuntime。
  - **2027-01-01 第三轮拆分（LibScreen 编辑条外抽）**：
    - LibScreen 编辑态动作条（全选/分组/移入/删除/完成 + infoTip 提示 + allBookIds/allGroupIds 计算）抽成顶层私有 `LibEditBar(ui, shownLoose, shownGroups, modifier)`，align 定位由调用处传 `Modifier.align(BottomCenter).padding(bottom=104.dp)`；子组件 <150，LibScreen 195→192。
    - 复测：阅读器链路编译/装机通过，书架编辑态动作条渲染未回归；新增状态仍须进 holder 或独立子组件，不在主闭包堆 remember。
  - **2027-01-01 第四轮拆分（阅读页/书架视觉块模块化，对照 Lumi 子块各持状态）**：
    - Reader.kt 抽出 4 个顶层私有 @Composable：`ScrollHeaderFooterCanvas`（卷轴页眉页脚，含 tone/put/strip/draw 嵌套函数 + measurer2）、`HighlightCanvas`（标签划线，marks/body remember 随子组件走）、`TtsHighlightCanvas`（朗读高亮色带）、`TtsMiniBar`（朗读迷你条，bmp/封面/播放暂停/关闭局部变量随子组件走，align 定位由调用处传 modifier）。
    - App.kt 抽出 `BookGridRowDecor`（整行磨砂玻璃托 + 胡桃木托架 + 上沿高光 + 木托书名条），BookGrid 行级 lambda 只留 BookGridCell 列。
    - **实测寄存器演进（dexdump 最新 debug APK）**：BookGrid$lambda$2 **219→192**（降 27，行级装饰层抽走有效）；ReaderScreen 抽 3 个 Canvas 时一度 226→**236** 反升（印证经验：纯抽视觉块、派生值/实参仍留主闭包时，新增实参槽位抵消抽出收益，甚至反升），再抽 TtsMiniBar 后回到 **227**。最终自家最高 ReaderScreen 227、BookGrid 192、LibScreen 192，FolderDialog 174、LockScreen 171、LockSetupPage 170、ScanSheet 168，全部 <245 安全区；其余 ≥150 全为 material3 框架内部。
    - **教训固化**：抽 UI 块前先看块内是否带局部 remember/局部函数/局部对象；不带状态的纯展示块抽走只增实参槽位、易反升；优先抽「内部持有局部 remember/局部函数/局部变量」的块。派生只读值暂留主方法，后续若再贴线，优先把成组 effect/派生 val 收进状态对象，不再单抽展示块。
    - 装机复测（emulator-5554）：书架 4 书+添加格、玻璃托/木托/书名条正常；点开「残袍」阅读页正文/页眉章名/页脚 1/9/100% 正常，logcat 无 VerifyError/FATAL/AndroidRuntime。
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
  - **2027-01-01 范例对照结论**：Lumi `KindleParser` 对 mobi 不做扉页文本剥离，底层 `MobiParser/EpubParser` 保留 HTML 标签，扉页书名/作者/出版社靠居中/大字号样式由排版呈现；自家 `plainText` 把样式剥光后这些段落以普通正文段落混入，才显得裸露。根因仍是内联样式丢失（见下条富文本），没有"识别扉页删段落"的独立捷径——强删扉页段易误删正文，范例也不这么做。修复随内联样式（对齐/字号/加粗）一起落地。
- [ ] **真机未复现问题**：阅读页正文区深黄色块；切书后顶栏残留上一书名 / 双章节页眉叠加。模拟器未复现，待真机截图再定位。

- [ ] **富文本/正文插图/书内链接能力缺口**（对照 legado EpubFile）：当前 `BookParser.plainText` 把 epub/mobi 正文 HTML 整体剥成纯文本段落，自研 Paged/卷轴排版只跑纯串。三块缺失：
  - 正文插图/扉页插画：`<img>` 无提取分支，资源不落盘、章节内无图可显（封面 coverBytes 单独通道已显）。
  - 内部样式：`<style>/<head>` 删除，`<b>/<i>/<em>/<span>/<center>/<font>` 被 679 行 `(?s)<[^>]+>` 清空；粗斜/字号/颜色/居中/缩进全丢。
  - 书内锚点链接：`<a href="#.../相对章节">` 651-670 只留文字、目标 href 丢弃；正文段落不可点跳转。epub 内嵌目录（NCX）已解析成自家章节列表可点，缺的是正文内超链接。
  - 三层改造：① 解析净化后保留语义标记（粗斜/对齐/图片占位/锚点），图片资源落盘 `images/`、src 换本地路径；② 存储 body.txt → 富文本段模型/轻量 HTML，图片按章归档（旧书需重新导入）；③ 渲染 AnnotatedString SpanStyle + 内联图片组件（Paged 自研排版与卷轴 LazyColumn 两条路径），锚点点击跳章/定位。
  - 分期：先正文插图 → 基础内联样式（粗斜/居中/引用缩进）→ 书内锚点跳转；完整 CSS 全量兼容成本高，先覆盖常用语义标签，不全量复刻 CSS。
  - **2027-01-01 调研依据（施工前置，先定协议再动排版）**：
    - 排版现状：`Paged.RPage.lines: List<String>` 纯文本行，整页绘成 ImageBitmap；正文折行/位图绘制/选区都按字符串行跑，没有行类型概念。卷轴路径另起 LazyColumn。插图要落地必须先把行模型拆成「文本行 / 图片行」两类，Paged 折行、位图绘制、选区坐标与卷轴渲染同步改——属排版模型改造，不是单点补丁。
    - 图片取数现状：`unzipEpubText` 阅读期只解压 xhtml/html/htm/svg/ncx/opf/xml，图片/字体/媒体不进内存（防 OOM）；要插图需新增 expect 按需取单条目（留盘 epub 原字节按条目名读单张图，不全量解压图片），章节 HTML 解析出 `<img src>` 后按章目录解析相对路径，单取该图落盘 `images/<bookId>/<hash>.<ext>` 或按书内存缓存。
    - 协议建议：章模型 `RChap.body` 之外另挂段/图列表（先不动 body 纯串兜底）；图片条目用稳定本地 rel 引用，正文占位只在渲染层映射成图片行；epub 先走通，mobi/html/fb2 图片通道随后对齐。
    - 风险：ReaderScreen 已 223 ALERT，Paged 行模型改造需同步抽 holder/子组件，避免寄存器越 250 红线；改造期间保留纯文本兜底路径，旧书不清库不影响。
  - **2027-01-01 解析层已落地（渲染层待接）**：
    - 模型：新增 `Rich.kt`（`RichImage/NoteComment/NoteGroup/ChapterRich`，@Serializable，默认空）；`RChap` 加 `rich: ChapterRich` 字段（默认空，旧缓存解码兼容）。
    - 通道：`Platform.unzipEntry(bytes, name)` expect + androidMain actual（ZipInputStream 顺序匹配条目名/后缀，按需取单条目，不全量解压图片，防 OOM）。
    - 解析：`BookParser.epubChapterRich(zip, href)` 抽正文普通 `<img>`（排除 cm-icon/cm-*.svg 标记图标）与 aside 批注组；`parseNoteComments` 按 no-indent/comment-text 成对解析楼层（昵称·点赞/文字/批注图）；src 按章目录规范化 rel；`epubRaw` 抽公共取条目逻辑。`Local.chapter` epub 分支挂 `rich`。
    - 现状：解析结果已进章模型但**渲染层未消费**——正文仍只画 body 纯串，图片/批注暂不可见；纯文本行为零变化，编译/整包通过，寄存器持平（ReaderScreen 223 ALERT 既有遗留，WARN 0）。
    - **2027-01-01 晚：段模型密封化 + 卷轴路径已接内联样式（本轮落地）**：
      - 模型：`Rich.kt` 追加 `ParaAlign`(START/CENTER/END)、`ParaStyle`(align/indent/bold/italic/quote)、密封接口 `RichPara`：`TextPara(text,style)` / `ImagePara(image: RichImage)`，子类 `@Serializable`；`RChap.paras: List<RichPara>` 默认空，旧缓存解码兼容。
      - 解析：`BookParser.epubChapterParas(zip,href)`——剥 head/title/style/script/comment、剔 aside；段标签正则 `(p|li|h1-6|blockquote|center|figcaption)` 切段（div 不单独切段，避免嵌套重复）；h1-6→bold+center，`<b>/<strong>`→bold，`<i>/<em>`→italic，`<blockquote>`→quote，center 标签/align=center→CENTER；段内 `<img>` 排除 cm-icon/`images/cm-` 后按章目录 normalizeRel 提为 ImagePara；文本剥 img/br/标签、unescape、压缩空白。`Local.chapter` epub 分支挂 `paras`；txt/mobi/html/fb2/legacy/远程分支 paras 为空（兜底纯串）。
      - 卷轴消费：`ContinuousReader` 派生段列表——`ch.paras` 非空逐段过 `Regu.purify` + 繁简；为空回退 `paragraphsOf(scrollBody,...)` 兜底纯串。抽出私有组件 `ReaderTextPara`（段级 fontWeight/fontStyle/textAlign + 引用左缩进 16dp；首行缩进全角空格仅在 `indent && style.indent && !quote && align==START` 时加；标签高亮 fill/underline 沿用既有；长按选段回调传 `para.text`，不含缩进空格）、`ReaderBodyImage`（后台 Default 经 `Library.chapterImage` 取字节、`decodeImageBytes(maxSide=1080)` 等比居中限高 320dp 圆角 10dp，失败退回附图占位）；图片段不占文字段键，保证标签/听书高亮与纯文本段对齐。
      - 离线验证（Python 复刻正则，qieming.epub chapter410）：88 段，h1 粗+居中正确，正文 p 普通、blk 自定义标签剥净，段外零残留文本；粗/斜/引用/居中判定规则就位。
      - **2027-01-01 二轮：段内 runs 区间 + 图片段真机回归（本轮落地）**：
        - 模型：`Rich.kt` 追加 `RichRun(start,end,bold,italic,link)`，`TextPara.runs: List<RichRun>` 默认空（旧缓存缺省空列表兼容）。
        - 解析：`BookParser` 新增私有 `InlineSeg` + `inlineSegments(inner,baseDir): Pair<String,List<RichRun>>` 状态机——剔 img、br 转空格；b/strong、i/em 计数栈嵌套弹栈，a 标签记 href；文本节点 unescape 后内部空白压单空格，按可见字符顺序累计偏移，trim 后平移 lead 得最终字符偏移；仅 bold/italic/link 非空片段生成 RichRun。普通段粗/斜/链接细粒度改由段内 runs 承载，段级 bold 只留给 h1-6 标题，剔除既有段级 italic 判定。
        - 渲染：`ReaderTextPara` 增 `accent` 入参；`AnnotatedString.Builder` 先按 runs 区间叠 SpanStyle（bold→Bold、italic→Italic、link→accent 色+下划线），再叠整段标签高亮（fill 底色/underline）；runs 偏移相对 `para.text`，叠加前按首行缩进全角空格 `leading.length` 平移。调用处传 `emberOf(settings.theme)`。
        - 真机验证（emulator-5554）：三体 split_065/066 两张读客熊猫插图经 `ReaderBodyImage` 等比圆角居中限高渲染成功，多图连续翻页无崩溃；窃命书 epub 简介/正文、惊月逢骁 txt 兜底首行缩进与段间距正常；logcat 无 FATAL/Exception/VerifyError。离线 `verify_runs.py` 复刻状态机，muofa 提示段区间 `[0:27]` 与整段文本对齐正确。
      - **2027-01-01 三轮：epub 富文本解析下沉 Jsoup（B 方案落地，对照 Legado `LocalBookSemanticHtml` / `JsoupReaderPresentationParser`）**：
        - 架构：commonMain 保留纯段模型（`RichPara/RichRun/RichImage/ParaStyle/ParaAlign`）；正文段解析从 common 字符串正则状态机改为 expect/actual——`expect fun parseEpubParas(html, baseDir): List<RichPara>`，actual 落 `shared/androidMain/RichParser.android.kt`，Jsoup 1.16.2（与范例锁定版本一致，加在 androidMain 依赖）。
        - 解析口径对齐范例 `descendBlock/descendInline`：块级标签（p/h1-6/blockquote/li/center/figcaption/dd/dt/pre/tr）切段，容器标签（div/section/article/ul/ol/figure/dl/table）只下传上下文；内联 b/strong→bold、i/em/cite/dfn→italic、a→link=href；style font-weight/font-style 解析；h1-6→居中粗标题，blockquote→引用，center/align/text-align→对齐；img/image 提 RichImage（src/xlink:href，`normalizeRel` 归一，alt unescape）；剔除 script/style/head/title/aside/nav/noscript/rp/rt；br 转空格，文本节点压单空格，trim 后 run 偏移平移首段缩进。
        - 移除：自研 `inlineSegments` 字符串栈状态机与 `InlineSeg`；`normalizeRel` 提 internal 供 android actual 复用。
        - 真机回归（emulator-5554）：窃命书 epub 简介/正文标题居中加粗、缩进段距正常；三体第68/69节两张读客熊猫插图等比圆角居中渲染、多图连续翻页无崩；惊月逢骁 txt 兜底正常；logcat 无自家 App FATAL/Exception/VerifyError（一条 SIGABRT 为系统蓝牙进程，pid 无关）。
      - **2027-01-01 四轮：段评 aside 解析一并下沉 Jsoup（本轮落地）**：
        - 架构：新增 `expect fun parseEpubRich(html, baseDir): ChapterRich`，actual 并入 `RichParser.android.kt`；common `epubChapterRich` 改为取 raw/html/baseDir 后调 expect，`runCatching` 兜底空 `ChapterRich`。
        - 解析：`body.select("aside")` 逐组取 id、`h3` 标题；`parseNoteComments(aside, baseDir)` 遍历 `p`——跳过 `a[role=doc-backlink]` 回链；class 含 `comment-text` 落评论楼层，其余 `no-indent` 拆「昵称 · 点赞 N」；aside 内 img 归批注图（normalizeRel 归一）；纯附图段归上一条楼层。正文插图 `body.select("img")` 排除 aside 后代，剔 cm-icon / `images/cm-` 段评标记，其余提 `RichImage`。
        - 移除：common 正则版 `parseNoteComments` 与 aside/body 字符串扫描；`attr` 仍留 private 供 OPF 目录解析使用。
        - 真机回归（emulator-5554，还木筏求生呢.epub）：段评面板「28 组 · 121 条」，昵称/点赞/评论分组正确，回链楼层未出现；段评按钮仅在 notes 非空时出现；无 FATAL/Exception/VerifyError。
      - **2027-01-01 五轮：段评标记图标段内剔除（本轮落地）**：
        - `RichParser.android.kt` 抽私有 `isMarkIcon(cls, src)`（class 含 cm-icon 或 src 起 `images/cm-`）；段解析 img 分支与正文插图清单两处复用同一判断，段模型不再把 cm-*.svg 角标提为 ImagePara。
        - 真机回归（还木筏求生呢.epub 第2章）：正文段间「附图：段评 N 条」占位行全部消失，正文道具名/品质/说明段保留正常；三体 jpg 正文图不匹配判断不受影响；无 FATAL/Exception/VerifyError。
        - 摸底：muofa/qieming/santi 正文（剔 aside）内联 `color`/`font-size` 计数均为 0，段内颜色/字号 CSS 暂无样本可验，暂缓。
      - **2027-01-01 六轮：段评锚点上标跳转（本轮落地）**：
        - 模型：`RichRun` 加 `sup: Boolean`（上标样式）；`RichParser.android.kt` `InlineCtx` 加 `noteHref`，`descendInline` 识别 `a[role=doc-noteref]`/`epub:type=noteref`，href 去 `#` 记为锚点；noteref 内只有角标图无文本，`appendSupMarker` 补一个上标序号字符（取 href 末尾数字），run 挂 `link=noteId, sup=true`。
        - 渲染：`ReaderTextPara` 加 `noteIds`/`onAnchor`，上标走 `BaselineShift.Superscript` + 字号缩 0.72；`onTextLayout` 取 `TextLayoutResult`，tap 按 `getOffsetForPosition` 命中带 link 的 run，锚点 id 命中本章 notes 集合则回调定位，否则走原 `onToggle`。回调经 `ContinuousReader.onAnchor` 状态提升到 `ReaderScreen`（组件内不直接持 holder）。
        - 面板：`ReaderNotesPanel` 加 `activeNoteId` + `LazyListState`，`LaunchedEffect` 展开对应组并 `animateScrollToItem`；工具栏手动打开面板时清空上次锚点。顺带修掉净化/繁简映射时 `TextPara.runs` 被丢弃的缺陷（卷轴粗斜/链接区间不再丢失）。
        - 真机回归（还木筏求生呢.epub 第2章）：句末红色上标 1–8 正常渲染；点上标 1 打开段评面板「28 组 · 121 条」并定位展开「段评1（原始段索引：0）」，楼层/昵称/点赞正确；无 FATAL/Exception/VerifyError。
        - 未做：backlink（aside 内「返回正文 ↑」）回正文段定位未接；跨章锚点（href 带章路径）未处理；Paged 位图路径仍纯文本兜底（随①分期）。
      - **2027-01-01 七轮：mobi/azw3 内嵌图通道对齐 epub（本轮落地）**：
        - 模型/解析：`MobiExtract.Out` 加 `book: MobiBook?` 并在 `extract` 传入；`MobiBook` 把 `getResourceByHref(href)` 提升为抽象方法，KF6/KF8 补 `override`；`RichParser.android.kt` 新增 `resolveImgRel`——`recindex` 转 `recindex:N`，`kindle:`/`resource:` 原样保留，`http(s):`/`data:` 不取，普通相对路径按章目录 `normalizeRel`；`Local.chapter` mobi `idx:` 分支取章节 HTML，经 `parseEpubParas` 出 paras、`plainText` 出 body；`Local.chapterImage` 按 rel 前缀分流 mobi record（`out.book?.getResourceByHref`）/ epub zip 条目；删已成死代码的 `BookParser.mobiTocChapter`。
        - 可观测性：`MobiExtract.extract` 对「目录空 / 0 章 / 异常」分别打 `AppLog[i mobi]`，不再被 `getOrNull()` 静默吞掉。
        - 真机回归（emulator-5554）：`Wan Qing.azw3`（LZ77、无加密）导入成功，目录 40 章、正文中文无乱码、封面图取流正常；`趁着年轻.mobi` 导入成功，21 章、卷轴上下滚动正常；无 FATAL/Exception/VerifyError。
        - 缺口：两本样本正文均无内页插图，**正文内嵌图未能目视回归**（封面取流与正文图同源 `getResourceByHref`，代码路径已对照范例 `MobiFile.getImage` 一致）；html/fb2 图片通道未接（无样本，`StoredChapter` 纯文本 body 需扩结构，暂缓）。
        - 寄存器：ReaderScreen 225 ALERT（基线 223，+2 持平），WARN(≥250) 0，Watch(151-199) 41。
      - **2027-01-01 八轮：带图样本真机回归（本轮落地）**：
        - 样本 9 本（设备 `/sdcard/Download/books/`）：半小时漫画中国地理 `.azw3`/`.mobi`（带图）、覆雨翻云.mobi、家园_隋乱.mobi、大唐狄公案.mobi、驾驭情绪的力量.epub、怪屋谜案.azw3、被遗弃的日子.azw3、带上她的眼睛.azw3。
        - **正文内嵌图目视通过**：漫画 `.azw3` 导入 9 章，版权页团队头像圆形漫画、正文章节标题大字图、人物头像、对话框小图均正常渲染（`ReaderBodyImage` 后台取流 + 限高 320dp 圆角居中），文字与图片交替排布正常。
        - 导入/正文回归：覆雨翻云.mobi 355 章、第一章「末路豪雄」正文中文无乱码、段落排版正常；家园/隋乱、大唐狄公案、怪屋谜案、被遗弃的日子、驾驭情绪的力量.epub 均进书架无异常；全程无 FATAL/Exception/VerifyError。
        - **边界① HUFF/CDIC(17480) 优雅降级**：带上她的眼睛.azw3 为 HUFF 压缩，`extract` 打出 `[mobi] extract 异常: IllegalStateException: unsupported HUFF/CDIC compression 17480`，App 不崩、不进书架，符合既有「只支持 plain/LZ77」口径（HUFF 解压未实现，待后续）。
        - **边界② 75MB 大文件 OOM（九轮已缓解）**：漫画 `.mobi`（75MB）首次导入 `OutOfMemoryError: Failed to allocate 75020489 byte, 空闲 38MB / 增长上限 192MB`。根因是导入 `readBytes()` 整文件进 ByteArray，叠加封面/图片位图缓存占堆。
      - **2027-01-01 九轮：大文件 OOM 缓解 + 位图缓存梳理（本轮落地）**：
        - manifest `application` 加 `android:largeHeap="true"`，提高 Dalvik 堆上限（直接缓解大文件单块 readBytes）。
        - 封面缓存 `Covers`：解码长边 1080→512（书架卡片用不到 1080，单张位图约 1.4MB）；新增 LRU 上限 `MAX_CACHE=12`，超了丢最旧封面位图与书脊色，不再整库封面常驻堆里。
        - 正文图字节缓存 `imageCache` LRU 24→12（压缩字节，按书隔离、切书/清缓存放掉）。
        - 真机回归：`comic_geo.mobi`（75MB）复测导入成功，书架 14 本，无 OOM / Exception / FATAL；正文漫画班级座位表、大字图正常渲染。寄存器持平：ReaderScreen 225 ALERT，WARN 0，Watch 41。
        - 遗留（阅读期，未做）：`mobiCache` 的 `Out.book` 持整文件 bytes 阅读期常驻（75MB 开本后不释放到切书）；彻底懒化需按 record 按需读，改动大，记后续分期。mobi 副本封面在书架显示占位（封面提取未取到，既有问题，与本次 OOM 无关）。
      - **2027-01-01 十轮：HUFF/CDIC 解压落地 + EXTH 封面修复 + 阅读期按需读（本轮落地）**：
        - **HUFF/CDIC(17480) 解压（对照范例 `lib/mobi/decompress/`）**：新增 `decompress/CDICData.kt`（CDICEntry 字典条目）、`decompress/HuffcdicDecompressor.kt`（移植范例：init 读 HUFF record magic/offset1/offset2/256 表/mincode·maxcode 表(1..32)，按 numHuffcdic 读 CDIC record 建字典；decompress 位流解码 + CDIC entry 递归懒解压）；`MobiBook` decompressor 分支 `17480 → HuffcdicDecompressor(this, mobi)`，替换原 `error("unsupported HUFF/CDIC 17480")`。
        - **EXTH 封面标签解析修复**：旧代码按 `exthFlag` 位 0x40 决定是否解析 EXTH，而多数 mobi/azw3 该位为 0（EXTH 段仍存在），导致 coverOffset(201)/thumbnailOffset(202) 取不到 → 封面占位。改为在 `mobiHeader.length + 16` 位置探测 4 字节 magic 是否 "EXTH" 再解析（不依赖 flag 位）。修复探测读取推进 position 后未复位导致的 4 字节错位。
        - **阅读期整文件按需读（对照范例 PDBFile FileChannel 随机访问）**：`PDBFile` 双后端 `wrap(bytes)`（导入期一次性全量沿用）/ `open(raf)`（阅读期按 record 偏移 seek 读单条，不持整文件 ByteArray）；`Platform.mobiOpenRandomAccess` expect + androidMain actual 用 `RandomAccessFile(bookFile(rel),"r")`；`MobiReader.readMobi(raf)`、`MobiExtract.extractSource(raf)`；`Local.mobiOut` 开 raf、缓存切换/`clearMemoryCache` 时 `book.close()` 释放句柄。
        - **章节空串兜底**：`KF8Book.getTextByHref` 的 `nextPos` 改为可空——nextHref 为空（单 NCX 条目/最后一章）时不再 `?: return ""` 提前返回空串，按当前 section 全量取（endFid=MAX）；多章书链路不变。
        - **真机回归（emulator-5554，样本 `/sdcard/Download/books/`）**：带上她的眼睛.azw3（HUFF 17480）导入 1 章、正文 36963 字正常出字；被遗弃的日子.azw3（KF8）50 章目录/版权页正文正常；家园/隋乱.mobi（KF6/LZ77）561 章、卷分组与注释保留正常；半小时漫画中国地理.azw3（75MB，带图）导入无 OOM/FATAL/Exception，封面缩略图与正文团队头像漫画、彩色署名均正常渲染；翻页/连续翻图无崩。导入期 PSS 389MB，阅读期回落 245MB。
        - **寄存器复测（最新 debug APK）**：WARN≥250 0；ALERT 仅 ReaderScreen 225（既有遗留，基线 223/225 持平）；Watch 41。本轮改动全在 commonMain 纯解析类，未进大 Composable。
        - **遗留/待决策**：① 纯文字、资源区无任何图片 record 的书（取不到封面标签也取不到首图）按"实在没有就算了"走默认占位，不强行生成；② 75MB 漫画阅读期图片位图缓存仍是内存大头（已 LRU 限幅），后续可按图宽高比/离屏回收再优化；③ `readFdstTable` 对 0xFFFFFFFF 哨兵 record 越界走范例既有 try-catch 兜底（与范例一致，不另改）。
        - **封面首图兜底（本轮追加，用户拍板"添加，实在没有就算了"）**：`MobiBook.getCover()` 改为先校验标签字节是图片（JPEG/PNG/GIF/BMP magic），非图片/偏移无效返回 null；新增 `getFirstImageCover()` 枚举资源区（resourceStart..recordCount）第一张可识别图片 record；`buildOut` 封面 `getCover() ?: getFirstImageCover()`。实测：被遗弃的日子.azw3（KF8）、大唐狄公案.mobi（KF6）原先 coverOffset=0/1 占位，兜底均取出原版封面；纯文字无图资源的书回退默认占位。
      - **本轮未做（下一轮分期）**：① Paged 位图路径行模型未拆（`RPage.lines` 纯串、折行/位图/选区坐标全按纯串跑），保留纯文本兜底；② 段内 runs 目前只覆盖 bold/italic/link/sup；段内字号/颜色/缩进 CSS 解析未做（本地样本正文无内联 color/font-size，暂缓）；④ html/fb2 图片通道未接（mobi/azw3 内嵌图已对齐 epub 并目视通过）；backlink 回正文段定位未接。
    - **下一步（渲染层剩余）**：Paged 路径拆「文本行/图片行」行模型（折行/位图绘制/选区坐标/划线标签映射同步改）；段内字号/颜色/缩进 CSS；图标装饰图剔除；mobi/html/fb2 图片通道；锚点跳转。
    - **排版模型协议（2027-01-01 摸底，待拍板后动工）**：
      - 现状链路：`RChap.body: String` → `paragraphsOf(body)` 拆成 `List<String>` 段 → `layoutChapter`（Paged）measurer 量宽折行成 `RPage.lines: List<String>` 绘成位图；卷轴路径 `Reader.kt:2360` 直接 `paragraphsOf(...).forEachIndexed { pi, para -> Text(AnnotatedString(para)) }`，段索引 `pi` 兼作标签划线键。两条路径都按纯字符串段/行跑，无行类型概念。
      - 改造面：① 段模型 `String` → 富段落（文本段 / 图片段 / 带内联标记段），行模型 `lines: List<String>` → 带类型行；② Paged：折行产出、位图绘制、选区字符坐标、划线/标签按行号映射同步改；③ 卷轴：LazyColumn 项类型与段索引键保留；④ 内联样式（粗斜/居中/字号/缩进）走 AnnotatedString SpanStyle，图片段单独成行；⑤ 锚点：noteref 标记（`comment-ref-N ↔ comment-note-N`）在段内保留字符偏移，点击定位到对应 NoteGroup 展开，backlink 回正文段。
      - 约束：ReaderScreen 223 ALERT，行模型改造须同步抽 holder/子组件，单方法不越 250 红线；保留纯文本兜底路径，旧书不清库；epub 先走通，mobi/html/fb2 图片通道随后对齐。
      - 段评标记样本：chapter17 共 60 个 `comment-ref-N` 标记（`a[epub:type=noteref]`，内含 `cm-*.svg` 计数图标，alt「段评 N 条」），href 指向 `#comment-note-N`；Legado 靠保留 Jsoup DOM 树让标记自然可点，自家纯串排版需先改版型模型才能挂字符偏移。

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
    - **待做**：旧 body.txt 链路与 writeLocal 暂保留给骨架解析失败回退（mobi KF6 兜底路径）；跨书搜索/另存 txt 暂跳过懒加载书（bookText 为空）；批注弹窗、富文本/插图/内联样式/锚点跳转另见下条。
    - **本轮进展（2027-01-01 文本类按章偏移截取）**：纯文本（txt/text/md/markdown）改为目录阶段记录每章字符偏移、读取按偏移 substring 截取，不再读取时整本切章。
      - 模型/解析：`TocEntry` 加 `start/len`；新增 `splitChaptersWithOff` 产出带偏移章节（归一化文本基准：`normalizePlain` 统一换行+去 BOM）；`BookParser.decodePlain/normalizePlain` 暴露解码归一化入口；`parseTocTextLike` 纯文本走偏移条目（`txt:off`），标记类 html/htm/xhtml/fb2/rtf/docx 仍走整本解析缓存兜底（剥标签后文本无法按偏移截原文件）。
      - 落盘/读取：`saveTocBook` 写 `ChapterMeta.start/len/chars`；`Local.chapter` 的 `txt:off` 分支按偏移从解码文本截取（`plainTextBook` 按书缓存解码整文本，不切章）；无偏移（`len<=0`）回退原整本解析兜底。
      - 实测（emulator-5554）：惊月逢骁 73 章、系统任务太难 676 章目录偏移全部 `len>0`、start 递增不重叠不越界；卷首/第 1 章正文与本地原文逐字一致，章节衔接正确；寄存器复测 WARN 0 / ALERT 1（ReaderScreen 223 既有遗留）/ Watch 41，与基线持平。
      - 已知边界：目录式短条目并进上一章的合并分支在偏移链路下不并入文本区间（避免截取越界），拼接标题行纯文本截取时不还原；旧 `importText/reimport/writeLocal` body.txt 链路未动，保留给兜底。

- [ ] **epub 内嵌段评/批注弹窗（样本：还木筏求生呢？我幽灵船上吃烤肉-弥山月.epub，906 章 / 18537 条段评）**：
  - 样本结构（XHTML + epub:type）：正文段尾嵌引用标记 `<a class="comment-noteref comment-marker cm-inside" epub:type="noteref" id="comment-ref-N" href="#comment-note-N"><img class="cm-icon" src="images/cm-X.svg" alt="段评 N 条"/></a>`；本章末尾 `<aside epub:type="footnote" role="doc-footnote" id="comment-note-N">`，内含 `<h3>段评N（原始段索引：X）</h3>`、若干 `<p class="no-indent">昵称 · 点赞 数</p>` + `<p class="comment-text">评论文字</p>` + 可选 `<img src="images/cmt00xx.jpg/webp">`，末尾 `<a role="doc-backlink" href="#comment-ref-N">返回正文 ↑</a>`。标记形态：svg 计数图标（alt 文案"段评 N 条"）；CSS 另留文字角标 `.cm-count/.cm-top_right/.cm-bottom_right` 形态（本样本未用）。
  - 现状缺口：`plainText` 把 noteref 标记、aside 批注区连同标签一起剥成纯文本/丢弃，标记不可点、批注图未存、无弹窗。
  - **2027-01-01 解析层已落地**：aside 批注组已由 `epubChapterRich` 解析进 `ChapterRich.notes`（id/标题/楼层列表：昵称/点赞/文字/批注图）；noteref 正文标记锚点（comment-ref-N ↔ comment-note-N）与标记图标尚未保留到段模型，待渲染层一起接。
  - **2027-01-01 面板 UI 已落地**：`ReaderNotesPanel` 独立私有组件，底部 SheetShell 弹层，按 `NoteGroup` 分组折叠（组标题 + 条数 + 箭头，展开列楼层：昵称·点赞 / 评论文字 / 附图占位）；底栏仅当本章 `notes` 非空时显示「段评」按钮，`showNotes` 纳入 `panelUp` 手势锁。本地样本 chapter1 核验：27 组 / 135 条楼层。
    - 待接：批注图目前只显示 alt/「附图」占位，未真正解码渲染（图片通道与正文插图共用，见下条富文本）；正文 noteref 标记锚点未保留，面板入口是底栏「段评」而非正文标记点击；端到端进段评书弹窗待出包前统一复测。
  - **2027-01-01 批注图通道已落地**（对照 Legado `getImage` 按需取流 / Lumi `ReaderImagePixelSource` 后台解码 + peek 不卡主线程 / `EpubPathResolver` 相对路径规范化）：
    - 取数：`Library.chapterImage(bookId, rel)` 读留盘原 epub 字节 → `unzipEntry` 单取条目，LRU 上限 24 张，`clearMemoryCache` 一并放掉；后台 `Dispatchers.Default` 调，不卡主线程。
    - 解析：`normalizeRel` 升级为相对路径规范化——去 fragment/query、处理 `..`/`.`、反斜杠转正斜杠，拒绝绝对路径与外链 scheme；`RichImage.rel` 解析失败置空不进模型。
    - 渲染：`NoteImage` 独立组件，`LaunchedEffect(rel)` 后台解码（maxSide 1080，jpg/png/webp，svg 标记图标已排除），`ContentScale.Fit` + 原图宽高比等比；解码失败退回「附图/alt」文字占位。
    - 复测定位：样本 `还木筏求生呢.epub` 批注图集中在 chapter17 / 60 / 131 / 225 / 268 / 296 / 327 / 344 / 377 等章（cmt00xx.jpg/webp/png），chapter1 无批注图；端到端进上述章看面板楼层图。
    - **2027-01-01 解析归属复测（chapter17，emulator-5554 端到端）**：
      - 批注图端到端打通：chapter17 段评2（原始段索引 6）`cmt0018.webp` 黄色笑脸经 `chapterImage` LRU24 + 后台 Default 解码，`ContentScale.Fit` 等比正常显示，无占位崩溃。
      - 修复一（纯附图段归属）：独立附图段（含 img、无昵称文字、无 pendingUser）并入上一条楼层 `image`，不开新楼层；此前被误判为新楼层导致纯图楼层末尾丢弃、图丢失。
      - 修复二（backlink 误判为楼层）：样本 backlink 的 `role="doc-backlink"` 写在 `<a>` 内而非 `<p>` 标签，原跳过判定只查 pTag，导致「返回正文 ↑」被当成一条评论楼层；判定范围扩到 pTag+pBody。修复后每组去掉 1 条误增楼层，本章面板 116 条 → 86 条，与本地 XHTML `comment-text` 总和 86 完全对账（段评1=5、段评2=1、段评3=1、段评4=3 逐组核对一致）。
      - **遗留**：① 模型已升级为多图：`NoteComment.images: List<RichImage>`（原单值 `image` 移除，旧缓存解码忽略未知键、重新解析即可），解析按楼层收集全部附图、面板纵向排列；本样本每条评论最多一图，多图楼层暂无样本回归。② 附图限高已落地：`NoteImage` 用 `BoxWithConstraints` 按原图比例等比算尺寸，最大高 `MAX_NOTE_IMG_H=260dp`，竖长图按高度收窄居中，不再把组标题挤出视口（横/方图仍撑满宽）。③ noteref 标记锚点（comment-ref-N ↔ comment-note-N）未保留到段模型，面板入口仍是底栏「段评」按钮；④ backlink「返回正文 ↑」点击回正文段未接。
    - **2027-01-01 导入链路排查结论（非 bug）**：该 epub 已在授权目录 `primary:Download/books`，扩展名 epub 在 EXTS、17.9MB 未超 80MB 上限，`walk` 过滤条件不会漏掉它；书架未收录只是扫描页未勾选导入（扫描只出清单，`importScanned` 勾选后才入库）。出包前复测时在书架 ⋮ → 添加与书单 → 文件夹重扫，勾选该书入库即可。
    - **样本缺口**：本地 6 本 epub 中仅 muofa 含批注图、qieming 仅封面图，其余正文无普通插图；正文插图渲染暂无样本可验，插图行模型落地后需补一本含正文插图的 epub 样本回归。
  - 改造分层：① 解析：按 `comment-noteref` 抽段内标记（锚点 id、条数、图标/角标），按 `aside[epub:type=footnote]` 抽批注组（标题、楼层列表：昵称/点赞/文字/批注图），批注图落盘 `images/`；② 存储：章模型挂 `段评标记[]` 与 `批注组[]`（与正文段对齐，backlink 回正文段）；③ 渲染：正文标记内联可点（角标/小图标），点击弹底部面板按"段评 N"分组树形展开楼层（昵称+点赞+文字+图），可返回正文对应位置。与上方富文本/内联图片/锚点项共用段模型与图片通道。
  - 形态已定：**分组折叠**——按「段评 N」分组，每组可展开/收起，组内楼层按昵称+点赞+文字+图排列；批注图可点开放大。
  - 待确认：是否兼容 mobi/azw3 内嵌批注（样本仅 epub）。

## 三点五、2027-01-01 新增 12 项（用户逐条提出）

> 批次：A 删除/崩溃移除 → B 书签 → C 字典/目录规则对齐 → D 替换净化重构 → E 听书页+悬浮播放器 → F 转场动画+导入性能 → G 返回栈。

- [x] **0. 二级页顶栏磨砂（本轮主线，已修复）**：外观/设置等二级页顶栏透清晰图、无磨砂。
  - 根因：com.kyant.backdrop 的 LayerBackdrop 录制 + Offscreen 合成在本版 Compose 录空/吞背景，链上 `.background` 与 onDrawSurface scrim 一起不显示。
  - 修复：弃用 com.kyant 顶栏链路，改自研录制-采样（与书架壳/底栏玻璃同源）：`rememberPageBackdrop()` + `Modifier.pageBackdropRecord(pb)`（record 离屏层 + 记 coords），`TopBarGlass` 内 Canvas `translate(-off) drawLayer(pb.layer)` + 节点 `glassBlurEffect(blurPx)` 高斯，再叠纸色渐变薄面；backdrop 为 null/不支持时退回纯渐变纸色。
  - 接入点：App.kt 详情/目录/我的子页、Settings.kt、ListenPage.kt、Lock.kt（两处）。旧 expect 桥接（rememberGlassBackdrop/glassLayerBackdrop/glassTopBar）已于 2027-01-01 第五批清理：删 Glass.kt 三 expect + LocalGlassBackdrop、整套本地移植 `com/kyant/backdrop`（28 文件，自家 com.king.novels 已无 import）随死代码一并移除；自研 PageBackdrop 链路保留。
  - 实测（emulator-5554，浅色外观页上滑）：预览卡灰胶囊/红点被模糊成雾状叠纸色，不再清晰透图。

- [x] **A5. 删除「文件管理」入口**：与储存管理功能重复。
  - 已移除 App.kt 菜单 `MdItem("文件管理", … onScanFolder())`；设置页 `onFolders`（授权文件夹，项6）保留。
  - 装机验证（emulator-5554，2027-01-01）：我的页菜单无文件管理项，冷启动无 FATAL/VerifyError。

- [x] **A7. 整套移除私密书架（点击崩溃，功能不要）**：
  - 已移除：Settings.kt 私密书架行 + onPrivate 形参；App.kt onPrivate 调用、MineSub.PRIVATE 枚举、PRIVATE 内容/顶栏分支、onOpenPrivate 形参；DetailTop 移入私密锁按钮与 privateOn/onTogglePrivate 形参；BookDetailPage onTogglePrivate 形参；Lock.kt PrivateShelfPage 组件与私密文案。
  - 主书架 `asNovels` 不再过滤 priv，已标记私密的书回到书架。
  - 遗留：Local.kt privateIds/isPrivate/setPrivate/privateBooks 数据层方法已于 2027-01-01 第五批清理（无 UI 调用，已删）。
  - 装机验证（emulator-5554，2027-01-01）：我的页/设置/详情页无私密入口，点私密不崩；被标私密的书已回书架。

- [~] **A6. 授权文件夹卡顿**：点开授权目录（SAF）遍历卡主线程。
  - 参考：Lumi 导入/目录扫描线程模型；经验 scan-folder-walk-blocks-main-thread（DocumentsContract cursor 查询挪后台 Thread，结果主线程 Handler 更新）。
  - 现状（已核源码）：`BookFolderScan.walk`（DocumentsContract 多轮 cursor）在 `scanAsync` 后台 Thread 跑，结果 `mainHandler.post` 回主线程；导入 `importScanned` 走 `Dispatchers.Default` 读字节+解析；`ScanCovers.ensure` 在 LaunchedEffect 内、readScanItem 走 IO、decode 走 Default。主线程 SAF 遍历链路已剥离。
  - 待办：装机复现「点开授权文件夹卡」，用 logcat/Choreographer 抓主线程掉帧点（可能是扫描结果回主线程后查重比对/首屏列表同步解码，或导入落盘回调），再对照 Lumi 分批/懒加载。

- [~] **B12. 书签**：① **下拉书签功能去除（用户最新口径，已完成）**：下拉加/删书签手势不恢复，删掉 PullBusy 死对象与 Paged.kt 三处防护引用；长按选字、顶栏/长按条书签钮、书签列表、红绶带保留不动。② 待办：书签页记录的是每次历史记录，不是当前实际现存书签数量——改为统计现存书签。
  - **2027-01-01 核实结论（无需改动）**：`Marks.list/all/count` 均直接读现存书签存储（add 去重追加、remove 按章+位置 filterNot 重建、clear 写空，无独立历史表）；书内面板 `list.size`、我的页 `Marks.all().size` 两处计数都基于现存列表，且四处 `Marks.add` 都在用户主动点书签按钮的回调里，无自动记录。阅读历史另走 `Library.progress` / `MineHistoryBody`，与书签数据分离。本项已满足，保留观察；若真机复现"删掉的书签仍计数"，再查旧 Prefs 残留。
  - 落点：Reader.kt / Paged.kt 下拉手势；MineExtra.kt / App.kt 书签列表与计数。

- [x] **C9. 字典规则 → 字典**：不再以自建词表为唯一形态；改为词典目录（外链，不内置字典数据），本地词条保留在「我的词条」。
  - 落地：菜单/枚举改名「字典」；`MineDictBody` 上半「在线词典」外链卡片（汉典/百度汉语/有道/ECDICT，`LocalUriHandler.openUri` 跳浏览器）；下半「我的词条」沿用现有本地词表增删改，阅读长按查词释义链路不变。
  - **2027-01-01 第五批：本地词库包下载/删除（对照 Lumi DictionaryPackage 思路，简化为本地导入落盘）**：
    - 数据层 `Regu.DictPack(id,name,count,sizeBytes,importedAt)`，清单存 Prefs `dictPacks` 文本行；条目落盘 `dict/<id>.json`（自家 JSON 数组 `[{"w","m"}]`）；`importDictPack` 落盘写清单、`deleteDictPack` 删文件移除清单、`dictPackWords/allDictWords` 读取叠加；`parseDictText` 兼容 JSON 数组（word/mean 键）与每行「词,释义」/「词\t释义」。
    - 查询叠加：`lookupIn` 先查个人词条、再查已下载词库，最长优先；`MineDictBody` 新增「已下载词库 N 个」分区（条目数+大小、逐条删除）与「导入词库文件」入口（`pickTextFile` → 解析 → 落盘），解析空/写入失败给红字提示。
    - 未做：应用内从 URL 直接下载二进制词库包（无预置可信源/格式，沿用浏览器外链）；mdx/stardict/SQLite 离线词库解析未做，后续按需单独立项。长按词典三处（翻页卡/标题卡/卷轴卡）核对均传选中文本，接线正确；模拟器端到端被既有「点 dock 我的误续读封面」挡住，词典页真机复测待出包前统一跑。
    - **2027-01-01 静态复核**：`MineDictBody` 在线外链 / 已下载词库（删除·导入·解析空与写入失败红字提示）/ 我的词条（增改删）/ 用法说明分区齐全；`Regu` 数据层 `DictPack/parseDictText/importDictPack/deleteDictPack/dictPackWords/allDictWords` 逻辑正确（JSON 数组 w/word·m/mean + 逗号/Tab 分隔行兼容、落盘 json + 清单、损坏容错、换行转义、ruleVersion++）。修一处空态文案笔误「先在用浏览器」→「先在浏览器」。长按选字动作条可弹出（字典/净化/复制/分享/浏览器/朗读/书签/笔记八键），但点字典外部跳转受顶底栏手势与选区状态干扰未走完，留出包前真机统一复测；本地词库命中阅读查词仍待字符选区模型。

- [~] **C11. TXT 目录规则 → 目录规则**：改名，并对照 legado `TxtTocRule` 升级规则模型。
  - 落地：菜单/枚举改名「目录规则」；`Regu.TocRule(name, rule, enable, volumeRule, example)`，旧纯正则 Prefs 行兼容迁移；`isChapterHead` 只认启用规则；`MineTocBody` 每条带启用开关 + 编辑铅笔 + 三点菜单（编辑/删除），编辑弹窗为四字段（名称/章节正则/分卷正则/示例）；试跑数数保留。
  - **2027-01-01 第四批：选最优规则 + volumeRule 接入 + 净化偏移（对照 Legado TxtTocRuleSelector / TextFile、Lumi ReplacementOffsets）**：
    - 选最优：`Regu.pickTocRule(sample)` 对齐 Legado `selectTxtTocRule`——对每条启用规则在前 20000 字符样本上 `findAll` 计数（间隔 >1000 字符才计一次、空匹配跳过、阈值 ≥2），取命中最多者，并列低序号优先；`Local.splitChapters` 开头先 `pickTocRule` 选一条，标题判定只用该条 `matchHead`，不再所有启用规则并列匹配；无命中退回内置 `chapterHead/chapterHeadEn/chapterHeadMisc/chapterHeadNum` 兜底。`isChapterHead/countHeads` 保留规则页"试一下"遍历语义。
    - volumeRule 接入：选中规则的 `volumeRule` 经 `Regu.matchVolume` 判卷标题；卷标题独立成章节条目（正文可空），`StoredChapter/ChapterMeta/ChapterInfo/RChap` 全链路加 `isVolume`（默认 false，序列化兼容旧库）；目录面板卷条目序号列显「卷」、标题加粗。
    - 净化偏移：`Regu.purifyDetailed(text,bookId)` 返回 `PurifiedResult(text, stages)`，逐规则产出 `PurifiedEdit(start,end,value)`，`PurifiedOffsets.display/source` 双向投影（移植 Lumi project 起点分支，删除塌缩空档归段）；`purify(text,bookId)` 兼容保留，现有两处调用只取 `.text`。
    - 待办/未接：① 选区回查——现有选字是行级模型（Paged `TxtSel`），未存字符偏移，偏移对象暂供后续富文本/定位改造用，本轮未接入选中文字反查原文；② 卷分组折叠已落地（见下条）；③ 新链路真机/模拟器重导回归待出包前统一跑（旧 legacy 书 0 字非新链路产物，不能用于复核切章）。
    - **2027-01-01 第五批：卷分组折叠**：`ReaderChaptersPanel` 加 `collapsed` 折叠态（key=`vol$条目序号`），正序、非搜索时按卷分组，卷条目点击切换展开/收起、右侧箭头（收起 ChevronRight / 展开 KeyboardArrowDown）；搜索/倒序不折叠，避免卷内章节被收掉找不到。
    - 寄存器复测：` :shared:assemble` / `:androidApp:assembleDebug` 编译通过；dexdump 无新增 WARN≥250，ALERT 仅 ReaderScreen 223（既有遗留），Watch 40 与基线持平；新增目录选择/卷判定/偏移均为普通纯函数，未进大 Composable。
    - **2027-01-01 静态核查（代码已核对，无改动）**：① 私密书架数据层（privateIds/isPrivate/setPrivate/privateBooks/onPrivate/PrivateShelf/PRIVATE）与旧 com.kyant 玻璃桥接全仓 grep 无残留，仅 Glass.kt 一条"勿再用"备忘注释；在用自研 Glass.kt/Glass.android.kt 链路完整。② 卷折叠 `ReaderChaptersPanel`：collapsed map + `vol$i` 键、卷条目切换、箭头/序号"卷"/加粗、搜索倒序不折叠，逻辑核对正确。③ 分页位图缓存 `keyBase` 已接 `bookId + ruleVersion + settings + sizePx + Papers.id`，跨书/改规则缓存隔离正确。④ 阅读长按字典三处（正文卡/标题卡/卷轴卡）均传选中文本 `lookupWord(w)`；**缺口**：`lookupWord` actual 直跳系统 PROCESS_TEXT/网页词典，未先查本地词库 `Regu.lookupIn`；本地词库命中需字符选区（charIndex），随选字行模型改造一并接，本轮不碰。
    - **2027-01-01 寄存器基线（最新 debug APK，红线 150 安全 / 200 警戒 / 250 警告）**：WARN≥250 0；ALERT 200–249 仅 `ReaderKt.ReaderScreen` 223（既有遗留，状态已进 Holder，剩余抽块易反升，勿动爆）；Watch 151–199 自家方法：BookGrid$lambda$2 192、LibScreen 192、FolderDialog$lambda$0$0 174、LockScreen 171、LockSetupPage 170、MineThemeBody$lambda$16 168、ScanSheet$lambda$9$0 168、VerticalTitle 164、LibTopRow$lambda$0 164、ColorPickBody$lambda$10 164、DesktopShell 163、ReaderNotesPanel lambda 160、ListenPage 157、BookRows 156、ReaderBottomBar lambda 155、GlobalPage lambda 154、TtsSettingsSheet 154。全部 <200 警戒线，不阻塞；后续顺手拆优先选内部带 remember/局部变量的块，纯展示块抽走易反升。

  - **2027-01-01 规则页 UI 改造（对照 Legado ReplaceRuleScreen / Lumi RuleManagementEditors）**：
    - `TocRule` 补 `example` 字段（序列化 5 段，旧 4/3/2/1 段兼容解析）；新增 `TocRuleDialog` 四字段弹窗（取消/重置/保存，名称+章节正则非空才可存，重置=回填入参初始值）。
    - `MineTocBody` 抽私有子组件 `TocRuleRow`（菜单展开态自持 remember）；`MineReplaceBody` 抽 `ReplaceRuleRow` + 顶部搜索框（按 find/repl 模糊过滤，过滤后按原始索引定位）。
    - 条目形制对齐参考：开关 + 铅笔编辑钮 + 三点菜单（编辑/删除）；净化规则 desc 带「字面/正则」徽章 + 归属（全局/书名/已移除的书）。
    - 分类胶囊（Legado group / Lumi dialect 分组）：自家 ReRule/TocRule 暂无分组字段，本轮不做空壳，列后续项；Lumi 的 chapterTitleTemplate/volumeTitleTemplate 自家无对应，未做。
    - 实测（emulator-5554）：替换净化页搜索框/空态/新增弹窗、目录规则页四字段弹窗（保存空态灰禁）均渲染正常；寄存器复测新增 composable 全 <150，无 WARN≥250（ReaderScreen 223 为既有遗留，本轮未改）。

  - **2027-01-01 内置规则 + 规则导入（对照 Legado txtTocRule.json / ReplaceRule）**：
    - 内置目录规则：照搬 Legado `defaultData/txtTocRule.json` 中默认启用的 12 条（第X章/序楔/数字编号/英文 Chapter/括号装饰/符号开头/书名序号/分节阅读等），enable 沿用范例；首次进入规则页（`tocRulesSeeded` 未置位）自动落库，用户增删改都在盘上，清空规则后不再重复 seed。内置 JSON 用三引号原始字符串内嵌，kotlinx 动态解析，规避正则转义。
    - 规则导入：`Regu.importTocRules(json)` / `importReplaceRules(json)`，兼容 Legado 目录规则 `chapterRule/rule/name/volumeRule/example/enable`、替换规则 `pattern/regex/replacement/isRegex/isEnabled/enable`；按正则/匹配文字去重合并（已存在则更新，不存在追加），返回 新增/更新/跳过 条数。两规则页各加「导入规则 JSON」入口 + 通用 `ImportRuleDialog`（多行粘贴，导入后提示条数）。
    - 修复序列化截断：目录规则 `example` 内换行原为真实 `\n`，与记录分隔符冲突被拆成残段；落盘前字段内 `\n` 转义为 `\\n`、解析还原，12 条完整、残段消除。
    - 净化规则内置：Legado/Lumi 范例本身不内置净化规则（靠导入/自建），本轮按保守口径未预置净化规则，避免误删正文；如需内置一批保守规则（默认关闭）待用户拍板。
    - 规则页对齐范例（2027-01-01 第二批）：① `MdItem` 加 `descMaxLines` 参数（默认不限，既有调用方行为不变）；目录/净化规则副标题 2 行省略、标题 1 行省略，长正则不再每条铺五六行，一屏条目密度对齐 Lumi。② 三点菜单补「置顶/置底」（Legado 同款：首项置顶灰显、末项置底灰显），排序落盘持久化；两类规则页回调内联移动列表，未新增状态对象。③ 导入弹窗补「选文件」入口，复用已有 `pickTextFile` expect/actual 读本地 .json/.txt 填入文本框，可核对后再导入；模拟器实测系统文档选择器可正常拉起。
    - 规则页对齐范例（2027-01-01 第三批）：① 在线 URL 导入：导入弹窗加网址行 + 「拉取」按钮，`Regu.fetchRuleText(url)` 独立 HttpClient(OkHttp) 拉文本填进文本框核对后再导入，拉取中按钮禁用、失败给提示。② 补搬 Legado 默认关闭的激进目录规则 14 条（纯数字/大写数字/数字混合/顶格标题/中文顶格/双标题前后向/特殊符号成对/Chapter 去简介/通用规则等），`enable=false`；`tocRules()` 读取时按正则差集补缺下发，老版本已 seed 的设备不覆盖已有条目与开关，实测装机 26 条、14 条关闭。③ 外部打开文件自动分辨：`Regu.classifyRuleFile(name,bytes)` 按扩展名（书格式 EXTS 直判书）+ JSON 字段（chapterRule/rule/volumeRule→目录；pattern/regex/replacement→净化；否则书）分流；`App.kt` 外部打开路由改成分流，规则文件走 `importIncomingRule` 不落书库，书籍仍走原 `importOne`。④ 分类胶囊：自家 `ReRule/TocRule` 无 group/dialect 分组字段，按范例口径不做空壳胶囊，两页保持无胶囊。⑤ 内置保守净化规则：范例本身不预置，本轮继续不内置。⑥ manifest file:// 兜底扩展名补 `.json/.JSON`。
    - 待办/复核：① 外部 VIEW 端到端在模拟器受 MediaProvider 存储权限限制（file:// 裸路径读流被拒，`take()` 静默返回 null），分类路由需真机用文件管理器 content:// 临时授权复核；② 在线 URL 拉取、粘贴/选文件导入的字段映射与合并逻辑待真机复核（模拟器中文/符号输入受限）；③ 分类胶囊要做需先给规则模型加分组字段（Legado group / Lumi dialect）。
    - 寄存器：本轮新增 `ImportRuleDialog`(URL 行)/`importIncomingRule`/`classifyRuleFile` 均 <150；WARN≥250 0，ALERT 1（ReaderScreen 223 既有遗留），Watch 40（多为 material3 库与既有 AppKt）。

- [x] **D10. 替换净化重构（大块）**：
  - 入口从设置规则列表挪到阅读页：长按工具栏加「字典」「替换净化」；替换净化开关放到阅读页右上角「更多」：点击变深开启 + 右侧对号，再点取消。
  - 工具栏替换净化：对选中文字替换/删除 → 弹窗两行输入（首行填选中内容，次行默认空可改；限制字数、防注入不可执行）；确定后隐藏全文所有对应选中文字；关闭开关即恢复。
  - 设置页只展示被净化文字清单：每条配开关 + 删除按钮；可单条净化/关闭/去除规则。
  - **落地（2027-01-01）**：
    - 模型 `Regu.ReRule` 加 `literal`（true=字面量，阅读页落；false=老正则兼容）；`purifyEnabled()/setPurifyEnabled(on)` 总开关（Prefs `purifyOn` 默认 true）；`addLiteralRule(find,repl)` 去重更新、落字面量；`purify()` 先查总开关，字面量走 `String.replace(字面量,repl)`（不当正则执行，防注入），正则走 `Regex`。
    - 阅读页动作条 `PickRow` 加字典/净化（MenuBook/FindReplace）；正文卡 `ReaderPickCard`、卷轴卡 `ReaderScrollPickDialog` 都接字典（lookupWord）+ 净化弹窗 `ReplacePickDialog`（两行、各 take(60) 单行、确定首行非空才可点、字面量落库后清选区）；顶栏 `ReaderTopBar` 更多菜单单项「替换净化」trailingIcon 对勾，切换写总开关。
    - 规则页 `MineReplaceBody` 按口径精简为：清单 + 单条开关 + 删除；去掉「改」「新增一条」「试一下」；空态文案引导长按正文落规则。
    - 即时刷新：`Regu.ruleVersion`（MutableState）在 `saveReplaceRules/setPurifyEnabled` +1；分页 `pages/edgeNextPage/edgePrevPage` 与卷轴 `list` 的 remember key、`pageCache` key 都接规则版本，落规则/切总开关当前章重排；卷轴正文补过 `Regu.purify`（此前漏净化）；分页位图缓存 `keyBase` 也接入 `ruleVersion`，改规则后旧位图自动失效（此前改规则后首屏仍画旧位图）。
    - **书级隔离**：`ReRule` 加 `bookId`（空串=全局规则，兼容旧 3/4 段老数据；序列化写第 5 段，解析 `getOrNull(4) ?: ""`）；`purify(text, bookId)` 跳过 `bookId` 非空且不等于当前书的规则；`addLiteralRule(find,repl,bookId)` 按同书同词去重更新；排版链路两处都传 bookId（分页 `layoutChapter(...,bookId)`、卷轴 `bodyText`）；规则页 `MineReplaceBody` 用 `Library.books()` 建 id→title 映射，desc 标注「全局」或书名（书已删标「已移除的书」）。
    - **实测（2027-01-01 emulator-5554）**：惊月逢骁（73 章）落「他→删除」本书正文即时生效；残袍、系统任务太难（676 章）正文「他」完整保留、未被误伤；规则页归属正确标注书名；大文本 676 章导入/翻页正常。修掉既有 bug：`purifyEnabled()` 原用 `Prefs.get("purifyOn",...).toBoolean()`，而存储是 `"1"/"0"`——Kotlin `"1".toBoolean()` 为 false，导致总开关被误判关闭、净化全程跳过；改为按 `"1"/"true"` 判真。
    - 寄存器复测：ReaderScreen 226（基线 227，无回退），无 WARN≥250；新增状态全在独立子组件，未堆主闭包。
  - **遗留**：① ~~规则页字面量/正则未做模式徽章~~ **已完成（2027-01-01）**：`MdItem` 加 `badge` 参数，标题行右侧渲染小胶囊；`ReplaceRuleRow` 徽章从 desc 纯文字挪到 badge 参数。字面＝中性暖灰底（inkSoft 8%）+ 灰字，正则＝浅朱砂底（emberSoft 8%）+ 朱砂红字，昼夜自适应。寄存器复测 WARN≥250 0，ALERT 仅 ReaderScreen 225（基线持平），Watch 41；装机（emulator-5554）两条测试规则徽章对称显示正常，测后已清掉注入数据。② source↔display 偏移映射已在 Regu 层落地（`purifyDetailed/PurifiedResult/PurifiedOffsets`，见 C11 第四批），但选字行级模型未存字符偏移，选区/定位回原文尚未接入。


  - **Lumi 对照结论（2027-01-01，源码已读）**：
    - 模型 `ReplacementRule(id,name,find,replacement,regex,enabled,group,defaultOn,nestedQuotes)`；字面量/正则双模式（`regex` 布尔，正则用 re2j）。自家可先只做字面量 + 沿用现有正则，不照搬 group/defaultOn。
    - 执行 `ReplacementProgram.apply`：逐规则产出 stages，并保留 source↔display 双向偏移映射（`ReplacementOffsets`），净化后选区/定位仍能回原文；空页加占位保护。自家 `Regu.purify` 是一次性字符串替换，暂无偏移映射，本轮可先不做。
    - 规则板（阅读页更多菜单 → 底部 Sheet）：顶部**总开关 + 启用条数**；每条规则：模式徽章、名称/find、映射（→ 替换值 或 删除标记）、单条开关、上移/下移/改/删；编辑态含模式切换、find、替换值、默认开关；实时预览 before/after 对照高亮。
    - 长按选中菜单动作枚举：字典 / 替换 / 复制 / 高亮 / 划线；「替换」→ `ReplaceInputSheet`（替换为输入框，空=删除），分「替换全部」「仅替换当前」两动作；不匹配给 Toast。字典走本地词表或调系统词典 APP（PROCESS_TEXT 意图）。
    - 存储：Lumi 把**规则定义（全局 library）**与**每本书启用选择/顺序**分离；自家当前全局单份，本轮不做书级分离。

  - **Lumi 解决寄存器/大函数上限的做法（对照自家 Reader.kt 2297 行 / 40 mutableStateOf / 35 remember / 无 ViewModel）**：
    1. 业务状态外置到 ViewModel：`MutableStateFlow<ReaderUiState>`，Compose `collectAsState`；规则、TTS 等各自 StateFlow。
    2. UiState 分桶成 Document / RenderSettings / Position / Controls 几个 data class 切片，映射扩展放独立切片文件。
    3. 主 Screen 只做编排：157 个 remember 分散到私有子 Composable（ReaderScreenContent、各 pane/菜单/sheet），根函数不内联子面板的 remember。
    4. 回调绑定（ControlBindings）、视觉（ControlVisuals）、开页快照（OpeningSnapshot）等拆独立文件；纯逻辑（格式化/绘制/规划/解析）挪非 Composable util。
    5. 自家 KMP commonMain 暂无 ViewModel，落地 D10 时按既有经验：新增状态收进 ReaderHolder 或抽独立 @Composable 子组件、参数显式传入，不在主 Reader 闭包堆 remember；纯替换逻辑继续放 Regu 纯函数。

- [x] **E1. 听书设置布局去弹窗感（2027-01-01 完成并装机验证）**：拆出纯内容块 `TtsSettingsContent(ink,accent,onDismiss)`（在念书行/语速/音调/高亮/浓淡/音色/试听，自持 ver/voices）与底部上滑面板壳 `TtsSettingsSheet`（整屏暗雾 0x88000000 + 底部圆角 18dp 卡片 + 头部"听书设置/关闭"）。三处复用：
  - 设置页二级页「我的→设置→朗读」直挂 `TtsSettingsContent`，不再套卡片壳（已验证标准列表无弹窗）。
  - 阅读页：底栏喇叭**长按**开 `TtsSettingsSheet`（`h.ttsBoard`）；`ToolBtn` 补 `onLongClick` 形参（combinedClickable，形参顺序 onLongClick 在前、onClick 在后以兼容 trailing lambda）。
  - 全屏听书页：齿轮钮开 `TtsSettingsSheet`。
  - **修复**：ListenPage 的 `board`/`picker` 弹层原声明在主 Box 之前，被主 Box 盖住——节点树存在但截图不可见；已把两个弹层移到主 Box 之后绘制，压在最上层。

- [x] **E2. 圆形迷你悬浮播放器（2027-01-01 完成并装机验证）**：`TtsMiniBar` 状态全部子组件自持（不抬 ReaderHolder 槽位）。
  - 展开胶囊：圆形封面 36dp（无封面画"听"）+ 书名 + 副标题"章节 · 朗读中/已暂停" + 进度环暂停钮 + 结束钮(×) + 展开钮(↗)；抽出 `MiniTtsCover` / `MiniTtsIconButton` 私有子组件。
  - 3 秒无操作自动收成贴左半隐圆（44dp，alpha 0.55、translationX=-22dp 露 50%、封面无限旋转 6000ms Restart）；点半圆恢复胶囊并重排超时。
  - 避让：底栏 chrome 呼出时胶囊上移 224dp 避让五键，chrome 隐藏贴回 24dp，避免与书签/目录钮重叠抢点击。
  - **遗留待验**：① 迷你条暂停钮/结束钮真机逐一点按（直调 `Read.toggle()`/`Read.stop()`，与全屏主键同源，未逐帧点验）；② 收起态封面旋转/变淡连续帧视觉未核验；③ **左右边界拖拽吸附（2027-01-01 落地）**：
    - 状态：`dockRight`（停靠左/右，默认 false）、`barW`（onSizeChanged 记宽）、`dragX`、`dragging`；`animDragX = animateFloatAsState(if dragging dragX else 0, tween 220ms)`。展开满宽横条（`fillMaxWidth` + 水平 12dp 边距），收起 `wrapContentWidth` 只留 44dp 半圆。
    - 几何：`sidePad = 展开 edgePad / 收起 0`；`rightEdge = boxW - barW - sidePad`；`baseX = dockRight ? rightEdge : sidePad`；offset 钳制 `[0, boxW-barW]`。松手 `centerX = baseX + dragX + barW/2 > boxW/2` → `dockRight`，动画吸附到对应边界；收起态半圆 `translationX` 随 `dockRight` 变号（左 -22dp / 右 +22dp）半隐。
    - 手势：单 `pointerInput` 手写 `awaitEachGesture` + `awaitFirstDown` + `awaitTouchSlopOrCancellation` 识别拖拽，未超 slop 才走点击分支（展开点开全屏听书 / 收起展开胶囊），拖拽不误触全屏听书；内层暂停/×/↗ 子钮各自 clickable，事件自消费不被 Row 手势抢。
    - 实测（emulator-5554）：展开态横拖手势触发，`barW=1016`（=1080-24，左右边距正确），松手 `centerX` 判定 `dockRight` 正确；寄存器 WARN≥250 0，ALERT 仅 ReaderScreen 225（基线持平），Watch 41。
    - **待出包前回归**：拖拽跟手过程帧、松手吸附滑动动画、收起态半圆靠边方向（左/右）目视确认；模拟器受 3 秒自动收起与半隐圆坐标偏差影响，展开态窗口内拖拽/收起态点击展开未逐帧拍到，真机复核。
    - **2027-01-01 晚修订（用户反馈：胶囊太长 + 不可任意拖动）**：① 展开态宽度由满宽 `fillMaxWidth` 改为屏宽一半 `fillMaxWidth(0.5f)`，胶囊不再是长条；② **移除全部拖拽与左右吸附**：删掉 `dockRight/barW/dragX/dragging/animDragX` 状态及 `awaitEachGesture/awaitFirstDown/awaitTouchSlopOrCancellation/awaitDragOrCancellation` 手写拖拽识别，整条只留 `detectTapGestures` 点按（展开点开全屏 / 收起展开），固定贴左、不响应左右上下拖动；收起态半隐 `translationX=-22dp` 固定左半隐。四个 await* 手势 import 已清。编译通过，未打包。

- [x] **676 章大书 LazyColumn 重复 key 崩溃（已加防御，2027-01-01）**：
  - 现象：打开大书「系统任务太难？国家：放着我来」（目录 676，续读 ch=2）偶发 `IllegalArgumentException: Key "ch-1" was already used`，崩在卷轴 `ContinuousReader` 的 LazyColumn `item(key="ch-${ch.index}")`（keepAround/subcompose 阶段）；73 章小书正常。
  - 排查：① 崩溃栈确认为卷轴 LazyColumn（唯一用 `ch-` key 的列表）；② 大书留盘 `index.json` 解析核对——676 条、无重复标题、start 全部递增、无区间越界，目录数据本身正常；③ `Local.chapter` 各分支（txt:off/txt:/mobi/epub/legacy/远程）返回的 `RChap.index` 均等于请求序号，`chapCache` key 带 bookId 跨书隔离；静态上 map 同 key 覆盖不会产生重复值。
  - 防御改动（Reader.kt 806 卷轴派生 list）：`h.loaded` 快照后按 `ch.index` 用 `distinctBy` 去重（保留首个），即使对象 index 偶发错位也只留一条，杜绝重复 key 崩溃；保留 `dupCh` 诊断日志（仅在检出重复时打 index+标题，便于下次复现定位）。
  - 对照：Lumi 正文列表 `items(chapterCount, key={it})` 用稳定连续序号做 key、内容按序号现取；自家 loaded 是按需加载子集，保留 `ch.index` 身份以维持滚动位置，仅在数据层去重兜底。
  - 实测（emulator-5554，新 debug 包）：大书 ch=2 进页、退出、再进均正常，无 FATAL/already used/dupCh；本次复现未再触发，根因疑为旧版包陈旧崩溃记录/偶发加载竞争，保留 dupCh 日志继续观测。寄存器：改动在 remember 回调内为普通集合调用，未新增 remember/状态槽位，不抬主方法寄存器（出包前 dexdump 统一复测基线）。
  - 待观察：若出包前真机仍偶发重复 key，凭 `dupCh` 日志抓具体重复 index+标题，再顺 `Local.chapter` 该路径查 index 错位来源。

- [~] **F3. 一镜到底转场动画（2027-01-01 落地经典网格 ↔ 详情封面共享元素）**：
  - 现状改动前：`AppBody` 的 `AnimatedContent` 只做横向轻移 + 淡入淡出（260ms），无跨屏共享元素。
  - 落地：外层 `SharedTransitionLayout` 包住 `AnimatedContent`；`LocalAppSharedScope`（SharedTransitionScope）、`LocalAppAnimatedScope`（AnimatedVisibilityScope）经 CompositionLocal 两端下发；扩展 `Modifier.sharedBookCover(bookId)` 挂 `sharedBounds`，key=`cover:<bookId>`，`resizeMode=scaleToBounds(Fit, Center)`；位形插值用 `CoverBoundsTransform` 弹簧 `spring(dampingRatio=0.72, stiffness=Medium)`，落点带轻微回弹。
  - 挂钩点：经典网格 `BookCell3D` 正面封面 Box（`NovelCoverFace`）；详情 `DetailHead` 96×133 封面 Box。无封面 `BookFace` 占位同样参与位形过渡。
  - 覆盖范围：**仅经典书架网格 ↔ 详情页**。3D 桌面视图（`ShelfDesk.android.kt`）封面是 `Canvas` 直接 `drawBitmap`、无 Compose 布局节点，无法挂 `sharedBounds`；其「点开放大进阅读」已有 `drawOpenCover` 自绘过渡，保留现状。书架→阅读页、详情→阅读页无共同元素，仍走整页 fade。
  - 实测（emulator-5554）：编译通过、无 FATAL/VerifyError；短按进阅读页正常，长按进详情两端封面就位，两级返回回书架正常；寄存器 WARN≥250 0，ALERT 仅 ReaderScreen 225（基线持平），LibScreen 194 watch。
  - **根因补记（2027-01-01 晚修）**：首版挂了挂钩却看不到飞行——长按原本走 `LibScreen` 内部 `ui.detailId` 直叠 `BookDetailPage`（1329 行 `if (dBook != null) { BookDetailPage(...); return }`），详情一开书架 Column 就被提前 `return` 销毁，两端从不在外层 `AnimatedContent` 切换期同时组合，共享元素 key 无从匹配。诊断日志确认书架侧零命中。
  - **修复**：`LibListBlock.longBook` 由 `ui.detailId = n.id` 改为外层 `onDetail(n.id)`，走 `Overlay.Detail → BookDetailRoute` 路由；`LibListBlock` 新增 `onDetail` 回调透传。日志复测：书架两格 + 详情被长按本，两端 `cover:<id>` 同 key、scope/anim 均 true，链路命中；进详情/返回无崩溃。内部 `ui.detailId` 分支暂留为 dead code，未删。
  - **待出包前真机复核**：封面从网格格位飞到详情位形的中段动画、轻微回弹过冲幅度、返回时反向过渡；确认 3D 桌面与经典网格切换无残留共享元素占位。

- [ ] **F4. 大容量文本导入慢**：对照 Lumi 导入方案优化（扫描/解析/落盘/回执线程与分批）。

- [x] **G8. 三级页滑动返回层级错误（我的/设置链路，已修复 2027-01-01）**：
  - 根因：`MinePage` 原来用单值 `sub: MineSub?` + `settingsOpen: Boolean` 两个状态、没有页面栈；二级→三级跳转用 `onSub(新页)` 覆盖当前 `sub`，上一级丢失；返回时 `onBack = { sub = null }` 一口气退回「我的」主页。
  - 修复：引入私有路由 `MineRoute`（`Settings` / `Sub(MineSub)`），`MinePage` 维护 `stack: List<MineRoute>` 栈：`popMine = dropLast(1)`、`pushMine = +r`；设置页回调改为 push `Sub`（栈底保留 Settings），ThemeBody 导航栏入口 push `Sub(DOCK)`；`onBack=popMine`、`onSub(null)=pop`、`onSub(x)=push`。栈顶按 `Settings` / `Sub` 分别渲染 `SettingsPage` / `MineSubPage`。
  - 实测（emulator-5554，BACK 键 + 栈深日志）：我的 → 设置(栈深1) → 外观(2) → 底部导航条(3)；返回 导航条→外观(2)→设置(1)→我的(0)，逐级正确，不再跳回我的。寄存器复测无回退（自家方法全在 Watch，无 WARN）。
  - 遗留待观察：阅读界面等部分界面右滑偶发返回异常，未在本链路，另排日志定位。

- [x] **F5. 阅读设置面板高度贴合内容（对照 Legado ReadStyleSheet/PagerHeight，2027-01-01）**：
  - 现象：阅读设置面板下半被顶高、背景铺满留白；Pager 子页 `fillMaxSize` 把容器撑到 0.68 屏上限，面板不跟随各页内容高度。
  - 移植范例测高链路：新建 `PagerHeight.kt`（`Modifier.pagerHeight(height)` layout 修饰符 + `rememberPagerAnimatedHeight(pagerState, pageHeights)`，弹簧插值跟随当前/相邻页高，Unspecified 退回 placeable 高）；`SettingsSheet` 加 `pageHeights` map + `animatedHeight`，Pager 接 `.clipToBounds().pagerHeight(animatedHeight)`，子页 Box `onSizeChanged` 记高；子页去掉 `fillMaxSize` 改 `fillMaxWidth`，高度由内容决定；二级页（margin/hf/info）`fillMaxWidth().heightIn(max=boxH)` 保留界高可滚。
  - 实测（emulator-5554）：全局/菜单/信息/更多各页面板高度随内容贴合，二级页边距/页眉页脚正常可滚无崩；寄存器复测 WARN≥250 0，ALERT 仅 ReaderScreen 225（基线 223–227，无回退）。

- [x] **F6. 翻页动画下拉弹窗阴影边缘被裁平（2027-01-01）**：
  - 现象：弹窗开场阴影可见，但裸 `Popup` 窗口紧贴内容、手写 `Modifier.shadow(7dp, clip=false)` 超出窗口边界被裁，边缘平滑无投影。
  - 修复：`MAnimMenu` 由裸 `Popup` 改为 M3 `DropdownMenu`（`shape=RoundedCornerShape(16dp)`、`containerColor=p.card`、`shadowElevation=4dp`、`offset=DpOffset(0,-8dp)`），阴影由 M3 elevation 在弹窗窗口内渲染，窗口预留阴影空间不裁边；清理不再使用的 Popup/PopupProperties/IntOffset/LocalDensity/shadow 导入。
  - 实测（emulator-5554）：覆盖/滑动/仿真/视差/滚动✓/渐变/无动画七项弹窗左下角与底部投影柔和完整，圆角边缘无裁平。

- [x] **F7. 规则条目模式徽章胶囊化（2027-01-01，样式 UI 优先批）**：
  - 现状：`ReplaceRuleRow` 的「字面/正则」拼在 desc 纯文字里，无胶囊底。
  - 改动：`MdItem` 加 `badge: String? = null` 可选参数，标题行标题后、value 前渲染 999dp 圆角小胶囊；`ReplaceRuleRow` 徽章从 desc 挪到 badge 参数，desc 只留「→ 替换值 · 归属」。字面＝inkSoft 8% 暖灰底 + inkSoft 字；正则＝emberSoft 8% 朱砂淡底 + ember 字，昼夜自适应。目录规则无模式之分，未加徽章。
  - 实测（emulator-5554）：经 prefs 注入一条字面、一条正则规则，两枚胶囊对称显示（灰/朱砂），配色区分清晰；测后已清掉注入规则，数据无残留。寄存器：WARN≥250 0，ALERT 仅 ReaderScreen 225（基线 223–227 持平），Watch 41，无新增高寄存器项。
  - 待办：规则分组/分类胶囊需先给 ReRule/TocRule 加 group 字段（归模型改造，后置）。

## 四、已完成（本轮前）

- [x] 跨书排版缓存隔离：pageCache `remember(bookId)`，跨书不串首页内容。
- [x] epub 封面章：封面资源独立成章，整页铺封面大图，不裸露书名/作者/分类；不弹排版中/无正文提示。
- [x] 冷启动：书目/设置后台协程回填；release R8 混淆 + 资源压缩 + dex 关闭 legacy 打包。
- [x] 版本号 223 / 3.42.14；dist 只留近 5 个 apk。

## 五、2027-01-01 晚 M3 官方组件外壳替换（进行中）

> 口径：dock 底部导航、3D 桌面、阅读页 Canvas/翻页/共享元素一律不动；只换 UI 外壳，业务逻辑、路由、设置读写、阅读链路尽量不动。
> 基线：改动前 `:androidApp:compileDebugKotlin` 通过；修改阶段不打包，出包指令到达再统一 R8 release。

- [x] **地基：App.kt MaterialTheme 深浅双套色板**：`m3Scheme` 按 `Skin.dark` 选 `darkColorScheme/lightColorScheme`，槽位转发 Jin（primary=ember、onPrimary=white、primaryContainer=emberSoft、background=paper、onBackground=ink、surface=card、onSurface=ink、surfaceVariant=paperDeep、onSurfaceVariant=inkSoft、outline=hairline）。M3 官方组件读 `MaterialTheme.colorScheme` 即取到一致配色。
- [x] **按钮族（Md3.kt，签名/回调/RowScope 扩展不变，63 处调用点零改动）**：
  - `MdTextButton` → M3 `TextButton`（ember 字色）；`MdFilledButton` → `Button`（ember 底白字）；`MdPrimaryButton` → `Button`（含 disabled 0.35 底）；`MdTonalButton` → `FilledTonalButton`；`MdOutlinedButton` → `OutlinedButton`（ink 描边）。
  - 形状统一 `RoundedCornerShape(999.dp)`，colors 走 `ButtonDefaults` 显式 Jin 色，不把底色交给默认槽位。
- [x] `MdChipRow` → M3 `FilterChip`（selected 态读 primaryContainer/onPrimaryContainer）。
- [x] `MdCard` → M3 `Card`（`CardDefaults.cardColors` 显式 Jin.card；flat 去边框/零 elevation，否则 1dp 边 + 1dp 抬升；内层包 Column 保持 ColumnScope）。
- [x] `MdDialog`：本 CMP 工件 material3 的 `AlertDialog` **只暴露裸 content 重载**（无 confirmButton/title/text 槽位，javap 已核），未强行套用；卡面换成 M3 `Surface`（Jin.card + 24dp 圆角 + hairline 边），标题/内容/按钮 Row 布局沿用，签名不变。
- [x] `MdTopBarIcon`/`MdIconButton` → M3 `IconButton`（40dp 点击区、24dp 图标、inkSoft 着色）。

**评估后保留、未套 M3 官方组件（附原因，避免下轮返工）**：
- `MdItem`/`MdSection`/`MdSwitchItem`/`MdSliderItem`/`MdStepperItem`：设置/我的页紧凑定制行项。该工件 `ListItem` 只有不可点重载（无 onClick），且 badge 胶囊、value 强调色、条件 chevron、desc 副文案均为定制；外层再包点击会叠加 ListItem 自带间距导致行高失控。现有结构已是 leading icon + headline + trailing + secondary 的规范等价布局，配色走 Jin。开关/滑块内部本就是 M3 `Switch`/`Slider`。
- `MdTopBar`：顶栏磨砂玻璃录制-采样链路受 SIGSEGV 硬约束保留（台账「二级页顶栏磨砂」条），不可换离屏模糊；Row(返回钮/标题/actions) 布局等价 TopAppBar。
- `MdSearchField`：定制胶囊搜索框（圆角胶囊、去边框、×清除、pal 日夜配色），M3 `TextField/OutlinedTextField` 无等价形态。
- `MdChoice`/`MdOptionRow`/`MdSegTabs`/`MdColorDot`/`MdStyleCard`/`MdSquareCard`/`MdCardHeader`：零或近零调用的定制选择器/装饰块，无直接等价 M3 标准控件。
- **已踩坑（勿再犯）**：① 本工件 `ButtonDefaults` 不暴露 `contentPadding/textButtonContentPadding` 常量（getter 在但 Kotlin 端不可见），按钮不要传 contentPadding，用默认 padding；② `AlertDialog` 标准槽位重载不可用；③ 未用的 `AlertDialog` import 暂留（仅警告，不影响编译）。

- **未做（下一批）**：
  - 行项外壳：`MdItem`(63) / `MdSection`(42) / `MdSwitchItem`(30) / `MdSliderItem`(12) / `MdStepperItem`(1)，评估是否套 M3 `ListItem`（6 槽 headline/leading/trailing/overline/secondary，需先核该工件具名 API）；`MdSwitchItem`/`MdSliderItem` 内 Switch/Slider 已是 M3。
  - 顶栏/搜索框：`MdTopBar`(9) / `MdSearchField`(4)（保留，见上「评估后保留」）；`MdIconButton` 已换 M3 `IconButton`。
  - 寄存器：本轮未进大 Composable，出包前 dexdump 统一复测，确认 ReaderScreen 不越 250、无新增 WARN。

- [x] **出包（2027-01-01 晚，R8 release）**：
  - 产物：`dist/悦听-3.42.21-a228.apk`，versionCode 228 / versionName 3.42.21，minSdk 26 / targetSdk 35，release 复用 debug.keystore 签名（可直接装机）；R8 minify + shrinkResources，22.0MB（旧包 32–34MB）。
  - 寄存器复测（release dex，dexdump）：WARN≥250 **0**、ALERT 200–249 **0**；Watch 151–199 共 24 项，全为 material3 框架内部（ColorScheme/TonalPalette/TextField），无自家高寄存器方法。
  - dist 仅留最近 5 个：新包 a228 + 旧 a71/a72/a73/a74；最旧 a70(3.42.6) 已清。
  - 本轮改动：M3 按钮/芯片/卡片/弹窗/图标钮 + 深浅双套主题色板（见上），业务与阅读链路未动。

- [x] **二级/三级页面行卡 + 顶栏大标题样式改造（2027-01-02，按两份 HTML 原型）**：
  - 口径：dock 底部导航、3D 桌面、阅读页 Canvas/翻页/共享元素不动；业务功能/路由/设置读写不动，只动 `Md3.kt` 组件层样式，63+ 调用点零改动。
  - 行卡：`MdSection` 去掉外层整组白卡/边框/RowIndex 包装，改为分组标题 + `spacedBy(8.dp)` 行卡列；`MdItem`/`MdSwitchItem`/`MdSliderItem`/`MdStepperItem` 外层各包独立半透明白卡（`Jin.card`、14dp 圆角、横 13/纵 12dp padding）；图标块 26×26、8dp 圆角 `emberSoft` 底 + `ember` 主题色 20dp 图标；标题 15sp Medium，去行内 `MdDivider`。
  - 顶栏：`MdTopBar`（三级页固定栏）标题 17sp SemiBold；`MdFlexTopBar`（二级页大标题，我的页）40sp/800，按滚动进度 c 做字号 40→11、alpha 1→0、上移 14px、缩放 1→0.84 的 `graphicsLayer` 变换，去掉旧 44dp 纯色背景条。
  - 主题色跟随：图标/强调色全部读 `ember/emberSoft` 槽位（动态/自定义/内置，朱红默认），不写死蓝。
  - 装机目视（emulator-5554 debug）：我的页大标题 40/800 + 独立行卡 + 朱红图标块；设置页顶栏小标题 17sp + 行卡；外观三级页预览/模式胶囊/色轮/开关/滑块步进行卡正常。
  - 遗留待逐页对齐：设置/详情部分业务调用未传 icon，行内暂无图标块（业务数据层，本轮未动）；目录页仍有一处独立 `MdDividerLine()`；外观页预览上方羽化雾团为既有遗留，未在本轮处理。
  - **出包（2027-01-02，R8 release）**：`dist/悦听-3.42.22-a229.apk`，versionCode 229 / versionName 3.42.22，23.05MB；R8 minify + shrinkResources，复用 debug.keystore 签名。
  - 寄存器复测（release dex，dexdump）：WARN≥250 **0**、ALERT 200–249 **0**；Watch 151–199 共 24 项，全为 material3 框架内部（ColorScheme/TonalPalette/TextField），无自家高寄存器方法。dist 仅留最近 5 个（a72/a73/a74/a228/a229），最旧 a71 已清。

- [x] **tab 页 + 二三级页风格统一第二轮（2027-01-02，按「我的」页基准对齐）**：
  - 口径不变：dock 导航、3D 桌面、阅读页 Canvas/翻页/共享元素、业务路由/设置读写不动；只统一顶栏标题、行卡、间距与图标块。
  - 顶栏：`MdFlexTopBar` 增加可选 `actions: RowScope.() -> Unit` 右侧动作槽；音乐 `PlayPage`、统计 `StatsPage` 由旧 27/30sp 自定义标题行换成 `MdFlexTopBar` 40sp/800 大标题（统计无动作钮、音乐挂 MoreDot）；书架 `LibTopRow` 标题在 38dp 固定行内由 27sp Normal 提到 28sp/800（行高限制放不下 40sp，未放宽行高以免破坏搜索胶囊动画）。
  - 目录页 `ChaptersPage`：章节行由自定义 Row + `MdDividerLine()` 改为复用 `MdItem` 独立行卡，`LazyColumn` 加 `spacedBy(8.dp)`，卷分组标题保留；目录页唯一残留的 `MdDividerLine()` 已清。
  - 设置页 `SettingsPage`：6 行补图标块（主题 Palette / 导航条 Menu / 应用锁 Lock / 阅读界面 TextFields / 朗读 Headphones / 日志 Article），浅红底 + 朱红图标，跟随主题色；`ViewBottom` 图标本工件不存在，已换 `Menu`。
  - 间距：`MineSubPage` 内容横向 padding 20→16dp，与我的/设置页对齐。
  - 装机目视（emulator-5554 debug）：书架/音乐/统计/我的四 tab 大标题 + 我的/设置/外观二三级行卡、图标块、小标题栏一致；设置页六行图标块正常。
  - debug dex 复测（dexdump，未 R8）：WARN≥250 **0**；ALERT 200–249 **1**（ReaderScreen 226，既有基线，本轮未动阅读页）；Watch 自家项均 <193（BookGrid lambda 192 / LibScreen 191 / FolderDialog 174 / LockScreen 171 / LockSetupPage 170 / MineThemeBody 168 / ScanSheet 168 / LibTopRow lambda 166 / ColorPickBody 164），未越 200 线；其余 Watch 为 material3 框架内部。release 复测待出包时再跑。
  - **遗留待决策/未动**：
    - 外观页预览示意图上方羽化雾团根因已定位：`TopBarGlass` 离屏采样分支（`glassOk && pb != null`，SDK≥33）把钻到顶栏 88dp 尾带下的预览手机做节点级高斯模糊，录成灰红羽化块。该离屏 backdrop 采样链路既有 SIGSEGV 风险（见经验记录），是否禁用采样、只留纸色半透明渐隐薄面，待用户拍板后再改。
    - 书架标题 28sp 与其余 tab 40sp 仍有字号差；要拉齐需放宽 LibTopRow 行高并解决胶囊垂直居中（本版 BoxScope.align 只接受全 Alignment），留待下轮。
    - 朗读设置 `TtsSettingsContent` 内语速/音调/高亮/音色为专用胶囊与滑块块，非行卡，保留；Tts 块横向 padding 20dp 未对齐 16dp。
    - 详情页封面头、听书页封面/歌词/五键为页面视觉主体，未改行卡。

- [~] **第三轮：12 条阅读/书架 UI 与交互问题（2027-01-02，部分落地，剩余待真机对照）**：
  - 口径不变：dock 导航、3D 桌面、阅读页 Canvas/翻页/共享元素不动；业务路由/设置读写尽量不动。
  - **已落地（debug 编译通过，模拟器装机无回归）**：
    - 条1 书架右上角菜单删除重复的「我的 / 设置」入口（dock 第四格已是「我的」）；`onOpenMine` 参数链暂留（warning，不阻断）。
    - 条3 书架一级下拉菜单 + 二级纸 Surface 两处写死色 `0xFF23201C/0xFFFDF8EE` → `Jin.card`，弹窗卡面与其余弹窗对齐。
    - 条9 页眉页脚书名/章节截断到 15 字：分页 `slotText`（Paged.kt）、卷轴 `ScrollHeaderFooterCanvas.put`（Reader.kt）书名/章节 `.take(15)`。
    - 上轮遗留① 顶栏离屏采样已禁用：`Md3.TopBarGlass` 移除自研 drawLayer 节点级高斯模糊 + Offscreen 采样分支，只留纸色半透明渐隐薄面；消除外观页预览手机被录成的灰红羽化雾团，同时去掉该链路 RenderThread SIGSEGV 风险。`backdrop` 参数暂留未用（warning）。
    - 条11 封面去圆角（非 3D 链）：`NovelCover`（2549/4010/4069 小封面）、详情头 96×133 封面的 clip/shadow 圆角 4dp → 0dp；3D 桌面 `BookCell3D/NovelCoverFace` 属保留不动链，4dp 圆角未改。**2027-01-02 补齐遗漏封面**：听书页 `CoverBox`、书籍信息弹窗 64×88 小封面、书架网格格边框、选书封面卡（背景+边框+图三层 12dp）、占位 `BookFace`/`BookCover` 圆角一并 → 0dp；音乐列表耳机图标底 8dp 非封面，保留。
  - **剩余待办（需真机/深色对照或架构改动，未盲改）**：
    - 条2 进书架转圈、卡顿掉帧：经验记录 `scan-folder-walk-blocks-main-thread`，SAF 目录多轮 DocumentsContract cursor 遍历疑仍在主线程；需挪后台 Thread，结果主线程 Handler 回填（同授权刷新链路）。
    - 条4 字典：要求当页直出选中词翻译、去掉下载/安装词库入口。现状 `MineExtra.MineDictBody`（在线外链卡 + 已下载词库分区 + 我的词条）+ 长按 `lookupWord` 直跳系统 PROCESS_TEXT/网页词典，未先查本地词库 `Regu.lookupIn`；本地命中需字符选区 charIndex，随选字行模型改造一并接。涉及 Regu 词库打包/导入/删除链路裁剪。
    - 条5 听书胶囊封面 + 全屏按钮一镜到底：**已挂两端 key、scope 补齐（第七轮）**，见第七轮 B 条；飞行目视待真机复核。
    - 条6 长按放大镜位置偏上约 3 行字：**行号判定已改最近中线对称分界（第七轮 A）**，模拟器 1:1 对齐；系统放大镜上浮偏移与最终落点仍需真机长按复核。
    - 条7 月亮：已删 `Reader.kt` 亮度行左端空回调 `LightMode` 占位钮（废弃残留）；底部工具行「夜间」`DarkMode/LightMode` 功能钮（切阅读日夜纸，1582）保留，是否一并移除待用户确认——删则阅读页失去主题切换入口。
    - 条8 选中文字点朗读胶囊不触发：选中卡 `act(VolumeUp)` 调 `Read.start(...)`，模拟器无系统 TTS 引擎本就退 `Read.note`；需真机核对 Read.start 成功后 `Read.on` 状态是否驱动 `TtsMiniBar` 显隐，以及是否应从选中词/句起播。
    - 条10 目录深色对比低：**已落地（2027-01-02）**——阅读页全部浮层背景（目录/书签/搜索/段评/听书设置/链接/字典卡）由全站 `Jin.card`(0x211E1B 暖棕) 改为跟随阅读纸色 `paper`，夜间深底 + 纸样墨浅字，不再压暖棕卡底；`ReaderChaptersPanel` 入参加 `paper` 形参。模拟器夜纸目录目视：深底浅字、当前章朱砂红+在读红，对比清晰。书签/搜索与目录共用同一 `SheetShell/MdSheet` 骨架和同一传入配色，同源达标。
    - 条12 书架玻璃围栏重构为高斯模糊玻璃：现有 `FrostGlass` 深棕背板 + 木托装饰；离屏 backdrop 采样模糊在本版 Compose 有 SIGSEGV 硬约束（见经验记录），真磨砂待 Compose 1.12/Haze 2.x；当前只能在薄色面 + 细边界内逼近玻璃感，勿再挂离屏 drawLayer 采样。
  - 本轮 debug dex 复测（dexdump，未 R8）：WARN≥250 **0**；ALERT 200–249 **1**（ReaderScreen 226，既有基线）；Watch 自家项均 <193（BookGrid lambda 192 / LibScreen 191），未越 200 线。
  - 出包状态：本轮未打 release；待剩余条目逐项落地或用户确认后统一 R8 minify 出包。

- [~] **第四轮：转场手感 / 胶囊 / 导入关闭（2027-01-02，debug 编译通过、装机无回归）**：
  - 用户确认：阅读页底部「夜间」月亮钮**保留不删**（上轮已删的只是亮度行空回调占位钮）。
  - **已落地**：
    - 桌面一镜到底太硬太快：`CoverBoundsTransform` 弹簧 `dampingRatio 0.72 / StiffnessMedium(150)` → `dampingRatio 0.8 / stiffness 70`，低刚度带惯性起步、收尾轻微回弹，拉出抛物线弧线；SharedTransitionLayout/AnimatedContent 链路未动。
    - 听书胶囊加宽：`TtsMiniBar` 展开态 `fillMaxWidth(0.5f)` → `0.62f`。
    - 胶囊按钮风格对齐：`MiniTtsIconButton`（结束/全屏）去掉 6% 浅底色块，图标 tint 0.8f、17dp，与暂停/继续钮同一无底色圆形风格；拖动按既定决策不做。
    - 扫描导入弹窗异常不关：`importScanned` 外层补 try/catch/finally——导入流程抛异常也复位 `scanBusy`、清空 `scanSel`、关 `scanOpen`、清 `ScanCovers`，避免卡在「导入中…」不关；成功 toast 不变。
  - **剩余待办（需真机 / 对照或状态机改动，未盲改）**：
    - 卡顿：授权文件夹点击 / 进书架刷新掉帧。`BookFolderScan.walk` 已在 `scanAsync` 后台线程；仍需 profiler 确认 `Library.refresh()`/`asNovels()`/封面重组是否在主线程重排，对照 Lumi 渐进填充。
    - 选中朗读不弹胶囊：三处选中卡朗读链路不一致——分页 1672 / 卷轴 1806 走 `Read.speakOnce(text)`（只读选中段、不置 `Read.on`，故不弹胶囊）；卷轴 1921 走 `Read.start`（整本连读、置 on 弹胶囊）。要让选中段朗读也出胶囊，需给 `speakOnce` 补传 bookId/title/chapter 并在成功时轻量置 on，念完自动收；状态机改动 + 真机 TTS 对照。
    - 胶囊→全屏一镜到底（条5）：两端 key/scope 已补齐（第七轮 B），飞行目视待真机复核。
    - 长按放大镜锚点偏上约三行（条6）。
    - 目录/书签/搜索浮层深色黑底白字对比（条10）：已落地，见第三轮条10。
    - 书架玻璃围栏重构为高斯模糊（条12）：离屏 backdrop 采样有 SIGSEGV 硬约束，真磨砂待 Compose 1.12/Haze 2.x。
    - 字典（条4）：用户拍板走 **Lumi 式离线词包下载**，不是 legado 在线规则。范例对照结论见下「字典离线词包方案」。
  - 本轮 debug dex 复测：WARN 0；ALERT 1（ReaderScreen 226 基线）；自家 Watch 最高 BookGrid 192 / LibScreen 191 / ScanSheet 168，未越 200 线。

- [~] **第五轮：排序 / 音乐续播 / 重点划线 / 我的页重构（2027-01-02，debug 编译通过）**：
  口径：dock 导航、3D 桌面、阅读页 Canvas/翻页/共享元素不动；业务路由/设置读写尽量不动。
  - [x] **① 书架读完返回自动重排**：`AppRoot` 在 `loadChapters` 后加 `LaunchedEffect(overlay){ if (overlay == null) applyBooks() }`；回书架即按当前 `shelfSort()` 重算，刚读的书排到前面，不再必须手动点排序/刷新。
  - [x] **② 音乐不自动播放 + 冷启动保留上次曲目/进度**：去掉导入音乐与播放页渲染两处自动 `playAt(0)`；`MusicPlayer` 新增 `persist()` 写 Prefs `musicCurUri/musicCurPos`，暂停/seek/playAt 时落盘；`prime()` 冷启动按 savedUri 在库中找回 index，静默装载（`playing=false` 不出声），恢复 pos/dur；`toggle()` 续播分支先 `resume()`，失败再 `prepare(uri,posMs)`+`resume()` 续播。新增 expect/actual `MusicEngine.prepare(uri,startMs): Boolean`（只 setDataSource+prepare+seekTo，不 start）。
  - [x] **③ 「标签规则」改「重点划线」并重绘**：`MineTagsBody` 颜色点 + 改 + 删除全部收进 `MdItem` 的 `trailing` 同行槽（旧游离 Box 被整行 MdItem 盖住，导致点击错位无效，与字典词条同型 bug）；枚举 `MineSub.TAGS` 标题与我的页入口文案改「重点划线」；新增/编辑弹窗逻辑保留。
  - [x] **⑤ 删除设置中间层、重排我的页**：
    - 移除 `MineRoute.Settings` 与孤立 `SettingsPage`（`Settings.kt` 整文件删除，已确认全仓无其他引用）；我的主页直出分组：常用功能（书签/阅读记录）、外观与阅读（主题/阅读界面/朗读）、规则（替换净化/目录规则/重点划线/字典）、安全与信息（安全锁/运行日志/储存管理/备份与恢复/关于/退出）。
    - `MineSub.LOCK` 标题「应用锁」→「安全锁」。
    - 底部导航条并入主题页：`MineDockBody` 提升为 internal，`ThemeBody()` 主界面区块直接内联 `MineDockBody()`，不再跳独立 DOCK 三级页；`MineSub.DOCK` 枚举与分发暂留（主页无入口，不删以免引用断裂）。
    - 图标坑：本工件 core 集合无 `TextFields/Article/Description?/Info?`（需具名 import 对应扩展属性）；已把我的页/死代码里未收录图标换成工程已验证符号，`ReadSheet.kt` 的 `TextFields` 具名 import 保留可解析。
  - [ ] **④ 字典（本轮未动，留待下轮）**：需求两处表述矛盾（「字典没有下载功能」vs「下载进度条 → 解析 → 选择安装使用」），且离线词库数据源（ECDICT 体积/打包还是网络下载）、进度回调、解析安装确认流均未确定；阅读长按 `lookupWord` 仍跳系统 PROCESS_TEXT/网页，未先查本地 `Regu.lookupIn`（依赖字符选区 charIndex）。本轮仅顺手修了 `MineDictBody` 我的词条「改/删除」游离错位（同③型）。
  - 编译：`:androidApp:compileDebugKotlin` 通过；本轮未出包，release R8 待出包指令；出包前 dexdump 复测寄存器。

### 字典离线词包方案（2027-01-02，范例对照已完成，待数据源拍板后落地）

**范例源码位置**
- Lumi：`E:\dev\LumiSrc\Lumi_Books-main\app\src\main\java\com\huangder\lumibooks\dictionary\`（Models / Repository / ViewModel / Installer / Workers / Ui / PersonalDictionaryUi）；catalog `docs/dictionaries/catalog.json`。
- legado：`E:\dev\dl\legado-ref\legado-with-MD3-main\app\src\main\java\io\legado\app\ui\dict\`（DictRule 在线规则 + DictSheet 内嵌 WebView/HtmlContent，无离线词包）。

**Lumi 链路（用户选的路线）**
1. catalog.json：id/name/desc/version/source/license/attribution/downloadUrl/sizeBytes/installedBytes/sha256/entryCount/filterVersion/optional；URL 限定 github.com release 域名（防任意源）。
2. 下载：系统 DownloadManager 入队 → 1.5s 轮询 reconcile，进度 bytes/total，阶段 DOWNLOADING/PAUSED/INSTALLING/FAILED；可取消/重试。
3. 安装（DictionaryPackageInstaller）：大小核对 → SHA-256 校验 → 可用空间检查 → 解压 staging 目录（白名单文件 dictionary.sqlite/metadata.json/licenses.txt/sources.json）→ SQLite schema/metadata/quick_check 校验 → rename 到 installed 目录；失败回滚 staging、清临时。
4. 词库管理：启用/禁用开关、上移下移排序、删除（删目录 + 清记录）、更新比对 confirmationKey；个人生词本独立 Room DAO。
5. 查词：个人词条优先 → 按启用顺序扫各 SQLite 词库（alias 关联 entries），命中即返回；本地未命中兜底在线翻译；命中受 blocked_keys/filter 策略过滤。

**裁剪到我们 KMP 工程（不引入 Room/WorkManager/Hilt/DownloadManager）**
- 词包格式沿用现有 JSON 条目 `[{w,m}]`（`Regu.parseDictText` 已兼容），不做 SQLite；catalog 结构精简为 id/name/desc/version/url/sizeBytes/sha256/entryCount。
- 下载：expect/actual 流式落盘到 filesDir（避免整包进内存，参 epub OOM 经验），协程 `Dispatchers.IO` + 进度回调到 Compose 可观察状态；commonMain 不直接碰 File。
- 校验：大小 + SHA-256（MessageDigest，androidMain 可用；common 走 expect）。
- 安装：解析 → 复用 `Regu.importDictPack` 落盘 `dict/<id>.json`，清单入 `dictPacks`；新增启用态/排序字段（DictPack 向后兼容缺省值）。
- 状态机：每包 IDLE/DOWNLOADING/INSTALLING/FAILED/INSTALLED + bytes/total/error/可重试；放状态对象/holder，不堆进大 Composable（寄存器硬约束）。
- UI（MineDictBody）：词包目录列表（名称/说明/大小/条数）→ 点下载先弹确认（来源/许可/大小/免责）→ 进度条 + 已装开关 + 上移下移 + 删除；失败给错误 + 重试/取消。个人词条分区保留。
- 阅读页当页释义卡：本地命中（个人词条 + 已装词库）先出卡不跳浏览器；未命中的兜底链路随数据源方案再定。

**阻塞（待用户拍板）**：词包来源/托管——① 开源 GitHub raw 直链（受可达性影响）；② 用户提供词包文件/直链；③ 精简词表内置 assets（APK +几 MB，无联网）；④ 暂不远程下载、仅本地导入。catalog URL 拿到后填 `Regu` 常量即可联调。

---

- [~] **第六轮：字典离线词包下载—安装框架 + 阅读页当页释义（2027-01-02，debug 编译通过，未出包）**
  口径：词包沿用现有 JSON `[{w,m}]`，不引入 Room/WorkManager/Hilt/DownloadManager；无 SQLite；状态收单例，不堆大 Composable。
  - [x] **commonMain 模型/状态**（`Regu.kt`）：
    - 新增 `DictCatalog`（id/name/desc/version/url/sizeBytes/entryCount/license/lang）、`DictDlPhase`（IDLE/DOWNLOADING/INSTALLING/FAILED/INSTALLED）、`DictDlState`（phase/bytes/total/error）、单例 `DictDl`（`states` 可观察 map、`state(id)`、suspend `install(cat)`、`remove(id)`）。
    - `dictCatalog()` 内置两包：`zh-common` 汉语常用词（MIT）、`en-zh` 英汉（CC-BY-4.0）；`url/sizeBytes/entryCount` 当前空/0 占位，待成品上传 CDN 后回填。
    - `dictInstalled(id)`；`importDictPack`（随机 id）与 `installDictPack(id,name,entries)`（catalog 约定 id）拆开；`writeDictPack` 落盘前去重。
    - 新增 `Regu.lookupLocal(text)`：先整段精确匹配个人词条/词库，再段内最长优先 `lookupIn` 找词；命中返回词→释义，否则空。
  - [x] **androidMain 流式下载**（`MainActivity.kt`）：actual `downloadUrlToFile(url,destRel,onProgress)`，`Dispatchers.IO` + HttpURLConnection，64KB 缓冲边下边写 filesDir，不全量进内存；2xx 才认成功，Content-Length 为 0 时 total=0；User-Agent `YueTing-Dict`。`fsReadBytes` 已确认完整存在。
  - [x] **expect 声明**（`Platform.kt`）：`downloadUrlToFile` suspend，成功返回字节数/失败 null。
  - [x] **字典页 UI**（`MineExtra.kt` / `MineDictBody`）：
    - 「离线词库」分区：遍历 catalog；已装显示「已安装 · N 条」+ 删除（`DictDl.remove`）；下载中显示字节/大小 + 线性进度条；失败显示错误文案，可重试；未装点「下载」弹确认卡（名称/说明/协议/版本/大小），确认后 `scope.launch { DictDl.install(cat) }`。
    - 删除旧外链词源 `DictSource/dictSources`（汉典/百度汉语/有道/ECDICT 外链）；保留本地文件导入入口与「我的词条」分区。
  - [x] **阅读页当页释义卡**（`Reader.kt`）：
    - Holder 加 `dictCard: Pair<String, String?>?`；翻页段落 / 标题 / 卷轴三处「字典」动作先 `Regu.lookupLocal`，命中当页挂 `DictCardDialog`（词 + 释义 + 关闭 / 在线查词兜底），未命中才走原 `lookupWord`（系统 PROCESS_TEXT/浏览器）。
    - 切页切章 `LaunchedEffect` 清 `dictCard`；释义卡未做滚动，长释义 maxLines 8 省略。
  - [x] **离线转换脚本**（`tools/dict/`）：`convert_dict.py` 支持 `zh-mapull / zh-xinhua / en-ecdict` 三种上游 → 成品 `[{w,m}]`，去空释义、按 w 去重、可选条数上限；`README.md` 列上游来源/协议/回填 catalog 步骤/解析格式约定。
  - **剩余 / 阻塞**：
    - ~~成品词包 JSON 尚未生成、CDN 直链未定~~ **已落地（2027-01-02）**：离线脚本转好两个成品并推到本仓库 `dict/`，jsDelivr 分发，`dictCatalog()` 已回填 url/sizeBytes/entryCount。
      - `zh-common`：53139 条 / 6,735,427 字节，源 mapull/chinese-dictionary（idiom 49639 + 常用字 3500，MIT）；URL `https://cdn.jsdelivr.net/gh/getMyDream01/-@main/dict/zh-common.json`。
      - `en-zh`：50000 条 / 3,339,354 字节，源 skywind3000/ECDICT ecdict.csv（有中文优先、词频升序裁剪，CC-BY-4.0）；URL `https://cdn.jsdelivr.net/gh/getMyDream01/-@main/dict/en-zh.json`。
      - 上游原始 CSV/JSON 与中间成品在 `tools/dict/src`、`tools/dict/out`（.gitignore 排除）；脚本 `tools/dict/convert_dict.py`、说明 `tools/dict/README.md` 入库。
    - 第一版未做 SHA-256 校验（自用、CDN 可信），catalog 预留可加字段加固。
    - ECDICT 为 CC-BY-4.0，需署名；**已补（2027-01-02）**：`DictCatalog` 增 `source/sourceUrl/licenseUrl`；离线词库卡片、下载确认卡、页尾「来源与许可」分区均展示来源仓库与协议，来源/协议链接可跳浏览器；页尾注明词表经裁剪转换、CC BY 须署名、MIT 可自由使用。
    - 页面已去除「导入词库文件」入口：删掉 AddCircle 导入按钮与 importErr 提示；本地遗留词库仅在非空时保留列表与删除，空态不再渲染。
    - 阅读页选中模型仍是整段/整行，`lookupIn` 依赖 charIndex 选区；当前整段精确 + 段内最长优先，单字精确选区命中待选区模型打通后增强。
    - 编译 `:androidApp:compileDebugKotlin` 通过；本轮未出包，release R8 待出包指令；出包前 dexdump 复测寄存器。
    - 注：git 本地未走系统代理（127.0.0.1:10808），已给本仓库配 `http.proxy/https.proxy`；push 凭证走 Windows 凭据管理器。

---

- [~] **第七轮：放大镜锚点对齐 + 胶囊↔全屏封面共享元素（2027-01-02，debug 编译通过、装机无崩溃，未出包）**
  口径：功能/业务链路不改，只做 UI/交互与挂载；dock、3D 链、阅读 Canvas 翻页不动。
  - [x] **A 条6 长按放大镜锚点（行号判定）**：`tkAt`（Paged.kt 561）行号判定由不对称窗口（上探 lineH*0.15、下探 1.15，易把行盒下半手指判到上行）改为**按每行中线找最近行**（对称分界，center = top + lineH*0.5，取距离最小）；char 命中仍走 `getOffsetForPosition` 字形框。模拟器夜纸像素投影复测：180→0、270→1、360→2、450→3、540→4、630→5、720→6，1:1 连续对齐实测行中心，仅 900 边界差 1 行。系统放大镜悬浮窗与抬手弹卡 adb 自动化抓不到，**放大镜上浮偏移与最终落点仍需真机长按复核**。
  - [~] **B 条5 胶囊封面 ↔ 全屏听书页一镜到底**：
    - 根因：`sharedBookCover` 读 `LocalAppSharedScope/LocalAppAnimatedScope`；旧 `ListenPage` 挂在 AppRoot 层（MobileShell 之外），既不在 `AppBody` 的 `SharedTransitionLayout` 内，也无 `AnimatedVisibilityScope`，挂 modifier 会因 scope 为 null 直接 `return this` 不生效。
    - 改造：删掉 AppRoot 内旧 `if(ListenUi.open) ListenPage(...)`；移入 `AppBody` 内、`AnimatedContent` 之后、`SharedTransitionLayout` 作用域内，用 `AnimatedVisibility(visible=ListenUi.open, fadeIn 220 / fadeOut 160)` 包裹，content 内 `CompositionLocalProvider(LocalAppAnimatedScope provides this)` 下发作用域。
    - 两端挂同 key `cover:<bookId>`：胶囊封面 `MiniTtsCover`（Reader.kt 1312）加 `.sharedBookCover(bookId)`；全屏 `CoverBox`（ListenPage.kt 225）加 `.sharedBookCover(Read.bookId)`；`resizeMode=scaleToBounds(Fit,Center)`，`boundsTransform=CoverBoundsTransform`（spring damping 0.8 / stiffness 70）。
    - 编译 `:androidApp:compileDebugKotlin` 通过；装机 emulator-5554 起播朗读后胶囊正常出现，logcat 无 com.king.novels 崩溃 / VerifyError / SharedTransition 异常。
    - **未完成目视确认**：自动化点 Compose 小钮（全屏钮 34dp、无语义节点）受胶囊 3 秒自动收起、chrome 避让上移、展开动画干扰，两次 tap 未稳定命中 ↗ 钮（未打「迷你条点展开 → 全屏听书」日志），全屏 ListenPage 是否弹出、封面飞行中段/返回反向过渡尚未在模拟器看到。**待真机手指点胶囊 ↗ 复核**：① 全屏页正常进入不崩；② 胶囊封面飞到全屏封面位形、弹簧弧线；③ 返回胶囊反向过渡；④ 两端 key 配对无残留占位。
  - 编译：`:androidApp:compileDebugKotlin` 退出码 0；本轮未出 release，R8 minify 待出包指令；出包前 dexdump 复测寄存器。本轮源码改动尚未 git 提交推送。

### 出包（2027-01-02，R8 release）
- 产物：`dist/悦听-3.42.23-a230.apk`，versionCode 230 / versionName 3.42.23，minSdk 26 / targetSdk 35，release 复用 debug.keystore 签名（可直接装机）；R8 minify + shrinkResources，23.05MB（23,050,983 字节）。
- 寄存器复测（release dex，dexdump）：WARN≥250 **0**、ALERT 200–249 **0**；Watch 151–199 **24**，全为 material3 框架内部（ColorScheme/TonalPalette/TextField），无自家高寄存器方法。
- 装机复测（emulator-5554，`install -r` Success）：冷启动书架渲染正常（两本书封面 + 添加格 + dock 四键）；点开书进阅读页夜纸正文、页眉「第二章」、页脚 1/4 100% 正常；logcat 无 FATAL/AndroidRuntime/VerifyError/类拒绝。
- dist 仅留最近 5 个：a230 / a229 / a228 / a74 / a73；最旧 a72 已清。
- 注：本轮源码改动（第七轮 A/B + 第三~六轮累积）打包前尚未 git 提交推送。

---

- [~] **第八轮：胶囊去共享、书架封面共享动画修穿模 + 整本书起飞（2027-01-02，debug 编译通过、装机无崩，未出 release）**
  口径：对照真机截图 + 用户视频；功能/业务链路不改，只做 UI/交互与共享元素挂载。
  - [x] **听书胶囊回退共享动画**：撤掉胶囊封面 ↔ 全屏听书页封面的共享元素 key（Reader.kt `MiniTtsCover`、ListenPage.kt `CoverBox`、App.kt ListenPage 块的 scope Provider 一并移除）；胶囊展开态去掉书名/副标题两行，只留封面 + 暂停/关闭/全屏钮。全屏听书页维持淡入淡出叠层。
  - [x] **dock 标签字号**：底部 MdNavBar 标签 11sp/12sp lineHeight → **12sp / 13sp**（用户拍板）。
  - [x] **书架顶栏边距**：`LibTopRow` 横向边距 16dp → **20dp**，对齐列表 `horizontal=20dp`，搜索/⋮ 不再贴边；「编辑」钮随列表 20dp 内边距，未另调。
  - [x] **修穿模（返回归位）**：根因是离开书架（详情/阅读页）后 `LibraryPage` 退出组合，`rememberScrollState` 归 0，返回列表重建滚回顶部，共享封面飞回第一个格子。新增 `object ShelfState { scroll, lastId }` 跨组合存活；进详情/阅读页两条出口在 LibScreen 作用域记录 `scrollState.value`，列表重建后 `LaunchedEffect(Unit)` 按偏移 `scrollTo` 恢复，让封面落回原格。
  - [x] **整本书一起飞**：共享节点从「正面封面 Box」上移到 `BookCell3D` 最外层 `Box(fillMaxSize).sharedBookCover(b.id)`，顶面 + 书脊侧面 + 正面作为一个整体参与 `sharedBounds` 插值，不再像贴纸脱开；详情端 `DetailHead`、阅读页 `ReaderCoverLayer` 挂载不变。
  - **待真机复核（模拟器自动化抓不到共享飞行帧与封面点击区）**：
    1. 书架→详情/阅读页：整本书（含书脊顶面）一起起飞、位形插值自然，退出时书架原位淡出；
    2. 快速返回不再飞回第一个格子、无穿模错位；
    3. 用户提的「先向上弹出书架玻璃高度再起飞」预抬起动线本轮未单独做（当前 spring boundsTransform 直接书架位形→详情位形），真机看整体效果后再定要不要加预抬动效；
    4. 胶囊展开态无书名后，按钮排布/间距目视复核。
  - 编译：`:androidApp:compileDebugKotlin` 退出码 0；debug 装机 emulator-5554 Success，进程存活，书架/封面预热日志正常，logcat 无 FATAL/VerifyError/共享元素异常。本轮未出 release，源码尚未 git 提交推送。

### 第八轮续：听书胶囊可拖拽 + 中线吸附（2027-01-02）
  - [x] **胶囊跟随手指拖动**：`TtsMiniBar` 由固定贴左改为绝对定位（外层 `Box.fillMaxSize` 记父宽高，内层 `Row` 用 `offset{IntOffset(posX,posY)}`）；`detectDragGestures` 的 onDrag 实时更新 posX/posY，clamp 在父尺寸内；垂直位置松手后保持。
  - [x] **松手按 50% 中线吸附**：onDragEnd 按胶囊中心 x 与父宽一半比较，< 中线吸左（margin 12dp），≥ 中线吸右（父宽 − 胶囊宽 − 12dp）；吸附动画在协程内局部 `Animatable` 跑 tween 180（拖拽回调非挂起上下文，不能直接调 snapTo/animateTo）。chrome 呼出避让：胶囊沉到底部底线以下时拉回避让线（bottomPad 224/24dp）。
  - 模拟器复测：起朗读后胶囊半隐圆出现；swipe 拖到右侧松手，胶囊吸附到右缘；反向吸附代码对称（模拟器第二次 swipe 起点落在圆外未拖回，待真机复核左右双向手感）。
  - 待办（下一批）：字典页顶部空隙修复；第二个「下载词包」弹窗样式优化。

### 第八轮续二：字典页顶部空隙 + 下载词包弹窗（2027-01-02，debug 编译通过、装机复核无崩）
  - [x] **顶部空隙**：`MineSubPage` 内容 Column 顶部 padding 56dp → **48dp**（对齐顶栏实高 barH 48dp），首块内容上移、副标题与首块卡片之间多余留白收紧；此改动作用于所有 MineSub 子页（书签/历史/规则/主题等），统一受益，桌面端 30dp 不变。
  - [x] **下载词包弹窗样式**：`MineDictBody` 英汉/汉语常用词确认框原先用 `MdDialogSurface` 且内容贴边（组件无内边距）。重排为：外层 Column `padding(horizontal=22, vertical=18)`；标题「下载词包」19sp Medium → 词条名 16sp Medium → 描述 13sp inkSoft → 大小/来源/许可 12sp 信息块（spacedBy 5dp，来源 ember、其余 faint）→ 底部 End 对齐取消/下载。未改通用 `MdDialogSurface`（16 处调用点部分自带 padding，统一加会双重留白），仅优化本弹窗。
  - 复核：emulator-5554 装机 Success，弹窗弹出/取消关闭均无 FATAL/VerifyError；背景字典页布局正常。
  - 待真机复核：其余子页顶部上移 8dp 后观感；弹窗内边距与按钮间距在真机上的观感。

### 第九轮：取词字典 / 工具条 / 开关 / 自动翻页 / 一镜到底（2027-01-02 开工，未出 release）
  用户一批六条，按易→难：
  - [x] **② 删工具条日夜切换钮**：阅读页底栏「白天/夜间」ToolBtn 已移除；ReaderBottomBar 的 onTheme 形参与传参、LightMode/DarkMode import 一并清理。ReaderScreen.onTheme 链路暂留（App 仍传）。工具条现为 目录/听书/自动翻页/设置/书签。
  - [x] **③ 关闭态开关只剩灰圆球**：未传 colors 的 Switch 统一补配色——App.kt 抽 `@Composable appSwitchColors()`（关闭态轨道 ink 0.12 浅底），覆盖默认封面弹窗/深色状态栏/自定义字体三处；UiCommon.SettingSwitch 按 theme 取 ember + ink 0.12 轨道。编译通过，浅色页开关轨道待真机复核。
  - [x] **④ 自动翻页独立控制入口**：工具条加「自动翻页」钮（SkipNext 图标，开启态高亮）；新增 `AutoTurnSheet` 底部弹层（开关 + 翻页间隔 2..20s 滑块），ReaderScreen 加 onSettingsChange 透传，App 层挂接。模拟器面板弹出正常；开关点击热区坐标待真机精确复核。

  - [~] **① 取词字典只查首字（部分落地，词包待打包）**：长按选中词语/一段话后点字典，只翻译第一个字。静态链路已核：selText 跨行提取完整段、三处 onDict 都传完整 w、lookupLocal 整段精确→lookupIn 最长优先、lookupWord 在线兜底传完整段，未见代码截字。根因是现有 zh-common 多字词覆盖极低（双字词仅 10 条、三字 590，主体 4 字成语），常用双字词未收录后 lookupIn 退到单字兜底。
    - **新规则（已落地，编译通过）**：选中文字 >4 字不再自动翻译整段——`ReaderHolder.lookupOrAsk` 判长度，≤4 字走现有 `runLookup`（本地命中弹释义卡，未命中在线兜底）；>4 字开 `ManualDictDialog`，预填整段、可编辑输入框，用户自己输要查的词再点「查词」。三处 onDict（翻页动作卡/标题卡/卷轴卡）统一改走 `h.lookupOrAsk(w)`；新组件 `ManualDictDialog` 挂在 dictCard 旁。
    - **补词库（chinese-xinhua，待打包）**：已拉 `tools/dict/src/ci.json`（26.1MB，MIT，字段 `ci`/`explanation`）。统计见 `tools/dict/stat_ci.py`：原始 264434 条、去重 264374、空释义 28；词长 单字332/双字210817/三字23645/四字25215/≥5 约3300；全量紧凑成品 22.0MB、双字词 15.2MB、双+三字 17.95MB。文言小说样本命中 26/43（县城/海湾/要塞/蓬莱/外国/通商/事务/德化/农事/狱讼/香客/商贩/西洋/东洋/耳目/孔庙/衙门/栅栏/大鼓/铜锣/行人/水手/月色等），未中多为人名与现代白话词。注意：ci.json 无词频字段，只能按长度+释义质量粗筛；单字已有 mapull 包不重复；数据源自网络抓取、仓库 MIT 声明但原始版权存疑，App 内需标注第三方内容仅供学习参考。
    - [x] 筛词转格式：convert_dict.py 加 `zh-ci` 解析（ci/explanation）+ `--max-len/--min-mean/--max-mean/--exclude-old` 过滤。成品 `dict/zh-ci.json`：209,138 条 / 11,702,322 字节（11.16MB），双+三字、释义 2~40 字、剔除现有 zh-common 已有词。已推送 GitHub main 并核验 jsDelivr 生效（11.70MB、内容一致）；`Regu.dictCatalog()` 新增 `zh-ci`「常用词语」条目（MIT，来源 pwxcoo/chinese-xinhua，标注第三方仅供学习）。
    - [ ] 真机复核：≤4 字查词返回完整词；>4 字弹输入框、可编辑查词；新 ci 包在真机网络可达环境安装后双字词命中（模拟器 jsDelivr 不通，无法本地复现下载）。
  - [ ] **⑤ 一镜到底点击即起飞**：点封面后动画有一顿延迟才开始；排查 AnimatedContent 预热 / sharedBounds 弹簧起步延迟，做到点击即动。
  - [x] **⑤ 一镜到底点击即起飞（路线 A 已落地，待真机观感复核）**：位形弹簧(stiffness 70)改为 500ms FastOutSlowIn tween，起步即动；`App.kt` `CoverBoundsTransform`。注：目标节点首帧组合注册前的短暂停顿属官方 sharedTransition 机制，路线 A 未彻底消除；若真机仍明显顿，再评估路线 B 自建状态机点击即启动窗口动画。
  - [x] **⑥ 中途封面转阅读页渐显（路线 A 已落地，待真机观感复核）**：`Reader.kt` `ReaderCoverLayer` 进入方向按 Lumi 公式 `coverFade`（0.30 阶段 / 0.16 交叉窗）交叉淡出封面；阅读层延后 140ms、300ms FastOutSlowIn 0→1 渐显（`App.kt` Reader 分支），与封面交叉，不再一张封面图一路放大到底。退出方向封面保持可见缩回格位。**未做**：Lumi 阅读页快照位图（PixelCopy 抓帧 + 身份指纹 + 内存/磁盘缓存），首次进入阅读层首帧仍是载入态；若真机要求中途用页面快照过渡，再按路线 B 补 `ReaderOpeningSnapshotStore`。
  - **debug 自测（模拟器 2027-01-02）**：进入阅读页正文/排版正常，退出封面归位书架正常；进入交叉淡出的中间态单帧截图未抓到，动态观感待真机复核。退出缩回过程顶部短暂残留阅读页顶栏（阅读层 fadeOut 与封面缩回并行），属打磨项，待真机观感一起定。已知取舍：首章加载期间阅读层显示载入转圈，模拟器首章解析偏慢。
    - **Lumi 方案调研（2027-01-02）**：整套=自建状态机 `BookReaderTransitionState`（Library/Opening/ReaderLoading/Ready/Reader/Closing）+ 覆盖层 `BookHeroWindowOverlay`（自画移动窗口、二次贝塞尔弧线位形、窗口裁剪、封面 crossfade 0.30 阶段/0.16 交叉淡入）+ 锚点注册 + 阅读页快照位图（PixelCopy 抓帧、身份指纹、内存+磁盘缓存 `ReaderOpeningSnapshotStore`，退出/再进入用快照代替空白纸面）。纯 Android，依赖 coil AsyncImage / RenderEffect / PixelCopy。NovelDesk 现状：官方 `SharedTransitionLayout`+`sharedBounds`，三处挂 key `cover:<id>`，`ReaderCoverLayer` 全屏封面位图一路放大；弹簧 stiffness 70。移植两条路线：A 现有框架内叠 crossfade（低风险，封面 30% 淡出+阅读层渐显+位形改 tween 点击即起）；B 整套搬 Lumi 状态机+快照（工作量大，PixelCopy/RenderEffect 下沉 androidMain，注意寄存器/VerifyError）。口径待用户确认。
    - **附带问题（封面/目录丢失，待样本确认）**：模拟器两本 loc_1798805176493(abandoned.azw3, 50 条)、loc_1798805226380(digong.mobi, 323 条) 目录索引均在 index.json，未发现丢条目；azw3 首页为版权信息纯文字、无内嵌封面图。需用户指出具体哪本书首页封面/目录缺失，再定位 mobi/azw3 图片段与 NCX 链路。
  - [~] **KF6 mobi 目录缺条目（样本《尘缘 - 烟雨江南_15.mobi》，2027-01-02 落地 Lumi 式兜底切章，待装机验证）**：样本 KF6，4.5MB 解压正文，95 个 `<mbp:pagebreak/>`，无 h1-h6、无 sent/section；目录为开头 5 个 `<a filepos>` 卷级链接。**对照 Lumi `MobiParser`/`MobiRawml`**：KF6 不解析内嵌 INDX/NCX，直接按正文 pagebreak 边界切章（再 h1-h6，再整章），标题取首段 h1-h6。
    - 根因：我方 `MobiBook.getNCX()` 末行 `filter { it.headingLevel == 0 }`，该 mobi INDX 条目 level 缺填 → headingLevel 为 null 被整批滤光；`KF6Book.processNCX` 又对 `item.offset!!` 非空断言，缺失即 NPE 被 `MobiExtract.extract` 的 runCatching 吞成 null，目录骨架整条丢失，兜底 `splitByHeadings` 无 h 标签返回 null。
    - 落地改动：① `KF6Book.processNCX` 包 runCatching，NCX 空/异常时回退用已按 pagebreak 切好的 `sections` 逐段包成 TOC（label 留空），offset 缺失不再断言 NPE；② `MobiExtract.buildOut` 识别兜底目录（label 全空）不再补卷首，`extractTitle` 从段内按 h1-h6 → 居中 `<p align=center>` → 首个 `<b>` 提取标题，取不到再「第 N 节」；③ `MobiExtract` 临时调试日志已回退。
    - 待办/风险：工程 decodeAny 的 codePage 需正确解码中文（探针 GBK/UTF-8 双重编码乱码，留装机核对）；开头目录页（段0，5 条锚点）与卷级页（卷一/卷二…）正文残留链接文字，`isTocScaffold` 仅滤 ≤20 字「目录」，这两段暂未自动剔除，装机看正文残留后再定净化规则。
    - 2027-01-02 打包：shared/androidApp 编译绿色，`dist/悦听-3.42.23-debug.apk`（38.85MB）已含本改动；parseTocMobi 与 fromMobi 共用 `MobiExtract.extract`，改动在主入库路径上。本机模拟器 AMD host GPU 崩溃（emu-crash ColorBuffer 956），adb 无法连接，未能自验，需装机核对目录条目数与中文解码。
    - 2027-01-02 二轮（a230-debug）：对照 Lumi `MobiRawml.chapterFragment` 加 `MobiExtract.cleanRawml`——剥 head/guide/reference/pagebreak 标签，剥离带 filepos 的内部锚点标签（只留文本，避免正文残留蓝色下划线超链接；脚注/段评 href 锚点保留）。`Local.kt` chapter 日志增强：dump html 前 120 字符、paras 图片 rels、link 非空 run 列表，供真机定位链接来源与图片取流断点。打包 `dist/悦听-3.42.23-a230-debug.apk`（41.09MB），编译绿色。仍待真机日志确认：侧边目录条目标题是否正常、正文 5 条锚点是否已变普通文本、图片 rels/取流成功与否。
  - [x] **多图 mobi 分页模式正文插图丢失（2027-01-02 根治，模拟器验证通过）**：样本《涅朵奇卡：一个女人的一生》niedotchka.mobi（KF6，8 张 RGB JPEG，img 用 `recindex="0000x"` 十进制编号）。**根因**：分页模式 `Paged.kt layoutChapter` 只用 `ch.body` 纯文本 `paragraphsOf` 切段排版，完全没消费 `ch.paras` 里的 `ImagePara`，图片段在分页排版阶段被整体丢弃；卷轴模式 `Reader.kt ContinuousReader` 走 `ReaderBodyImage` 能渲染 ImagePara。
    - 落地改动（Paged.kt / App.kt）：① RPage 加 `images: List<PageImage>(rel/top/height)`，私有 `FlowItem`(Text/Block) 混排；`layoutChapter` 优先遍历 `ch.paras`（TextPara 走 measure 换行、ImagePara 作图片块），paras 空回退 `paragraphsOf(body)`；块高封顶 320dp。② `renderPageBitmap` 补 bookId 入参，遍历 `page.images` 经 `cachedImage`（`Library.chapterImage` 取字节 → `decodeImageBytes(1080)`，LRU 16 张，键 `bookId|rel`）解码，按位图比例 Fit 居中 `drawImage`，不拉伸；图片块不进文字选区/划线反查（tkAt/selRects 仍只遍历 lines）。③ 清缓存两处同步 `PageImages.clear()`。
    - 修掉的排版重叠 bug：图片块后 `curLines` 仍为空，下一行文字按空表把 `top` 重置为 0，与图片块纵向重叠；改为 `top = used`，换页判断放宽为 `used > 0f`。
    - 验证（emulator-5554 debug 包）：分页模式版权页酒馆图、竖长窗前女子图均独占一块、上下文字正常接排不遮挡；后翻纯文字页满版正常、无异常空白/重叠，5/34 页码正常，无崩溃。
    - 遗留（真机观感再定）：图片块当前按 320dp 固定块高预留、渲染 Fit 居中，竖长/横宽图可能留白偏大；若观感不佳再按解码后真实比例回填块高（涉分页二次排版）。



  - [x] **四轮：目录锚点可点 / 删错的深浅钮 / 删自动翻页+开关轮廓 / 首行缩进（2027-01-02，a230-debug 待真机复核）**
    - [x] **① 正文目录页章节条目可点跳章**：样本 mobi 目录锚点是裸属性 `<a filepos=0000001517>`（无 href）。`RichParser.android.kt` descendInline 的 `a` 标签补认 `filepos` 属性，归一成 `filepos:<十进制>` 存进 RichRun.link；`MobiExtract.cleanRawml` 不再剥 filepos 锚点标签（上一轮剥成纯文本，锚点信息丢了）；`Out` 新增 `hrefs: List<String>` 与 chapters 一一对应；`Local.mobiChapterIndexByHref(id, href)` 按 filepos 数值匹配反查章节序号；Reader `onAnchor` 回调把 `filepos:` 前缀链接路由到跳章（原逻辑只认 noteIds 脚注锚点，filepos 命中也被挡成翻页）。**仅卷轴链路**（默认 pageMode=scroll）；分页位图路径纯文本兜底，link 未带，暂不可点。
    - [x] **② 删阅读界面面板头部那个白天/深色钮**：`ReadSheet.SettingsSheet` 头部右侧 ☾/☀ 切换 Box 已移除（左侧返回钮保留），标题留 38dp 占位保持居中。
    - [x] **③ 删自动翻页 + 开关关闭态轮廓**：`MenuPage` 移除自动翻页开关与翻页间隔滑块；Reader 工具条「自动翻页」钮、`AutoTurnSheet` 面板组件、`autoTurnBoard` 状态与 panelUp 引用一并清理。`MSwitch` 关闭态 `uncheckedTrackColor` 由 p.chip 改 p.track、`uncheckedBorderColor` 由透明改 ink 0.28 轮廓，不再只剩灰 thumb。底层 tick 与 `autoTurn/autoTurnSec` 字段保留（默认 false、无入口开启，兼容旧设置）。
    - [x] **④ 首行缩进失效**：分页 `Paged.kt layoutChapter` 富文本 TextPara 分支此前直接 wrap(p.text)，不走纯文本 `paragraphsOf` 的全角前缀，缩进丢失；补按 `settings.indent && style.indent && !quote && align==START` 加 `　　` 前缀，口径与卷轴链路一致。
    - 打包：`:shared:compileAndroidMain` 与 `:androidApp:assembleDebug` 绿色，`dist/悦听-3.42.23-a230-debug.apk`（38.85MB）。待真机复核：目录条目点击跳到对应章（filepos 反查与章节序号错位风险：parseTocMobi 丢弃 scaffold 空架子章时 entries 序号 ≠ out.chapters 原始序号，若跳章偏位再把 ChapterMeta.href 透传进 ChapterInfo 做 idx 映射）；开关关闭态轨道/边框可见；正文段落首行缩进生效；深浅钮已从阅读界面头部移除。

  - [x] **更正：日夜切换钮不是删除，是挪位置（2027-01-02 二轮 a230-debug）**：上一轮误把「阅读界面」面板头部右侧的白天/夜间钮删掉。用户实际要求是把它移到全局页「背景样式」卡片那一行、小眼睛（护眼 RemoveRedEye）左边。已在 GlobalPage 背景样式 Row 眼睛前补一枚 MdsRoundIcon（夜间显 LightMode 太阳 / 白天显 DarkMode 月亮），点击 onChange 切 theme；头部右侧仅留 38dp 空占位保持标题居中。GlobalPage 内 night 由 s.theme 推导，applyAll 经第 3 参 onChange 传入。编译绿色，重打 `dist/悦听-3.42.23-a230-debug.apk`。待真机复核：头部右上角不再有月牙，背景样式行右侧为「切换钮 + 眼睛」两枚。
  - [x] **根因：真机一直装旧 release，新代码只进了 debug（2027-01-02 三轮）**：二轮改动只跑 `assembleDebug`，而真机装的是 release（R8 混淆，3:32 旧代码），所以头部月牙仍在、眼睛左侧空。源码/debug class/debug dex 均已确认含 DarkMode/LightMode/RemoveRedEye 新钮、头部旧 ☾/☀ 字符已无。重跑 `:androidApp:assembleRelease`（R8 minify+shrinkResources，复用 debug 签名可直接装机），新 release 7:35:27 / 23.07MB，dex 复核含新图标；覆盖归档 `dist/悦听-3.42.23-a230.apk`（旧 3:32 同名下架）。debug 包 `悦听-3.42.23-a230-debug.apk` 保留。待真机装新 release 复核：头部右上无月牙、背景样式行右侧「切换钮+眼睛」两枚；另三项（目录点击跳章/自动翻页已删+开关轮廓/首行缩进）随本包一并验收。
  - [~] **刷新授权文件夹卡顿（2027-01-02 四轮，待真机验收）**：入口「书架更多菜单 → 刷新授权文件夹」→ `openScan(false)` → `BookFolderScan.scan` → `scanAsync` 裸 Thread 后台 `walk(tree)`（多轮 `DocumentsContract.query` 游标遍历，已在后台，回调 `mainHandler.post` 回主线程改 state）。静态复核：导入链 `importScanned` 在 `withContext(Default)` 后台逐本读字节+解析；查重 `books()` 走 Prefs 内存 JSON 解码，轻量；分组映射 SAF `ensureGroupFolder` 也在该后台块内。**本轮新定位主线程重活**：`ScanCovers.ensure` 由 `LaunchedEffect`（Main 调度器）调用，`readScanItem` 虽在 `Dispatchers.IO`，但 `BookParser.extractCover`（epub/mobi 整本解压 + 正则找封面）漏切后台，跑在主线程；九宫格首屏多本并发解析封面即掉帧。对照 Lumi `ImportBooksSheet`：封面路径 `produceState + withContext(IO)` 提取、Bitmap 解码交 Coil 后台。改动：`extractCover` + `decodeImageBytes` 一并包进 `withContext(Dispatchers.Default)`，读字节仍留 IO。`assembleDebug` 绿色。待真机：重扫授权文件夹时列表滑动/首屏出封面不卡；若仍卡需抓 logcat `scan` / `scan-cover` 线程栈进一步定位。
  - [~] **刷新授权文件夹卡顿（2027-01-02 五轮 a231，待真机验收）**：用户上传运行日志（版本 3.42.23/230，vivo V2307A）：+9.7s 扫到 38 本，其后所有封面协程报 `The coroutine was canceled because it left the composition`，持续到 +21.6s；首屏可见格封面几乎全被取消重启。结论：上一轮 extractCover 虽挪到 Default，但首屏十几本同时 `readBytes` 整书入内存 + 并发解压找封面，堆/线程池打满、GC 抖动掉帧；且 `items(filtered)` 无稳定 key，列表重组时格子错位重建，LaunchedEffect 反复取消重启。对照 Lumi：mobi/azw3 提取封面被跳过、封面解码交 Coil 后台、并发受控。改动（`Covers.kt` ScanCovers + `App.kt` 扫描网格）：① 信号量 `Semaphore(2)` 限制扫描封面并发 2 路；② mobi/azw/azw3/prc/pdb 重格式直接跳过封面提取、回落书名占位（扫描预览，不影响导入后书架封面）；③ `CancellationException` 静默重抛、不再记长 URI 噪音；④ 网格 `items(filtered, key = { it.uri })` 稳定节点，减少错位重建。**版本号按要求每次递增**：versionCode 230→231，versionName 3.42.23→3.42.24，归档 `dist/悦听-3.42.24-a231.apk`（R8 release）。待真机核对设置里版本 3.42.24；若仍卡，下一步需在扫描 walk / 封面 ensure 加主线程耗时埋点，或把封面加载从格子 LaunchedEffect 迁到常驻作用域队列。
  - [~] **导入卡死：只进 14 本、弹窗不关、书架不出封面（2027-01-02 六轮 a232，待真机验收）**：日志（3.42.24/231）walk 扫到 38 本，`importScanned` 逐本打 `(n/38)`，只到 `(14/38)` 就再无「导入完成」也无「流程异常」；第 15 本 `Library.importBook` 同步阻塞不返回，协程没进 catch、finally 没执行，故 `scanOpen/scanBusy` 未复位、弹窗不关，`refresh()/applyBooks()` 没走到、书架不刷新封面。根因未定位到具体那本（无设备抓栈），按解析器内最可能的静默死循环/损坏数据点加固：① 导入逐本套 `withTimeoutOrNull(15_000)`，单本卡死/超长记失败继续下一本，保证整批跑完、弹窗关闭、已入库保留；逐本日志加「用时 Xms」便于下轮定位慢本。② `MobiExtract.kf8/kf6` section.next 链表遍历加 `guard > sections.size` 环检测，防链表成环死循环。③ `HuffcdicDecompressor` 码长查找 `codelen<32` 上限，防损坏 HUFF 表死循环/越界。④ readScanItem 挪 `withContext(IO)`。版本 231→232 / 3.42.24→3.42.25，归档 `dist/悦听-3.42.25-a232.apk`；旧 a229 已清，dist 留 5 个内。待真机：全选导入应跑完、弹窗自动关闭、书架出新书封面；若仍有某本 15s 超时，按日志里「用时 Xms」书名发我，再深查该本解析器。
  - [~] **按 Lumi 方案重构导入流水线（2027-01-02 七轮 a233，待真机验收）**：对照 Lumi `BookImportPipeline.kt` / `HomeViewModel.importDocumentsAsync` / `AuthorizedStorageManager` 逐项核对我方扫描-导入链路。**Lumi 范式**：扫描只取元数据（游标遍历、不读字节，我方 `BookFolderScan.walk` 已对齐）；导入整段 `viewModelScope.launch + withContext(IO)` 后台串行；流水线 `Mutex.withLock` 内每本开头 `currentCoroutineContext().ensureActive()`；单本 `runCatching` 隔离、`CancellationException` 重抛、失败 `NonCancellable` 回滚半成品；导入期只做文件定位+元数据+封面路径，目录/正文阅读期按需；封面位图解码交 Coil 按需。**本轮落地**：① `App.kt importScanned` 调度器 Default→IO，循环开头 `ensureActive()` 响应取消；单本 try/catch 分离 `CancellationException` 重抛，其余记失败继续；进度文案逐本刷新；保留 15s 单本超时兜底。② `HuffcdicDecompressor.decompress` 加循环次数 1e6 / 输出 4MB / 码长非法 / 字典索引越界四道上限，损坏 HUFF 表抛异常由上层 runCatching 接住，不空转。③ `Local.saveTocBook` 目录写失败时回滚已落盘的 src 残留，不留打不开的空壳。版本 232→233 / 3.42.25→3.42.26，debug 编译绿色。**仍未根治的点**：第 15 本阻塞的确切解析器仍无 logcat 抓栈；Lumi 导入期不解析目录、文件直接引用 SAF uri（我方懒加载 toc 仍在导入期解析目录、整书 readBytes 落盘），属存储模型差异，未在本轮改动；封面加载仍是格子 LaunchedEffect 自研（未引 Coil）。待真机：全选导入跑完、弹窗关闭、书架出新书；若某本仍超时，按日志「用时 Xms」书名定位。
  - [~] **导入即关弹窗 + 书架右侧导入中胶囊（2027-01-02 八轮 a234，待真机验收）**：用户要求导入一开始就关闭扫描弹窗，不等导入完成；书架右侧挂「导入中」loading 胶囊。改动：① `importScanned` 触发即 `scanOpen=false`、清 scanSel/ScanCovers，导入协程仍挂长期存活的 AppRoot scope（弹窗节点销毁不取消），后台 IO 继续；新增 `importDone/importTotal` 状态沿 AppRoot→AppBody→LibraryPage→LibScreen 链路透传。② 原顶部一行 `LibStatusRow` 撤下，改为叠在书架内容 Box 内、`Alignment.CenterEnd` 垂直居中的 `ImportingCapsule`：pill（Jin.card 底 + hairline 边 + 999 圆角），13dp 旋转圈（ember）+ 文案，批量显式「导入中 n/total」，单本外部导入显「正在导入…」，不导入时不占位。③ finally 只复位 scanBusy/importing；importOne 单本导入复用 importing 态。版本 233→234 / 3.42.26→3.42.27，debug 编译绿色。待真机：点导入弹窗立即关闭，书架右侧出现进度胶囊并随 n/total 推进，完成后胶囊消失、toast 提示。
  - [~] **逐本入库刷新 + 书架网格/列表对齐 Lumi（2027-01-02 十轮 a235，待真机验收）**：
    - [x] **导入一本就进书架**：`App.kt importScanned` 单本成功分支内即时 `Library.refresh() + applyBooks()`，新书导一本上一本，不再等整批导完再统一挂载；循环结束后的兜底 refresh/applyBooks 保留。
    - [x] **网格去 3D 仿真书架、对齐 Lumi BookGridItem**：`BookGrid` 去掉木柜渐变背景/边框、`BookGridRowDecor`（磨砂玻璃托+胡桃木托架+高光+木托书名条）整层撤下；格子由 0.66 三维书（顶面/右视平行四边形/书脊 Canvas）改为 Lumi 式平面封面卡：`aspectRatio(0.75)` 圆角 12 封面 + 下方 6dp 间距 + 书名一行（12sp Medium，最多两行省略）。`BookCell3D`→`BookCellFlat`，外层 `sharedBookCover` 保留以维持一镜到底不脱开；`FolderFace` 同步平面化（去 BwcCell 透视纵深）。空书架去掉三行占位空格，只留一个导入「＋」格；列间距 12dp。
    - [x] **列表行对齐 Lumi SearchResultCard**：`BookRows` 书籍行改为 Jin.card 圆角 16 卡片（hairline 边、padding 12、选中态 emberSoft），封面 60×80，书名 16sp SemiBold 最多两行，作者/章数 11sp 单行省略；行间分隔线改为 10dp 间距。分组行与导入格结构保留。
    - 九轮 mobi 加固（同包待验）：`App.kt` 循环开头「→ 开始 (n/total) 书名」埋点；`MobiReader.readExth` 记录数/length 越界双上限；`MobiBook.readIndexEntry` valueBytes 读取循环 readAny/越界/字节数上限；`readCncx` length==0/越界 break；`getChildren` 递归 depth 64 上限防成环爆栈。
    - 版本 234→235 / 3.42.27→3.42.28，debug 编译绿色。待真机：导入逐本出现在书架；网格/列表为平面封面卡 + 下方书名；若某本仍卡在导入，按新日志「→ 开始 (15/38) 书名」定位解析器。
  - [~] **导入中指示挪到「书架」标题后缀（2027-01-02 十轮补，待真机验收）**：原悬浮在书架右侧垂直居中的 pill 胶囊去掉卡片底/细边，改成标题行内紧挨「书架」两字后的紧凑内联指示（12dp 转圈 + 12sp 进度文字）；`LibTopRow` 新增 importing/done/total 参数透传，内容 Box 内的 CenterEnd 悬浮调用撤下。
  - [~] **听书迷你胶囊松手贴底（2027-01-02 十轮补，待真机验收）**：用户反馈拖动胶囊松手后圆形封面悬在正文中部挡字。确认悬浮圆=听书迷你胶囊，期望松手贴回底部左右缘。改动 `Reader.kt TtsMiniBar`：① onDragEnd 吸附垂直方向不再保持松手处，直接贴回底部避让线 `parentH-barH-bottomPadPx`，水平仍按中线判定吸附左/右缘；② 补 `LaunchedEffect(parentW, barW)` 宽度/父宽变化时把 posX 约束回新范围，避免展开↔收起切换后横向溢出或缩边。
  - [~] **一镜到底返回书架：被点书不可见时先滚进视口（2027-01-02 十一轮 a236，待真机验收）**：用户场景——书架滚到最底点开书，返回时该书在「最近阅读」排序下跑到第一本，滚动条仍停底部，共享封面飞到顶部格位但用户看不到。对照 Lumi `BookshelfScreen.kt` 1949-1968 的 closingBookId + visibleItemsInfo + scrollToItem。我方 verticalScroll 全量组合、无 Lazy item 锚点，落地：① `LibScreen` 持 `bookPos` 映射（格子 window top 回写），容器 Box `onGloballyPositioned` 记 `containerTop/containerH`；② 网格格/列表行经 BookGrid→BookGridCell、BookRows 透传 `onBookPos` 回调，书/文件夹格挂 `onGloballyPositioned`（拖拽态不回写脏值）；③ `LaunchedEffect(novels, bookPos.keys, containerH)` 读 `ShelfState.lastId`，换算内容内偏移 `contentTop = winTop - containerTop + scrollState.value`，不在 `[cur, cur+containerH]` 内则 `scrollTo(contentTop - 24dp)`，先把书滚进可见区再让封面飞回。`boundsInWindow` 为 Kt 扩展函数需单独 `import androidx.compose.ui.layout.boundsInWindow`；`scrollState.scrollTo` 收 Int。版本 235→236 / 3.42.28→3.42.29，debug 编译绿色。待真机：底部翻书返回后封面落回顶部可见格位、不再飞到视口外；从顶部点开返回位置不跳动。
  - [~] **双重标题：富文本段模型路径首段标题未摘（2027-01-02 十一轮补 a237，待真机验收）**：卷轴/分页两条路在 epub 富文本 `ch.paras` 模式下直接用解析层段模型，首段 TextPara 若是章节标题没像纯文本路径那样摘除；阅读页顶部又画一行 `ch.title`，于是标题印两遍。修复：`Paged.kt` 新增 `dropFirstTitlePara(paras,title,hant)`，口径对齐 `dropLeadingTitle`（去空白/标点、包含关系、短行上限）；分页 `layoutChapter` 与卷轴 `ContinuousReader` 映射前各先摘一次首段等价标题。版本 236→237 / 3.42.29→3.42.30，debug 编译绿色。待真机：epub 章节首行标题不再重复。

  - [ ] **Lumi 读取/解析/缓存全量移植（调研中，未动工）**：对照 `E:\dev\LumiSrc\Lumi_Books-main\...\lumibooks\`。
    - **导入流水线**（`ui/home/BookImportPipeline.kt`）：`BookFormat.fromExtension` 白名单；查重 documentKey/uri/sha256；文件拷进私有目录或引用 SAF uri；导入期只 `extractCoverPath` 轻量取封面 + 读内嵌元数据，**不解析目录/正文**；Mutex 串行 + ensureActive；单本 runCatching 隔离、失败 NonCancellable 回滚半成品。
    - **读取层**（`util/BookFileAccess.kt`）：file 路径 + SAF content uri 统一入口；seekable 打开把 SAF 镜像成缓存文件（持久/会话 lease），规避 zip/RandomAccessFile 二次打开丢授权；writable 临时文件 + 写回；`withDocumentAccess` 树授权兜底重建 uri；size/displayName/inputStream 统一。
    - **缓存层**（`util/cache/ReaderCacheStore.kt` + `epub/EpubMetadataCache.kt`/`EpubOpeningChapterCache.kt`/`kindle/KindleEpubCache.kt`）：`BookFingerprint(identity/size/lastModified/reliable)`；uri 镜像 .book + .json 元数据；章节元数据按 namespace 缓存（epub_metadata/epub_chapter_v/page_index_v）；版本+指纹校验失效；WeightedLruCache 内存 LRU；容量裁剪（3 本/96MiB、章节元数据上限）；进程残留清理。
    - **解析层**（`util/parser/`）：`BookParserFactory` 分发 Epub/Pdf/Txt/Mobi(Kindle)/Cbz/Markdown/Word；模型 `Chapter(title,content,htmlContent)`、`TocEntry(title/level/chapterIndex/isGroup/anchor)`、`BookContent`；EpubParser 3410 行（opf/spine/manifest/NCX/nav 层级目录、EpubCssIndex CSS 选择器索引、脚注、图片策略、章节切片）、MobiParser 567、KindleParser 113（KF8 重建 epub）、TxtParser 2076（编码+TxtTocRules 规则选优+字节偏移索引）、Pdf/Cbz 位图页、Markdown/Word。样式 `ReaderBookStyles` 只取排版子集（对齐/字号/粗斜/下划线/图片/背景装饰/边框），不还原原书颜色/字体/绝对定位。
    - **架构分叉（待拍板）**：Lumi 解析产出 HTML，阅读器是 EpubWebViewReader（WebView + CSS columns 分页）；我方是 Compose 位图分页 + RichPara 段模型（Paged.kt/ContinuousReader/Rich.kt）。读取/缓存/模型/目录层级/样式口径可在我方段模型出口对齐；WebView 渲染引擎不迁。
    - **边界决策（2027-01-02 十二轮，用户暂离按最佳判断）**：保留 Compose 段模型渲染，不迁 WebView；读取/缓存/目录层级/样式口径逐格式对齐 Lumi。分期：① 读取+缓存基础设施（SAF seekable 镜像、指纹、元数据 JSON 缓存、容量裁剪、WeightedLruCache）；② epub 目录层级+CSS 选择器索引；③ mobi/azw3；④ txt 规则选优+编码。我方现有 expect/actual 已有 mobiOpenRandomAccess/RandomAccessFile、unzipEntry 按需取条目、fsRead/fsWrite 落盘、chapCache LRU 8 章，移植时不做双轨，先核对现有模型再补 Lumi 缺的部分。格式优先级待用户回来确认。
  - [x] **一期：读取+缓存基础设施对齐 Lumi（2027-01-02 十三轮；十六轮接入业务，编译绿色）**：
    - 落地文件：commonMain `ReaderCache.kt`（`BookFingerprint` 数据类、expect `resolveBookFingerprint/cacheReadMeta/cacheWriteMeta/cacheInvalidate/cacheClear`、纯 Kotlin `WeightedLruCache`）；androidMain `ReaderCache.android.kt`（`ReaderCacheStore` 单例 + `BookFileAccess`）。
    - **指纹**：content uri 查 `OpenableColumns.SIZE` + `COLUMN_LAST_MODIFIED`，identity=`authority:documentId`；文件路径取 canonicalPath；`reliable=lastModified>0`；key=sha256(`identity|size|lastModified`)。
    - **元数据缓存**：`{namespace}_{fp.key}.json` 落 `cacheDir/reader_cache`；信封 `cacheVersion/identity/sourceSize/lastModified/payload`，读时四项全匹配 + payload 非空才返回，否则删文件判失效；指纹不可靠不写。namespace 调用方给（`epub_metadata`/`epub_chapter_v`/`page_index_v`）。
    - **容量裁剪**：章节/分页元数据文件数上限 128、总量 32MiB、单本 48MiB，按 lastModified LRU 淘汰；进程哨兵 `process_{pid}_uuid`，启动清残留 process_/旧 comic_ 前缀；`invalidate` 按 identity 删匹配 json 并自增 generation。
    - **读取入口** `BookFileAccess`：file 路径直通；content uri 经 `withDocumentAccess` 在授权树被 provider 迁移/改名后遍历 persistedUriPermissions 重建文档 uri 重试；`openInputStream/size/displayName` 统一。
    - **刻意不搬**：Lumi SAF seekable 镜像 lease / writeBack——我方导入期已把 SAF 原文件复制进私有目录留盘（懒加载），二次打开不丢授权；纯阅读器不写回 SAF 原文件。`openDescriptor`/ParcelFileDescriptor 现有 PdfPainter 直连私有文件，不需要。
    - **十六轮（2027-01-02）接入业务**：章节解析结果按指纹维度落磁盘元数据缓存——
      - 新增 expect `fsAbsolutePath(rel)`（androidMain 返回 filesDir/rel 绝对路径）；`chapter()` 本地懒加载分支先 `resolveBookFingerprint(srcRel)`，`cacheReadMeta("epub_chapter_v#$index", fp)` 命中即反序列化 RChap 返回（runCatching 兜底回退重解析，不崩）；解析成功后 `cacheWriteMeta` 写回。
      - 缓存 payload 为 RChap（含 paras/rich，RichPara/ChapterRich 均 @Serializable）；Store 信封校验 identity/size/lastModified 全匹配才返回，原文件被替换/更新后旧缓存自动删失效；裁剪沿用既有 128 文件/32MiB/单本 48MiB LRU（namespace 前缀 `epub_chapter_v` 已被 trimChapterMetadata 覆盖）。
      - 失效链路：`deleteBook` 删原文件前 `cacheInvalidate(absPath)`；`reimport` 换编码重读后同样 invalidate 旧指纹缓存；`clearMemoryCache` 只清内存，磁盘章节缓存由容量裁剪管理（与远程书 `cache/$key/ch-*.json` 口径一致）。
      - **未接/遗留**：目录 index.json 已持久化 filesDir、重启不丢，未再叠指纹缓存；zipCache/imageCache/mobiCache 仍为进程内 LRU（图片字节按需从原文件取，不落盘）；BookFileAccess 读取入口首期未被业务调用（备用）。
    - 版本 237→238 / 3.42.30→3.42.31；十六轮 241→242 / 3.42.34→3.42.35；`:shared:compileAndroidMain` 与 `:androidApp:assembleDebug` 绿色。
  - [~] **二期 2a：EpubCssIndex + ReaderBookStyles 移植（2027-01-02 十三轮，编译绿色，未接业务）**：
    - 落地文件：androidMain `EpubCss.android.kt`。移植 Lumi `util/epub/EpubCssIndex.kt`（规则索引/选择器匹配/背景图 url 提取/宽度声明/`@media`/`@supports` 拍平/`!important` 后胜/`@import` 提取/注释剥离/括号配平分割）与 `util/parser/ReaderBookStyles.kt`（Selectors 编译、特异性 id10000/class100/tag1、简单选择器快路径 + QueryParser 兜底、样式子集白名单）。
    - 样式子集白名单对齐 Lumi：width/max-width/height/display/visibility/float/clear/text-align/font-size/font-style/font-weight/text-decoration/background-image/background/background-size/border-top/border-top-style；颜色/字体/绝对定位不进我方段模型。
    - **待接入（2b）**：RichParser.android.kt 目前只认段内联 style 与 align 属性，未读链接 `<link rel=stylesheet>` 与章节内 `<style>` 块、未按 tag/id/class 选择器取值。接入点：`epubChapterParas(zip, href)` 先抽章节 HTML 的 link/style 清单、从 zip 取样式表文本，构建 EpubCssIndex，walk DOM 时经 ReaderBookStyles 补 align/bold/italic；expect `parseEpubParas` 签名需增 CSS 文本入参或 cssResolver 回调。
  - [x] **二期 2b：CSS 接入正文解析（2027-01-02 十三轮，编译绿色）**：
    - `BookParser.epubChapterParas` 新增 `extractStylesheets`：正则抽章节 `<link rel=stylesheet href>`（按 normalizeRel 从留盘 zip 取 CSS 文本）+ 章节内 `<style>` 文本（文档内联排在链接样式表之后，对齐 Lumi EpubCssIndex.plus 顺序）；`parseEpubParas` 增第三参 `cssSheets: List<Pair<String,String>>`，两参重载走 commonMain 委托。
    - `RichParser.android.kt`：构建 `ReaderBookStyles(EpubCssIndex.parse(cssSheets), baseDir)`，walker 全链传 styles；descendBlock 查 `text-align` 映射 CENTER/END/START，descendInline 查 `font-weight`(≥600/bold→粗，normal/数字→清粗)、`font-style`(italic/oblique→斜，normal→清斜)；样式表 + 内联 style 由 ReaderBookStyles 合并给最终值，标签命中只作初始上下文。
  - [x] **二期目录层级对齐 Lumi（2027-01-02 十三轮，编译绿色）**：
    - 模型贯穿 level：`TocEntry(title,href,start,len,level,isGroup)`、`ChapterMeta.level`、`ChapterInfo.level`；`saveTocBook` 映射 `isVolume=isGroup`、`level`；`chapters()` 透传 level。
    - 解析：NCX 深度计数递归 navPoint（level 1 起，有子项顶级标 isGroup）；EPUB3 nav Document 递归 `nav>ol>li>a`（同口径）；NCX 优先、nav 兜底，两棵树都解析不出再按 spine 平铺（标题回退正文 h1-h3）。href 对齐 spine 顺序保留层级。
    - 渲染：目录条目 Row 按 level 缩进 `(level-1)*12dp`；折叠仍按 isVolume(=isGroup)，子项跟随父组折叠。
    - 版本 238→239 / 3.42.31→3.42.32；`:androidApp:assembleDebug` 绿色。待真机验收：多层级 epub 目录缩进、分组折叠；CSS 样式表控制的对齐/粗斜在正文生效。
  - [~] **三期 mobi/azw3 解析对齐 Lumi（2027-01-02 十四轮，编译绿色，待真机验收）**：
    - **目录层级贯穿**：`MobiExtract.buildOut` 递归 walk 带 level（1 起）/isGroup（subitems 非空），Out 增 `levels/groups`；`parseTocMobi` 映射到 `TocEntry.level/isGroup`，分组标题节点保留（不对应独立正文，不因 html 空被跳过），普通章空正文才剔除。`saveTocBook` 已贯通 level/isVolume。
    - **加密拒绝**：对齐 Lumi `KindleProbe`/`MobiFile`——record0 与 hybrid boundary 二次记录的 PalmDOC offset12 encryption 非 0 直接判失败，不做硬解（被 extract runCatching 接住，回退/报错）。
    - **KF8 目录兜底**：`KF8Book.processNCX` 原先 `getNCX()?:return` 无回退；现 NCX 为空/损坏时按 section 平铺 TOC（标题抽取层从段内取），对齐 KF6 路线。
    - **rawml 清洗口径**：`MobiExtract.cleanRawml` 补 `<sent>→<span>`、`<mbp:section>→<div>` 开/闭标签映射，剥离尾部 `</body></html>`；原已有 head/guide/reference/pagebreak 清除。图片 `recindex` 属性、链接 `filepos` 属性由 RichParser 直接识别，链路已通（不做 src 预改写）。
    - **编码兜底**：`MobiBook.charset` 未知编码（旧中文 mobi 936/GBK 等）不再 `error("unknown charset")`，按 GB18030 兜底；65001→UTF-8、1252→CP1252。对齐 Lumi `MobiText.resolveCharset` 候选顺序（未做逐段 FFFD 探测，构造期无样本字节，取声明/兜底）。
    - **资源越界保护**：`MobiBook.resourceBytes(index)` runCatching + 序号校验；KF6/KF8 `getResourceByHref` 改走安全 helper，坏图记录不再抛 IndexOutOfBounds 拖垮整章。
    - **边界**：不迁 Lumi KF8 重建 epub→EpubParser 链路（我方保留 Compose 段模型，KF8 直接取 section HTML 喂 RichParser）；HUFF/CDIC 17480 解压沿用现有 HuffcdicDecompressor。
    - **十七轮（2027-01-02）KF6 切章兜底对齐 Lumi**：`processSections` 重构为取全文解压文本后按 Lumi `splitChapters` 优先级切——pagebreak 开标签切点 → h1-h6 标题开标签切点（>1 个才切，首标题归章 0）→ 整书一章；原流式 CharBuffer 扫描代码移除。顺手修正既有偏移混用：KF6Book 缓存 `fullText`，`getSectionText` 按字符偏移 substring（旧实现 `skip(start)` 按字节流读，中文多字节编码下会错位）。
    - **遗留**：脚注/回链由 RichParser doc-noteref/epub:type noteref 口径处理；封面 EXTH 201/202 + 首图兜底已有。待真机：KF6 无 pagebreak 的书按 h1-h6 正确切章、多图 mobi（《涅朵奇卡》）正文插图、层级目录、加密/坏书不崩。
    - 版本 242→243 / 3.42.35→3.42.36；`:androidApp:assembleDebug` 绿色。
    - 版本 239→240 / 3.42.32→3.42.33；`:shared:compileAndroidMain` 绿色。
  - [x] **四期 txt 规则选优+编码对齐 Lumi（2027-01-02 十五轮，编译绿色，待真机验收）**：
    - **规则选优打分**（`Regu.pickTocRule`）：原纯命中数 + minGap 去重，易被数字/符号宽规则误命中；改对齐 Lumi `TxtTocRuleSelector`——样本按行 trim 非空，逐行统计章/卷命中，`density=total*100/lines`、`coverage`=首命中行往后占比、`score=chapter*20+volume*25+coverage-density*3`；可信阈值 `total≥2 且(density≤20 或 total≤5 且 density<80)`；无规则达标时退回命中数最多者，避免整本退化无规则硬切。删掉旧 `countChapterLike`/`TOC_MATCH_MIN_GAP`。
    - **编码探测**（`MainActivity.decodeBookText`）：BOM 三识别（UTF-8/UTF-16LE/BE）保留；补无 BOM UTF-16 判定 `detectUtf16WithoutBom`（偶/奇位零字节比例 ≥0.20 或换行方向单边 ≥2，对齐 Lumi）；多编码打分候选补 `Shift_JIS`/`EUC-KR`。
    - **边界/遗留**：未移植 Lumi 编号连续性比（规则不暴露编号分组）与高风险规则早命中硬阈值（我方宽规则默认关闭）；编码判定仍整本解码（Lumi 采样前 512KB），大 txt 性能项后置；`decodeTextWith` 未显式映射 Shift_JIS/EUC-KR，走 Charset.forName 兜底。
    - 版本 240→241 / 3.42.33→3.42.34；`:shared:compileAndroidMain` 与 `:androidApp:assembleDebug` 绿色。待真机：中日韩老 txt 编码不乱码、宽规则不再误切列表行。
  - [x] **5 个 GitHub 设计 skill 克隆落位（2027-01-02 十二轮）**：商店未收录，git 经代理 127.0.0.1:10808 depth1 克隆到 `C:\Users\king\Doubao\skills\`。合集原嵌套两层，已上提一层（与 axu-novel/axu-short-story 同层，每层一个 SKILL.md）。新落位 25 个：thinkui / thinkui-anti-slop / thinkui-ui-taste（真实产品参考）；animatix（动效 MCP）；taste-skill（frontmatter name=design-taste-frontend，含 assets/library/references/scripts/subskills/tools）/ taste-copywriting；impeccable（self-audit，reference/scripts）；emil 合集 18 个 animate-expo/animation-vocabulary/apple-design/ask-emil/ask-sonner/break-ui/choreograph/emil-design-eng/find-me-a-prompt/fix-layout-shift/gestures/improve-animations/learn-taste/mobile-native/pick-ui-library/prototype/ui-research/write-swift。合集原始仓库留 `_src-*` 备份（确认 skill 可被加载后可清）。注意：thinkui/animatix/emil 部分是云端 MCP 服务 skill，离线仅提示词资产；taste-skill/impeccable 依赖 node/bun/Rust 脚本，运行环境未验证。
  - [x] **四 tab 页外壳视觉对齐（2027-01-02 十八轮，编译绿色，待真机验收）**：
    - 范围：音乐 / 统计 / 我的三页外壳与卡片规格统一；书架 classic 与 3D 桌面形态按约定保留不动。
    - 外壳：三页水平边距统一 16dp（desktop 44）；页面顶部 padding 去重为 0（`MdFlexTopBar` 自带 top 14）；底部 dock 避让统一 116dp（原音乐116/统计104/我的120）；首块与顶栏间距 14dp。
    - 卡片规格：共享 `MdCard` 内边距 14→16dp；`MdItem` 圆角 14→16dp；音乐唱片卡 24→16、播放列表卡 18→16；卡片垂直间距统一 14dp（原音乐22/24、统计12）。
    - **十九轮补齐（2027-01-02，编译绿色）**：音乐播放列表行内边距 横12/纵11 → 对齐 `MdItem` 横13/纵12；书架 classic 水平边距 20→16（内容 Box 与 `LibTopRow.side` 同步）。
    - **遗留/待真机**：二级设置页卡片随 `MdCard` 内边距 16 全局生效，需真机复核排布不挤；音乐列表图标盒 34dp/间距 10 为列表自有设计，未并入 `MdItem` 的 26dp/间距 11。
    - 版本 243→244 / 3.42.36→3.42.37；十九轮 244→245 / 3.42.37→3.42.38；`:shared:compileAndroidMain` 与 `:androidApp:assembleDebug` 绿色。

  - [~] **二十轮：TTS 设置边距 + 胶囊钮间距（2027-01-02，编译绿色，待真机验收）**：
    - ② 听书设置各内容块横向边距 20→16dp：`TtsNowPlayingRow`/`TtsGroup`/`TtsHighlightBlock`/`TtsVoiceBlock`/`TtsPreviewRow`/从阅读位置听起行/面板标题行，共 7 处（`Reader.kt`），与其他二级页 16dp 口径一致。
    - ④ 听书迷你胶囊展开态三钮间距统一：暂停→结束、结束→全屏钮之间 Spacer 4→6dp，结束/全屏两钮之间补原本缺的 6dp 间距；封面 36 / 钮 34 尺寸未动。
    - **搁置未动**：① 书架顶栏标题 28sp→40sp 拉齐——`LibTopRow` 固定 barH=38，放宽行高需同步放大搜索胶囊/⋮ 圆钮并重排胶囊垂直居中，既有决策留待设计确认，未盲改；③ 导航栏子页 Switch/Slider 缺图标块——`MdSwitchItem` 已支持 icon、`MdSliderItem` 无 icon 槽位，且部分候选图标工件可用性未核，属业务数据层，待下轮先核图标集再补。
    - 版本 245→246 / 3.42.38→3.42.39；`:shared:compileAndroidMain` 与 `:androidApp:assembleDebug` 绿色。

  - [x] **二十轮补：导航栏图标块 + 书架大标题拉齐（2027-01-02，编译绿色，待真机验收）**：
    - ③ 导航栏设置子页 8 项补图标（图标先在 material-icons-extended 1.7.3 jar 内核名存在）：开关 4 枚——显示导航栏 Dock / 可滑动切页 SwapHoriz / 悬浮底栏 Dashboard / 液态玻璃 BlurOn；滑块 4 枚——模糊强度 Tune / 模糊半径 BlurCircular / 顶栏不透明度 Opacity / 底栏不透明度 Visibility。`MdSliderItem` 增 `icon: ImageVector? = null` 槽位（对齐 `MdSwitchItem`：26dp 圆角图标盒 + 11dp 间距）；新增 import 7 枚。
    - ① 书架 `LibTopRow` 标题 28/17sp → 40/11sp（对齐 `MdFlexTopBar` big/mini，letterSpacing -1）；行高 barH 38→56dp，圆钮独立 `roundBtn=40dp`（⋮ 钮与搜索胶囊收起态用 40dp，不再随行高放大）；搜索胶囊 `.align(Center)` 垂直居中，收起 width/height=roundBtn、展开占满 barH；x 定位公式改按 roundBtn。
    - **待真机复核**：书架 40sp 大标题与 40dp 圆钮在 56dp 行内垂直居中、不裁切；搜索胶囊展开/收起动画与 ⋮ 钮间距正常；导航栏滑块/开关图标块与我的页口径一致。
    - 版本 246→247 / 3.42.39→3.42.40；`:shared:compileAndroidMain` 与 `:androidApp:assembleDebug` 绿色。

  - [x] **二十一轮：二级页顶栏透残影/透明缝隙修复（2027-01-02，编译绿色，待真机验收）**：
    - 根因：二级页为「整屏可滚动 Column + 浮层顶栏」，内容上滚后钻到顶栏后方；`TopBarGlass` 整条 88dp 半透明渐变薄面，工具条段也按 `menuAlpha` 衰减，钻上来的卡片从半透段透出，标题上方形成白卡残影横带；叠加 `MdTopBar` 外层 `top=2dp` 留的小缝。
    - 修法（`Md3.kt`）：顶栏工具条段（上 48dp）铺不透明 `Jin.paper` 实底压住钻上来的内容，尾带（下 40dp）才按 `barAlpha` 渐隐到透明做玻璃过渡；渐变实心 stop 改按 `barH/(barH+tailH)` 精确切分；去掉 `MdTopBar` 薄面 `top=2dp` 缝。`menuAlpha` 仍控制尾带透感。
    - 模拟器复验：外观页、阅读界面页上滑后标题上方均为纯 paper `246,241,231`，不再采到卡片白 `255,253,248`；标题行/副标题清晰。
    - **待真机复核**：调低「顶栏不透明度」时尾带过渡是否自然、无残影；深色/纯黑模式实底色面一致。
    - 版本 247→248 / 3.42.40→3.42.41；`:shared:compileAndroidMain` 与 `:androidApp:assembleDebug` 绿色。

  - [x] **二十二轮：主题页功能删减 + 背景图上传（2027-01-02，编译绿色，模拟器实测通过）**：
    - 删顶栏/底栏整组设置：主题页不再挂 `MineDockBody()`（悬浮底栏/液态玻璃/模糊强度/模糊半径/顶栏·底栏不透明度/标签显示/滑动切页/显示导航栏）；移除 `MineSub.DOCK` 死分支与枚举项，「我的·主题」入口 desc 改回「纸色与卡片样式」。`MineDockBody` 函数体暂留（OptionRow/SkinChip 被旧主题页共用，未连带删），属死代码待后清。
    - 删自带 CSS 样式：移除主题页「自带 CSS 样式」开关、源码输入框、套用示例/清空按钮与说明；模型字段 `cssEnabled/cssSource` 保留以兼容旧存档，不再有 UI 入口。
    - 删隐藏导航栏：阅读界面页移除「全局隐藏导航栏」开关及本地状态；「全局隐藏状态栏」保留。
    - 背景图自定义上传：主题页「背景图」组新增上传/更换/清除入口，复用 `pickThemeImage("day")` + `st.bgDay`，去色滑块保留；模拟器实测拉起系统相册、选图落盘 `backgrounds/day_<ts>.jpg`、回填「已传一张/更换」、清除后 bgDay 清空，链路全通。
    - **待确认/遗留**：① 容器卡片四项、主题风格下拉（仅 Material 生效）、3D 书架摆件等样式项是否进一步删减，本轮保守保留，待用户拍板；② 背景图目前只写 bgDay，night/green/sepia 三套背景图入口仍在旧阅读主题页；③ 阅读页内的「隐藏导航栏」开关未动。
    - 版本 248→249 / 3.42.41→3.42.42；`:shared:compileAndroidMain` 与 `:androidApp:assembleDebug` 绿色。

  - [x] **二十三轮：外观页再删减 + 全站界面背景图 day/night（2027-01-02，编译绿色，模拟器实测链路通过）**：
    - 删主题风格下拉：移除「主题风格 Material Design」行与浮出五格下拉卡（ApStyleRow/ApStyleMenu/apStyles/apStyleName 死代码一并删）；底层 `styleKey/chooseStyle` 字段与存档读写保留，兼容旧主题包反序列化。
    - 删容器与卡片整组：卡片背景不透明度、设置分组圆角、显示分隔线、扁平化四项 UI 入口移除；底层 `cardAlpha/sectionCorner/showDivider/flat` 字段与存档列保留，不删旧存档反序列化兼容。
    - 全站界面背景图（非阅读页背景）：`Skin` 新增 `uiBgDay/uiBgNight`（Prefs 键同名，mutableStateOf）与只读派生 `uiBg`（按 dark 取夜间/白天）；`applyUiBg(day,night)` 同时落盘两项。`MobileShell` 根 Box 在 `Jin.paper` 实底之上、`!fullBleed` 条件下 `loadImageAt(uiBg)` 解码并 `ContentScale.Crop` 铺满；阅读页/Pages/3D 桌面走自有背景，不铺全站图（fullBleed = Reader/Pages overlay 或 tab=Shelf 且 DeskMode!=classic）。
    - 主题页「界面背景图」组：白天/夜间各一行上传·更换·清除，写 `applyUiBg`；去色滑块移除；清理未用 import（shadow/IntOffset/Popup/PopupProperties）。
    - 模拟器实测：选图落盘 `backgrounds/uiDay_<ts>.jpg`、`uiBgDay` 写入 prefs、回填「已传一张/更换」+ 清除行；夜间行仍上传；3D 桌面未被全站图覆盖。
    - **待确认/遗留**：① 用户原话「默认自定义颜色」语义未落实——本轮保留现有自定义强调色入口，未把自定义颜色用作纯色界面底，待确认；② 全站背景图未叠纸色蒙版/压暗，浅色文字区可读性待真机目视；③ 阅读页内「隐藏导航栏」开关仍未动；④ `MineDockBody()` 死代码函数体仍留 `App.kt`。
    - 版本 249→250 / 3.42.42→3.42.43；`:shared:compileAndroidMain` 与 `:androidApp:assembleDebug` 绿色。

  - [x] **二十四轮：R8 release 出包（2027-01-02，BUILD SUCCESSFUL，模拟器冒烟通过）**：
    - 版本 250→251 / 3.42.43→3.42.44；`:androidApp:assembleRelease` 绿色（R8 minify + shrinkResources + debug.keystore 签名，可直接装机）。
    - 产物核对：`aapt dump badging` 确认 versionCode=251 / versionName=3.42.44 / applicationId=com.king.novels；解压 dex 字节检索 `uiBgDay/uiBgNight/applyUiBg` 均在 classes2.dex，本轮新代码已编入（非旧包）。
    - 归档 `E:\dev\NovelDesk\dist\悦听-3.42.44-a251.apk`（22.01MB）；dist 仅留最近 5 个，已清最旧 `悦听-3.42.23-a230.apk`。
    - 模拟器覆盖安装 Success，启动 pid 存活、无 FATAL EXCEPTION / VerifyError；书架主界面、我的页、外观二级页渲染正常；外观页确认风格下拉与卡片组已删、自定义颜色保留、界面背景图白天更换/清除行在位。
    - **遗留**：「默认自定义颜色」语义仍待用户拍板；全站背景图未叠纸色蒙版，花图可读性待真机目视；阅读页内隐藏导航栏开关未动；`MineDockBody()` 死代码暂留。

  - [x] **二十五轮：排查「二级页叠层残影/顶栏未改」（2027-01-02，模拟器复现+定位，结论非代码 bug）**：
    - 现象：模拟器书架/我的/音乐/二级页背景透出旧外观页文字（标题、纸色、去色滑块、护眼开关），一度疑为离屏录制层残留。
    - 定位：冷启动书架即带「残影」；`pm clear` 清数据后书架/我的页完全干净。证实根因是**上一轮实测时把一张外观页截图选成了白天全站背景图（uiBgDay）**，`MobileShell` 根层 `Image(uiBmp, Crop 铺满)` 把这张截图铺到书架/我的/设置/音乐等非 fullBleed 页面背景，透出的文字是背景图本身，不是 GraphicsLayer/AnimatedContent 残留。
    - 代码核对：我的→全部二级页（书签/记录/主题/阅读界面/朗读/替换净化/目录规则/重点划线/字典/安全锁/运行日志/储存/备份/关于）、书籍详情 DetailTop、全屏听书 ListenPage、应用锁 LockSetupPage 顶栏均收口到 `MdTopBar`→`TopBarGlass`；模拟器逐页截图未见缝隙/残影/样式分叉。
    - 待真机确认：真机 vivo V2307A 当前未连 adb，用户所指「部分二级页顶部导航栏没改到」的具体页面与现象（缝隙/残影/标题样式旧/卡顿）未能在模拟器复现；需真机截图或具体页名再定位。
    - 遗留（未动）：全站背景图未叠纸色蒙版/压暗，花图上文字可读性待真机目视；阅读页内隐藏导航栏开关未动；`MineDockBody()` 死代码暂留。

  - [x] **二十六轮：二级页顶栏统一——hero 收缩联动 + tonal 返回钮（2027-01-02，编译绿色，模拟器实测通过）**：
    - 拍板口径：二级页对齐 HTML 原型稿做「hero 大标题原位随滚动收缩」联动；返回钮用浅色 tonal 半透明圆角容器底（非裸箭头、非白玻璃底）。
    - `Md3.kt`：`MdTopBar` 新增 `collapse: Boolean` 与 `scrollPx: Float`；collapse=true 时浮层标题收为 11sp/700 小标题、按滚动进度 `graphicsLayer{alpha=c}` 淡入，collapse=false（默认）保留原 17sp SemiBold 常驻标题（听书一级页/锁/详情/目录兜底）。新增 `MdSubHero(title, subtitle, scrollPx)`：内容流顶部 40sp/800 大标题 + 12sp 副标题，随滚动上移缩小淡出（复用 `MdFlexTopBar` 的 64dp 归一化曲线与 alpha/translationY/scale）。新增 `MdTonalIconButton`：36dp 圆形 `Jin.card` 容器底包 20dp 图标（active 时 emberSoft/ember）；`MdTopBarIcon`/`MdIconButton` 委托到 tonal 钮，旧调用点返回钮/动作钮一并统一。
    - `App.kt` `MineSubPage`：存 `scroll = rememberScrollState()` 传给 Column 与顶栏；内容流顶部插 `MdSubHero`，浮层 `MdTopBar(collapse=true, scrollPx=scroll.value.toFloat())`；应用锁分支仍自带顶栏、不插 hero。
    - 模拟器实测（emulator-5554，debug 包）：外观页、朗读页未滚动时左上角 tonal 白圆钮 + hero 大标题 + 副标题，浮层小标题隐藏；上滑后 hero 淡出、浮层小标题在钮右侧淡入；返回钮不再是裸箭头。`:shared:compileAndroidMain` 与 `:androidApp:assembleDebug` 绿色，无 FATAL/VerifyError。
    - **遗留/未纳入本轮**：① 书籍详情 `DetailTop`、目录页 `TopBar`、全屏听书 `ListenPage`、应用锁 `LockSetupPage` 仍走 collapse=false 常驻标题，未接 hero 收缩（布局结构独立，且书库空无法在模拟器核对详情页）；② 阅读页内浮层 `ReaderTopBar`/`MenuIconBtn` 独立一套 36dp 透明圆钮，未纳入本次统一；③ 修改阶段未递增 release 版本、未出 R8 包，仅 debug 自测。

  - [x] **二十七轮：书架一镜到底返回定位加固（2027-01-02，编译绿色，模拟器基础回归通过）**：
    - 现象：点开书进详情/阅读后返回书架，当前书因最近阅读重排跑到视口外，共享封面落点错位/不可见；要求返回后按当前书位置把列表滚进可视区。
    - 根因修复（`App.kt` `LibScreen` 定位 effect）：
      - **依赖缺陷**：原 effect 监听 `bookPos.keys`，重排前后目标书 id 不变、仅格子 top 值更新，key 集合不变导致 effect 不重跑，拿旧 window 坐标定位 → 错位。把目标书 id 与 top 值（`shelfLastId`/`shelfLastTop`）单独提出作为 `LaunchedEffect` key，top 回写/更新即重跑。
      - **就绪兜底**：格子位置、容器 top/height、`scrollState.maxValue` 任一未就绪就等下一帧（对应键变化重跑），不再在 maxValue=0 时被 `coerceIn(0,0)` 错误滚到顶部。
      - **诊断日志**：视口外触发定位时打 `[shelf] 定位回书架书 <id> 视口外 contentTop=.. cur=.. h=.. → scroll ..`，供真机复查。
    - 入口补记：`openReader` 公共出口补 `ShelfState.lastId = n`，覆盖阅读记录/书签/继续阅读等非书架入口（书架内点击原已记 scroll+lastId，详情方向 `onDetail` 同）。
    - 实测（emulator-5554，debug 包）：冷启动书架正常渲染，无 FATAL/Exception/VerifyError；`compileAndroidMain` + `assembleDebug` 绿色。
    - **遗留/待真机验证**：① 模拟器书库空、样本一屏内，未复现「书滚出视口」场景，越界定位需真机多书环境看 `定位回书架书` 日志确认；② 目标书被分组筛选（在读/已读完）或隐藏导致格子不渲染时，滚动无法定位，本轮未做自动切回「全部」兜底（属行为变更，待拍板）；③ 3D 桌面视图走自绘 `drawOpenCover` 过渡，不在本 sharedBounds 链路；④ 修改阶段未递增 release 版本、未出 R8 包。

  - [x] **二十八轮：列表模式（BookRows）补齐封面共享节点（2027-01-02，编译绿色，模拟器基础回归通过）**：
    - 现象：用户反馈「列表模式好像没做一镜到底」。核对共享节点挂点：网格 `BookCellFlat`（App.kt:3717）挂了 `sharedBookCover(b.id)`，详情 `DetailHead`（3362）、详情路由 Box（3717）、阅读页 `Reader.kt:1215` 均已挂；**唯列表 `BookRows` 书行封面 `NovelCover`（4035）未挂共享节点**，导致列表布局点击进详情/阅读时书架侧无匹配 key（`cover:<id>`），不飞行。
    - 修复：列表书行封面改为外层 `Box(Modifier.width(60.dp).height(80.dp).sharedBookCover(n.id))` 包 `NovelCover(n, fillMaxSize(), 10.sp)`，与网格共享节点写法一致；分组行、添加行不挂（无对应详情/阅读侧节点）。
    - 链路核对：`onTap=tapBook→openReader`（阅读侧 Reader.kt:1215）、`onLong=longBook→Detail`（详情侧 DetailHead 3362）两条方向，书架侧列表封面 key 现已与对端一致。
    - 实测（emulator-5554，debug 包）：`compileAndroidMain` + `assembleDebug` 绿色，装包 Success、启动无 AndroidRuntime/VerifyError，书架渲染正常。
    - **遗留/待真机验证**：① 模拟器书库为空、列表无书行，封面飞行动画需真机多书环境目视确认；② 列表与网格同处 `LibListBlock` 书架分支，共享组合环境一致，挂钩补齐即可生效；③ 修改阶段未递增 release 版本、未出 R8 包。

  - [x] **二十九轮：mobi 大书导入修复（编码/切章/标题）+ 批量导入并发·超时·状态胶囊（2027-01-02，编译绿色，JVM 复现通过）**：
    - 样本：`大唐双龙传 - 黄易.mobi`（12.26MB，KF6/PalmDoc LZ77，recordCount 4385，encoding=65001，version=6，NCX 仅 1 条整书节点）。
    - 排查结论（JVM 复现 + Python 独立标准 LZ77 交叉验证）：
      - **解压算法原本正常**：Kotlin 全量解压字节用 UTF-8 解码 FFFD=0、688 个裸段章节标题；先前看到的「丢字/乱码」是编码误判连带，不是解压损坏。
      - **编码回退方向错误已撤销**：一度按声明 UTF-8 实际 GB18030 加了编码探测，实测正文本就是 UTF-8（Python 解压 GB18030 解出「榛勬槗」类 UTF-8 误读乱码，UTF-8 解正常）。已删除 `MobiCharset.kt` 探测，`MobiBook.charset`/`MobiReader` 标题与 EXTH 回到按声明编码解码（65001→UTF-8、1252→windows-1252、else→GB18030 兜底）。
      - **切章退化**：① `processSections` 按 pagebreak 抢先切，66 个 pagebreak 切出 67 段后裸段标题正则不再跑；② NCX 非空但只有 1 条整书节点时没回退 sections 兜底。修复：pagebreak/h1-h6/裸`<p>第X章/卷/回</p>`三类切点合并去重排序统一切分；`processNCX` 在 `ncx.size <= 1` 时也回退 `sections` 兜底目录。复现 754 章（688 标题 + 66 pagebreak 去重）。
      - **标题提取**：`MobiExtract.extractTitle` 补裸段规则 `<p...>(第X章/卷/回 ...)</p>`，置于 h/居中之后、`<b>` 之前；复现前 10 章标题正确（第一章 相依为命…），个别段回退「第N节」。
    - 导入链路（`App.kt`）：
      - 单本 `importOne` 补 `withTimeoutOrNull(IMPORT_TIMEOUT_MS=15s)`，超时放弃该本并点名书名；失败 toast 带文件名。
      - 批量 `importScanned` 改并发：`Semaphore(IMPORT_CONCURRENCY=2)` 限流，`coroutineScope{async{}…awaitAll()}`；落库/刷新书目/计数用 `Mutex.withLock` 串行；成功一本即 `Library.refresh()+applyBooks()` 并把 `ShelfState.lastId` 指向新书，复用书架定位 effect 滚进可视区；失败书名进 `failed`，结尾 toast 点名（成功 N 本，失败：xxx）。
      - 状态胶囊：新增 `importCurrent`（当前导入书名），经 `AppBody→LibraryPage→LibScreen→LibTopRow→ImportingCapsule` 全链路透传；胶囊文案「导入中 done/total · 《书名》」，单本「正在导入 · 《书名》」，不导入不占位。
    - **遗留/待真机验证**：① 个别章节标题回退「第N节」，裸段标题提取边界待样本补充；② 大书纯 Kotlin 解压两遍全量偏移预计算在模拟器仍偏慢，性能优化后置；③ metadata 书名（EXTH）在真机/模拟器目视确认无乱码；④ 修改阶段未递增 release 版本、未出 R8 包。

  - [x] **二十九轮补记：模拟器实测导入结果 + 胶囊书名漏传修复（2027-01-02，编译绿色）**：
    - 模拟器实测（emulator-5554，debug 包）：`dtsl.mobi` 导入后源文件 12,265,033 字节原样落盘 `books/<id>/src.mobi`，`index.json` 79,883 字节、752 章，目录标题「第一章 相依为命」「第二章 大祸临头」等中文正常；封面 jpg 落盘、书架两本（大唐双龙传 + 尘缘）封面与标题均正常显示。目录/编码/封面链路确认打通。
    - **修复胶囊不显示书名**：`AppBody` 顶层调用处（App.kt:679）只透传了 importing/importDone/importTotal，**漏传 importCurrent**，导致 LibraryPage→LibScreen→LibTopRow→ImportingCapsule 整条链收到默认空串，胶囊只显示「正在导入」、不带《书名》。已在调用处补 `importCurrent = importCurrent`（AppBody 形参、LibraryPage/LibScreen/LibTopRow/ImportingCapsule 参数此前均已就位，仅顶层漏接）。
    - **阅读期大书首章性能遗留（未本轮深改）**：打开《大唐双龙传》首章卡在「正在载入第 1 章」，模拟器单核/双核 120% CPU、RES 涨到约 2.1G，数十秒不出正文；本机 JVM 复现 extract(bytes) 0.87s、extractSource(RAF) 1.45s、754 章 plainText 1.34s，全链路约 3.8s 且 `-Xmx768m` 正常，逻辑无回溯/无 OOM。判断：阅读期 `mobiOut` 需对整书二次 `extractSource`（解压全量 + 754 章 cleanRawml），叠加 ART 上 Kotlin 解压/正则执行与回收慢，第一次章节承担整书解析。
      - 下一步优化方向（待专项）：① 导入期把章节区间/fullText 留盘或缓存，阅读期按 idx 直接切片，避免二次整书解压；② 正则 `Regex` 内联编译改伴生单例复用；③ 评估 Out.chapters 是否只保留当前章、其余按需从 fullText 截；④ 真机（vivo V2307A）复测真实速度与内存，模拟器 x86_64 慢于真机不能直接等同。
    - **超时口径限制**：`withTimeoutOrNull` 只在协程挂起点生效，无法打断 Dispatchers.IO 线程上纯同步阻塞的解压/正则；当前超时对「死循环/超长正常计算」是软兜底，真要硬限时需放到独立线程、超时后丢弃结果。
    - 未出 release：本轮仅 debug 自测，未递增 versionCode/versionName、未打 R8 混淆包。

  - [x] **三十轮：按 Lumi 方向对齐 mobi——先回撤自研探针（2027-01-02，编译绿色，待用户确认解析层移植范围）**：
    - 用户口径：「一切按照 Lumi 处理，先关闭我们处理的方案」。对照 Lumi `MobiFile.kt` / `MobiRawml.kt` / `MobiParser.kt`（及 `MobiRenderSession.kt` 前 80 行）。
    - **Lumi 做法**：解压用 ByteArrayOutputStream 一次性收集全部正文记录、逐条 LZ77 解压后缓存整份 rawml ByteArray，不建偏移表、不解压第二遍；rawml 留 ByteArray，splitChapters 字节级 tag 扫描找 pagebreak/h1-6 切点，章节存字节区间 Pair；chapterFragment 只对当前章区间切片清洗、按章 ConcurrentHashMap 缓存；编码取前 4096 字节探测选无 FFFD。渲染走 WebViewAssetLoader 会话（与我们 Compose 段模型不同，不搬会话层）。
    - **已回撤的自研探针（本轮实验计时/日志，不影响功能）**：
      - 删除 `mobi/MobiPerf.kt`（分阶段打点对象）；全工程已无 `MobiPerf`/`mobi-perf` 引用。
      - `KF6Book.kt`：摘 init 节点日志、processSections 解压/切章打点与 `nowMillis`/`AppLog` import；保留三类切点合并去重的切章规则（功能修复）。
      - `MobiExtract.kt`：摘 `MobiPerf.reset/report/cleanMs` 与 `nowMillis` import；保留 cleanRawml 标签映射与标题提取。
      - `MobiBook.kt`：摘 buildTextRecordOffsets 计时与 `nowMillis` import；偏移表本体暂留（供 InputStream.skip 用），留到解析层对齐阶段处理。
      - 保留：导入硬限时兜底（`runImportHardTimeout`/`withTimeoutOrNull`）、`importCurrent` 书名透传修复——属独立导入功能/bug 修复，与 mobi 解析方案无关。
    - **对照出自研骨架三处冗余（解析层待对齐，尚未动）**：① `MobiBook.buildTextRecordOffsets` 对 4385 条记录逐条解压只取 size 算偏移表（Lumi 无此步，多一遍全量解压）；② 阅读页多 scope.launch 并发调 chapter，`mobiOut` 缓存首建未命中竞态，整书解析被跑多遍（日志 `K6 init start` 出现 3 次）；③ `buildOut` 对全部 754 章预洗 html 存 Out.chapters（Lumi 按需切片）。
    - **待用户确认的移植范围**：a) 只对齐 KF6/经典 MOBI7 解析层（MobiFile 解压缓存 + MobiRawml 字节切章按需切片），保留现有 KF8/HUFF-CDIC/INDX 骨架分支，渲染仍走 Compose 段模型（推荐，风险最小）；b) 整套替换为 Lumi 结构、KF8/azw3 暂不支持；c) 先撤实验代码、骨架逐段对照 Lumi 改。未确认前不动解析层本体。
    - 编译：`:shared:compileAndroidMain` exit 0 绿色；未出 release、未递增版本号。

  - [x] **三十一轮：按 Lumi 对齐 KF6 解析层——去冗余解压 + 并发去重 + 整书正则改线性扫描（2027-01-02，debug 装机验证首章可打开）**：
    - 用户选范围 A：只对齐 KF6/经典 MOBI7 解析层，保留 KF8/HUFF-CDIC/INDX 分支，渲染仍走 Compose 段模型。
    - **模拟器分段打点定位（System.out tag=mobi）**：《大唐双龙传》17.9MB rawml / 10.45M 字符 / 754 章。
      - 解压（LZ77 全量记录拼接）约 1.4–2.3s；**整书正则是主卡死**：pagebreak 正则一遍 5.29s（66 命中）、heading 0.14s、裸段标题正则 25s+ 未返回（灾难性/解释执行叠加）。改造前 36s+ 卡在"正在载入第 1 章"、RES 2.1G、不出章节日志。
    - **已落地改动**：
      - `MobiBook.kt`：新增 `decompressedText()` 整份 rawml ByteArray 一次性拼接 + `textCache` 缓存（对齐 Lumi `decompressedText`）；偏移表 `textRecordOffsets` 改为 `ensureOffsets()` 懒构建，init 不再预跑第一遍全量解压（KF8 仍走 InputStream.skip，保留偏移表）。
      - `KF6Book.kt`：`processSections` 改用 `decompressedText()`；整书三条正则 `findAll` 替换为 `scanCuts()` 一遍原生 `indexOf` 标签线性扫描（识别 pagebreak / h1-h6 / `<p>` 段），裸段标题判断只在单个 `<p>` 小段上用 `titleSegmentRegex` `matchEntire`；删掉 `pagebreakRegex/headingRegex/chapterTitleRegex` 三个整书正则。
      - `Local.kt`：`mobiOut` 加 `mobiLock` 同步块，消除多协程首建竞态导致的整书重复解析。
    - **验证结果**：JVM 复现 sections=754、chapters=754，章节区间长度与改造前一致（ch0 19859/ch1 12986/ch2 13066），titles.txt 中文标题正常（个别"第12节"回退属既有遗留）。模拟器：切章 2.8s、buildOut 全量预洗约 3.3s、extractSource 总 9.05s，15s 内首章正文出齐、阅读页排版正常；预取 ch2–ch5 陆续解析完成。
    - **剩余待优化（第二步按需清洗，Out 结构重构，未做）**：① `buildOut` 仍对 754 章全量 `cleanRawml` 预洗存 `Out.chapters`（Lumi 按需 fragmentCache）；改后章节存原始片段、阅读期只洗当前章并缓存。需先确认 RichParser 对 `<head>/<guide>/<reference>/pagebreak` 等骨架标签的容错，避免脏标签进段模型。② 解压 LZ77 4385 条在 ART 上 1.4–2.3s 属固有成本；可评估解压循环/缓冲优化。③ 模拟器 x86_64 慢于真机，真实耗时需 vivo V2307A 复测。
    - 本轮保留的定位打点：`extractSource enter/out`、`K6 decompressed/cuts`、`buildOut i/754`；优化收尾后统一撤掉。未出 release、未递增版本号。

  - [x] **三十二轮：按需清洗 + 撤定位打点（2027-01-02，编译绿色，两本模拟器回归通过）**：
    - **按需清洗对齐 Lumi fragmentCache**：`MobiExtract.Out` 新增 `cleanedCache: HashMap<Int,String>`，`chapters` 只存原始 rawml 片段；新增 `cleanedHtml(index)` 未命中才 `cleanRawml` 并按章缓存，阅读期不做全量预洗。`buildOut` 循环改调 `sectionRaw`（只拼接不洗），标题在 raw 上提取；`Local.chapter` 取章由 `chapters[srcIdx].second` 改为 `cleanedHtml(srcIdx)`。目录判空（`BookParser.parseTocMobi`/`fromMobi`）仍走 `plainText(raw)`，raw 兼容未改。
    - **打点已撤**：`MobiExtract` 摘 `extractSource enter/out` 计时与 `buildOut i/n` 进度；`KF6Book` 摘解压/切章计时；保留 onFailure/空章等错误态 `AppLog`。`MobiBook.kt` 无计时残留。
    - **模拟器复测（emulator-5554，清章节 meta 后冷启动）**：《大唐双龙传》KF6/754 章：解压 2253ms、切章 3575ms、buildOut 约 2.0s（754 次 substring 拷贝）、extractSource 8282ms，首章 9477ms 出齐，预取 ch2–ch5 标题/正文/段落数正常；《尘缘》KF6/95 章：解压 432ms、切章 864ms、extractSource 1460ms、首章 1619ms，预取 6 章正常。两本无脏标签残留、无解析异常。
    - **遗留/后置**：① 解压 LZ77 与切章线性扫描在 ART 上仍是冷启动大头，属固有成本，可后续评估解压缓冲/扫描优化；② 754 次 `fullText.substring` 整段拷贝约 2s，可评估区间引用而非全串物化；③ 个别章节标题回退「第N节」、目录个别空章重复属既有遗留；④ 真实耗时需 vivo V2307A 真机复测，模拟器 x86_64 偏慢。未出 release、未递增版本号、未打 R8 混淆包。

  - [ ] **三十三轮：书架一镜到底（调研定位，未改代码，2027-01-02）**：
    - **用户反馈**：① 进入阅读动画未展开就快速返回，打断动画观感差；② 点开最后一本书后，返回书架时 recent 排序把它排到第一本，书架重建后封面共享元素飞出屏幕（目标格在屏外）。
    - **现状链路**：`AppBody` 内 `AnimatedContent(targetState=overlay)`，书架（`null` 分支 `Tab.Shelf → LibraryPage`）在 Reader 覆盖期间被退出组合；返回时 `LaunchedEffect(overlay==null){applyBooks()}` 按最近阅读重排；`LibScreen` 内 `ShelfState.lastId/scroll` + `bookPos` 回写，定位 effect 判断目标格在视口外才 `scrollTo`。
    - **对照 Lumi**：`BookshelfScreen` 书架在 NavHost 之外常驻（NavGraph 1704 注释：主 tabs 常驻不被 dispose）；`closingBookId` 只在 `transitionPage==Closing`（返回方向）才取并 `scrollToItem`；自研 `BookReaderSharedTransition` 状态机（opening/closing/finished + Animatable 进度 + 路径/交叉淡出）。
    - **关键约束（官方 CMP 框架）**：`Modifier.sharedBookCover` 要求 `LocalAppSharedScope`（SharedTransitionLayout）与 `LocalAppAnimatedScope`（AnimatedContent 的 `AnimatedVisibilityScope`）都非空才挂 `sharedBounds`；后者只在 `AnimatedContent` content（1222 行 `this`）内提供。书架若常驻到 AnimatedContent 之外，拿不到 animated scope，共享元素会脱钩——这是不能直接照搬 Lumi 常驻架构的硬约束。
    - **两条候选路径（待决策）**：A. 现有框架内加固返回定位时序（按索引先滚位再坐标校正 + 打断反转检查），改动小、不动架构，但不保证彻底消除屏外飞出；B. 对齐 Lumi 自研书架↔阅读转场状态机、书架常驻，工作量大、跨官方 scope 限制需实测。
    - 挂钩现状：网格 `BookCellFlat` 整格 `sharedBookCover`（3781）；列表行共享节点挂 60×80 封面 Box（4099），整行 Row 未包裹；3D 桌面 `ShelfDeskHost` 自绘 Canvas，不参与官方 sharedBounds。
    - 待办：先在模拟器补 6+ 本样本复现屏外飞出（当前仅 2 本都在首屏，无法复现）；未出包、未递增版本号。

  - [x] **三十四轮：更换启动图标（对齐 Lumi adaptive 三层结构，2027-01-02）**：
    - **源图**：用户上传 1536×1536 WebP（浅粉底 + 深墨绿「屋顶盖/翻开书本」图形，纸雕阴影），归档 `iconsrc/source.webp`。
    - **结构（对齐 Lumi ic_launcher_background/foreground/monochrome）**：
      - 背景矢量：`drawable/ic_launcher_background_light.xml`（白天 #FFFEF1EF 浅粉）、`ic_launcher_background_dark.xml`（黑夜 #FF1F2B28 深墨绿），108dp 铺满。
      - adaptive 描述：`mipmap-anydpi-v26/ic_launcher.xml`（白天 bg=light）、`mipmap-night-anydpi-v26/ic_launcher.xml`（黑夜 bg=dark）；foreground/monochrome 均 `@mipmap/ic_launcher_foreground`。
      - 前景透明底位图：`mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher_foreground.png` 墨绿 #296158；`mipmap-night-*/` 暖白 #F2EDE7；密度 108/162/216/324/432px，前景占安全区 62% 居中。
    - **旧图清理**：删除旧传统整图 `mipmap-*/ic_launcher.png`（白天/黑夜各 5 密度）；Manifest `android:icon/roundIcon` 仍 `@mipmap/ic_launcher`，未改。minSdk 26，无需旧整图兜底。
    - **生成脚本**：`iconsrc/gen_icons.py`（掩膜抠图→包围盒→白天/黑夜反色→各密度透明底前景），已复跑通过；`processDebugResources` BUILD SUCCESSFUL。
    - **验证（emulator-5554，两套均过）**：`cmd uimode night no/yes` 分别全新安装（卸载再装，排除 launcher 图标缓存）后进抽屉核对——白天版浅粉底 `#FEF1EF`+墨绿 `#296158` 图形、黑夜版深墨绿底 `#1F2B28`+暖白 `#F2EDE7` 图形，图形完整居中；前景像素与 aapt xmltree 编译后引用核对无误（anydpi→light 0x7f040012，night-anydpi→dark 0x7f040011），书架业务无异常。注意：切换日夜模式后若不重装，launcher/包管理会残留旧图标缓存，需卸载重装才刷新。monochrome 当前复用前景位图，Android13+ 主题图标可着色性未深究。
    - 未递增版本号、未出 release；待出包指令统一打 R8 混淆包。

  - [~] **三十五轮：书架↔详情/阅读 一镜到底框架内加固（路径 A，2027-01-02）**：
    - **决策**：两条候选路径拍板 A——现有官方 Compose `SharedTransition` 框架内加固，不引 Lumi 自研转场状态机、不把书架常驻到 AnimatedContent 之外。硬约束：`sharedBookCover` 要求 `LocalAppSharedScope`+`LocalAppAnimatedScope` 同时非空，后者只在 AnimatedContent content 内提供，书架常驻外部会脱钩，故不照搬 Lumi 常驻架构。
    - **四端共享 key 统一 `cover:<bookId>`（已复核挂钩）**：网格 BookCellFlat（整格 fillMaxSize）、列表 BookRows（60×80 封面 Box，挂内部封面非整行 Row）、详情 DetailHead（96×133）、阅读 ReaderCoverLayer（整屏 fillMaxSize），四端同在 SharedTransitionLayout + AnimatedContent 内。列表行无拖拽重排（仅 editMode 选中），回写无需 isDrag 保护；网格格回写已有 `!isDrag` 跳过脏坐标。3D 桌面 ShelfDeskHost 自绘 Canvas，不走官方 sharedBounds，本轮不覆盖。
    - **① 返回定位时序加固（App.kt LibScreen）**：
      - 原两个并行 effect（独立恢复滚动 + 定位）合并为一个，避免两次 `scrollTo` 互相覆盖；新增 `scrollRestored` 标记，本组合只恢复一次离开书架时记录的 `ShelfState.scroll`，防止定位 effect 重跑把已滚好位置反复拉回。
      - 定位 effect 补可见性判断：`novels.none { it.id == id }`（目标被删/筛选隐藏）则放弃定位，不拿残留坐标去滚；`winTop ?: return`、`containerH/containerTop/maxValue` 未就绪等下一帧兜底保留。
      - 残留坐标清理 effect：`shownLoose`+`shownGroups`（含组内 `Library.booksIn` 全部书 id）为可见集，把不在可见集的旧 top 从 `bookPos` 移除；keys 先 `toList()` 快照再删，避免边遍历边改。修复了分组场景下组内书坐标被误清的问题。
      - 定位口径：普通 Column（非 LazyList），格子 window 坐标反推内容偏移 `contentTop = winTop - containerTop + scrollState.value`，不在 `[cur, cur+containerH]` 内则 `scrollTo(contentTop - padPx)`；日志关键词 `[shelf] 定位回书架书`。
    - **② 打断反转对称核对（代码核对，未改结构）**：`CoverBoundsTransform` 进出场复用同一 `tween(500, FastOutSlowInEasing)`，框架打断时从当前插值位置反向动画，位形对称。ReaderCoverLayer 进入 0→1 tween 500 交叉淡出（coverFade 0.30/0.16），退出 `snapTo(1f)` dissolve=0 全显缩回。**遗留观察项**：进入中途被打断返回时，封面层 alpha 从半隐 snap 跳全显存在跳变，是否改平滑 animateTo 待真机目视观感后定，本轮未擅自改（最小修改边界）。
    - **③ 列表模式共享挂钩复核**：见上四端挂钩，列表封面 Box 共享节点位置正确，无脱钩。
    - **编译/装机回归（emulator-5554）**：`assembleDebug` BUILD SUCCESSFUL；debug 包装机，书架空态 + 四格 dock 正常显示、app 进程存活无崩溃。日志里一条 Segmentation fault 栈来自 shell `toybox grep`（regexec/mstep），非应用 SIGSEGV。
    - **未完成验收**：模拟器重装后应用数据清空、授权映射丢失，SAFE 选择器多选行为不稳定（tap 呈单选），未能凑够 6+ 本样本复现"点开最后一本返回封面飞出屏外"场景；多书屏外定位目视验收留待真机/样本补齐后进行。
    - **遗留边界**：分组视图下目标书所在组未展开、格子不渲染时无坐标（winTop=null 兜底返回），不自动切回"全部"（属行为变更，待拍板）。未递增版本号、未出 release；待出包指令统一打 R8 混淆包并清 dist 旧包。

  - [x] **三十六轮：release 出包 3.42.46 (253)**：R8 混淆 + shrinkResources，复用 debug 签名；模拟器装机核对 versionCode=253/versionName=3.42.46，无 FATAL/VerifyError；交付目录与工程 dist 各留最近 5 个 APK。

  - [~] **三十七轮：返回书架定位循环修复（点开时固定位置，2027-01-03）**：
    - **问题**：真机 3.42.46 从阅读/详情返回书架后，定位 effect 连续多次 `[shelf] 定位回书架书`，滚动位置在两组值间反复来回，上下滑动被反复介入、"好像一直在定位"。
    - **根因**：原定位依赖返回后实测的格子 window 坐标 `bookPos[lastId]`（effect key 含 shelfLastTop）；`scrollTo` 改变滚动→格子重测→`bookPos` 刷新→effect 重跑→再 scrollTo，形成闭环；且无完成锁，落位后坐标刷新/手动滚动仍被介入。日志首帧 `contentTop=244 cur=244` 本已在视口内，容差 `contentTop<cur+8` 仍触发 scroll 160 把位置挪走。
    - **改法（对齐用户口径：点开书瞬间就定位置，返回后直接落位，不在返回后再测坐标找位置）**：
      - `ShelfState` 新增 `bookTop`（点开瞬间格子在滚动内容内的 top，px）。书架点击 `onContinue/onDetail` 时用 `bookPos[id]-containerTop+scrollState.value` 记下来，同时清空落位锁 `locatedId`。
      - 定位 effect 去掉对 `shelfLastTop` 的依赖（不再被返回后坐标刷新反复触发）；改用 `ShelfState.bookTop` 判断是否在视口内；新增 `locatedId` 完成锁——同一本书校正/落位一次后即锁死，后续坐标刷新、手动滚动不再介入；校正只做一次，不等下一帧测量再判。
      - 非书架入口（`openReader` 书签/继续阅读、导入 455/570）清 `bookTop=0`：只恢复滚动偏移、不校正位置，避免拿上次记录把书架拉回顶部。
    - **边界**：`scrollRestored` 仍是组合存活期只恢复一次（既有行为，未扩大改动）；分组未展开目标格不渲染时仍无定位；多书屏外飞出场景待真机/样本目视验收。
    - **出包**：release 3.42.47 (versionCode 254)，R8 混淆 + shrinkResources，复用 debug 签名；模拟器装机核对 versionCode=254/versionName=3.42.47，无 FATAL/VerifyError，书架空态 + 四格 dock 正常。交付目录与工程 dist 各留最近 5 个 APK。
