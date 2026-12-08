<div align="center">

# Ruler · 手机直尺

把手机横过来，就是一把有真实毫米刻度的 15cm 直尺。

<img src="docs/screenshots/home.png" width="900" alt="Ruler 主界面"/>

[![Release](https://img.shields.io/github/v/release/moanet/Ruler?style=flat-square)](https://github.com/moanet/Ruler/releases/latest)
![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Size](https://img.shields.io/badge/APK-0.62%20MB-blue?style=flat-square)
![Permissions](https://img.shields.io/badge/permissions-none-success?style=flat-square)
[![License](https://img.shields.io/github/license/moanet/Ruler?style=flat-square)](LICENSE)

</div>

临时要量个东西，手边偏偏没有尺子。这个 App 只做一件事：**让手机屏幕变成一把够准的尺子**。

掏出手机 → 横过来 → 物体左端顶住屏幕左边 → 拖游标 → 读数。全程两秒，不需要网络，不需要任何权限。

---

## 特性

| | |
|---|---|
| **真实毫米刻度** | 按校准后的物理比例绘制，不是按 dp 糊上去的 |
| **横屏直尺形态** | 刻度沿长边横排、0 在左端、数字正着读，握着就像握尺子 |
| **单指游标** | 竖线贯穿全屏，手柄偏移在线外侧，手指不挡测量位置；贴边自动翻侧 |
| **读数浮层** | 0 到游标的长度，cm / mm / inch 三单位切换，末位用次级色标出估读 |
| **四向适配** | 0 端左/右 × 刻度边下/上，四种组合随时切换（镜像模式 = 从右往左量） |
| **刻度字号可调** | 小 13sp / 中 16sp / 大 20sp，远近视力都够用 |
| **零权限** | 不声明 INTERNET，不读存储，无第三方 SDK，无广告 |
| **极小体积** | 0.62 MB，纯 Kotlin + 原生 View 自绘，零 AndroidX 依赖 |
| **真心省电** | 测量期间常亮不熄屏，退出即恢复 |

---

## 下载安装

前往 [Releases](https://github.com/moanet/Ruler/releases/latest) 下载 `Ruler-vX.Y.Z.apk`，手机上直接安装（需允许"安装未知来源应用"）。

- 支持 Android 8.0 及以上
- 包名 `com.mruler.ruler`，已签名，可覆盖升级

---

## 用之前必须校准一次

出厂默认值来自系统上报的屏幕 dpi，而不少厂商在系统里填的是**占位值**，误差 5%~15% 都很常见。不校准直接用，读数不可信——这是这类 App 唯一真正的技术难点。

校准只要一次，之后按机型记住：

1. 首次打开自动进校准页（横屏）。
2. 拿一张银行卡（或身份证，长边同为 85.6 mm），**横着平放**在屏幕上。
3. 卡片左端对齐左边那条固定竖线。
4. 拖动右边蓝色竖线，对齐到卡片右端；差一点点用 `−0.1 mm` / `+0.1 mm` 微调。
5. 点"下一步"，用钢尺量一下屏幕上的 10 / 50 / 100 mm 三根横条，对得上就完成。

<div align="center">
<img src="docs/screenshots/calibration.png" width="440" alt="校准页"/>
<img src="docs/screenshots/check.png" width="440" alt="自检页"/>
</div>

> **为什么要用银行卡**：ISO/IEC 7810 ID-1 标准的卡片长边正好 85.60 mm，误差被摊到 85.6mm 上（而不是 53.98mm 的短边），同样的对齐误差只贡献一半的相对误差。

---

## 使用

- 手机横屏（已锁定 `sensorLandscape`，竖着拿会自动转横，支持左右 180° 翻转）。
- 物体一端顶住屏幕左边缘（那条虚线就是机身外沿）。
- 拖绿色手柄让游标线压住另一端，左上角就是读数。
- 拖不准就点 `+` / `−`，一次 0.5 mm，长按连续跳。
- 点空白处任意位置，游标直接跳过去。

设置抽屉（右上角 ☰）：单位、0 端、刻度边、刻度字号、边缘补偿、带壳补偿、吸附整毫米、重新校准。

<div align="center">
<img src="docs/screenshots/settings.png" width="440" alt="设置抽屉"/>
<img src="docs/screenshots/mirror.png" width="440" alt="镜像模式"/>
</div>

**边缘补偿**是第二个校准量：屏幕显示区边缘并不等于机身外沿，边框、保护壳、2.5D 弧边会让 0 点内外偏 1~3 mm。如果实测发现整体偏大/偏小，调它就行。

---

## 从源码构建

需要 JDK 17+ 与 Android SDK（platform 34、build-tools 34）。项目不用 Gradle Wrapper，用本机 Gradle 8.7 即可：

```powershell
$env:JAVA_HOME  = '<你的 JDK>'
$env:ANDROID_HOME = '<你的 Android SDK>'
gradle assembleRelease
```

产物在 `app/build/outputs/apk/release/app-release.apk`。

自定义签名需要 `keystore.properties`：

```properties
storeFile=keystore/ruler-release.jks
storePassword=******
keyAlias=ruler
keyPassword=******
```

---

## 技术栈与取舍

- **原生 Kotlin + 原生 View 自绘**：整屏一个 `View.onDraw`，刻度／游标／浮层全部 Canvas 画。没有 Compose、没有 AndroidX、没有第三方库。
- **不用 WebView / Capacitor**：拿不到物理 dpi，触摸还要过一层 JS 桥，读数会飘。
- **不用 Compose**：本界面就是自绘 + 几个自绘控件，Compose 只带来版本耦合和 2MB 体积。
- **单一换算中枢**：`pxPerMm` 与 `offsetMm` 只存在 `RulerConfig` 一处，刻度位置和读数由同一表达式导出，杜绝"刻度准、读数飘"。
- **锁定横屏**：竖屏能测但不像尺子——刻度竖排、数字要歪头看。横屏是这个产品的形态基础。

<details>
<summary>代码结构</summary>

```
app/src/main/java/com/mruler/ruler/
 ├─ RulerConfig.kt        换算参数 + SharedPreferences 持久化（唯一真相源）
 ├─ RulerView.kt          横向刻度、游标竖线、吸附、读数浮层、微调按钮
 ├─ SettingsSheet.kt      右侧设置抽屉（自绘）
 ├─ RulerActivity.kt      宿主：沉浸式、常亮、横屏锁定、首启进校准
 ├─ CalibrationView.kt    校准向导（银行卡 85.6mm）+ 实物自检页
 └─ CalibrationActivity.kt
```

</details>

---

## 已知限制

- 单次最长约 **14.5 cm**（受屏幕长边限制，6.7 英寸屏实测 145.8 mm）。
- 精度目标 **±1 mm**：0~100 mm 段最好，越靠近屏幕右端越松。
- 曲面屏、2.5D 玻璃边缘会让 0~3 mm 段不准，用"边缘补偿"抵消。
- 带壳测量打开"带壳补偿"，或直接把边缘补偿调成壳体厚度。
- 不是计量器具，**不能用于交易称量、工程验收或任何有法律效力的测量**。

---

## License

[MIT](LICENSE) © 2026 moanet

随便用、随便改、商用也行，保留版权与许可声明即可。软件按"原样"提供，不附带任何担保——量错了不负责。
