# 弹性工位 Elastic Workstation

一个纯本地、无账号、无后台的 Android 记录 App：记录你每天的不同模式（做实验、专注学习、轻量学习、玩手机、学习状态很差……），记录身心状态，自动生成每日报告与建议，可选接入你自己的 AI 接口做深度分析。页面走极简高级风：纸感浅色 / 墨色深色两套主题、大量留白、细线分隔、无花哨动画。

## 功能

- **模式计时**：一键开始 / 切换模式，自动结束上一段并写入时间线；任意模式都可开启番茄钟（默认 25 分钟，到点自动结束并提醒）。
- **灵活记录**：补录时间段、编辑已结束时间段、删除记录；模式可自定义（名称、emoji、类型、颜色）。
- **身心状态**：精力、心情、专注、压力四维评分 + 睡眠时长与质量 + 症状标签（头痛 / 眼睛酸 / 腰颈不适 / 困倦 / 肠胃不适 / 心慌）+ 情绪标签 + 备注，支持编辑、删除。
- **每日报告**：目标达成、各模式时长分布、与过去 7 天均值对比、身心状态汇总、本地规则建议；近 7 天堆叠柱状图。
- **AI 深度分析（可选）**：在设置中填入兼容 OpenAI 格式的接口（Base URL / 模型 / API Key，例如 DeepSeek），生成当日深度复盘。未开启时完全使用本地规则建议，离线可用。
- **数据**：全部保存在本机；支持导出 / 导入 JSON 备份；清空数据需二次确认。
- **外观**：跟随系统 / 浅色 / 深色三档。

## 页面结构

底部四个页签：**今日**（当前计时、模式网格、今日概览、建议、最近状态、时间线）、**记录**（按日期查看时间段与身心状态，可补录 / 编辑 / 删除）、**报告**（每日指标、分布、身心汇总、建议、AI 分析、近 7 天图）、**设置**（外观、目标、AI、模式管理、数据、关于）。

## 用 GitHub 打包 APK

1. 在 GitHub 新建一个空仓库（建议私有，因为仓库里会带个人签名 keystore）。
2. 把本目录 `elastic-workstation/` 下的**全部文件**（包括隐藏的 `.github` 文件夹）推到仓库的 `main` 分支：

   ```bash
   cd elastic-workstation
   git init
   git add -A
   git commit -m "init: 弹性工位"
   git branch -M main
   git remote add origin https://github.com/<你的用户名>/<仓库名>.git
   git push -u origin main
   ```

3. 打开仓库的 **Actions** 页 → 选择 **Build APK** → **Run workflow**（或直接 push `main` 自动触发；打 tag `v1.0.0` 会自动创建 Release）。
4. 构建完成后在该次运行页底部的 **Artifacts** 里下载：
   - `elastic-workstation-release`：对齐、已签名的发布版 `app-release.apk`（推荐日常安装）
   - `elastic-workstation-debug`：调试版 `app-debug.apk`
5. 把 APK 传到手机安装即可（Android 8.0 及以上）。若打 tag（如 `git tag v1.0.0 && git push --tags`），两个 APK 还会自动附到 Release 页面。

## 本地构建（可选）

需要 JDK 17、Android SDK（platform 34 + build-tools 34）和 Gradle 8.9（已带 wrapper，可直接 `./gradlew`）：

```bat
set JAVA_HOME=C:\path\to\jdk17
./gradlew assembleDebug
gradlew assembleRelease
```

产物在 `app/build/outputs/apk/`。若国内访问 Maven 慢，可以先 `set ELASTIC_LOCAL_MIRROR=1` 再构建（会优先走阿里云镜像）。本目录的 `dist/` 已经附带一份本地编译验证过的 `elastic-workstation-release.apk` 和 `elastic-workstation-debug.apk`（未提交到 git，仅随交付压缩包提供），可以直接安装使用。

## 关于签名

仓库自带 `keystore/elastic-release.jks`（别名 `elastic`，密码见 `app/build.gradle.kts`），方便 Actions 直接产出可安装的签名 APK。**这是个人自用的便捷方案**：以后升级安装要靠同一个 keystore 才能覆盖安装。如果你打算公开发布或长期使用，强烈建议换成你自己的 keystore 并改用 GitHub Secrets 保存密码，不要把他人的签名密钥写进公开仓库。

## 隐私说明

- 无网络权限声明之外的任何权限；AI 分析只会在你手动点击「AI 深度分析」时，把**当天的汇总文本**（模式时长、状态评分、备注）发送到你在设置里填写的 Base URL。
- 记录仅用于自我观察，不构成医疗或心理诊断建议。
