# 语音识别依赖

本目录需要放置 sherpa-onnx 的 Android AAR（约 52 MB），它体积较大，未纳入 git 仓库。

## 想自己编译 App？

1. 下载 `sherpa-onnx-2.0.3.aar`：
   https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.3/sherpa-onnx-2.0.3.aar
2. 把它放到本目录（`android/app/libs/`），文件名保持 `sherpa-onnx-2.0.3.aar`
3. 正常用 Android Studio 构建即可

如果只是想**使用** App，直接去 Releases 下载 APK，无需编译、无需管这个文件。
