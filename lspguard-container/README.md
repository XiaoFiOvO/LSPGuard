# LSP Guard Container

把 LSP Guard 从「LSPosed/Xposed 模块」改造成「容器型运行器」的第一阶段 MVP。

宿主 APK 导入目标 APK 后，在自己的进程里加载并运行目标的 Activity：

- 不需要 root
- 不需要 LSPosed / Xposed
- 不修改、不重打包目标 APK
- 目标 Java 崩溃尽量不退出宿主，并写入原有 SQLite 崩溃记录

> 这不是安全沙箱。目标代码以宿主 uid 在宿主进程里运行，能访问宿主能访问的数据和权限。只应导入你信任的 APK。

## 状态

- 版本：`0.2.0`（versionCode 2）
- 包名：`com.xiaofiovo.lspguard.container`
- 验证环境：MuMu 模拟器 Android 12（API 32，x86_64）
- GitHub 分支：`XiaoFiOvO/LSPGuard` 的 `container` 分支（从 `main` 创建；`main` 保持 1.3.2 不动）
- 远程仓库中的工程目录：`lspguard-container/`（`release.jks` 未提交；首次构建会自动生成新 keystore）
- 本地工程：`D:\app\lspguard-container`

## 已实现

### 导入与列表

- SAF 选择 APK，复制到内部存储 `files/containers/<包名>/`
- 自写 AXML 解析器读取 `AndroidManifest.xml`：包名、版本、launcher Activity、权限、Application 类
- 从 APK 资源加载图标并缓存为 `icon.png`，读取应用名
- 列表展示图标、名称、包名、版本、Activity/权限数量、崩溃次数
- 长按或点删除按钮删除 APK、容器数据和该应用崩溃记录
- 重复导入时提示覆盖

### 容器启动

- 宿主 Manifest 注册 `StubActivity` / `StubService0..3` / `StubProvider`
- `ContainerInstrumentation` 把显式指向已导入包名的 Intent 改写成 `StubActivity`
- 在 `ActivityThread.mH` 的 `EXECUTE_TRANSACTION` 消息上重写 `LaunchActivityItem` 和 Android 12 的 `mLaunchingActivities` 记录
- 用目标的 `ApplicationInfo` 让 `ActivityThread` 创建目标的 `LoadedApk`，从而加载目标 dex、资源和 Application
- 目标内部 `startActivity`（显式、同进程）可用，返回栈正常
- `PackageManager` 代理：目标查询自身 `getPackageInfo` / `getApplicationInfo` / `getPackageUid` 时返回合成结果
- 目标 Context 的 `getOpPackageName()` 改为宿主包名，避免 Toast/输入法/startActivity 被系统以「包不属于该 uid」拒绝

### Binder 系统服务代理（0.2.0 新增）

- 通用 `MethodInvocationStub` / `MethodProxy`：按方法名分发，未命中回退原 Binder
- 替换 `IActivityManager` / `IActivityTaskManager` 的 `Singleton.mInstance`
- 拦截 `startActivity`、`startService`、`bindService`、`stopService`、`checkPermission`、`getPackageUid`、`getPackagesForUid`
- 目标组件改写成 Stub，calling package 改成宿主包；`startService` 返回的 `ComponentName` 还原成目标组件
- `PackageManager` 扩展：`checkPermission` / `checkSignatures` 对容器包返回已授权/签名匹配

### Service 支持（0.2.0 新增）

- `startService`：系统启动 `StubService0..3`，客户端 `CREATE_SERVICE` 消息按 `Stub→目标 Service` 映射恢复目标 `ServiceInfo`，目标 Service 在宿主进程内创建
- `bindService` / `bindIsolatedService`：`BIND_SERVICE` 的 Intent 还原成目标 Intent，目标 `onBind` 收到原始 extras
- `publishService`：把 Intent 换回 Stub Intent，系统才能把 Binder 写入自己的 `ServiceRecord` 并回调 `onServiceConnected`
- `SERVICE_ARGS` / `STOP_SERVICE`：Intent 还原，目标 `onStartCommand` / `onDestroy` 正常
- `Stub→目标` 映射写入 SharedPreferences，进程重启后 `CREATE_SERVICE` 仍能恢复
- Service 的 Context `opPackageName` / AttributionSource 也改成宿主包

### 防闪退

