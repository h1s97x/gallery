# ZenKit 相册（ZenKit Gallery）

面向国内使用习惯的 Android 原生相册应用，全简体中文界面，纯本地运行：不申请网络权限、无账号、无云同步、无广告、无统计，是 ZenKit 中文化工具套件的一员。

> 当前状态：**MVP（1.0.0）+ 视觉与动效升级已完成**。JVM 单元测试 69 个全部通过，`assembleDebug` 构建成功，ZenKit v1 统一图标已接入并补齐 API 33+ 主题图标单色层（`<monochrome>`），冷启动窗口底色跟随深浅色。已在 API 36 模拟器上完成部分逐屏核验（权限页、时间线、相册、相册详情、全屏查看器的浅色 / 深色静态界面），其余交互、动效过程与深色页面等未验项见 `TODO.md`。

## 功能（MVP，对标 ColorOS 17 系统相册）

- **时间线**：通过 MediaStore 读取本机图片与视频；按本地日期分组（今天 / 昨天 / M月D日 周X / YYYY年M月D日 周X）；网格密度可切换 3 / 4 / 5 列并持久化；每页 60 项分页，滑动接近底部自动加载下一页，底部另有「点击加载更多」兜底；视频磁贴带时长角标，收藏项带红心角标。
- **筛选**：全部 / 图片 / 视频 / 收藏 四个胶囊。
- **相册**：按系统 bucket 聚合（相机 / 截图 / 录屏 / 微信 / QQ / 抖音 / 哔哩哔哩 / 下载 等常见目录映射为中文名，未命中的原名保留，空名归为「其他」），双列卡片展示封面、名称与数量；相册内独立分页浏览。
- **全屏查看器**：左右滑动切换（缩略图先显示，原图随后就绪）；双指缩放与平移；双击以点击位置为中心放大到 2.5 倍，再次双击还原，最大 5 倍；放大状态下禁用翻页并把滑动交给平移；单击切换顶部控制栏。
- **信息页**：底部弹层展示文件名、类型、尺寸与像素、时长（视频）、大小、添加 / 修改时间、所在相册、路径、收藏状态。
- **视频播放**：查看器内基础播放：播放 / 暂停、进度条拖动、当前时间与总时长；切页即暂停并释放。
- **收藏**：查看器内红心切换，本地持久化（SharedPreferences）；「收藏」筛选下取消收藏，条目立刻从列表移除并把查看器顺延到相邻项。
- **多选与删除**：长按进入多选，顶部栏显示「已选 N 项」、全选 / 取消全选、删除；删除走系统确认（`MediaStore.createDeleteRequest`，Android 11+），确认后同步清理列表、收藏与查看器位置并重新聚合相册；Android 10 及以下提示到系统相册或文件管理删除。
- **权限**：Android 13+ 申请 `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO`，Android 14+ 额外声明 `READ_MEDIA_VISUAL_USER_SELECTED` 并识别部分访问，Android 12 及以下申请 `READ_EXTERNAL_STORAGE`；无权限时展示全屏引导页，拒绝后引导前往系统设置，从设置返回前台自动复查并刷新。
- **主题与视觉**：ColorOS 17 风格。基于 `zenkit-common` 的 `ZenKitTheme` 扩展 `GalleryPalette`（背景 / 卡片 / tonal 次层 / 文字 / 次文字 / 强调橙 / 柔和强调底 / 危险色 / 缩略图占位与高光 / 发丝线），深浅色各一套并映射到 Material 3 `ColorScheme`；`GalleryShapes` 统一圆角（胶囊、10dp 磁贴、20dp 相册封面、22dp 卡片、28dp 弹层）；30 / 20 / 16 / 15 / 13 / 12 / 11sp 字体层级；底部导航为居中悬浮胶囊「照片 / 相册」；冷启动窗口底色 `gallery_window_background`（浅色 `#E3E4E6` / 深色 `#1E1E20`）通过 `Theme.ZenKitGallery` 的 `windowBackground` 随深浅色切换，避免启动白闪。
- **动效与反馈**：`GalleryMotion` 统一时长（160 / 260 / 380ms）、缓动与弹簧；权限页与主界面淡入淡出、页签切换淡入 + 视差横移、相册详情转场、列表与相册卡片逐项错峰入场、筛选项切换内容淡入上浮、多选选中磁贴缩小高亮而其余压暗并弹入对勾、查看器淡入缩放进出场、双击 / 捏合缩放带缓动与回弹、图片加载闪光占位与 240ms 渐显；按钮按下回弹与水波纹，轻点 / 长按 / 收藏等操作带触感反馈（`GalleryHaptics`）。

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2，Java 17 兼容，JDK 22 构建
- minSdk 26 / targetSdk 36 / compileSdk 36
- 共享设计系统：`com.zenkit:common`（不修改共享库，通过 `-PzenkitCommonPath` 以组合构建引用本地源码）
- 依赖原则：仅 activity-compose / foundation / material3 / lifecycle 与 `zenkit-common`，未引入 Coil、Media3、Room/KSP、material-icons 等三方库；图片解码、内存缓存、图标全部自研 / 自绘

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/gallery/
  domain/     纯 Kotlin 业务逻辑（无 Android 依赖，可 JVM 单测）：
              MediaItem、Paging（PagedItems / MediaQuery / MediaRepository）、MediaFilter、
              TimelineGrouper、AlbumGrouper、BucketLabels、FavoritesCodec、SelectionState、
              GridColumns、MediaFormatter、ThumbnailPolicy、PermissionPolicy、DeleteCapability、
              GalleryPreferences
  data/       MediaStoreSource（MediaStore 分页与相册聚合、收藏持久化）、
              MediaImageLoader（两级内存 LRU、缩略图 / 原图解码与 EXIF 旋转）、
              FavoritesStore、SettingsStore、AppContainer
  ui/         GalleryViewModel + GalleryUiState（全部界面状态与分页 / 多选 / 收藏 / 删除逻辑）、
              GalleryApp（权限、删除确认、Snackbar、底部导航、查看器浮层）、
              PhotosScreen、AlbumsScreen、AlbumDetailScreen、ViewerScreen、PermissionScreen
  ui/components/  MediaGrid / MediaTile、自绘 GalleryIcons、Interactions（触感 GalleryHaptics 与按压回弹 Modifier.pressBounce）、
              通用小部件（EmptyState、FilterPill、RoundIconButton、SelectionMark、ShimmerBox、DayHeader、InfoRow、VideoBadge 等）
  ui/theme/   GalleryTheme（调色板、形状、字体、深色 / 浅色）、GalleryMotion（时长、缓动与弹簧令牌）
  MainActivity.kt / GalleryApplication.kt
