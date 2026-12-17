# 拾题

**把自己的 Excel 或 CSV 题库装进手机，离线刷题。** 拾题是一款原生 Android 应用，支持单选、多选和判断题。无需注册，应用不申请联网权限。

[**下载 Android 安装包 · v1.1.4**](https://github.com/Nirlvy/shiti/releases/download/v1.1.4/Shiti-1.1.4.apk) · [版本说明](https://github.com/Nirlvy/shiti/releases/tag/v1.1.4) · [Excel 导入模板](https://github.com/Nirlvy/shiti/raw/refs/heads/main/app/src/main/assets/template.xlsx) · [CSV 示例](app/src/main/assets/demo.csv)

<p align="center">
  <a href="docs/screenshots/home.png"><img src="docs/screenshots/home.png" width="31%" alt="首页显示已刷题数、正确率和继续练习入口"></a>
  <a href="docs/screenshots/feedback.png"><img src="docs/screenshots/feedback.png" width="31%" alt="答题后原位标出正确答案、错次和解析"></a>
  <a href="docs/screenshots/dark.png"><img src="docs/screenshots/dark.png" width="31%" alt="深色模式下的多选练习"></a>
</p>

## 第一次使用

1. 在 **Android 8.0 及以上**设备上安装 APK。打开后，点「先试练 12 道示例题」即可体验。已有题库时，点「选择表格」导入。
2. 在「导入预览」核对工作表、题型和答案。列名没有认对时，点「调整列」手动指定，再点「确认导入」。已有题库可以追加题目。
3. 在首页选「随机刷题」，进入[练习设置](docs/screenshots/settings.png)调整每组题数、分类、题型和「混入旧错题」的比例。要切换练习模式，返回首页选择即可。例如一组 10 题、比例 30%，新题和错题都充足时，会抽 7 道新题和 3 道旧错题，同一组内不重复。
4. 单选和判断题点选后立即判题，多选题选好后点「提交答案」。[答对](docs/screenshots/correct.png)后默认停留 1 秒再进入下一题。[答错](docs/screenshots/feedback.png)时会停在原题，显示解析并记录错次。

## 答对后自动下一题

在[练习设置](docs/screenshots/settings.png)或「我的」里找到 **答对后自动下一题**。两个入口共用同一份设置，修改后自动保存。

- **想快一点**，选「立即」就会在记下本次作答后直接切题。想看一眼结果，可以选 0.5 秒、1 秒或 2 秒。
- **想自己定时间**，点「自定义」输入 0 到 60 秒，最多两位小数，例如 1.25 秒。填 0 等同于「立即」。要改已设的自定义时间，点对应的秒数。
- **想停下来看解析**，倒计时期间点「查看解析」或触碰题目区域，就会取消本次跳转。读完再点「下一题」。关闭开关后，所有题目都由你手动切换，再开启时保留原来的时间。

多选题只在提交且全部选对后跳转。最后一题保留「查看本组结果」按钮。切到后台、退出练习、回看已答题时，倒计时会停止。模拟考试、背题模式和纯看题都按原来的方式翻题。

## 选择练习方式

| 想做什么 | 从哪里开始 |
| --- | --- |
| 优先练新题，穿插复习 | **智能练习**或**随机刷题**。错题抽取会考虑累计错次、上次作答时间和连续答对次数 |
| 接着上次的进度刷 | **顺序练习**按题库顺序出题。首页可继续未完成的一组，保留打乱后的选项顺序和未提交的选择 |
| 只复习薄弱题目 | **错题重练**只抽待巩固的题。连续答对 3 次移入「已掌握」，再答错会重新进入「待巩固」，累计错次保留 |
| 按范围集中练习 | **专项练习**可按分类或题型筛选。想单独复习的题可以点星标收藏 |
| 读题或背答案 | [**纯看题**](docs/screenshots/reader.png)可连续翻阅、仅看题干、跳转题号，点一下展开答案。**背题模式**直接显示答案和解析 |
| 计时自测 | **模拟考试**支持答题卡和回看修改，交卷后统一判分。离开页面仍继续计时 |

每个题库分别统计进度。**已刷题目**按题目去重，**累计作答**按提交次数统计。同一题答了三次，已刷题目增加 1，累计作答增加 3。纯看题和背题都不计入作答，纯看题另存阅读位置，不会替换当前练习。

## 准备题库

可以直接使用已有表格，也可以下载 [Excel 模板](app/src/main/assets/template.xlsx)，保留第 7 行表头，从第 8 行开始替换示例。自己建表时，每行一道题，最简单的写法如下。

| 题型 | 题干 | 选项A | 选项B | 选项C | 选项D | 答案 |
| --- | --- | --- | --- | --- | --- | --- |
| 单选 | 太阳系中哪颗行星离太阳最近？ | 金星 | 水星 | 地球 | 火星 | B |
| 多选 | 下列哪些数是偶数？ | 2 | 3 | 6 | 9 | AC |
| 判断 | 正方形的四条边等长。 | | | | | 正确 |

- 支持 `.xls`、`.xlsx` 和 `.csv`，单个文件上限 16 MiB。多工作表文件每次选一张。CSV 支持 UTF-8、UTF-16 和 GB18030。
- 可选填「分类」「解析」「题库名」。选项可以按 A 到 H 分列，也可以放在「试题选项」一列，单元格内每行一个，最多 12 个。CSV 中包含换行或逗号的字段请用双引号包住。
- 答案可写字母或完整选项文字。多选可写 `AC`、`A,C`，也可将正确选项的文字逐行填写。判断题可写「正确」「错误」「对」「错」「√」「×」。
- 导入时自动接合题干内的硬换行，合并同一道题中的重复选项，并重新映射答案。题干、选项和答案完全相同的题目只保留一份。答案无法匹配时，去「题库 → 待核对」按原表行号修正。

## 数据与备份

题库、收藏和作答记录保存在设备本地。导入不会改动原表。仓库和安装包只包含通用示例题和导入模板。

- **换机或卸载前**，在「我的 → 备份当前题库」导出 `.shiti` 文件。恢复时会新建一份题库，包含题目、收藏和已提交记录。未完成的练习断点与个性设置不随备份迁移。
- **查看作答历史**，在「我的 → 导出作答明细」导出 CSV。明细按原始选项顺序显示答案，便于和原表对照。
- 备份文件未经加密。若要反馈导入问题，请用虚构题目复现，避免在公开 Issue 中上传真实题库或备份。

## 从源码构建

项目使用 Java、Android View、Canvas 和 SQLite。Android 13 及以上设备支持硬件加速时，部分玻璃卡片会用 AGSL 对背景做实时折射。可在「我的」切换深浅色、界面动效和答题触感。

### Gradle

使用 JDK 17、Gradle 8.9 和 Android SDK Platform 35。仓库使用 Android Gradle Plugin 8.7.3，未附带 Gradle Wrapper。可在 Android Studio 打开仓库根目录，或用本机安装的 Gradle 运行以下命令。

```bash
git clone https://github.com/Nirlvy/shiti.git
cd shiti
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```

调试包输出到 `app/build/outputs/apk/debug/app-debug.apk`。应用 ID 为 `cn.shiti.glass`。使用不同签名的调试包和发布包无法互相覆盖安装，切换前请先备份题库。

### 独立构建脚本

已有 JDK 17 或 21、Android SDK Platform 35、Build Tools 35.0.0、Bash 和 zip 时，可在仓库根目录直接构建签名包。

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
read -rs -p '本地签名密码（至少 6 位） ' SHITI_PASS
export SHITI_PASS
bash build-apk.sh
unset SHITI_PASS
```

脚本首次运行时会创建本地签名密钥，默认存放在 `~/.android/shiti-local.p12`。可以用 `SHITI_KEY` 指定其他路径。生成的 APK 在 `out/`，签名密钥和密码请单独保管。

### 测试与源码导航

```bash
# 只需 JDK 和 Bash，验证表格解析、答案映射、错题状态及抽题比例
bash test.sh

# 检查本机表格的题型计数和待核对行号
bash test.sh "/path/to/questions.xlsx"
```

| 模块 | 代码 |
| --- | --- |
| 读表与答案匹配 | [Tables](app/src/main/java/cn/shiti/glass/Tables.java) · [Biff](app/src/main/java/cn/shiti/glass/Biff.java) · [Import](app/src/main/java/cn/shiti/glass/Import.java) |
| 抽题、练习断点与本地存储 | [Question](app/src/main/java/cn/shiti/glass/Question.java) · [Round](app/src/main/java/cn/shiti/glass/Round.java) · [Store](app/src/main/java/cn/shiti/glass/Store.java) |
| 练习与阅读 | [MainActivity](app/src/main/java/cn/shiti/glass/MainActivity.java) · [ReaderFeed](app/src/main/java/cn/shiti/glass/ReaderFeed.java) · [ChoiceCard](app/src/main/java/cn/shiti/glass/ChoiceCard.java) · [AdvanceSettings](app/src/main/java/cn/shiti/glass/AdvanceSettings.java) |
| 界面与光效 | [Dashboard](app/src/main/java/cn/shiti/glass/Dashboard.java) · [Glass](app/src/main/java/cn/shiti/glass/Glass.java) · [Optics](app/src/main/java/cn/shiti/glass/Optics.java) |
| 自动化测试 | [导入和抽题规则](tests/Rules.java) · [Android 界面和数据库](app/src/test/java/cn/shiti/glass/PracticeTest.java) |
