# （赤石科技）续费簿 · RenewBook

一个**纯本地**的 Android 订阅 / 会员续费记录应用。记下每个网站会员的金额和周期，到期前提醒你，过期了帮你留档对账。没有账号、没有后端、没有任何网络请求，数据只存在你自己的手机上。完全由DeepSeek-V4.1-Flash开发。

界面风格上Material3和iOS液态玻璃大杂烩，主打一个强兼苹果。

<p>
  <img alt="Platform" src="https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2.21-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Compose" src="https://img.shields.io/badge/Compose-1.9.4-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="License" src="https://img.shields.io/badge/License-MIT-blue">
</p>

<p>
  <a href="https://github.com/garyzhang0903/RenewBook/releases"><img alt="Release" src="https://img.shields.io/github/v/release/garyzhang0903/RenewBook?color=3DDC84"></a>
  <img alt="Downloads" src="https://img.shields.io/github/downloads/garyzhang0903/RenewBook/total">
  <img alt="Last commit" src="https://img.shields.io/github/last-commit/garyzhang0903/RenewBook">
</p>

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/about_deepseek.webp" width="420" alt="关于页插画">
  <br>
</p>

---

## 下载

编译好的 APK 在 [Releases](https://github.com/garyzhang0903/RenewBook/releases) 页面，仓库源码里不放二进制。目前用 debug 密钥签名，可以直接覆盖安装，首次安装要允许「未知来源的开发者」。

---

## 界面预览

| 浅色模式 | 深色模式 |
| :---: | :---: |
| <img src="docs/screenshots/home-light.webp" width="300" alt="浅色模式首页"> | <img src="docs/screenshots/home-dark.webp" width="300" alt="深色模式首页"> |

## 功能

**订阅管理**

- 名称、金额（单条上限 100 万元）、周期（每月 / 每季 / 每半年 / 每年 / 自定义天数）、下次续费日、提前提醒天数（可关闭）、自动续费标记、到期后重复提醒、备注
- 金额按「分」用字符串解析，不走浮点，避免 0.1 + 0.2 那种误差
- 详情页有倒计时环，一键「标记已续费」（二次确认），误点可以撤销
- 删除有 15 秒撤销窗口，续费历史和订阅一起原样放回

**首页与过期页**

- 首页：本月预计支出、本月已续金额、最近一次扣款倒计时、即将到期列表（按扣款日排序）
- 过期页：待处理（显示逾期天数）/ 已处理（补续记录，方便对账），与首页平级，靠底栏切换

**「只记录」模式**

已经过期的老会员不想被提醒、又不想丢掉记录时，用「只记录」：不提醒、不计入待续订和本月预计支出，单独列在首页和过期页的「只记录」栏里。哪天想继续用了，详情页点「重新续费」就转成正常订阅。

**提醒**

只用系统通知，不申请精确闹钟权限。每天 9 点左右由 WorkManager 检查一次，把「进入提醒窗口」和「已经过期」的订阅推成通知；点通知直接打开对应订阅。

**存储与备份**

- 自动清理：过期订阅超过 N 天、已处理记录超过 M 天各自清理（0 = 不清理）
- 手动清理三项，都带二次确认
- 导出 / 导入整个 JSON 备份（走系统文件选择器，不需要存储权限），导入前先预览，确认后整份覆盖

**外观**

- 浅色 / 深色 / 跟随系统，三段滑块切换，选择持久化
- 深色模式下所有玻璃、卡片、文字都有单独调过的参数，不是简单反色

## 液态玻璃是怎么做的

视觉核心是 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) 的 `backdrop` 库。思路是：把整页内容录进一张 `LayerBackdrop`，玻璃节点再去采样这张背板，依次做彩度增强 → 模糊 → 透镜折射（带球面鼓包和色散）→ 高光 / 内阴影。玻璃里透出来的是**真实的下层像素**，会跟着内容一起变形、变色。

这个库有几条必须遵守的规则，踩过的坑写在下面，改玻璃相关代码前建议先看：

- 玻璃元素**必须画在背板图层外面**（同级覆盖）。画在 `layerBackdrop` 里面会采样到自己这一帧，轻则糊成一团，重则闪退
- 背板必须真的录到东西：`rememberLayerBackdrop { drawRect(背景色); drawContent() }`；写成空 lambda 会录进一张空图层，玻璃就只剩半透明白
- 同一个 `LayerBackdrop` 只能挂**一个** `layerBackdrop` 节点
- `drawBackdrop` 在背板还没有布局坐标 / 纹理时会**静默 return**，不画也不报错。冷启动第一帧正好是这种情况，所以 `Glass.kt` 里用 `LocalBackdropReady` 门控：等录制图层真的布局完成、再多等两帧，才开始建玻璃节点，之后再用一次 tick 触发重绘
- 效果顺序按官方文档：颜色滤镜 ⇒ 模糊 ⇒ 折射，写反了模糊会把折射糊掉
- `lens(refractionHeight, refractionAmount, …)` 的 height 要 ≤ 圆角半径、amount 要 ≤ 短边，否则折射带会溢出

`ui/components/Glass.kt` 里的 `REAL_GLASS_ENABLED` 是总开关，改成 `false` 全 App 退回静态玻璃（低端机或者出问题时用）。

系统版本上：

- **Android 13（API 33）及以上**：完整的液态玻璃（模糊、彩度增强、边缘折射、色散、高光）
- **Android 11 / 12**：自动退化为半透明玻璃（`isLiquidGlassSupported`），不会崩、不影响功能

## 技术栈