app/src/main/res/
  mipmap-anydpi-v26/ic_launcher.xml、ic_launcher_round.xml（Adaptive Icon，含 `<monochrome>` 主题图标层）
  mipmap-xxxhdpi/ic_launcher_foreground.png、ic_launcher_background.png（ZenKit v1 前景 / 背景层）、
                      ic_launcher_monochrome.png（API 33+ 主题图标单色层，由前景层 alpha 生成）
  mipmap-mdpi ~ xxxhdpi/ic_launcher.png（完整图标兜底）
app/src/test/java/com/zenkit/gallery/
  domain/     11 个测试类（时间线分组、相册聚合、目录中文名、分页、筛选、多选、网格密度、
              格式化、收藏编解码、缩略图采样、权限与删除能力）
  ui/         GalleryViewModelTest（内存假仓库 + 假偏好，覆盖刷新、分页、筛选、收藏、删除、多选、查看器、报错重试）
```

设计要点：

- `domain/` 不依赖 Android；`GalleryViewModel` 只依赖 `MediaRepository` 与 `GalleryPreferences` 抽象，构造时可注入 `sdkInt` 与协程作用域，在 JVM 上同步驱动测试。
- 分页在 `PagedItems.append` 中按 id 去重；系统删除后 `removeIds` 回退 `nextOffset`，避免因 offset 漂移漏掉条目。
- MediaStore 查询在 API 30+ 使用 Bundle 查询参数（selection / args / sort / limit / offset），旧版本用 `sortOrder ... LIMIT ? OFFSET ?`；`relative_path` 在 API 29+ 使用，旧版回退 `_data`。「收藏」筛选用 `_id IN (...)`，单次最多拼入 800 个收藏 id（超出部分不会显示在「收藏」筛选中）。
- 图片加载不进第三方库：缩略图按字节数做 LRU（堆的 1/8），API 29+ 用 `ContentResolver.loadThumbnail`，旧版视频用 `MediaStore.Video.Thumbnails`、图片用 `BitmapFactory` 采样；原图 API 28+ 用 `ImageDecoder`（软件分配 + 目标采样），API 26/27 用 `BitmapFactory` + `ExifInterface` 旋转。查看器滑动只保留前后各一页，删除或退出时主动淘汰对应缓存。
- 缩放手势用自定义 `awaitEachGesture`：只有双指或已放大时才消费事件，未放大时的单指横滑完整留给 `HorizontalPager`。
- 主题：`ZenKitTheme` 只覆盖部分 Material 3 颜色槽位，因此 `ui/theme/GalleryTheme` 在其外层提供 `GalleryPalette`（背景、卡片、文字、次文字、强调橙、危险色等）+ `GalleryShapes` / `GalleryTypography`，并通过 `CompositionLocal` 下发；所有动效时长、缓动与弹簧集中在 `GalleryMotion`，避免各页面各写一套。
- 交互反馈：`ui/components/Interactions.kt` 提供 `GalleryHaptics`（通过 `View.performHapticFeedback` 使用系统常量，不依赖 Compose 版本的触感枚举）与 `Modifier.pressBounce`（按压缩小、松手回弹）；缩略图加载先显示 `ShimmerBox` 斜向高光占位，就绪后 240ms 淡入并从 1.08 倍回落。

## 构建与测试

环境要求：JDK 17+（本机使用 JDK 22）、Android SDK（compileSdk 36）。本机离线开发，需要本地 `zenkit-common` 源码：

```bash
# 单元测试
./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain

