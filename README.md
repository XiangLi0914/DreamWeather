# Dream Weather

纯端侧、无 VPS、无广告、零追踪的轻量开源 Android 天气应用。

## 核心特点

- **纯端侧直连**：无自建后端、无中转代理、无商业推送 SDK；所有请求直接由设备发往公开气象接口。
- **轻量化与低耗电**：手写依赖注入、原生 SQLite 缓存（自动封顶 8 MB）、纯 Compose 矢量微动效、R8 代码与资源压缩（Release APK 仅 ~3.4 MB）；默认零后台常驻，仅在打开 App 时刷新。
- **6 大免 Key 气象源 + 4 个自带 Key 扩展源**：无需注册即可热切换对比预报，联合缓存键 `(locationId, sourceId)` 秒切不重复请求。
- **极速精准搜索与定位**：内置全国 3,577+ 省/市/区/县离线坐标索引（0ms 瞬出）+ 国内直连乡镇秒搜 + 85+ 全球国际城市索引；零 GMS 依赖，兼容类原生与国产 ROM。
- **丰富可视化卡片与自定义布局**：
  - 多维度平滑曲线「逐小时预报」（天气状况 / 降雨概率 / 空气质量 / 风速一键切换）；
  - 7–9 天温差胶囊预报、穿衣建议、国标/美标空气质量、物理太阳高度角紫外线、风向罗盘、月相与日出日落轨迹；
  - 交互式「风向地图」（国内高德中文底图 + 海外全球高清底图，深色海陆分色、单指拖动与两指缩放）；
  - 左上角一键自定义首页卡片开关与排序（支持拖动与无障碍上移/下移）。
- **按需开启的本地天气提醒（平时 0 内存常驻）**：默认全部关闭，可选开启暴雨/高温/寒潮预警、未来一小时降雨提醒、自定义时间每日早间简报、指定城市温差与 AQI 提醒（基于系统原生 `AlarmManager`）。
- **原生 Material 3（Material You）**：支持按时间自动深浅色、跟随壁纸取色（Android 12+）、自定义色相与动画速度；底部悬浮快捷栏支持多城市横向滑动；支持 GitHub Releases 自动检查更新。

## 支持的数据源与署名

| 数据源 | 模式 | 能力 | 署名 / 说明 |
| --- | --- | --- | --- |
| **中国气象局 (CMA)** | 免 Key | 国内官方实况、7 天预报、国标 CN AQI、四级预警 | 中国气象局 (`weather.cma.cn`) · HJ 633-2012 国标 AQI |
| **Open-Meteo** | 免 Key | 全球 7 天预报、逐小时降雨概率、空气质量 | Open-Meteo (CC BY 4.0)，限非商用 |
| **ECMWF (欧洲气象中心)** | 免 Key | 欧洲中心 IFS 高精度模型、7 天预报、空气质量 | ECMWF IFS · Open-Meteo (CC BY 4.0) |
| **DWD ICON (德国气象局)** | 免 Key | 德国气象局 ICON 全球模型、7 天预报、空气质量 | Deutscher Wetterdienst · Open-Meteo (CC BY 4.0) |
| **NOAA GFS (美国气象局)** | 免 Key | 美国海洋大气局 GFS 模型、7 天预报、空气质量 | NOAA GFS · Open-Meteo (CC BY 4.0) |
| **MET Norway (Yr.no)** | 免 Key | 全球 9 天预报、逐小时、≥3 小时本地节流 | MET Norway (CC BY 4.0)，内置 HARICA 根证书兼容旧系统 |
| **和风天气 (QWeather)** | 自带 Key | 7 天预报、逐小时、空气质量 | 需控制台独立 API Host + API Key |
| **OpenWeatherMap** | 自带 Key | 5 天预报、逐 3 小时 | 建议在后台设置每日调用上限 |
| **WeatherAPI.com** | 自带 Key | 3 天预报、逐小时、AQI、预警 | Powered by WeatherAPI.com |
| **彩云天气 (Caiyun)** | 自带 Key | 7 天预报、逐小时、2 小时分钟级降水、AQI、预警 | 填入彩云 API Token |

> 所有用户自行填写的 API Key 均通过 **Android Keystore (`AES/GCM/NoPadding`)** 加密保存在本机（已排除云备份），绝不上传到任何第三方中转服务器。

## 本地打包 APK

环境要求：JDK 17、Android SDK 37（`minSdk = 29` / Android 10+）。

```bash
# 运行单元测试
./gradlew testDebugUnitTest

# 构建 Debug APK
./gradlew assembleDebug

# 构建 Release APK（开启 R8 与资源压缩）
./gradlew assembleRelease
```

产物位于 `app/build/outputs/apk/release/app-release.apk`。如需正式签名，在项目根目录创建 `keystore.properties`（已被 `.gitignore` 排除）：

```properties
storeFile=path/to/release.jks
storePassword=***
keyAlias=***
keyPassword=***
```

## 开源许可与非商用声明

- 本项目源码采用 **GNU General Public License v3.0 (GPL-3.0)** 许可，详见 [LICENSE](LICENSE)。
- **禁止商用**：本项目及所接入的免费公开气象数据源（如 Open-Meteo 等）**仅供个人学习、研究与日常自用，严禁任何形式的商业用途**（包括但不限于商业分发、二次打包售卖、植入广告盈利等）。如需商用，请自行向对应气象服务商购买商业授权。
