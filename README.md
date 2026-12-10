# 虎的AI翻译助理 · Tiger Translate

<p align="center">
  <img src="android/app/src/main/res/drawable-nodpi/tiger_badge.png" width="128" alt="Tiger Translate">
</p>

完全离线的安卓翻译 App。基于腾讯混元 `HY-MT1.5-1.8B` 的 1.25-bit 量化模型，**所有翻译在本机完成，文字不上传、不联网也能用**。

这款软件主要为了解决出国时没网络或信号差、和外国人交流不便的痛点而做。

作者是 73 年的老男孩，以前从没编过 App，这是第一次借助 AI 写出来的作品。

软件免费、无广告、无内购。如果你觉得好用，欢迎到文末打赏支持后续开发。

---

## 功能

- **37 种语言互译**，使用官方 HY-MT1.5 提示词模板
- **离线语音识别**：内置 SenseVoice（中 / 英 / 日 / 韩 / 粤语自动检测）；俄 / 德 / 西 / 法 / 丹麦等 1600+ 小语种可在设置里按需下载 Omnilingual 模型，下载后同样完全离线
- **语音模型手动切换**：自动分流 / 仅 SenseVoice / 仅 Omnilingual / 双模型对比
- **译文朗读、一键复制、清除文字**
- **界面语言**：简体中文 / English / 日本語 / 한국어
- **设置页**：模型信息、语音模型下载与切换、诊断日志、关于

## 下载安装

👉 **[前往 Releases 下载最新版 APK](https://github.com/freman123/tiger-translate/releases/latest)**（当前 v1.7）

- 文件：`Tiger.Translate-1.25bit-v1.7.apk`，约 763 MB（[直接下载](https://github.com/freman123/tiger-translate/releases/download/v1.7/Tiger.Translate-1.25bit-v1.7.apk)）
- 国内备用：[夸克网盘下载](https://pan.quark.cn/s/3c7776693291)（速度快，推荐国内用户）
- 要求：Android 10（API 29）及以上，**arm64-v8a** 机型（绝大多数现代手机）
- 空间：首次启动会把内置模型解压到应用私有目录，请预留约 700 MB 可用空间
- 安装：下载后直接安装，系统提示时允许"安装未知来源应用"即可（debug 签名，无需额外操作）

## 打赏支持

软件永久免费。如果它帮你省过一次查词、完成过一次跨国对话，可以考虑请我喝杯咖啡 —— 你的支持会用于后续的语言扩展和 bug 修复。

👉 **[爱发电打赏页](https://afdian.com/a/freman-tiger)**

爱发电是按月赞助的会员制，选 **1 个月**即相当于一次性打赏对应金额（也可一次选 3/6/12 个月长期支持）：

| 档位 | 金额 | 说明 |
| --- | --- | --- |
| vip1 | ¥5/月 | 请我喝一瓶快乐水，你的支持会用于后续维护 |
| vip2 | ¥10/月 | 请我喝一杯咖啡，感谢支持，我会持续更新和模型更新。 |
| vip3 | ¥50/月 | 请我吃一顿大餐，您作为大佬级支持者，将进入 README 致谢名单。 |
| 自选金额 | 自定义/月 | 本方案可反复发电 |

爱发电支持微信 / 支付宝，平台抽成 6%（到手 94%）。以上档位与金额可按需调整。

> **注意**：由于爱发电只支持按月订阅制付费，各位大佬注意如不想多次打赏的话留意取消，谢谢。

## 关于

- **制作时间**：2026 年 12 月
- **联系邮箱**：26759921@163.com
- 有问题、建议或想反馈某语言识别不准，欢迎发邮件，附上设置页里的诊断日志截图。

## 技术实现

基于 llama.cpp 的 JNI 推理引擎 + Jetpack Compose 界面，内置 1.25-bit（STQ1_0）内核移植、预填充优化和线程池修复。语音识别使用 sherpa-onnx。

完整的测试平台数据、基准见 [README-upstream.md](README-upstream.md)。

### 从源码构建

如果只想**使用** App，直接下载 Releases 里的 APK 即可，无需下面步骤。想自己编译的话：

1. 用 Android Studio 打开 `android/` 目录（需要 Android SDK + NDK）
2. 下载语音识别依赖 sherpa-onnx AAR（约 52 MB，未入库）：
   `https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.3/sherpa-onnx-2.0.3.aar`
   放到 `android/app/libs/`，文件名保持 `sherpa-onnx-2.0.3.aar`（详见 [libs/README.md](android/app/libs/README.md)）
3. 翻译模型（GGUF）和语音模型（ONNX）也在 `.gitignore` 中，需自行放入对应 assets 目录或按上游文档准备
4. 点 Build → Generate Signed Bundle / APK 即可

> 源码仓库刻意不含模型与大依赖，体积很小；这些大文件仅打包在 Releases 的 APK 里。

## 许可

- **代码**：MIT 协议（fork 自 [dodola/hy-mt2-android](https://github.com/dodola/hy-mt2-android)）
- **模型权重**：遵循腾讯 Hy-MT 系列模型许可协议
- **语音识别**：sherpa-onnx（Apache-2.0）、SenseVoice、Omnilingual ASR 各自遵循其原许可

> 重新分发包含模型权重的 APK 前，请自行确认模型许可条款是否允许再分发。
