# 开源 + 打赏发布操作手册

全程免费，不需要开发者账号、不需要 $25、不需要 12 人测试。预计 30–40 分钟。

> 下面所有 `你的用户名` 都要换成你自己的 GitHub 用户名（英文小写，如 `freman1`）。

---

## 第 0 步：准备两个账号

1. **GitHub**（代码和 APK 托管）：打开 github.com/signup，用 `freman1@gmail.com` 注册，用户名定为 `tiger-translate` 的主人，例如 `freman1`。
2. **爱发电**（收打赏）：打开 afdian.com 注册 → 点「成为创作者」→ 设置四档金额和回报 → 复制你的主页链接，形如 `https://afdian.com/a/你的用户名`。
   - 微信 / 支付宝收款，平台抽成 6%，到手 94%，次月 1 号可提现到支付宝。
   - 不需要营业执照，个人即可。

---

## 第 1 步：建 GitHub 仓库

1. GitHub 右上角 `+` → `New repository`
2. Repository name 填 `tiger-translate`
3. 选 **Public**（公开，别人才看得到）
4. **不要**勾选 "Add a README file"（本地已有，避免冲突）
5. `.gitignore` 和 license 也都不要勾
6. 点 `Create repository`

---

## 第 2 步：推源码到你的仓库

在本机打开终端，逐行执行（路径按你的实际位置）：

```bash
cd "C:/Users/frema/WorkBuddy/2026-12-08-10-31-03/hy-translate-android"

git config user.name "你的名字"
git config user.email "26759921@163.com"

git remote set-url origin https://github.com/你的用户名/tiger-translate.git
git branch -M main
git add -A
git commit -m "Tiger Translate v1.7"
git push -u origin main
```

说明：

- 本地改动一直没提交过，所以必须先 `commit` 再 `push`，否则推上去的是上游旧代码。
- 原来的 `origin` 指向上游 `dodola/hy-mt2-android`，必须先 `set-url` 改成你自己的，否则会推到别人仓库（也推不进去）。
- `git add -A` 不会打包 461MB 模型和 239MB 语音模型，`.gitignore` 已经排除了；52MB 的 AAR 会提交（在 GitHub 100MB 限制内），保证别人能重新构建。

---

## 第 3 步：上传 APK 到 Release

**763MB 的 APK 不能用网页拖拽**（网页单文件上限 25MB），必须用命令行。

1. 安装 GitHub CLI：https://cli.github.com （Windows 用 `.msi` 安装包）
2. 登录并上传：

```bash
gh auth login
# 按提示选 GitHub.com → HTTPS → 浏览器登录

gh release create v1.7 "C:/Users/frema/WorkBuddy/2026-12-08-10-31-03/Tiger Translate-1.25bit-v1.7.apk" \
  --title "Tiger Translate v1.7" \
  --notes "虎的翻译助理 v1.7：完全离线翻译，内置 1.25bit 模型与离线语音识别。"
```

Release 单个附件上限 2GB、总量和下载流量不限，763MB 完全没问题，也不占仓库体积。

国内下载慢的话，可以再传一份到夸克/百度网盘，作为补充链接加到 README 里。

---

## 第 4 步：把链接填进 README

编辑 `README.md`，替换两处 `你的用户名`：

1. 下载链接：`https://github.com/你的用户名/tiger-translate/releases/latest`
2. 打赏链接：`https://afdian.com/a/你的用户名`

打赏四档目前按国内习惯设为 ¥6 / ¥20 / ¥50 / ¥100（对应你原来定的咖啡/午饭/大感谢/赞助人），可自行改金额。

改完后推上去：

```bash
cd "C:/Users/frema/WorkBuddy/2026-12-08-10-31-03/hy-translate-android"
git add README.md
git commit -m "Update download and sponsor links"
git push
```

---

## 第 5 步：发布推广

- GitHub 仓库 Settings → General → 勾选 "Sponsor this project" 并不适用（Sponsors 大陆个人开不了），直接靠 README 里的爱发电链接即可。
- 把仓库链接发到酷安、小众软件、V2EX、相关贴吧/群，README 里已有完整介绍和打赏入口。
- 用户点 Star、下载 APK、打赏都从这个页面进来。

---

## 注意事项

- **模型许可**：README 已注明代码 MIT、模型权重遵循腾讯 Hy-MT 许可。重新分发含模型权重的 APK 前，请自行确认许可是否允许再分发。
- **不要再改包名**：`com.tigertranslate.app` 已固定，改了会让老用户更新时变成两个应用。
- **后续更新**：改完代码重新打 APK → `gh release create v1.8 ...` 发新版本即可，不用再做封测。
