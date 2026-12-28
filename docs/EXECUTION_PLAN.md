# ZenKit 相册执行计划

## P0 — Repository scaffold

- [x] 明确 Android 原生技术路线（单 `:app` 模块 + 纯 Kotlin `domain/`）
- [x] 建立 Gradle 工程骨架（AGP 9.4.1 / Gradle 9.8.2 / Kotlin 2.4.21，minSdk 26 / targetSdk 36）
- [x] 接入共享设计系统 `zenkit-common`（`-PzenkitCommonPath` 组合构建，不修改共享库）
- [x] 接入 ZenKit v1 统一应用图标（`gallery` 前景 / 背景层 + `mipmap-anydpi-v26/ic_launcher.xml` + 传统密度兜底）
- [x] 对齐 ZenKit v2 图标规范：补齐 API 33+ 主题图标单色层 `<monochrome>`，冷启动窗口底色随深浅色切换（`Theme.ZenKitGallery.windowBackground`）
- [x] 编写中文 README、执行计划与 CHANGELOG

## P1 — Domain（纯 Kotlin，JVM 单测覆盖）

- [x] `MediaItem`：图片 / 视频统一模型、`contentUri`、相册显示名
- [x] `TimelineGrouper`：按本地日期分组、今天 / 昨天 / 同年日期 / 跨年日期标题与星期
- [x] `AlbumGrouper`：按 bucket 聚合相册（封面取最新一项、排序规则）
- [x] `BucketLabels`：常见系统目录英文名映射为中文（相机 / 截图 / 微信 等）
- [x] `Paging`：`PagedItems` 去重追加、删除后回退 offset、`MediaRepository` 抽象
- [x] `MediaFilter`：全部 / 图片 / 视频 / 收藏
- [x] `SelectionState`：多选开始 / 切换 / 全选 / 移除 / 清空
- [x] `FavoritesCodec`：收藏 id 集合的文本编解码
- [x] `GridColumns`：3 / 4 / 5 列网格密度
- [x] `MediaFormatter`：大小、时长、尺寸、像素、日期、路径格式化
- [x] `ThumbnailPolicy`：缩略图采样率计算
- [x] `PermissionPolicy` / `DeleteCapability`：按 API 级别决定申请权限、访问判定与系统删除能力

## P2 — Data

- [x] `MediaStoreSource`：MediaStore 分页查询（API 30+ Bundle 查询参数 / 旧版 sortOrder LIMIT OFFSET）、相册聚合全量查询、收藏筛选
- [x] `MediaImageLoader`：自研两级内存 LRU（缩略图 / 原图）、`loadThumbnail`、`ImageDecoder` 采样解码、旧版 `BitmapFactory` + EXIF 旋转
- [x] `FavoritesStore` / `SettingsStore`：SharedPreferences 持久化
- [x] `AppContainer` / `GalleryApplication`：轻量手动依赖注入

## P3 — UI（Jetpack Compose + Material 3，全中文）

- [x] 权限引导页：Android 13+ 图片 / 视频权限、Android 14+ 部分访问、旧版存储权限；拒绝后引导系统设置；返回前台自动复查
- [x] 时间线：日期分组头部、可调网格密度（3 / 4 / 5 列，持久化）、滑动接近底部自动加载下一页、底部「点击加载更多」兜底
- [x] 筛选胶囊：全部 / 图片 / 视频 / 收藏
- [x] 相册页：按 bucket 聚合的双列卡片（封面、名称、数量）
- [x] 相册详情：独立分页列表、多选与删除
- [x] 多选：长按进入、顶部栏计数、全选 / 取消全选、删除
- [x] 收藏：查看器内红心切换、网格角标、「收藏」筛选下取消收藏立刻移出列表
- [x] 全屏查看器：左右滑动（HorizontalPager）、双指缩放、双击放大 / 还原（2.5x，上限 5x）、单击切换控制栏
- [x] 信息页（底部弹层）：文件名、类型、尺寸、时长、大小、添加 / 修改时间、所在相册、路径、收藏状态
- [x] 视频播放：`VideoView` 基础播放 / 暂停、进度条拖动、时间显示、切页暂停与释放
- [x] 删除：`MediaStore.createDeleteRequest` 系统确认（Android 11+）；Android 10 及以下给出提示
- [x] 深色 / 浅色主题跟随系统，配色基于 `ZenKitTheme` 扩展

## P4 — Verification

- [x] domain 与 ViewModel 单元测试共 69 个全部通过
- [x] `assembleDebug` 构建成功（`app/build/outputs/apk/debug/app-debug.apk`）
- [x] APK 校验：无 `INTERNET` 权限、仅声明的媒体读取权限、应用名「相册」、图标资源就位（`aapt2 dump xmltree` 确认两套自适应图标含 `<monochrome>` 且单色层 PNG 已打包；`dump resources` 确认 `gallery_window_background` 默认 `#E3E4E6` / `night` `#1E1E20` 且被 `Theme.ZenKitGallery` 的 `windowBackground` 引用）
- [x] 在 API 36 模拟器上 `adb install` 成功
- [ ] 模拟器逐屏视觉与交互核验（第一轮截图：权限页浅色、时间线深浅色、收藏空状态深色、相册页浅色、相册详情浅色、查看器静态浅色；补齐轮共享模拟器锁 `.locks/emulator` 被另一会话自 23:46 起持续占用、排队约 2 小时（23:46–01:45）未获取，未再插手模拟器，也未新建 AVD。未验项：查看器收藏 / 信息面板 / 缩放 / 翻页 / 视频页、多选、网格密度菜单、各页面深色与权限拒绝态、浅色空状态、各转场动效过程、多日分组头、单色层与启动窗口底色实机渲染，清单见 `TODO.md`「设备实测」）
- [ ] 真机核验（不同国产 ROM 的媒体库差异、旧版本系统）

## P5 — Release（未在本版范围）

- [ ] 英文 / 多语言
- [ ] 相册重命名、新建相册、移动 / 复制
- [ ] 视频播放器升级（Media3 或自研解码、音量 / 倍速 / 手势控制）
- [ ] 回收站、图片编辑（裁剪 / 旋转 / 滤镜）
- [ ] 桌面小组件、F-Droid / 应用商店元数据
