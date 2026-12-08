<div align="center">

# Ruler

Android 手机横向直尺：按校准后的物理比例绘制毫米刻度，拖动游标读取 0 到游标的长度。

<img src="docs/screenshots/home.png" width="900" alt="主界面"/>

[![Release](https://img.shields.io/github/v/release/moanet/Ruler?style=flat-square)](https://github.com/moanet/Ruler/releases/latest)
![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Size](https://img.shields.io/badge/APK-0.62%20MB-blue?style=flat-square)
![Permissions](https://img.shields.io/badge/permissions-none-success?style=flat-square)
[![License](https://img.shields.io/github/license/moanet/Ruler?style=flat-square)](LICENSE)

</div>

## 简介

手机横屏后可测长度约 14.5 cm（6.7 英寸屏），最小刻度 1 mm，读数可估读到 0.1 mm。用于临时缺少量具时测量小件、纸张、螺丝、相框等物体的长度。

不联网、无权限、无第三方依赖，安装包 0.62 MB。

## 特性

| | |
|---|---|
| **毫米刻度** | 按校准后的 px/mm 绘制，不依赖 dp 缩放 |
| **横屏形态** | 刻度沿屏幕长边排布，0 点在左端，数字正立 |
| **游标** | 单指拖动，竖线贯穿全屏，手柄位于线外侧；接近屏幕边缘时自动换侧 |
| **读数** | cm / mm / inch 三种单位，末位为估读位 |
| **布局切换** | 0 端左/右 × 刻度边下/上，四种组合 |
| **刻度字号** | 13 / 16 / 20 sp 三档 |
| **整毫米吸附** | 距整毫米 0.35 mm 内吸附，可关闭 |
| **权限** | 未声明任何权限，不含 INTERNET |
| **体积** | 0.62 MB，纯 Kotlin + 原生 View，无 AndroidX |

## 安装

从 [Releases](https://github.com/moanet/Ruler/releases/latest) 下载 `Ruler-vX.Y.Z.apk`，在手机上安装（需允许安装未知来源应用）。

- 最低系统版本 Android 8.0
- 包名 `com.mruler.ruler`，签名一致，可直接覆盖升级

## 校准

首次启动会进入校准流程，只需做一次，参数按机型保存在本地。

系统上报的屏幕 dpi 在部分机型上是占位值，与真实密度相差 5%~15%，因此不能直接作为刻度依据。

1. 将银行卡（或身份证，长边同为 85.6 mm）横向平放在屏幕上。
2. 卡片左端对齐校准页左侧的固定竖线。
3. 拖动右侧竖线，对齐到卡片右端；需要时用 `−0.1 mm` / `+0.1 mm` 微调。
4. 点击"下一步"，用钢尺比对屏幕上的 10 / 50 / 100 mm 三条横条。
5. 比对无误后点击"完成"。

<div align="center">
<img src="docs/screenshots/calibration.png" width="440" alt="校准页"/>
<img src="docs/screenshots/check.png" width="440" alt="自检页"/>
</div>

使用银行卡长边而非短边，是因为 85.6 mm 更长，同样的对齐误差在比例上只占约一半。

## 使用

- 横屏握持，应用锁定横屏，支持左右 180° 翻转。
- 物体一端对齐屏幕左边缘，虚线表示机身外沿。
- 拖动绿色手柄，使游标线对齐物体另一端，读数显示在左上角。
- `+` / `−` 每次移动 0.5 mm，长按连续移动。
- 点击空白处，游标跳转到点击位置。

设置抽屉（右上角 ☰）包含：单位、0 端、刻度边、刻度字号、边缘补偿、带壳补偿、整毫米吸附、重新校准。

<div align="center">
<img src="docs/screenshots/settings.png" width="440" alt="设置抽屉"/>
<img src="docs/screenshots/mirror.png" width="440" alt="0 端置右"/>
</div>

**边缘补偿**是第二个校准量：屏幕边缘与机身外沿之间存在边框、保护壳、2.5D 弧边造成的 1~3 mm 差值，实测发现读数整体偏大或偏小时调整此项。

## 构建

需要 JDK 17+ 与 Android SDK（platform 34、build-tools 34）。项目未使用 Gradle Wrapper，本机 Gradle 8.7 可直接构建：

```powershell
$env:JAVA_HOME    = '<JDK 路径>'
$env:ANDROID_HOME = '<Android SDK 路径>'
gradle assembleRelease
```

产物位于 `app/build/outputs/apk/release/app-release.apk`。

自行签名需在项目根目录创建 `keystore.properties`：

```properties
storeFile=keystore/ruler-release.jks
storePassword=******
keyAlias=ruler
keyPassword=******
```

## 实现说明

- **单一换算中枢**：`pxPerMm` 与 `offsetMm` 只存放于 `RulerConfig`，刻度位置与读数由同一表达式导出，避免两者出现偏差。
- **全屏自绘**：单个 `View.onDraw` 绘制刻度、游标与读数，无 Compose、无 AndroidX、无第三方库。
- **横屏锁定**：Manifest 中两个 Activity 均设置 `sensorLandscape`。
- **零权限**：不声明 `INTERNET`，不读写外部存储。

<details>
<summary>代码结构</summary>

```
app/src/main/java/com/mruler/ruler/
 ├─ RulerConfig.kt        换算参数与 SharedPreferences 持久化
 ├─ RulerView.kt          刻度绘制、游标拖拽、吸附、读数浮层、微调按钮
 ├─ SettingsSheet.kt      设置抽屉
 ├─ RulerActivity.kt      宿主：沉浸模式、常亮、横屏锁定、首启进入校准
 ├─ CalibrationView.kt    校准向导与实物自检
 └─ CalibrationActivity.kt
```

</details>

## 已知限制

- 单次最长约 14.5 cm，受屏幕长边长度限制（6.7 英寸屏实测 145.8 mm）。
- 精度目标 ±1 mm，0~100 mm 区间最好，越靠近屏幕末端越松。
- 曲面屏与 2.5D 玻璃边缘会使 0~3 mm 区间读数偏大，需通过边缘补偿修正。
- 非计量器具，不可用于交易称量、工程验收或其他需要法律效力的测量。

## License

[MIT](LICENSE) © 2026 moanet

软件按"原样"提供，不附带任何明示或默示担保。