- `Thread.setDefaultUncaughtExceptionHandler` 记录崩溃到原有 `guard.db`
- 主线程崩溃：记录后结束所有容器 Activity、回到容器首页，并在同一主线程重新进入 `Looper.loop()`（嵌套 Looper），进程不退出
- 后台线程崩溃：记录为线程异常，线程结束但进程继续
- 生命周期异常（`onCreate`/`onStart`/`onResume`/...）由 `ContainerInstrumentation` 捕获，记录并回首页
- 崩溃记录页复用原 `RecordsPage` / `RecordAdapter` / 详情 Sheet，可复制堆栈

### 兼容处理

- Hidden API 豁免（`VMRuntime.setHiddenApiExemptions` 的反射调用链），用于访问 `ActivityThread.mLaunchingActivities` 等 BLOCKED 字段
- 宿主 `targetSdkVersion=27`，降低 Android 9+ 隐藏 API 限制的影响
- 提取目标 `lib/<abi>/*.so` 到容器数据目录，设置 `nativeLibraryDir`
- 覆盖导入使用新的 APK 文件名并清理 `ActivityThread` 的 LoadedApk 缓存
- Service Stub 池（4 个）+ SharedPreferences 持久化 Stub→目标映射

## 明确不支持（第一阶段）

- ContentProvider、BroadcastReceiver、JobScheduler、Widget、Shortcut、Notification 等非 Activity/Service 组件
- 多进程（`android:process`）、多任务/`taskAffinity`、`singleTop`/`singleTask`/`clearTop` 等完整 launchMode 语义
- Service 的 `onServiceConnected` 回调里 `ComponentName` 仍是 StubService（目标组件名已通过映射保存，但未替换回调参数）
- `PendingIntent`、通知里的 PendingIntent、深链、隐式 Intent 分发
- split APK / App Bundle（检测到 `split` 或没有 `classes.dex` 会拒绝导入）
- 加固/壳、签名校验、需要多 dex 动态加载之外的特殊 ClassLoader 逻辑
- 目标在 Manifest 里声明的权限：宿主没有对应权限，运行时检查会按宿主权限结果处理
- 目标的外部存储目录 `getExternalFilesDir()`：系统会按目标包名校验，通常失败；内部 `files/cache/databases/shared_prefs` 正常
- 原生崩溃（SIGSEGV 等）、`System.exit()`、`Process.killProcess()`、ANR、`Looper.quit()`
- 大型 native 库、依赖 linker namespace/多 ABI 的应用
- 目标包名与设备上已安装应用同名时的系统归属冲突（部分系统服务仍会按已安装包判断）

## 构建

依赖：JDK、Android SDK、build-tools、Python 3。不需要 Gradle。

```bat
cd /d D:\app\lspguard-container
set ANDROID_HOME=D:\app\sdk
set ANDROID_BUILD_TOOLS=D:\app\bt\android-14
build.bat
```

产物：

```text
D:\app\lspguard-container\build\LSPGuardContainer.apk
```

脚本步骤：aapt2 编译/链接资源 → 编译 hidden API 桩 → javac → d8 → 写入 classes.dex → zipalign → apksigner。本地签名默认使用工程内 `release.jks`（与 LSP Guard 1.3.2 相同 key，包名不同）；远程仓库未提交该密钥，缺失时脚本会自动生成新 keystore。

安装：

```bat
adb install -r build\LSPGuardContainer.apk
adb shell am start -n com.xiaofiovo.lspguard.container/.ui.MainActivity
```

## 使用

1. 打开「LSP Guard 容器」
2. 点「导入 APK」，选择目标 APK
3. 点应用卡片或「启动」
4. 目标崩溃后会自动回到容器首页，记录页可看堆栈
5. 删除：卡片上的垃圾桶或长按

## 代码结构

```text
java/com/xiaofiovo/lspguard/container/
  ContainerApplication.java        进程入口，安装崩溃/hook
  container/
    StubActivity.java              系统实际启动的占位 Activity（hook 失败时的兜底界面）
    StubService.java / StubService0..3.java   Service Stub 池
    StubProvider.java              进程早期入口，提前安装 hook
    ContainerManager.java          APK 导入、数据目录、ActivityInfo/ServiceInfo/PackageInfo 构造、Service Stub 映射
    ContainerApp.java              导入应用模型
    ApkManifest.java / ApkManifestParser.java / BinaryXml.java   AXML 解析
    ApkResources.java              未安装 APK 的资源/图标加载
    ContainerIntents.java          Activity/Service Intent 重写与原始 Intent 还原
    ContainerInstrumentation.java  Activity Intent 重写、生命周期异常兜底、caller 包名修正
    ContainerHooks.java            ActivityThread.mH / mLaunchingActivities / Service 消息重写
    ContainerRuntime.java          当前容器包、崩溃恢复、opPackage 修正
    ContainerCrashHandler.java     未捕获异常 + 嵌套 Looper
    HiddenApiBypass.java           hidden API 豁免
    PackageManagerHook.java        PackageManager 自身查询/权限/签名代理
    MethodInvocationStub.java      通用 Binder 动态代理分发
    MethodProxy.java               方法级代理接口
    SystemServiceHooks.java        IActivityManager / IActivityTaskManager 代理与组件重写
  data/GuardStore.java             复用原 SQLite（records/scopes + 新增 containers 表）
  ui/                              复用原主题、记录页、详情 Sheet
stubs/android/app/Instrumentation.java   编译期 hidden 方法桩（不打包）
```

