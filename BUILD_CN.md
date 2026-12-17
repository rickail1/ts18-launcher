# 本地构建与测试

构建脚本面向 Windows。请安装 Python 3.10 或更高版本、完整 JDK 和 Android SDK。将 `java`、`javac` 加入 `PATH`，把 `JAVA_HOME` 指向 JDK 根目录。

默认从 `ANDROID_HOME` 或 `ANDROID_SDK_ROOT` 读取 `platforms/android-29/android.jar` 和 `build-tools/36.0.0`。也可通过 `ANDROID_JAR` 和 `TS18_TOOLS` 分别指定平台文件和构建工具目录。

在仓库根目录打开 PowerShell。只运行离线测试时执行 `python build.py test`。需要构建 APK 时执行 `python build.py`，构建前会自动运行测试。

- `dist/` 下以 `-debug.apk` 结尾的是本机调试包，使用独立签名，无法直接覆盖正式发布包。首次生成的调试密钥位于 `.local/`，请勿提交。
- `dist/preview.html` 用于在电脑上体验界面。应用、定位和媒体使用模拟输入。
- `dist/replay.html` 用于界面回放，标题以 `PASS` 开头表示通过。原厂服务、文件选择器和实际 USB 设备仍需在车机上验证。

### 项目目录

| 路径 | 内容 |
| --- | --- |
| `work/desk/` | 桌面界面、车机接口、地图导入与打包入口 |
| `work/probe/CloudCaption.java` | 媒体信息和歌词处理 |
| `work/maps/` | 地图依赖、测试数据和许可说明 |
| `outputs/TS18-Record.html` | 构建使用的页面模板 |
| `tests/` | 离线测试 |

版本号取自 `work/desk/AndroidManifest.xml`。执行 `python work/desk/version.py` 可查看版本标签、发布标题、APK 文件名和预发布标志。

<details>
<summary>澳洲地图源的维护与迁移</summary>

在「离线地图 → 导入路网地图」中选择一个文件名为 `AU.map`、大小为 0 字节的空文件。启用后可下载澳洲路网和参考限速、检查更新或开启每周自动检查。普通的非空同名文件仍按路网文件处理。

</details>
