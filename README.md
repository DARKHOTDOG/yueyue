# 月月

一款只在手机本地记录经期、并估算下次日期的轻量安卓日历。

- **极简**：打开就是日历，点一下日期就完成记录，没有注册、登录、广告和推送。
- **隐私**：所有记录只保存在这部手机里，应用**不联网、不申请任何权限**。卸载应用或清除应用数据后，记录会丢失。
- **轻量**：原生 Kotlin 编写，不使用任何第三方界面库，安装包不到 1 MB，最低支持 Android 8.0（API 26）。
- **预测**：记录满两段经期后，会用最近 6 段经期的数据估算下次经期，并在日历和底部直接显示。

> 预测日期只是根据过去记录做的估算，不是准确的日期。压力、生病、作息变化、药物等都会让周期提前或推后。它**不能用于避孕，也不能作为看病依据**，身体不适请及时就医。

## 功能

- 月视图 / 年视图切换，左右滑动切换月份或年份
- 在月视图点某一天即标记为经期，再点一次取消
- 今天以灰色软块加粉色描边标出
- 记录满两段经期后显示预测日期（半透明灰蓝色软块 + 底部「下次经期 X月X日」）
- 底部「回到当日」一键回今天，点顶部年月同样可回今天
- 「说明」弹窗内含使用方法、预测算法、注意事项与隐私说明

## 下载安装

1. 打开本仓库的 [Releases](../../releases) 页面，下载最新的 `yueyue-vX.Y.apk`。
2. 在手机上点击安装包，按提示允许「安装未知来源应用」后安装。
3. 首次打开即可使用，无需任何设置。

## 预测算法

- 采用日历平均法，只用最近 6 段经期的数据。
- 下次经期开始日 = 最近一段经期的第一天 + 这几段经期之间的平均间隔。
- 预测天数 = 这几段经期的平均天数。
- 粉色日期中间断开不超过 2 天的，算作同一段经期。
- 若算出的日期已经过去，就往后顺延一个周期。

## 从源码构建

需要 JDK 17+ 与 Android SDK（compileSdk 37）。工程使用 AGP 9.5.0、Gradle 9.6.0，全部依赖来自安卓系统自带能力，无第三方库。

**方式一：Android Studio**

用 Android Studio 打开本工程目录，等待 Gradle 同步完成后运行或打包即可。

**方式二：命令行**

```bash
# 在工程根目录
./gradlew assembleRelease     # Windows 用 gradlew.bat
```

正式包输出在 `app/build/outputs/apk/release/app-release.apk`。

**关于签名**：正式包使用工程外单独保管的签名文件签名，仓库中**不包含**签名文件与密码，因此克隆后无法直接打出与官方同签名的正式包。想自行构建体验，可以：

- 在 `app/build.gradle.kts` 里去掉 `signingConfig` 直接打 debug 包（`./gradlew assembleDebug`）；或
- 用自己的签名文件，并在本机个人 Gradle 配置（`~/.gradle/gradle.properties`）中提供 `YUEYUE_STORE_PASSWORD`、`YUEYUE_KEY_PASSWORD` 两行。

## 目录结构

```
app/src/main/
├── java/com/yueyue/calendar/
│   ├── MainActivity.kt      # 入口：标题、信息行、底部切换、说明弹窗
│   ├── CalendarView.kt      # 自绘月视图与年视图（颜色常量在 companion object）
│   └── PeriodStore.kt       # 本地存储与预测算法
├── res/
│   ├── layout/activity_main.xml
│   ├── values/              # colors.xml / strings.xml / themes.xml
│   └── drawable/, mipmap-*  # 软糖块、胶囊托盘、应用图标
└── AndroidManifest.xml
```

## 参与贡献

欢迎提 Issue 反馈问题或建议，也欢迎提交 Pull Request。动手前请先阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
