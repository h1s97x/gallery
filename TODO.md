# TODO

> 记录尚未完成、被降级或明确不做的事项；已实现的功能见 `README.md`，变更见 `CHANGELOG.md`。

## 设备实测

在共享模拟器（AVD `CnbPocket_API36`，API 36，1080×2400，density 2.625）上分两轮做过核验；模拟器为多会话共用，按 `.locks/emulator` 排队使用。

- **已验证（第一轮截图确认）**：权限引导页（浅色）、时间线（浅色 / 深色，含 4 列网格、筛选胶囊、悬浮胶囊底栏、缩略图闪光占位与分页加载完成态）、「收藏」空状态（深色）、相册页（浅色）、相册详情（浅色）、全屏查看器静态界面（浅色顶部渐变栏 / 日期 / 页码）。
- **已做但未实机逐项核验**：查看器内收藏红心切换与网格红心角标、信息面板、双击与捏合缩放、滑动翻页、视频页播放控件；多选模式（长按、选择圈、多选顶栏、全选 / 取消全选、删除确认与 Snackbar）；网格密度下拉菜单；筛选切换与页签转场、查看器进出场、相册详情转场等动效过程；相册页 / 相册详情 / 查看器 / 信息面板 / 权限页的深色版本、权限拒绝态与「重新授权 / 前往系统设置」入口；浅色空状态；多日日期分组头（模拟器媒体 `date_added` 都是扫描时刻，只出现「今天」一组）；冷启动窗口底色与主题图标单色层的实际渲染。
- **本轮（补齐轮）拿不到模拟器锁**：`.locks/emulator` 自 23:46 起被另一会话持续占用（期间可见对方在模拟器上对其它 ZenKit 应用做 uiautomator / 截图验证），排队等待约 2 小时（23:46 至 01:45）未能获取，未再插手模拟器，也未新建 AVD。
- **本轮无需模拟器的静态验证**：`aapt2 dump badging` / `dump resources` / `dump xmltree` 确认 APK 无 `INTERNET` 权限、应用名「相册」、两套自适应图标 XML 均含 `<monochrome>` 且 `mipmap-xxxhdpi/ic_launcher_monochrome.png` 已打包、`gallery_window_background` 默认 `#E3E4E6` / `night` `#1E1E20` 且被 `Theme.ZenKitGallery` 的 `windowBackground` 引用；JVM 单测 69 个全过，`assembleDebug` 成功。
- **待办**：在空闲模拟器或真机上补完上述未验项，重点是查看器手势与滑动翻页、查看器内收藏与信息面板、视频播放控件、多选与删除确认、深色全页面、权限拒绝流程、动效过程录屏回看。

## 图标

- ZenKit v1 统一图标已接入（key=`gallery`，粉色图标）：`mipmap-xxxhdpi/ic_launcher_foreground.png` / `ic_launcher_background.png` 作为 Adaptive Icon 前景 / 背景层，`mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml`，完整图标生成 mdpi–xxxhdpi 传统 `ic_launcher.png` 兜底。
- ZenKit v2 图标包只新增 5 款应用（camera / messages / phone / documents / video），不含 `gallery`，相册图标沿用 v1 的粉色图标，因此 v2 侧能对齐的是规范要求而不是换色。
- 本轮已补：API 33+ 主题图标单色层 `<monochrome>`，`mipmap-xxxhdpi/ic_launcher_monochrome.png`（432×432，由前景层 alpha 推导的黑色剪影，保留山景 / 圆点镂空），两套自适应图标 XML 同步引用；冷启动窗口底色 `gallery_window_background`（浅色 `#E3E4E6` / 深色 `#1E1E20`）通过 `Theme.ZenKitGallery` 的 `windowBackground` 跟随深浅色，避免启动白闪（与套件内 calculator / clock 的做法一致）。
- 未做 / 未验：单色层是从位图前景推导的，不是矢量；未在支持主题图标的 launcher / 真机上目视核对实际着色与各形状（圆形 / 圆角方形 / 水滴）裁切；启动窗口底色未实机冷启动录制核对。

## 功能缺口与降级项

- **设备与系统**：只在 API 36 模拟器上做过部分核验；真机与不同国产 ROM（MediaStore 目录命名、部分访问行为、旧版本系统）未验证。Android 10 及以下不支持 `createDeleteRequest`，应用内删除只弹提示，需要到系统相册或文件管理删除；旧系统存储权限路径仅实现未实测。
- **浏览**：部分访问（Android 14+ 仅授权选定照片）按「有访问权限」处理，界面尚未区分「全部访问 / 部分访问」文案，也没有「管理已选照片」入口；相册页与总数统计需要一次性读取全部图片 / 视频元数据（不分页），媒体量特别大时首次进入相册页偏慢；多日日期分组只按 MediaStore `date_added` 的本地日期分组，未用 EXIF 拍摄时间。
- **收藏**：「收藏」筛选单次查询最多拼入 800 个收藏 id，超出的条目不会出现在该筛选列表里（仍可在「全部」中看到红心标记）。
- **查看器**：翻页只加载前后各一页的原图；原图未就绪时先显示缩略图再替换；缩放上限 5 倍、双击 2.5 倍为固定值，无旋转 / 裁剪 / 编辑；不支持动图（GIF / 动态照片）与 HEIF / RAW 等专有格式的特殊处理，按系统默认解码能力显示。
- **视频**：使用系统 `VideoView`，仅支持播放 / 暂停 / 拖动进度，没有倍速、音量手势、静音切换，也不支持自动循环；无视频缩略图帧抽取以外的编辑能力。
- **相册管理**：未实现相册重命名 / 新建相册 / 移动 / 复制 / 排序、回收站。
- **界面**：仅简体中文；未做平板 / 折叠屏适配、桌面小组件、长按快捷方式、完整无障碍适配（TalkBack 逐项朗读未测）。
- **工程与发布**：无 release / AAB 构建与签名配置；仓库已配置 `origin`（CNB，Private），按用户要求**尚未 push**，本地 `main` 领先远端若干提交；CI 未配置。
