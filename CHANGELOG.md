# Changelog

All notable changes to ZenKit Gallery will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

### Added

- Android 原生工程骨架：单 `:app` 模块 + 纯 Kotlin `domain/` 包，Kotlin 2.4.21 / AGP 9.4.1 / Gradle 9.8.2，minSdk 26 / targetSdk 36，接入 `zenkit-common` 共享设计系统。
- 纯 Kotlin 领域层与单元测试：`MediaItem`、`TimelineGrouper`（今天 / 昨天 / 日期标题与星期）、`AlbumGrouper`、`BucketLabels`（相机 / 截图 / 微信等中文目录名）、`Paging`（`PagedItems` 去重追加、删除回退 offset、`MediaRepository`）、`MediaFilter`、`SelectionState`、`FavoritesCodec`、`GridColumns`、`MediaFormatter`、`ThumbnailPolicy`、`PermissionPolicy` / `DeleteCapability`。
- 数据层：`MediaStoreSource`（MediaStore 分页查询 API 30+ Bundle 参数 / 旧版 LIMIT OFFSET、相册聚合、收藏筛选）、`MediaImageLoader`（两级内存 LRU、`loadThumbnail` / `ImageDecoder` / 旧版 `BitmapFactory` + EXIF 旋转）、`FavoritesStore`、`SettingsStore`、`AppContainer`。
- 时间线：MediaStore 读取图片与视频，按本地日期分组，3 / 4 / 5 列网格密度可调并持久化，每页 60 项分页与滑动触底自动加载（另有「点击加载更多」兜底）。
- 筛选胶囊：全部 / 图片 / 视频 / 收藏。
- 相册：按 bucket 聚合的双列相册卡片（中文目录名、封面、数量），相册详情独立分页。
- 全屏查看器：左右滑动切换、双指缩放平移、双击放大 / 还原（2.5x，上限 5x）、单击切换控制栏、底部弹层信息页（文件名、类型、尺寸、时长、大小、时间、相册、路径）。
- 视频播放：`VideoView` 基础播放 / 暂停、进度条拖动与时间显示，切页自动暂停释放。
- 收藏：查看器红心切换，本地 SharedPreferences 持久化；「收藏」筛选下取消收藏立刻移出列表并顺延查看器。
- 多选与删除：长按进入多选、计数、全选 / 取消全选；删除走 `MediaStore.createDeleteRequest` 系统确认（Android 11+），旧系统提示到系统相册删除。
- 权限：Android 13+ 图片 / 视频权限、Android 14+ 部分访问、旧版存储权限；引导页、拒绝后前往系统设置、返回前台自动复查。
- 界面主题：基于 `ZenKitTheme` 的 `GalleryTheme`（调色板、圆角、字体），深色 / 浅色跟随系统，全简体中文界面。
- 单元测试 69 个（11 个 domain 测试类 + `GalleryViewModelTest`），全部通过。
- 中文文档：`README.md`、`docs/EXECUTION_PLAN.md`、`CHANGELOG.md`。

### Changed

- 应用图标由占位图标替换为 ZenKit v1 统一图标（key=`gallery`）：`mipmap-xxxhdpi/ic_launcher_foreground.png` / `ic_launcher_background.png` 作为 Adaptive Icon 前景 / 背景层，`mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml`，并用完整图标生成 mdpi–xxxhdpi 传统 `ic_launcher.png` 兜底；`AndroidManifest` 的 `android:icon` / `android:roundIcon` 指向新图标，同时注册 `GalleryApplication`。
