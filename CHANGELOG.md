# Changelog

All notable changes to 相册 will be documented in this file.

The format is based on Keep a Changelog.

## [0.0.6] - 2027-01-01

本版本为 CI 与覆盖率工程铺设：补齐 PR 检查流水线并启用 Kover 覆盖率门槛；不改变业务功能、不新增运行时依赖；版本号由 0.0.5 升至 0.0.6（`VERSION_CODE=6`）。

### Added

- CNB `.cnb.yml` 新增 `main.pull_request` 的 `pull-request-check` 流水线：PR 创建、重新打开或源分支推送时，与 `main.push` 的 `build-and-test` 一样运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`、`:app:koverVerifyDebug`；`sync-to-github` 仍仅在 `main.push` 执行，PR 作业不引用密钥。
- `app/build.gradle.kts` 新增 Kover debug 变体验证规则：行覆盖率最低 20%（`minBound(20)`），低于门槛时 `:app:koverVerifyDebug` 失败并阻断流水线；Kover 插件保持 `0.9.11`，未新增运行时依赖。
- `README.md` 新增「CI 与覆盖率」说明；`docs/ENGINEERING.md` 更新为当前 38 个测试类 / 247 项单测与最新覆盖率基线；`TODO.md` 同步 0.0.6 工程记录与未验证项。

### Changed

- 覆盖率基线（2027-01-01，`:app` debug 变体，仅 JVM 单测）：行 20.85%（1782 / 8548）、指令 19.61%（18110 / 92350）、分支 21.63%（1023 / 4730）、方法 29.58%（341 / 1153）、类 42.48%（113 / 266）。门槛 20% 略低于当前行覆盖率，用于防止覆盖率回退；统计范围包含 Compose UI、`BuildConfig` 等，不含 `androidTest` / 真机插桩。
- 版本号 `0.0.5` → `0.0.6`（`VERSION_CODE=6`）；未申请 `INTERNET` 权限，未引入第三方 SDK。

## [0.0.5] - 2026-12-31

本版本落地竞品调研剩余可纯代码推进的 P1 项：相册重命名 / 新建 / 移动、时间线本地搜索与日期快速定位、GIF 与动态照片支持；版本号由 0.0.4 升至 0.0.5（`VERSION_CODE=5`）。

### Added

- 相册管理与写入确认：新增纯逻辑 `AlbumEditPolicy`（名称校验：1–40 字、禁止路径分隔符等非法字符；目标相对路径计算：重命名保留顶层目录，移动落到 `Pictures/<相册>/` 或 `Movies/<相册>/`；应用内占位空相册 id 与合并去重逻辑）与 `AlbumWriteResult`（成功 / 需系统确认 / 不支持 / 失败）；`MediaStoreSource` 在 Android 11+ 通过 `MediaStore.createWriteRequest` 系统确认后更新 `RELATIVE_PATH`，Android 10 及以下返回不支持提示；`SettingsStore` 持久化应用内新建的空相册占位并在同名真实相册出现后自动隐藏；相册页标题栏「+」新建、长按相册 / 相册详情编辑按钮重命名、照片页与相册详情多选顶栏文件夹按钮移动所选到指定相册；`GalleryViewModel` 增加待确认写入队列与确认结果处理。
- 本地搜索与日期定位：新增纯逻辑 `MediaSearch`（多关键词 AND 匹配文件名、相册显示名、目录名、相对路径、MIME、类型关键词（视频 / 图片 / GIF / 动图 / 实况照片 / 动态照片 / 全景）与日期写法 `yyyy年M月d日`、`yyyy-MM-dd`、`yyyy/M/d`、`M月d日`）与 `DateJumpIndex`（年 / 月 / 日索引与项数统计、日视图网格含日期头时的跳转下标计算）；照片页标题栏新增搜索按钮展开搜索框，搜索作用于日 / 月 / 年三档视图并显示「搜索到 N 项」，无结果时展示专用空状态；新增日历按钮打开「按日期定位」弹窗，按年 / 月选择并在日期列表点选后切回日视图滚动到对应分组；切换搜索自动清空选择并回到顶部。
- GIF 与动态照片：新增 `MotionPhotoParser`（解析 XMP 中 `MotionPhoto` / `MicroVideo` 标记、`MicroVideoOffset` / `MotionPhotoOffset` 偏移、`Container:Directory` 中 `video/mp4` 的 `Item:Length`、呈现时间戳，并按文件大小计算合法嵌入区间）与 `MotionPhotoExtractor`（流式跳过并只截取嵌入视频字节，支持 skip 返回 0 的输入流）；`MediaItem` 增加 `motionVideoOffset` / `motionVideoLength`，`MediaStoreSource` 改为解析 XMP 填充；新增 `MotionPhotoLoader` 按需把嵌入 MP4 提取到应用私有缓存；查看器 GIF 页在 API 28+ 用 `ImageDecoder` + `AnimatedImageDrawable` 循环播放并在切页 / 隐藏时暂停，解码失败或 Android 8 回退静态图；动态照片页在可缩放静态图上新增「播放实况」按钮，提取后用 `VideoView` 循环带声音播放，缺少偏移信息时显示「无法播放实况」；媒体网格新增「GIF」「实况」角标，无障碍描述与信息页类型（GIF 动图 / 实况照片 / 全景照片）及动态照片可播放状态同步更新。
- 新增纯 JVM 单测：`AlbumEditPolicyTest`、`AlbumEditViewModelTest`、`MediaSearchTest`、`DateJumpIndexTest`、`SearchViewModelTest`、`MotionPhotoParserTest`、`MotionPhotoExtractorTest`；JVM 单测共 247 个（38 个测试类）。

### Changed

- 照片页副标题与空状态适配搜索；日视图在搜索 / 定位时基于已加载全量数据分组与滚动；相册列表合并应用内占位空相册并支持长按重命名。
- 未新增权限与第三方依赖，仍未申请 `INTERNET` 权限；相册写入仅使用系统 `createWriteRequest` 确认流程，不申请广泛存储写权限。
- README 与 TODO 同步 0.0.5 功能、已知限制与真机待验证项。

## [0.0.4] - 2026-12-31

本版本落地竞品调研第二批 P1 项：视频查看器手势增强、清理建议内容级去重与相似照片聚类；版本号由 0.0.3 升至 0.0.4（`VERSION_CODE=4`）。

### Added

- 视频查看器手势：新增纯逻辑 `VideoGestureMath`（双击分区、±10 秒进度夹取、竖滑目标分区与亮度 / 音量调整量）；视频页双击左侧 / 右侧 1/3 快退 / 快进 10 秒，左半竖滑调节当前窗口亮度（退出查看器恢复原亮度，不改系统设置），右半竖滑调节播放器音量并同步静音状态；操作时居中显示亮度 / 音量百分比浮层并在约 900ms 后自动隐藏，配合轻触感反馈。
- 清理建议内容级去重：新增 `MediaFingerprint` / `MediaFingerprintProvider` 与 `MediaFingerprintScanner`，仅对同大小候选（至少两项）读取流计算 SHA-256；`CleanupAdvisor` 在提供指纹时按同大小 + 相同 SHA-256 判定重复，未提供指纹时保持旧的元数据兜底分组，缺指纹的条目跳过而不误判。
- 相似照片聚类：新增 `ImageSimilarity.dHashFromArgb`（区域平均灰度缩到 9×8 计算 64 位 dHash）与汉明距离阈值（默认 10）；`MediaFingerprintScanner` 对非视频图片按缩小尺寸解码计算感知哈希并内存缓存；`CleanupAdvisor` 用并查集聚类，排除精确重复项与视频，每组默认保留分辨率最高项（并列时取较新、较大者）；清理建议「重复项」页合并展示精确重复组与相似照片组，支持同样的全选 / 多选删除，删除后同步重算并清理已删指纹。
- 新增纯 JVM 单测：`VideoGestureMathTest`、`ImageSimilarityTest`，扩展 `CleanupAdvisorTest`（SHA-256 精确分组、缺指纹跳过、相似聚类保留最高分辨率、排除精确重复、阈值与传递聚类）与 `GalleryViewModelRedesignTest`（加载指纹、隐藏私密项、失败回退与删除后清理）；JVM 单测共 214 个。

### Changed

- 清理建议加载文案与空状态说明同步为内容去重 / 相似照片口径；重复项页签计数与副标题合计包含可删的相似照片。
- 未新增权限与第三方依赖，仍未申请 `INTERNET` 权限。

## [0.0.3] - 2026-12-31

本版本落地竞品调研第一批 P0：私密图集密码锁与密钥安全存储、系统分享入口、最近删除补齐；版本号由 0.0.2 升至 0.0.3（`VERSION_CODE=3`）。

### Added

- 私密图集锁：首次进入设置 4–8 位数字密码，PBKDF2-HMAC-SHA256 加盐哈希（6 万次迭代、常数时间比较）；连续 5 次错误锁定 30 秒；支持系统指纹 / 面容解锁（`androidx.biometric`，`MainActivity` 改为 `FragmentActivity`）；进入私密图集与退到后台自动上锁并清理解密缓存；私密页面启用 `FLAG_SECURE` 禁止截屏与最近任务预览；可隐藏「更多项目」里的私密图集入口，长按「更多项目」标题仍可进入。
- 私密图集主密钥改由 Android Keystore 中不可导出的 AES-GCM 密钥包装保存（密文 + IV 存于应用私有 SharedPreferences），旧版 `vault_key` 明文密钥自动迁移并删除；已有密文无法解开时保留原密文并报错，不重新生成密钥。
- 系统分享：照片页、相册详情与查看器支持单张 / 多选分享；私密图集查看器与多选支持分享私密内容，先解密到应用私有缓存 `cache/private_share/`，经 `FileProvider`（`${applicationId}.fileprovider`）临时只读授权；单张使用 `ACTION_SEND`，多张使用 `ACTION_SEND_MULTIPLE`，混合类型使用 `*/*`；分享返回约 120 秒后与下次启动时清理临时文件。
- 最近删除补齐：记录并恢复原相对目录（API 29+ 优先原目录，路径非法 / 超长 / 旧系统回退 `Pictures/GalleryRestore` 或 `Movies/GalleryRestore`）；尽量还原拍摄 / 添加 / 修改时间；列表显示剩余天数与删除时间；支持多选全选 / 取消全选、批量恢复与批量永久删除；重名文件自动追加序号；启动时与打开列表时清理超过 30 天的副本。
- 新增纯 JVM 单测：`VaultLockTest`（含密码哈希、锁定策略与密钥包装相关用例）、`ShareIntentBuilderTest`、`TrashPolicyTest`，并补充 `GalleryViewModelRedesignTest` 的私密锁、分享与最近删除多选用例；JVM 单测共 198 个。

### Changed

- `MainActivity` 继承 `FragmentActivity` 以接入 `BiometricPrompt`；新增 `androidx.biometric:biometric:1.1.0` 与 `androidx.core:core-ktx:1.18.0` 依赖，仍未申请 `INTERNET` 权限。
- 删除前快照与恢复流程补充原始目录与时间字段；最近删除恢复不再固定写入 `GalleryRestore` 目录。
- 私密图集 `clearCache()` 不再清理 `private_share/`，避免退后台自动上锁破坏正在进行中的系统分享。

## [0.0.2] - 2026-12-30

本版本包含时间轴视图、图集页、查看器胶囊、最近删除、清理建议、私密图集与地点改版，以及夜间自驱补充的边界修复、166 项 JVM 单测与真机 / 模拟器验收文档；版本号由 0.0.1 升至 0.0.2（`VERSION_CODE=2`）。

### Added

- Android 原生工程骨架：单 `:app` 模块 + 纯 Kotlin `domain/` 包，Kotlin 2.4.21 / AGP 9.4.1 / Gradle 9.8.2，minSdk 26 / targetSdk 36，接入 `zenkit-common` 共享设计系统。
- 纯 Kotlin 领域层与单元测试：`MediaItem`、`TimelineGrouper`（今天 / 昨天 / 日期标题与星期）、`AlbumGrouper`、`BucketLabels`（相机 / 截图 / 微信等中文目录名）、`Paging`（`PagedItems` 去重追加、删除回退 offset、`MediaRepository`）、`MediaFilter`、`SelectionState`、`FavoritesCodec`、`GridColumns`、`MediaFormatter`、`ThumbnailPolicy`、`PermissionPolicy` / `DeleteCapability`。
- 数据层：`MediaStoreSource`（MediaStore 分页查询 API 30+ Bundle 参数 / 旧版 LIMIT OFFSET、相册聚合、收藏筛选）、`MediaImageLoader`（两级内存 LRU、`loadThumbnail` / `ImageDecoder` / 旧版 `BitmapFactory` + EXIF 旋转）、`FavoritesStore`、`SettingsStore`、`AppContainer`。
- 时间线：MediaStore 读取图片与视频，按本地日期分组，3 / 4 / 5 列网格密度可调并持久化，每页 60 项分页与滑动触底自动加载（另有「点击加载更多」兜底）。
- 筛选胶囊：全部 / 图片 / 视频 / 收藏。
- 相册：按 bucket 聚合的双列相册卡片（中文目录名、封面、数量），相册详情独立分页。
- 全屏查看器：左右滑动切换、双指缩放平移、双击放大 / 还原（2.5x，上限 5x）、单击切换控制栏、底部弹层信息页（文件名、类型、尺寸、时长、大小、时间、相册、路径）。
- 视频播放：`VideoView` 基础播放 / 暂停、进度条拖动与时间显示，切页自动暂停释放（已扩展倍速 / 静音 / 循环，见 Added）。
- 收藏：查看器红心切换，本地 SharedPreferences 持久化；「收藏」筛选下取消收藏立刻移出列表并顺延查看器。
- 多选与删除：长按进入多选、计数、全选 / 取消全选；删除走 `MediaStore.createDeleteRequest` 系统确认（Android 11+），旧系统提示到系统相册删除。
- 权限：Android 13+ 图片 / 视频权限、Android 14+ 部分访问、旧版存储权限；引导页、拒绝后前往系统设置、返回前台自动复查。
- 界面主题：基于 `ZenKitTheme` 的 `GalleryTheme`（调色板、圆角、字体），深色 / 浅色跟随系统，全简体中文界面。
- 单元测试 90 个（14 个 domain 测试类 + `GalleryViewModelTest`），全部通过。
- 中文文档：`README.md`、`docs/EXECUTION_PLAN.md`、`CHANGELOG.md`。
- 视觉升级：`GalleryPalette` 补充 tonal 层次（`surfaceAlt` / `surfaceHigh` / `accentSoft` / `onAccentSoft` / `dangerSoft` / 缩略图占位与高光 / 发丝线），并映射到 Material 3 `ColorScheme`；`GalleryShapes` 统一圆角（胶囊、10dp 磁贴、20dp 相册封面、22dp 卡片、28dp 底部弹层）；重排字体层级（30sp 大标题、20sp 页标题、16sp 标题、15 / 13 / 12sp 正文、14 / 12 / 11sp 标签）。
- 动效令牌 `GalleryMotion`（160 / 260 / 380ms、标准与强调缓动曲线、按压 / 弹跳 / 回弹弹簧）与触感 `GalleryHaptics`（轻点 `CLOCK_TICK`、长按 `LONG_PRESS`、确认 `CONFIRM`）。
- 通用组件：`Modifier.pressBounce` 按压回弹、`SelectionMark` 选择圈弹入、`ShimmerBox` 缩略图闪光占位、`RoundIconButton` 圆形图标按钮（支持刷新图标旋转）、`EmptyState` 弹入空状态、`InfoRow` 信息行。
- 主题图标单色层：新增 `mipmap-xxxhdpi/ic_launcher_monochrome.png`（由前景层 alpha 生成的黑色剪影，保留山景与圆点镂空），`mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml` 增加 `<monochrome>`，对齐 ZenKit v2 规范中 API 33+ 主题图标要求（ZenKit v2 图标包不含 `gallery`，颜色仍沿用 v1 粉色图标）。
- 冷启动窗口底色：新增 `values/colors.xml` / `values-night/colors.xml` 的 `gallery_window_background`（浅色 `#E3E4E6` / 深色 `#1E1E20`），`Theme.ZenKitGallery` 设置 `android:windowBackground`，与时间线深浅底色一致，避免冷启动白闪；用法与套件内 calculator / clock 一致。
- 部分访问识别与管理入口：`PermissionPolicy` 新增 `AccessLevel`（NONE / PARTIAL / FULL）、`accessLevel()`、`hasPartialAccess()`；Android 14+ 仅授予所选照片时，照片页与相册页顶部显示「仅可访问所选照片 · 管理」提示条（`PartialAccessBanner`），点按重新唤起系统权限 / 照片选择器；权限级别变化（全部 ↔ 部分）返回前台时自动重载列表。
- 收藏筛选解除 800 项上限：新增 `FavoritesPaging` 内存分页器，`MediaStoreSource`「收藏」筛选不再把收藏 id 拼进 SQL `IN` 子句，改为读取候选媒体后在内存中过滤分页，任意数量收藏均可完整显示。
- 拍摄时间优先：`MediaItem` 新增 `dateTakenMs` / `timelineSec`，MediaStore 查询投影增加 `DATE_TAKEN`；时间线日期分组与倒序排列优先使用拍摄时间，缺失（为 0）时回退添加时间；查看器顶栏日期与信息页「拍摄时间」改用该口径。
- 相册排序：相册页标题栏新增排序按钮，支持「最近更新 / 项目最多 / 名称（中文拼音序）」，当前项带对勾；选择通过 `album_sort` 持久化，切换时原地重排不重新扫描；封面与最近时间按拍摄时间取值。
- 无障碍语义：媒体磁贴内容描述含类型、文件名与「已收藏」，多选模式设置 `selected` 与「已选中 / 未选中」状态描述；筛选胶囊与底栏页签设置 `selected`；日期分组头标记为标题（`heading()`），信息行合并子节点；多选计数声明礼貌型 `liveRegion`；相册卡片补充名称与数量描述。
- 桌面长按快捷方式：新增「收藏 / 视频 / 相册」三个静态快捷方式（`res/xml/shortcuts.xml` 与配套矢量图标）；`MainActivity` 改为 `singleTop` 并在 `onCreate` / `onNewIntent` 处理，`LauncherShortcut` 映射 action，`GalleryViewModel.applyShortcut` 关闭查看器 / 相册详情 / 多选后跳到对应筛选或页签。
- 平板与折叠屏自适应列数：新增 `AdaptiveLayout`，宽度 ≥600dp 时照片网格至少 4 列、相册卡片 3 列，≥840dp 时照片网格至少 5 列、相册卡片 4 列，仍尊重用户在网格密度中的更高列数选择。
- 视频播放选项：支持 0.5× / 1.0× / 1.5× / 2.0× 倍速循环切换、静音开关与循环播放开关（`PlaybackSpeed` + `GalleryIcons.Volume` / `VolumeOff` / `Repeat`），通过 `MediaPlayer.setPlaybackParams` / `setVolume` 实现；播完开启循环时自动从头播放，切走页面不循环。
- 时间轴视图（照片页）：新增 `TimelineScale`（日 / 月 / 年）、`TimelineBuckets`（月卡 / 年卡聚合）与 `DateRangeFormatter`（日期范围头与查看器大日期文本）；日视图按天分组四列网格，月视图两列月卡（封面 +「12月 › 11日」），年视图大年卡；底部左侧圆钮单击循环切换粒度，内容区双指捏合放大 / 缩小切换；大标题下显示日期范围副标题；右上三点菜单提供「视图（日 / 月 / 年）/ 沉浸视图 / 日期视图 / 选择」与网格密度；沉浸模式隐藏顶栏并显示悬浮菜单按钮。
- 图集页改版：置顶六张卡片（最近项目 / 相机 / 视频 / 截屏录屏 / 个人收藏 / 实况照片，`PinnedAlbum`）带计数与「调整」排序弹层（`GalleryPreferences.loadPinnedOrder/savePinnedOrder` 持久化）；按媒体类型分组（`MediaTypeGroup` 实况照片 / GIF / 全景，`MediaClassifier` 基于文件名、MIME、XMP 等本地识别）；「更多项目」入口（最近删除 / 清理建议 / 私密图集 / 地点）；改为 12 格基础网格混排分区、置顶卡与普通相册卡。
- 查看器：底部左侧新增关闭圆钮与「日 / 月 / 年」胶囊（`ViewerBottomControls`），图片左下角叠加随粒度变化的大日期浮层；`ViewerScreen` 新增 `scale` / `onScaleChange` 参数。
- 最近删除：`StorageModels`（`TrashEntry` / `TrashStore`）、`FileTrashStore`（副本存 `filesDir/trash`、索引存 SharedPreferences、30 天保留）、`TrashScreen`；删除前通过 `snapshotForTrash` 留副本，取消系统删除弹窗调用 `discardTrashSnapshot` 回滚；支持恢复（写入 `Pictures/GalleryRestore` 或 `Movies/GalleryRestore`）、单项永久删除与清空。
- 清理建议：`CleanupAdvisor`（大文件 ≥20 MB、重复项按大小 / 分辨率 / 时长 / 类型分组且默认保留首项、截图）与 `CleanupScreen`，支持标签切换、可删项全选、多选删除；删除复用系统确认并进入最近删除。
- 私密图集：`PrivateEntry` / `PrivateVault`、`FilePrivateVault`（AES-256-GCM 加密到 `filesDir/private_album/<id>.enc`，密钥存应用私有 SharedPreferences，播放缓存到 `cacheDir/private_playback`）与 `PrivateAlbumScreen`（列表、选择器、解密缩略图与全屏图片 / 视频预览、移除确认）；`GalleryViewModel.addToPrivate` / `removePrivateEntries` / `restorePrivateEntries` / `readPrivateBytes` / `exportPrivateForPlayback`，`privateSourceIds` 让已移入项在应用内隐藏；私密查看器「移出」把密文解密写回系统相册 `Pictures/GalleryRestore` 或 `Movies/GalleryRestore` 并移除加密条目；私密图集支持右上角「选择」或长按进入多选、全选 / 取消全选与批量「移出 N」，结果通过 Snackbar 汇总成功 / 失败数量；新增 `RestoreNaming` 对重名写回文件在扩展名前追加 `(1)`、`(2)` 序号（忽略大小写、支持多扩展名并去掉路径分隔符），`FilePrivateVault.restore` 会先查询目标目录已有文件名再为批内与已有重名续号；私密条目进出时同步重算相册聚合 / 总数 / 清理建议 / 地点分组；加解密抽为纯 JCE `PrivateCrypto` 并补 JVM 单测；系统删除弹窗待确认 id 与最近删除副本 id 改用 `rememberSaveable`，旋转屏幕 / 进程重建不丢失确认结果。
- 地点：`LocationGrouper`（`GeoPoint` / `LocationAlbum` / `LocationProvider`）、`ExifLocationReader`（系统 `ExifInterface` 读取图片 GPS 经纬度）与 `LocationsScreen`（两列封面卡片，不联网、不做地图）。
- 新增图标：`GalleryIcons` 追加 `More` / `ChevronRight` / `Lock` / `History` / `Pin` / `Clean` / `Live` / `Panorama` / `Gif` / `Tune`。
- 单元测试：新增 `TimelineBucketsTest`、`DateRangeFormatterTest`、`GalleryUiStateTest`、`GalleryViewModelRedesignTest`、`PrivateCryptoTest`、`RestoreNamingTest` 并补充各领域测试边界用例，JVM 单测由 90 个增至 166 个（26 个测试类）；`GalleryViewModelTest` 注入 `locationProvider` / `trashStore` / `privateVault` 与置顶顺序偏好；覆盖私密图集移出成功 / 部分失败 / 全部失败、批量选择 / 全选 / 空选 / 关闭与删除后的选择清理、恢复 / 移出结果提示，以及 AES-256-GCM 往返、随机 IV、篡改 / 错误密钥 / 非法密钥长度 / 过短密文校验与重名续号（多扩展名、隐藏文件、大小写、路径分隔符、空名回退）。
- 真机 / 模拟器验收文档：新增 `docs/ACCEPTANCE.md`，按权限、时间轴、图集、查看器、最近删除、清理建议、私密图集、地点与健壮性编号列出验收步骤、预期结果与已知限制。

### Changed

- 应用图标由占位图标替换为 ZenKit v1 统一图标（key=`gallery`）：`mipmap-xxxhdpi/ic_launcher_foreground.png` / `ic_launcher_background.png` 作为 Adaptive Icon 前景 / 背景层，`mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml`，并用完整图标生成 mdpi–xxxhdpi 传统 `ic_launcher.png` 兜底；`AndroidManifest` 的 `android:icon` / `android:roundIcon` 指向新图标，同时注册 `GalleryApplication`。
- 视觉风格按 ColorOS 17 打磨：浅色 `#E3E4E6` 底 + 纯白卡片，深色 `#1E1E20` 底 + `#2A2A2D` 卡片，强调橙与危险红在深浅色下各取对应色；全部页面统一去阴影、改用 tonal 底色与 1dp 发丝描边分层。
- 时间线与相册详情网格：`3dp` 细间距 + `10dp` 圆角磁贴；缩略图未就绪时显示斜向高光扫过的占位块与淡淡图标，加载完成后 240ms 淡入并从 1.08 倍回落到 1 倍；条目带逐列错峰淡入与位置变化动画；收藏爱心改为左上角半透明圆底小爱心，视频角标改为胶囊。
- 顶栏与筛选条：标题 30sp 加粗 + 副标题交叉淡入（「共 N 项」/「收藏 N 项」/「正在读取…」）；筛选胶囊选中态填充强调橙、轻微投影与按压回弹，切换筛选时内容区淡入并上浮 18dp、列表回顶。
- 多选：长按进入多选时顶栏交叉淡入切换为「关闭 / 已选 N 项 / 全选 / 删除」；计数与「全选 / 取消全选」文字带翻动淡入；选中磁贴 0.90 倍缩小、圆角放大到 16dp 并叠加橙色淡染，未选中磁贴压暗到 0.42，右上角选择圈由白边空圈弹入橙色对勾。
- 相册页：页面标题「相册」+「N 个相册」副标题；双列 `20dp` 大圆角封面卡片（正方形封面 + 下方名称与数量，封面加载前显示闪光占位，浅色下有轻微投影），卡片按压回弹并有逐张错峰入场。
- 相册详情：进入时整体从右侧轻滑淡入（36dp）；顶栏为圆形返回按钮 + 相册名（20sp 加粗）+ 项数交叉淡入；内容与多选顶栏复用时间线同一套组件。
- 底部导航改为居中悬浮胶囊：`surface` 底 + 发丝描边 + 柔和投影，选中页签为浅橙胶囊底 + 深橙图标文字，切换页签或进入相册时内容淡入并带轻微横移视差。
- 全屏查看器：纯黑画布（`#0A0A0B`），进入 / 退出为淡入 + 0.94 倍缩放；顶部栏改为渐变遮罩上的圆形半透明按钮（返回 / 爱心 / 信息 / 删除），日期标题与页码随翻页淡入切换；收藏爱心切换时弹跳并变色；双击缩放改为 300ms 缓动插值并支持在放大状态下直接双击还原；原图与缩略图切换用 240ms 交叉淡入；视频控制条淡入 + 缩放出现，进度条改为渐变遮罩 + 强调橙滑块。
- 信息面板：`28dp` 顶部圆角弹层，标题 + 文件名副标题，信息行包在 `18dp` 圆角 `surfaceAlt` 卡片内并以发丝线分隔。
- 权限引导页与空状态：权限页改为暖色径向光晕 + 橙色渐变应用图标 + 胶囊主按钮（带橙色投影）+ 隐私说明胶囊；空状态改为双层强调色圆环 + 图标 + 标题 + 说明并带弹入动效。
- 页签与权限闸门转场：权限页与主界面之间 `Crossfade` 淡入淡出；照片 / 相册页签切换为淡入 + 视差横移。
- 删除成功、操作失败提示改为统一胶囊 Snackbar（反色底）。
- 相册页在大屏设备上按宽度显示 3 / 4 列卡片；时间线日期分组与排序改为优先拍摄时间；视频控制条在进度条上方新增倍速、静音、循环选项；相册页标题栏新增排序按钮。
- 相册页更名为图集页：标题下副标题「N 个相册 · M 项」，置顶与类型卡片使用虚拟图集详情（`AlbumRoute.virtual`），「更多项目」进入二级页面时隐藏底部导航栏。
- 删除流程改为「先写最近删除副本 → 系统确认 → 确认后移除索引条目 / 取消则丢弃副本」；删除后同步刷新最近删除与清理建议。
- 私密图集移入流程为「加密复制 → 系统删除原文件（不写最近删除）」，Android 10 及以下仅保留原文件并在应用内隐藏。

### Fixed

- 视频页播放 / 暂停按钮与进度条控件：此前外层按 `showControls` 直接移除组合，导致 `AnimatedVisibility` 的退出动画不会播放；改为控件常驻组合、仅切换可见性，播放中点击画面隐藏控件时恢复淡出 / 下滑动画，未就绪时仍只显示加载指示。
- 滑入或切回视频页时不自动续播：此前只在页面首次进入时开始播放，滑到别的页再滑回来会停在暂停态；改为 `active` 变为 true 且播放器已就绪、未播完、当前不在播放时自动 `start()`，离开时暂停并重置播放状态（`ViewerScreen.kt` 的 `VideoPage`）。模拟器验证：直接打开、滑入、切回均自动播放，切走即暂停。
- 进度条拖动与控件淡出复核（无代码改动）：用关键帧齐全的合成视频实测，暂停态拖动即时换帧、拖动后播放从新位置继续、播放中拖动跳转正确；`screenrecord` 生成只有单个关键帧的视频在模拟器解码器上无法中途 seek，属文件特性，已在 `README.md` 已知限制注明。
- 私密图集隐藏项泄漏到派生列表：把媒体移入 / 移出私密图集或启动时加载私密条目后，相册聚合、总数、已加载的清理建议与地点图集原先仍按全量媒体计算；现统一经 `derivePrivateVisibility` 按隐藏集合重算，移出时若地点页已加载会重新分组恢复地点。
- 旧系统恢复最近删除失败：`FileTrashStore.restoreToMediaStore` 在 API 26–28 上会写入不存在的 `RELATIVE_PATH` 与 `IS_PENDING` 列；现仅在 API 29+ 写入，旧系统恢复时直接插入并写入字节。

## [0.0.1] - 2026-12-29

### 变更

- 套件统一发布：版本号统一为 `0.0.1`（`VERSION_NAME=0.0.1`，`VERSION_CODE=1`），与 ZenKit 其余 App 对齐。
- 包名 / `applicationId` 未改动，功能与代码逻辑无变更。
