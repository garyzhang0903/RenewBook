# 参与开发

欢迎 issue 和 PR。这个项目是Harness跑出来的，代码风格比较直白，没有多层抽象，改起来不需要太多背景知识。

## 环境

- JDK 17
- Android SDK Platform 36（compileSdk 36）
- 用仓库自带的 Gradle Wrapper（8.13），别用本机全局的 Gradle

```bash
./gradlew assembleDebug
./gradlew lint
```

## 提交前

跑通 `assembleDebug` 和 `lint` 再提 PR。`lint` 会报可访问性、未使用资源、新 API 兼容性这类问题，能顺手改的就改掉；确实不打算改的，在 `app/build.gradle.kts` 的 `lint {}` 里按规则名加豁免，但别整块关掉。

## 代码约定

这些是踩过坑之后定下来的，改代码时尽量遵守：

1. **Material 图标必须 import 扩展属性**。`Icons.Filled.ArrowBack` 是扩展属性，写成全限定名编译不过，要 `import androidx.compose.material.icons.Icons` + `import androidx.compose.material.icons.filled.ArrowBack`，再用 `Icons.Filled.ArrowBack`。工程只依赖 `material-icons-core`，没有的图标得自己写 vector。
2. **`fontFeatureSettings` 属于 `TextStyle`**，不是 `Text()` 的参数。有 style 的写 `style = X.copy(fontFeatureSettings = "tnum")`，没有的写 `style = LocalTextStyle.current.copy(...)`。
3. **每一屏都要自己铺不透明底色**（`screenBackdrop()`），否则导航过场会透出两层内容。
4. **没显式指定颜色的小字依赖 `LocalContentColor`**，必须由根部的 `Surface` 提供，不然深色模式下会变黑字。
5. **带输入框的页面最外层要 `imePadding()`**（配合 `android:windowSoftInputMode="adjustResize"`），底部按钮条不要再加 `navigationBarsPadding()`，否则键盘弹起会盖住输入框。
6. **`var x by remember { mutableStateOf(...) }` 需要 `getValue` / `setValue` 两个 import**，删文件里的其他 import 时最容易被顺手删掉。

## 改玻璃相关的代码

液态玻璃（`ui/components/Glass.kt`、`GlassSegmentedSlider.kt`、`Dock.kt`）有一套硬性规则，写错了不是"不好看"而是直接闪退。动之前请先读 README 的「液态玻璃是怎么做的」那一节，重点三条：

- 玻璃节点不能画在自己的 `layerBackdrop` 里
- 背板必须 `drawRect(背景色)` + `drawContent()`，不能是空 lambda
- `drawBackdrop` 在背板没准备好时静默 return，需要门控

## 提交

- 一个 PR 尽量只做一件事
- 说明"改了什么"和"为什么"，不要只写"fix bug"
- 用户可见的改动请同步在 [CHANGELOG.md](CHANGELOG.md) 顶部加一条，版本号跟 `app/build.gradle.kts` 对齐
- 不要在仓库里提交签名文件、`local.properties`、`build/` 产物（`.gitignore` 已经覆盖）

## 关于界面文案

界面文案是中文，语气偏口语。加新文案时不用刻意正式，但请保持简洁——这个应用的目标是"打开就知道下个月要花多少钱"。