## 已知问题 / 调试记录

- Android 12 的 `LaunchActivityItem.execute()` 不读自己的 `mInfo/mIntent`，而是读 `ClientTransaction.preExecute` 提前放入 `mLaunchingActivities` 的 `ActivityClientRecord`；只改 item 字段不会生效。必须同时改 record。
- `mLaunchingActivities` 是 hidden API `BLOCKED` 字段，直接 `getDeclaredField` 会抛 `NoSuchFieldException`；工程里用 FreeReflection 式豁免解决。
- 主线程崩溃时 ART 仍会打印 `FATAL EXCEPTION` 日志，但异常已被处理器接管，进程继续运行；这是预期现象。
- 目标 Toast/输入法最初会被 `NotificationManagerService`/`InputMethodManagerService` 以包名不属于 uid 拒绝；已通过把 `ContextImpl` 的 `AttributionSource.packageName` 改成宿主包名解决。
- 目标外部存储路径会打印 `ContextImpl: Failed to ensure /storage/emulated/0/Android/data/<目标包名>/files`；内部存储不受影响。
- 如果目标包名与设备上已安装应用相同，系统部分服务可能按已安装应用归属处理；建议导入前卸载同名应用，或换一个测试包。
- 覆盖导入后建议先关闭目标应用再启动，避免旧 classloader 仍在运行。
- Service 的 `CREATE_SERVICE` 消息里 `intent` 本来就是 null，目标信息来自 `startService` 时写入的 Stub→目标映射；`SERVICE_ARGS` 才带原始 Intent。
- `publishService` 必须收到 Stub Intent，否则系统不会把 Binder 写进自己的 `ServiceRecord`，`onServiceConnected` 不会回调。
- `onServiceConnected` 的 `ComponentName` 仍是 StubService；目标若拿它做组件比较可能不匹配。
- Service Stub 池只有 4 个；同一应用同时运行超过 4 个 Service 时会复用/冲突。

## 验证记录

2026-12-05，MuMu 模拟器（Android 12 / API 32 / x86_64）：

- 导入 `testapp.apk`，列表显示名称/包名/版本/Activity 数/权限数
- 启动 launcher Activity，目标 UI 正常显示；按返回回到容器首页
- 目标内部 `startActivity`（CrashLab → LogActivity）成功，返回栈正常
- `testapp` 后台线程未捕获异常：写入记录，进程存活
- `CrashLab` 主线程 `RuntimeException`：写入记录，自动回到容器首页，进程 PID 不变（嵌套 Looper 生效）
- 生命周期/系统 `SecurityException` 也能被记录并恢复
- 删除应用：APK/数据/记录一并删除
- 重复导入：提示覆盖，覆盖后使用新 APK 路径可正常启动
- 修复 opPackage 后，目标 Toast 不再触发 `NotificationManagerService` 的包归属拒绝
- 0.2.0 新增 Binder 代理后：`startService` 创建目标 Service（onCreate/onStartCommand、内部 dataDir、opPackage 正常）
- `bindService` 成功回调 `onServiceConnected`，Binder 方法可调用；`unbindService` / `stopService` 正常触发 `onUnbind` / `onDestroy`
- Binder 代理上线后再次验证 Activity 启动与主线程崩溃恢复，未回归

## 后续路线

1. ContentProvider / BroadcastReceiver 的 Stub 与 Intent 重写
2. 多进程容器（`android:process` 映射到独立宿主进程）
3. native 库隔离/加载器、SIGSEGV 兜底（现有 `native/lspguard.c`）
4. 退出拦截（`System.exit` / `killProcess` / `Looper.quit`）
5. 目标权限映射、外部存储路径重定向、PackageManager 更完整的查询代理
6. 多任务/launchMode 语义、PendingIntent、通知
