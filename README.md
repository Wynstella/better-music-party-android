# Better Music Party — Android 客户端

为自建在线听歌房 [`Wynstella/better-music-party`](https://github.com/Wynstella/better-music-party)（Beta 3.0）打造的原生 Android 客户端，基于 **Kotlin + Jetpack Compose + Media3 (ExoPlayer)** 构建。

## 核心特性
- **零服务端改动**：完全复用现有 ASP.NET Core 后端的 `/api/*`、`/music`（SignalR）与 `/musicproxy` 接口，无需修改服务端代码。
- **完整保留原项目视觉灵魂**：
  - **OKLCH 封面动态取色**：`CoverColorExtractor.kt` 1:1 移植自原项目 `covercolor.ts`（OKLCH 色彩空间 + 64-bin 亮度直方图 + 6 角色色板加权 + 4 通道浅/深色阶 + `glow` / `readableInk`）。
  - **双层字体体系**：`Type.kt` 还原 `Bodoni Moda` / `Shippori Mincho` / `Noto Serif SC`（标题与歌词）+ `Outfit` / `Noto Sans SC`（UI 与等宽数字时间轴）。
- **真后台同步听歌**：
  - `MusicPartyPlaybackService`（Media3 `MediaSessionService`）接管锁屏通知栏、蓝牙耳机/车载控制与音频焦点。
  - `PlaybackClock.kt` 1:1 移植原项目 `playbackclock.ts` 心跳防抖与进度校准逻辑。
  - 默认启用 SignalR **LongPolling**，直接兼容 SakuraFrp 等 HTTP 穿透隧道。
- **Beta 3.0 全功能覆盖**：搜歌点歌、网易云日推/歌单/扫码登录/同步红心、双语+罗马音滚动歌词、待播队列与播放历史、房间动态与聊天、听歌报告与音乐画像（Cookie 自动同步至内置 WebView）。

## 快速构建
1. 使用 **Android Studio Ladybug / Meerkat** 或更新版本直接打开本项目目录。
2. （推荐）同步原项目离线字体到 `app/src/main/assets/fonts/`，确保在无 GMS 的国产安卓机上也 100% 渲染原版字体：
   ```bash
   pip install fonttools brotli
   python3 scripts/sync_fonts.py
   ```
3. 等待 Gradle Sync 完成，点击 **Run** 即可安装调试，或执行 `./gradlew assembleRelease` 构建安装包。
4. 启动后输入你的自建房间地址（如 `https://your-room.example.com` 或局域网 `http://192.168.x.x:5080`）即可直接进入房间。
