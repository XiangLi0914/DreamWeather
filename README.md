# Dream Weather

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Latest Release](https://img.shields.io/github/v/release/XiangLi0914/DreamWeather?label=Download%20APK)](https://github.com/XiangLi0914/DreamWeather/releases/latest)
[![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-3DDC84.svg)](https://github.com/XiangLi0914/DreamWeather/releases/latest)

纯端侧、无自建后端、无广告、无统计埋点的轻量开源 Android 天气应用（通用 Release APK 约 **3.4 MB**）。

👉 **[前往 Releases 下载最新 Android APK 安装包](https://github.com/XiangLi0914/DreamWeather/releases/latest)**  
🍎 **[iPhone / Safari 免签名网页版（PWA 添加到主屏幕）](https://xiangli0914.github.io/DreamWeather/)**

## 界面预览

| 首页与实时背景 | 逐小时平滑曲线 & 7 天温差条 | 多数据源免 Key 切换 | 外观与个性化设置 |
| :---: | :---: | :---: | :---: |
| ![首页](docs/screenshots/home.png) | ![逐小时与7天预报](docs/screenshots/forecast.png) | ![数据源管理](docs/screenshots/sources.png) | ![设置页](docs/screenshots/settings.png) |

## 核心特点

- **纯端侧直连**：无自建服务器、无中转代理、无商业推送 SDK，所有天气请求由设备直接发往第三方接口。
- **轻量化与低耗电**：手写依赖注入、原生 SQLite 缓存（自动封顶 8 MB）、纯 Compose 矢量微动效、R8 代码与资源压缩；默认不常驻后台，仅在打开 App 时刷新。
- **6 大免 Key 气象源 + 4 个自带 Key 扩展源**：无需注册即可热切换对比预报，联合缓存键 `(locationId, sourceId)` 秒切不重复请求。
- **极速精准搜索与定位**：内置全国 3,577+ 省/市/区/县离线坐标索引（0ms 瞬出）+ 国内乡镇直连检索 + 85+ 国际城市索引；零 GMS 依赖，兼容类原生与国产 ROM。
- **可自定义的首页卡片**：
  - 多维度平滑曲线「逐小时预报」（天气状况 / 降雨概率 / 空气质量 / 风速一键切换）；
  - 7–9 天温差胶囊预报、穿衣建议、国标/美标空气质量、物理太阳高度角紫外线、风向罗盘、月相与日出日落轨迹；
  - 交互式「风向地图」（单指拖动、两指缩放、深色海陆分色）；
  - 左上角一键开关与排序首页所有卡片（支持拖动与无障碍上移/下移）。
- **按需开启的本地天气提醒**：默认全部关闭，可选开启暴雨/高温/寒潮预警、1 小时降雨提醒、自定义时间每日早间简报、指定城市温差与 AQI 提醒（基于系统原生 `AlarmManager`，平时不常驻内存）。
- **原生 Material 3（Material You）**：按时间自动深浅色、跟随壁纸取色（Android 12+）、自定义色相与动画速度；底部悬浮快捷栏与原生 4×2 桌面小组件。

## 支持的数据源与稳定性说明

| 数据源 | 模式 | 能力 | 署名 / 稳定性说明 |
| --- | --- | --- | --- |
| **Open-Meteo** | 官方开放 · 免 Key | 全球 7 天预报、逐小时降雨概率、AQI | Open-Meteo (CC BY 4.0)，**官方条款仅限非商业用途** |
| **ECMWF (欧洲气象中心)** | 官方开放 · 免 Key | 欧洲中心 IFS 高精度模型、7 天预报、AQI | 经 Open-Meteo 分发 (CC BY 4.0) |
| **DWD ICON (德国气象局)** | 官方开放 · 免 Key | 德国气象局 ICON 模型、7 天预报、AQI | 经 Open-Meteo 分发 (CC BY 4.0) |
| **NOAA GFS (美国气象局)** | 官方开放 · 免 Key | 美国海洋大气局 GFS 模型、7 天预报、AQI | 经 Open-Meteo 分发 (CC BY 4.0) |
| **MET Norway (Yr.no)** | 官方开放 · 免 Key | 全球 9 天预报、逐小时、≥3 小时本地节流 | MET Norway (CC BY 4.0)，内置 HARICA 根证书兼容旧系统 |
| **中国气象局 (CMA)** | 网页公开源 · 免 Key | 国内实况、7 天预报、国标 CN AQI、四级预警 | 直连 `weather.cma.cn`（非正式开放 API，不可用时自动降级 Open-Meteo） |
| **和风天气 (QWeather)** | 自带 Key (BYOK) | 7 天预报、逐小时、AQI | 需控制台独立 API Host + API Key |
| **OpenWeatherMap** | 自带 Key (BYOK) | 5 天预报、逐 3 小时 | 建议在后台设置每日调用上限 |
| **WeatherAPI.com** | 自带 Key (BYOK) | 3 天预报、逐小时、AQI、预警 | Powered by WeatherAPI.com |
| **彩云天气 (Caiyun)** | 自带 Key (BYOK) | 7 天预报、逐小时、2 小时分钟级降水、AQI、预警 | 填入彩云 API Token |

> **说明**：国内增强通道（中国气象局网页接口 `weather.cma.cn`、中国天气网乡镇检索 `toy1.weather.com.cn`、高德标准底图瓦片）并非官方正式商业授权 API，存在对方改版或限流风险；应用内均已设计自动降级机制（分别回退至 Open-Meteo、本地 3,577 区县离线库、Esri 全球底图）。

## 隐私与数据去向说明

本应用**无广告、无第三方统计/崩溃收集 SDK、无自建后端服务器**。使用过程中，设备仅会向你主动选择或触发的第三方服务直接发送必要请求：

- **天气预报查询**：将你选定城市或当前定位的**经纬度坐标**发送至你当前选用的气象服务商（如 Open-Meteo、MET Norway、CMA 或你自带 Key 的服务商）。
- **地点搜索与逆地理编码**：国内省市区县检索优先走本机离线索引（不联网）；在线地点搜索或 GPS 定位解析名称时，会将搜索词或经纬度发送至系统自带 `Geocoder`、中国天气网公开搜索或 ArcGIS 地理编码服务。
- **风向地图底图**：打开地图卡片时，按当前视野瓦片编号向高德底图（国内）或 Esri World Topo（海外）拉取公开地图瓦片。
- **版本更新检查**：打开应用时向 GitHub Releases API（`api.github.com`）请求最新版本号（不含任何设备识别码）。
- **本地密钥安全**：你自行填写的天气服务 API Key 仅通过 **Android Keystore (`AES/GCM/NoPadding`)** 加密保存在本机，并已排除系统云备份。

## 本地打包 APK

环境要求：JDK 17、Android SDK 37（`minSdk = 29` / Android 10+）。

```bash
# 运行单元测试与 Lint
./gradlew testDebugUnitTest lintDebug

# 构建 Debug APK
./gradlew assembleDebug

# 构建正式签名 Release APK（开启 R8 与资源压缩）
./gradlew assembleRelease -PrequireReleaseSigning=true
```

产物位于 `app/build/outputs/apk/release/app-release.apk`。正式签名请在项目根目录创建 `keystore.properties`（已被 `.gitignore` 排除，严禁提交）：

```properties
storeFile=/path/to/dreamweather-release.jks
storePassword=***
keyAlias=***
keyPassword=***
```

## 开源许可

- 本项目源码采用标准 **GNU General Public License v3.0 (GPL-3.0)** 协议开源，完整条款见 [LICENSE](LICENSE)。
- 请注意：本项目内置的 **Open-Meteo** 免费天气接口受其上游服务条款约束，**仅限非商业用途**；如果你基于本项目进行商业分发或运营，请自行更换为具备商业授权的气象数据源 API Key。
