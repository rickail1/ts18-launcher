# 本地构建与测试

当前构建脚本面向 Windows。需要 Python 3.10 或更高版本、完整 JDK 和 Android SDK。已在 Python 3.12 和 JDK 27 环境验证。请将 java、javac 加入 PATH，并将 JAVA_HOME 指向 JDK 根目录。

默认从 ANDROID_HOME 或 ANDROID_SDK_ROOT 读取 platforms/android-29/android.jar 和 build-tools/36.0.0。也可以用 ANDROID_JAR 和 TS18_TOOLS 分别指定 android.jar 文件和包含 aapt2.exe、zipalign.exe、lib/d8.jar、lib/apksigner.jar 的工具目录。

在仓库根目录打开 PowerShell，执行以下命令。

```powershell
python build.py test
python build.py
```

第一条命令运行媒体、限速、下载和模拟收音机测试。第二条命令会再跑一次测试，然后在临时目录编译、打包和签名。

- dist/ 下的 debug.apk 后缀文件为本机调试包。首次构建会在 .local/ 生成调试密钥，请勿提交。调试包不能直接覆盖使用发布密钥签名的版本。
- dist/preview.html 为电脑交互预览，使用模拟定位、应用和媒体数据。
- 用浏览器打开 dist/replay.html，页面标题以 PASS 开头表示页面回放通过。电脑回放无法验证原厂接口是否可用。

## 目录

- work/desk/ 包含安卓桌面、车机接口、网页组件和打包入口。
- work/probe/CloudCaption.java 处理媒体信息和歌词。
- work/maps/ 包含地图依赖、内置数据和回放样本。
- outputs/TS18-Record.html 是构建输入模板，请保留。更改模板后需要复核 work/desk/build.py 中的补丁与模板校验值。
- tests/ 包含离线测试。

## 版本

版本信息取自 work/desk/AndroidManifest.xml。运行 `python work/desk/version.py` 可查看标签、发布标题、APK 名称和预发布标志。

日常改动先写入更新记录的「未发布」部分。兼容修复递增修订号，兼容的新功能递增次版本号，不兼容变更递增主版本号。Beta 和 RC 使用预发布标签。需要覆盖升级的不同构建独立递增 versionCode，已发布的标签和安装包保留不变。
