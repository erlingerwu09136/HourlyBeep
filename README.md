# HourlyBeep - 整点提醒 App

一个极简的 Android 应用，每个整点播放一声提醒音。

## 功能特性

- ✅ **整点精准提醒** - 使用 `AlarmManager.setExactAndAllowWhileIdle` 确保准时响铃
- ✅ **系统铃声 + 本地文件** - 系统闹钟铃声库任选，也可从手机里挑任意音频做自定义铃声
- ✅ **开机自启** - 重启手机后自动恢复定时
- ✅ **一键测试** - 立即播放一次验证效果
- ✅ **极简 UI** - 开关、选铃声、预览、测试，没别的

## 权限说明

| 权限 | 用途 | 版本要求 |
|------|------|----------|
| `SCHEDULE_EXACT_ALARM` | 精确整点唤醒（核心功能） | Android 12+ |
| `RECEIVE_BOOT_COMPLETED` | 开机自动恢复定时 | 所有版本 |

## 构建安装

### 方式一：Android Studio（推荐）
1. 电脑安装 Android Studio
2. File → Open → 选择 `HourlyBeep` 文件夹
3. 等待 Gradle 同步完成
4. 连接手机（开启 USB 调试）或启动模拟器
5. 点击 ▶️ Run → 安装到设备

### 方式二：命令行构建（需 JDK 17+ 和 Gradle）
```bash
cd HourlyBeep
./gradlew assembleDebug
# 输出: app/build/outputs/apk/debug/app-debug.apk
```

### 方式三：手机端构建
- **AIDE** / **APK Editor M** / **Termux + ecj** 均可直接打开项目编译

### 方式四：在线 CI 构建
- 推送到 GitHub → GitHub Actions 自动构建 APK
- 或使用 GitLab CI、Bitrise 等

## 安装后首次使用

1. 打开 App，开启「启用整点提醒」开关
2. 系统会弹窗请求「精确闹钟」权限，**必须允许** 才能后台准时响铃
3. 点击「系统铃声」挑选内置铃声，或点「本地文件」选任意音频作为自定义铃声
4. 点击「预览」试听、「立即测试」验证整个流程
5. 之后每个整点（如 17:00、18:00）会自动「滴」一声

## 项目结构

```
HourlyBeep/
├── app/
│   ├── src/main/
│   │   ├── AndroidManifest.xml      # 权限、组件声明
│   │   ├── java/com/example/hourlybeep/
│   │   │   ├── MainActivity.java    # 主界面
│   │   │   ├── AlarmReceiver.java   # 整点广播接收器（播放铃声）
│   │   │   ├── BootReceiver.java    # 开机自启接收器
│   │   │   ├── AlarmScheduler.java  # 闹钟调度逻辑
│   │   │   └── RingtoneHelper.java  # 铃声存储/读取
│   │   └── res/
│   │       ├── layout/activity_main.xml
│   │       ├── values/strings.xml
│   │       ├── values/themes.xml
│   │       ├── values/colors.xml
│   │       └── xml/backup_rules.xml + data_extraction_rules.xml
│   └── build.gradle.kts
├── build.gradle.kts
├── settings.gradle.kts
├── gradlew
├── gradle/wrapper/gradle-wrapper.properties
└── proguard-rules.pro
```

## 核心实现要点

1. **精确整点**：`Calendar` 算下一个整点毫秒数，`setExactAndAllowWhileIdle` 保证 Doze 模式下也能唤醒
2. **铃声持久化**：`SharedPreferences` 存 URI 字符串，跨进程/重启不丢失
3. **MediaPlayer 管理**：静态单例 + `prepareAsync` + `onCompletion` 释放，避免泄漏
4. **开机恢复**：`BOOT_COMPLETED` 广播重新 `scheduleNextHour`
5. **自定义铃声持久化**：SAF `takePersistableUriPermission` 保存读权限，重启后仍可播放；文件被移动会自动回退默认铃声
6. **闹钟自愈**：每次响铃后自动续约下一个整点；开机、应用更新、改时区后均重新调度
7. **权限引导**：Android 12+ 自动跳转「精确闹钟」设置页

## 许可证

MIT License - 随意用、改、发。