| 项目 | 说明 |
| --- | --- |
| 语言 | Kotlin 2.2.21 |
| UI | Jetpack Compose 1.9.4（Compose BOM 2025.10.01）+ Material 3 1.4.0 |
| 导航 | Navigation Compose 2.9.5，单 Activity，页面切换用侧滑视差 |
| 状态 | ViewModel + `StateFlow` + `collectAsStateWithLifecycle` |
| 存储 | DataStore Preferences 1.1.7（设置）+ `org.json`（订阅与续费记录） |
| 后台 | WorkManager 2.10.5，每天一次检查 |
| 视觉 | `io.github.kyant0:backdrop:1.0.0`（液态玻璃） |
| 构建 | AGP 8.13.2、Gradle 8.13、JDK 17 |
| SDK | compileSdk 36 / targetSdk 35 / minSdk 30 |

## 用到的开源项目

| 项目 | 用途 | 许可证 |
| --- | --- | --- |
| [Kotlin](https://github.com/JetBrains/kotlin) | 开发语言 | Apache-2.0 |
| [Jetpack Compose](https://github.com/androidx/androidx) | 全部界面（`ui` / `foundation` / `material3` / `material-icons-core`） | Apache-2.0 |
| [AndroidX](https://github.com/androidx/androidx) | `core-ktx`、`activity-compose`、`lifecycle`、`navigation-compose`、`datastore-preferences`、`work-runtime-ktx` | Apache-2.0 |
| [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) | 液态玻璃（`io.github.kyant0:backdrop:1.0.0`）：背板录制、模糊、透镜折射、色散 | Apache-2.0 |
| [Gradle](https://github.com/gradle/gradle) | 构建工具 | Apache-2.0 |

## 构建

**要求**

- JDK 17
- Android SDK Platform 36

**命令**

```bash
git clone https://github.com/garyzhang0903/RenewBook.git
cd RenewBook

./gradlew assembleDebug        # 调试包：app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # 发布包（未签名）：app/build/outputs/apk/release/
```

**关于发布签名**

仓库里没有放任何签名文件（这是故意的）。`assembleRelease` 产出未签名 APK，想装机得自己配 `signingConfig`：

```kotlin
android {
    signingConfigs {
        create("release") {
            storeFile = file("你的.jks")
            storePassword = System.getenv("RENEWBOOK_STORE_PASS")
            keyAlias = "你的别名"
            keyPassword = System.getenv("RENEWBOOK_KEY_PASS")
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
        }
    }
}
```

或者直接对未签名产物用 `apksigner` 签。发布版开了 R8（`isMinifyEnabled` / `isShrinkResources`）。

## 目录结构

```
RenewBook/
├── app/src/main/java/com/renewbook/app/
│   ├── RenewBookApp.kt              应用入口：通知渠道、排提醒
│   ├── MainActivity.kt              单 Activity：edge-to-edge、通知权限、深链、启动清理
│   ├── model/                       Subscription / PaymentRecord / 周期推算 / ThemeMode
│   ├── util/Format.kt               金额、日期、周期文案
│   ├── data/                        DataStore + JSON 读写（订阅、设置）
│   ├── reminder/                    通知渠道、每日检查、WorkManager 排程
│   └── ui/
│       ├── RenewBookRoot.kt         导航、过场动画、悬浮底栏、录制图层
│       ├── LiquidLayers.kt          背板与「是否在录制图层内」的标记
│       ├── OverlayHost.kt           弹层 / 主按钮 / 顶部提醒的投递槽位
│       ├── components/              玻璃、底栏、分段滑块、跟手开关、日期条、共用行
│       ├── screens/                 首页 / 过期 / 详情 / 添加编辑 / 设置 / 存储 / 关于
│       └── theme/                   Material 3 配色与字体阶梯
├── app/src/main/res/                图标、关于页插画、主题 XML
└── docs/screenshots/                README 里的界面截图
```

## 权限

| 权限 | 用途 |
| --- | --- |
| `POST_NOTIFICATIONS` | 发续费提醒（首次启动时申请） |
| `VIBRATE` | 开关、滑块、长按的线性马达反馈 |

没有网络权限、没有存储权限。导出的备份走系统文件选择器。

## 限制

- **提醒不是精确闹钟**。目前靠 WorkManager 每天检查一次，系统在省电 / 打盹状态下可能推迟，应用被强行停止或 ROM 清理后台后可能收不到。
- **液态玻璃的完整效果需要 Android 13+**，低版本是半透明玻璃；部分机型关闭硬件加速或开省电模式时观感会打折
- **数据只在本机**。卸载即清除，记得用「存储 → 导出」备份
- 单机应用，没有多设备同步


## 许可证

本项目使用 [MIT License](LICENSE)。

第三方依赖各自遵循其许可证（以上表为准，主要是 Apache-2.0），分发时请一并保留它们的许可声明。

## 致谢

- 界面与代码完全由 **DeepSeek-V4.1-Flash** 在Harness中生成，Garyzhang只负责给大肥鱼喂饭。
- 液态玻璃来自 [Kyant](https://github.com/Kyant0) 的 [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)
- 交互灵感来自 iOS 27 的 Liquid Glass
- 这个Readme和项目整理是由豆包电脑模式完成的，甚至编译上也有你豆姐的帮助。

## Garyzhang原话
- 这段是由人写的
- 其实我完全不懂Android开发，一开始整这个项目只是想记录一下机场每个月的续费情况，所以程序也对机场续费场景下进行了优化。项目烧了2亿Token左右，实际上大概也就花了8块钱，第一次开发我也不知道为啥烧了这么多，而且至少60%是花在液态玻璃上的，（有点本末倒置了。不过经过了这次开发，我对Android项目也有了甚少的理解。如果能给你带来些许帮助的话也请帮忙点个Star吧！
---

<sub>1000 万以内最好的续费记录簿，没有之一，啊啊啊我们这个，是吧</sub>
