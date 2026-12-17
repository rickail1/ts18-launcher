# TS18 Launcher · 律动桌面

[English](README.md) · [下载 APK](https://github.com/rickail1/ts18-launcher/releases) · [更新记录](CHANGELOG_CN.md)

## 主界面与快捷栏

底部快捷入口可以换为其他应用。

![日间桌面，阿德莱德市中心路网、车速、参考限速与蓝牙歌词](docs/zh/day.png)

## 蓝牙音乐、收音机和电话

**蓝牙音乐**　手机播放音乐时，桌面显示歌名、歌手和播放进度。车机收到歌词时会同步显示一行歌词。点击播放键暂停或继续，左右切歌。「设置 → 律动参数」里可调节律动条的频谱、旋转速度和鼓点效果。

**夜间模式**　点击左上角的时间可切换日夜配色。支持车灯信号的车机也可以在「设置 → 日夜」里选择「随车灯」。

![夜间桌面，深色地图与音乐律动](docs/zh/night.png)

**收音机**　切换到收音机后，音乐卡片会换成调频面板。点击波段切换 FM 和 AM，左右搜台。

![FM 收音机，当前频率、横滑预设和搜台按键](docs/zh/radio.png)

**蓝牙来电**　来电时显示接听和挂断按钮。

![来电时的桌面与接听、挂断按钮](docs/zh/call.png)

以上画面定位、车速、限速、歌曲、电台和来电均为演示数据。

## 安装和第一次使用

1. 从 [Releases](https://github.com/rickail1/ts18-launcher/releases) 下载 APK，复制到车机安装。
2. 首次安装默认英语。「设置 → 语言」可切换中文。
3. 授予权限。定位用于显示位置、车速。录音权限用于驱动律动条。

## 导入自己的离线地图

安装包无预装地图。路网文件和限速文件可分别添加。

| 想显示的内容 | 准备的文件 | 在「设置 → 离线地图」中选择 |
| --- | --- | --- |
| 道路、路名和当前位置 | [Mapsforge](https://download.mapsforge.org/maps/v5/) 格式的 `.map` | 导入路网地图 |
| 参考限速 | 同一地区的 OpenStreetMap `.osm.pbf`，可从 [Geofabrik](https://download.geofabrik.de/) 获取 | 导入限速数据 |

![离线地图页面，可分别导入路网和限速数据，也可切换速度单位](docs/zh/import.png)

把文件放进 U 盘或车机本地存储，在文件选择器中分别选取。导入成功后，可拔出 U 盘或删除原始文件。

应用会自己保留对应数据，可分别替换或删除。

## 兼容性

本项目面向 TS18 安卓车机，最低安装要求为 Android 10。

蓝牙媒体、歌词、通话、车灯、收音机和音效功能取决于车机已有的服务，一般由原厂固件提供。

导入文件需要可用的文件管理器。

车速以车辆仪表为准，限速以现场标志为准。

[本地构建与测试](BUILD_CN.md) · [第三方资源](THIRD_PARTY_CN.md) · [MIT 许可](LICENSE)

地图数据 © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) · [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/)