# 构建 debug APK（产物：app/build/outputs/apk/debug/app-debug.apk）
./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain
```

- 联网环境下可去掉 `-PzenkitCommonPath`（`settings.gradle.kts` 在未传入时直接从仓库解析 `com.zenkit:common`），或加 `--offline` 离线构建。
- C 盘紧张时可指定 `GRADLE_USER_HOME=F:/gradle` 复用已有依赖缓存。

## 权限说明

| 权限 | 用途 |
| --- | --- |
| `READ_MEDIA_IMAGES` | Android 13+ 读取本机图片 |
| `READ_MEDIA_VIDEO` | Android 13+ 读取本机视频 |
| `READ_MEDIA_VISUAL_USER_SELECTED` | Android 14+ 部分访问（用户只授权选定照片时仍可浏览） |
| `READ_EXTERNAL_STORAGE`（maxSdkVersion 32） | Android 12 及以下读取本机图片与视频 |

APK 清单已用 `aapt2 dump badging` 校验：**不包含 `INTERNET` 权限**，除上述媒体读取权限外没有其他业务权限。

## 隐私说明

- 纯本地：不联网、无账号、无云同步、无 AI 能力、无第三方 SDK。
- 唯一写入本机的数据是两份 SharedPreferences：收藏 id 列表（`gallery_favorites`）与网格密度（`gallery_settings`）。
- 删除操作全部交给系统确认弹窗（`MediaStore.createDeleteRequest`），应用自身不直接删除文件。

## 已知限制与未完成项

- **模拟器逐屏核验只完成了一部分**：本机共用的 API 36 模拟器被并行会话持续占用（长期持有共享模拟器锁 `.locks/emulator`，本轮排队约 2 小时仍未轮到），第一轮已截图确认的页面与其余未验项（查看器内收藏 / 信息面板 / 缩放 / 翻页 / 视频页、多选、网格密度菜单、转场动效过程、各页面深色、权限拒绝态与系统设置入口、浅色空状态、多日日期分组头、主题图标单色层与启动窗口底色实机渲染）统一列在 `TODO.md`「设备实测」，待空闲模拟器或真机统一验收补测。
- Android 10 及以下系统不支持 `createDeleteRequest`，应用内删除只弹提示，需要到系统相册或文件管理删除。
- 未接入动图（GIF / 动态照片）播放、HEIF / RAW 等专有格式的特殊处理，按系统默认解码能力显示。
- 相册页与总数统计需要一次性读取全部图片 / 视频元数据（不分页），媒体量特别大（数万项）时首次进入相册页会偏慢。
- 部分访问（Android 14+ 仅授权选定照片）按「有访问权限」处理；应用未专门做「管理已选照片」的入口。
- 「收藏」筛选单次查询最多 800 个收藏 id；收藏数量超过 800 时，超出的条目不会出现在该筛选列表里（仍可在「全部」中看到红心标记）。
- 视频播放使用系统 `VideoView`，仅支持播放 / 暂停 / 拖动进度，没有倍速、音量手势、静音切换，也不支持自动循环。
- 查看器翻页只加载前后各一页的原图；滑动过程中原图未就绪时先显示缩略图，再替换为原图。
- `PermissionPolicy.hasFullAccess` 已实现并测试，但界面尚未使用（未区分「全部访问」与「部分访问」文案）。
- 未实现相册重命名 / 新建相册 / 移动 / 复制、回收站、图片编辑、桌面小组件、英文界面、应用商店元数据。
- 真机验证未做：不同国产 ROM 的 MediaStore 目录命名、部分访问行为与旧版本系统可能有差异。

## 相关文档

- 执行计划：`docs/EXECUTION_PLAN.md`
- 变更记录：`CHANGELOG.md`
- 待办与未验清单：`TODO.md`
