# LSP Guard

一个 LSPosed / Xposed 模块：**全局防闪退**。采用“启动阶段 + 运行期 + 退出请求”三层拦截。

- 包名：`com.xiaofiovo.lspguard`
- 版本：1.3.2（versionCode 7）
- 作用域：不写死，LSPosed 里勾选任意应用即可
- 官网：https://lspguard.xiaofiovo.com
- 模块仓库：待 LSPosed 收录（submission issue 被 GitHub 阻止，稍后补）
- 发布页：https://github.com/XiaoFiOvO/LSPGuard/releases

---

## 1. 功能

### 1.1 拦截范围

| 层级 | 拦截内容 | 默认 |
|---|---|---|
| 启动阶段 | `Application.attach` / `attachBaseContext` 异常 | 开 |
| 启动阶段 | `Instrumentation.callApplicationOnCreate`（`Application.onCreate`）异常 | 开 |
| 启动阶段 | `ActivityThread.installContentProviders`（ContentProvider 初始化）异常 | 开 |
| 运行期主线程 | 嵌套 `Looper.loop()` 兜底，主线程 `Throwable` 不退出 | 开 |
| 运行期所有线程 | `Thread.dispatchUncaughtException` + 全局/线程 Handler，未捕获异常只记录不杀进程 | 开 |
| 退出请求 | `System.exit` / `Runtime.exit` / `Runtime.halt` | 开 |
| 退出请求 | `Process.killProcess` / `killProcessQuiet` / `killProcessGroup` / `sendSignal(SIGKILL/SIGTERM)` / `Os.kill` / `Os.exit` | 开 |
| 退出请求 | 主线程 `Looper.quit` / `quitSafely` | 开 |
| 界面退出 | `Activity.finish`（仅根 Activity）/ `finishAffinity` / `finishAndRemoveTask` / `moveTaskToBack` | 开（可在设置里关） |
| 通知 | 拦截到崩溃 / 退出时发系统通知；5 秒内只提醒一次，通知显示应用名与包名 | 开 |
| 记录分类 | 崩溃 / 启动异常 / 线程异常 / 原生崩溃 / 退出 / 界面退出 / Looper 退出 / 其他 | 开 |
| 应用视图 | 按 A-Z 排序拦截过的应用，点击查看该应用的全部记录 | 开 |
| 静默守护 | 首页一键开启防护并关闭通知，拦截记录继续保存 | 开（按钮） |
| 设备适配 | 平板内容限宽居中；手表圆屏 / 方屏紧凑布局、横向页签、可滚动卡片 | 开 |
| 更新检测 | 启动后每天检查一次 GitHub Releases，也可在设置里手动检查 | 开 |
| Native 崩溃 | `SIGSEGV` / `SIGABRT` / `SIGBUS` / `SIGILL` / `SIGFPE` 的 `siglongjmp` 恢复 | 关（实验性，可能卡死） |

> 默认“任何 Throwable 都吞”。关闭设置里的“拦截所有 Throwable”后，`Error`（OOM、StackOverflow、NoClassDefFoundError 等）会按系统逻辑退出，只保留 `Exception` 兜底。
>
> 界面退出默认开启：根 Activity 的返回键也不会退出；需要正常退出时在设置里临时关闭。

### 1.2 记录与作用域

- 每次拦截都会写入模块本地 SQLite：
  - 应用包名、进程名、线程名
  - 类型（崩溃 / 启动异常 / 线程异常 / 原生崩溃 / 退出 / 界面退出 / Looper 退出）
  - 异常信息、完整堆栈
  - 时间
- 首页显示：防护状态、覆盖应用数、拦截总数、今日拦截、最近 3 条。
- 记录页：按“全部 / 崩溃 / 启动 / 线程 / 原生 / 退出 / 界面 / Looper / 其他”筛选，点击查看完整堆栈，可复制。
- 应用页：按 A-Z 排序拦截过的应用，显示应用图标、包名、拦截总数与分类统计；点击进入该应用的记录页。
- 作用域页：显示**实际加载过本模块**的应用，带应用图标、包名、最近加载时间、加载次数和单应用开关。
  - LSPosed 勾选但从未启动过的应用不会出现在这里。
  - 单应用开关关闭后，需要重启目标应用生效。
- 设置页（底部导航第五项）：
  - 防护：启用防护、拦截所有 Throwable、拦截退出请求、拦截界面退出、拦截主线程 Looper 退出、拦截通知
  - 实验性：独立弹窗，放置原生崩溃恢复等高风险选项
  - 外观：语言、颜色
  - 关于：版本、检查更新、官网、仓库

### 1.3 UI

- Google Material 3 风格：
  - 浅灰背景 + 白色描边卡片（深色模式对应深灰卡片）
  - 顶栏大标题 + 页面副标题
  - 首页状态卡、三张统计卡、最近拦截列表
  - 全宽底部导航，五个槽位：首页 / 记录 / 应用 / 作用域 / 设置，选中项为 Material 3 药丸指示器
  - 记录卡片、应用卡片、分类徽章（崩溃红 / 启动橙 / 线程紫 / 原生粉 / 退出黄）
  - 记录详情使用底部抽屉
  - 深色模式（`values-night`）
  - 首页「静默守护（不通知）」按钮：一键开启防护并关闭通知，再次点击恢复通知
  - 平板（`smallestScreenWidthDp >= 600`）内容限宽 840dp 并居中
  - 手表（`layout-watch` + `values-watch`）：紧凑标题、横向页签、圆屏 / 方屏安全边距
  - 全面屏安全区避让（状态栏 / 手势条 / 刘海）
  - 所有可点击项 ≥ 48dp
  - 作用域搜索框在页面顶部，配合 `adjustResize`，软键盘不遮挡输入

### 1.4 语言与颜色

- 语言：默认跟随系统；也可在设置里选择中文（澳门、香港）、中文简体、英语，立即生效。
  - 资源目录：`values`（英语兜底）、`values-zh-rCN`、`values-b+zh+Hant`。
- 颜色：设置里的“颜色”弹窗提供
  - 默认颜色（Google 蓝）
  - 8 个预设色
  - 自定义色相 / 饱和度
  - 强调色会应用到导航指示器、开关、筛选芯片、按钮、链接、统计强调与图标。

---

## 2. 安装

1. 从 [Releases](https://github.com/XiaoFiOvO/LSPGuard/releases) 下载 `LSPGuard.apk`。
2. 安装 `LSPGuard.apk`。
3. 在 LSPosed 中启用 **LSP Guard**。
4. 在 LSPosed 作用域里勾选需要防护的应用（可以全选；模块会跳过 `android` 和自身）。
5. 打开 LSP Guard，按需调整设置。
6. **重启目标应用**（从最近任务划掉再打开），作用域页会出现该应用。

> 修改任何设置后都需要重启目标应用；模块不会热更新已加载的进程。

### 2.1 建议先小范围测试

先只勾选一个不重要的测试应用，确认：

1. 打开测试应用，LSP Guard 作用域页出现它；
2. 制造一次 Java 崩溃（测试应用如果有崩溃按钮最好），应用不退出，记录页出现堆栈；
3. 再逐步扩大作用域。

如果某个应用被拦截后黑屏 / 卡死：

- 在 LSP Guard 作用域页关闭该应用，重启；
- 或直接在 LSPosed 里取消勾选该应用；
- 或关闭“拦截所有 Throwable”再试。

---

## 3. 实现原理

### 3.1 主线程：嵌套 Looper 兜底

`LooperGuard` 被 `postAtFrontOfQueue` 到主线程队列最前面。它自己再调用一次 `Looper.loop()`：

```java
while (true) {
    try {
        Looper.loop();
        return;
    } catch (Throwable t) {
        report(t);
        Thread.sleep(50);
        // 继续下一轮，主线程不退出
    }
}
```

外层 `Looper.loop()` 正在 dispatch 这个 Runnable，内层 loop 接管消息；内层某个消息抛异常被吃掉后重新进 loop，外层栈帧一直挂着，所以主线程不会退出。

对应文件：`java/com/xiaofiovo/lspguard/core/LooperGuard.java`

### 3.2 全局 Handler：未捕获异常只记录

```java
Thread.setDefaultUncaughtExceptionHandler(GuardHandler.INSTANCE);
```

`GuardHandler` 记录后**不杀进程**。同时 Hook 了 `Thread.setDefaultUncaughtExceptionHandler`，应用后续再设置自己的 handler 时，会被替换成我们的，原 handler 被保存；当防护关闭时再把原 handler 放回去。

对应文件：`java/com/xiaofiovo/lspguard/core/GuardHandler.java`、`CrashGuard.java`

### 3.3 启动阶段：Application / ContentProvider 兜底

`StartupGuard` 用 `XC_MethodReplacement` 包住：

- `Application.attach(Context)` → 覆盖 `attachBaseContext`
- `Instrumentation.callApplicationOnCreate(Application)` → 覆盖 `Application.onCreate`
- `ActivityThread.installContentProviders(Context, List)` → 覆盖 ContentProvider 初始化

异常被捕获后记录并返回，应用继续启动。对应文件：`java/com/xiaofiovo/lspguard/core/StartupGuard.java`

### 3.4 退出请求

`ExitGuard` 用 `beforeHookedMethod` + `param.setResult(null)` 拦截：

- `System.exit(int)`
- `Runtime.exit(int)` / `Runtime.halt(int)`
- `Process.killProcess(int)` / `killProcessQuiet(int)`
- `Process.killProcessGroup(int, int)`（第二个参数是 pid 时）
- `Process.sendSignal(int, int)`（只拦自己 + SIGKILL/SIGTERM）
- `Looper.quit()` / `quitSafely()`（只拦主 Looper）
- `Activity.finishAffinity()` / `finishAndRemoveTask()`（默认开）

对应文件：`java/com/xiaofiovo/lspguard/core/ExitGuard.java`

### 3.5 跨进程记录 / 配置

- 模块内 `GuardProvider`（authority `com.xiaofiovo.lspguard.provider`）导出，目标应用通过 `ContentResolver.call` 上报记录、读取配置。
- 目标应用侧 `Reporter` 负责：
  - `config`：读取开关和单应用禁用列表
  - `report`：写入崩溃/退出记录
  - `scope`：上报“本应用已加载模块”
- 模块 UI 与 Provider 同进程，共享 `GuardStore`（SQLite + SharedPreferences）。
- 早启动阶段还会尝试 `XSharedPreferences` 读取配置；读不到就使用默认值，随后由 Provider 配置覆盖。

对应文件：`java/com/xiaofiovo/lspguard/data/GuardStore.java`、`GuardProvider.java`、`java/com/xiaofiovo/lspguard/core/Reporter.java`

### 3.6 更新检测

`UpdateChecker` 请求 GitHub Releases API：

```
https://api.github.com/repos/XiaoFiOvO/LSPGuard/releases/latest
```

取 `tag_name` 与当前 `versionName` 做数字比较；发现新版本时弹出对话框并打开 Release 页面。应用启动后每天最多自动检查一次，也可以在设置页里手动检查。

对应文件：`java/com/xiaofiovo/lspguard/core/UpdateChecker.java`

### 3.7 通知节流与拦截对象

`GuardNotifier` 使用一个进程级时间戳做 5 秒冷却：5 秒内只发一次通知，但每条拦截记录仍会写入 SQLite。通知标题显示拦截类型与应用名，正文显示包名与异常消息，并附带目标应用图标。

对应文件：`java/com/xiaofiovo/lspguard/data/GuardNotifier.java`

---

## 4. 限制（务必阅读）

1. **Native 崩溃默认不恢复（实验性开关）**
   - `SIGSEGV` / `SIGABRT` / `SIGBUS` 等 native 崩溃不会产生 Java `Throwable`，Java 层兜底抓不到。
   - 已加入 native 信号处理器（`SIGSEGV/SIGABRT/SIGBUS/SIGILL/SIGFPE`）和实验性 `siglongjmp` 恢复；但实测在 ART 主线程上可能死锁，把闪退变成卡死，所以 **默认关闭**。
   - 设置里的“原生崩溃恢复（实验性，可能卡死）”可以打开；只建议在测试应用上验证。
   - 关闭时 native 崩溃仍按系统逻辑退出；Java 崩溃、线程未捕获、启动阶段、退出请求的拦截不受影响。

2. **吞异常可能让应用进入坏状态**
   - 例如 Activity 半初始化、资源未加载、线程锁未释放，表现为黑屏、白屏、点不动、ANR。
   - 所以每个应用都有独立开关；出问题就关掉它。

3. **`Error` 默认也吞**
   - `OutOfMemoryError`、`StackOverflowError`、`NoClassDefFoundError` 默认也会被吃掉并继续跑。
   - 这很激进；如果只想吞普通异常，在设置里关闭“拦截所有 Throwable”。

4. **系统进程不处理**
   - 模块跳过 `android`（system_server）和 `com.xiaofiovo.lspguard` 自身。
   - 其他系统应用如果被勾选，也会被 Hook；请谨慎。

5. **Hook 可能失败**
   - 不同 ROM / Android 版本的方法签名、hidden API 限制不同；单个 Hook 失败会写 Xposed 日志，不影响其他 Hook。
   - 如果启动阶段 `invokeOriginalMethod` 失败，应用可能无法正常启动；此时请在 LSPosed 取消勾选该应用。

6. **Provider 是导出的**
   - 为了让目标应用能上报记录，`com.xiaofiovo.lspguard.provider` 没有加权限校验。
   - 这是本地工具，不要把它当安全边界；任何应用理论上都能写假记录。

7. **验证范围**
   - 已在 MuMu Android 12 x86_64 模拟器（`emulator-5554`）上安装，并用 LSPatch 0.6 把模块嵌入 CrashLab 做了实测。
   - 未在真实 LSPosed + 真机上验证；LSPosed 的加载路径与 LSPatch 不同，请按 2.1 节小范围测试。

---

## 5. 构建

需要：

- JDK 17
- Android SDK Platform 33（或更高）
- Android Build Tools（`aapt2` / `d8` / `zipalign` / `apksigner`）
- Python 3（把 `classes.dex` 打进 APK）
- Android NDK（可选；没有 NDK 时直接使用 `assets/native` 下预编译的 `.so`）

环境变量：

- `JAVA_HOME`：JDK 目录
- `ANDROID_HOME` 或 `ANDROID_SDK_ROOT`：Android SDK 目录
- `ANDROID_BUILD_TOOLS`（可选）：build-tools 目录，默认取 SDK 下最高版本
- `ANDROID_NDK`（可选）：NDK 目录，默认取 SDK 下最高版本

命令：

```bat
build.bat
```

流程：

1. `aapt2 compile` 编译资源
2. `aapt2 link` 生成 base APK（含 `assets/xposed_init`）
3. `javac` 编译 Xposed API 桩 + 模块源码
4. `d8` 生成 `classes.dex`
5. Python `zipfile` 把 `classes.dex` 塞进 APK
6. `zipalign`
7. `apksigner` 签名（首次自动生成 `release.jks`，alias `lspguard`，默认密码 `android`）

产物：

- `build/LSPGuard.apk`

> `release.jks` 只是本地测试签名，已加入 `.gitignore`。正式分发请换成你自己的 keystore，并修改 `build.bat` 里的签名参数。

---

## 6. 目录

```
.
  AndroidManifest.xml
  assets/xposed_init
  assets/native/<abi>/liblspguard.so
  java/com/xiaofiovo/lspguard/
    ModuleEntry.java
    core/ CrashGuard LooperGuard GuardHandler StartupGuard ExitGuard NativeGuard
          Reporter Config CrashRecord ScopeInfo UpdateChecker GuardType
    data/ GuardStore GuardProvider GuardNotifier AppSummary
    ui/   MainActivity HomePage RecordsPage AppsPage ScopePage SettingsPage
          RecordAdapter AppsAdapter ScopeAdapter Sheet Dialogs
          ThemeManager AppLanguage Ui Insets Page
  res/
    layout/ activity_main page_home page_records page_apps page_scope page_settings
            item_record item_app item_app_header item_scope item_option
            dialog_experimental dialog_options dialog_color
            sheet_record_detail
    layout-watch/ activity_main page_home item_record（手表紧凑布局）
    drawable/ 图标与背景
    values/ colors strings styles dimens（英语兜底）
    values-zh-rCN/ strings（简体中文）
    values-b+zh+Hant/ strings（繁体中文）
    values-watch/ dimens styles（手表尺寸与字号）
    values-night/ colors styles
    color/ 选择器
    anim/ 底部抽屉动画
  native/lspguard.c
  stubs/de/robv/android/xposed/ 编译期 Xposed API 桩（不打进 APK）
  tools/add_dex.py
  build.bat
```

---

## 7. 编译、静态与模拟器校验

- `aapt2 link` 通过；所有 `R.*` 引用可解析。
- `javac` 通过；`d8` 生成 `classes.dex`。
- APK 内确认包含：
  - `classes.dex`
  - `assets/xposed_init` → `com.xiaofiovo.lspguard.ModuleEntry`
  - `AndroidManifest.xml` 中 `xposedmodule=true`、`xposedminversion=82`、`xposeddescription`
- DEX 中确认：
  - 存在 `Lcom/xiaofiovo/lspguard/ModuleEntry;`
  - 存在 `LooperGuard` / `GuardHandler` / `StartupGuard` / `ExitGuard` / `GuardProvider`
  - 不存在 `de.robv.android.xposed` 的桩类定义（只引用，不打包）
- `apksigner verify`：v2 / v3 通过（自签名证书，属正常）。
- 已在模拟器上通过 LSPatch 嵌入实测，结果见第 8 节。

---

## 8. 模拟器实测（LSPatch）

环境：

- 设备：`127.0.0.1:16384`（MuMu 5.0，Android 12，x86_64）
- 测试时用 LSPatch 0.6 CLI 把 `LSPGuard.apk` 嵌入闪退实验室（测试应用）和自建 `com.lspguard.test` 测试台
- 模拟器后来也装了 Magisk + LSPosed Manager；模块已能被 LSPosed 识别为 1.3.2，但本表结果来自 LSPatch 真实进程内测试
- LSPatch 只是测试壳；真实 LSPosed 的加载路径不同

实测结果：

| 测试 | 结果 |
|---|---|
| ① Java 崩溃 RuntimeException | **拦截成功**，进程存活，记录页出现完整堆栈 |
| ② NullPointerException | **拦截成功**，进程存活 |
| ③ StackOverflowError | **拦截成功**，进程存活 |
| ④ OutOfMemoryError | `LooperGuard` 捕获到并记录；但系统在内存压力下仍可能杀进程，属尽力而为 |
| ⑤ 主线程阻塞 → ANR | 不处理；这是 ANR，不是崩溃 |
| ⑥ Process.killProcess / System.exit | **拦截成功**，记录页出现“退出”记录 |
| ⑦ native SIGSEGV | native 信号处理器已打包；`siglongjmp` 恢复实测会让 ART 主线程卡死，因此 **默认关闭**，关闭时按系统逻辑退出 |
| ⑧ 后台线程未捕获异常 | **拦截成功**，`Thread.dispatchUncaughtException` 记录后进程存活（测试台记录 `java.lang.RuntimeException: test thread crash`） |
| ⑨ finish + exit(0) / finishAndRemoveTask | **拦截成功**，记录页出现“退出 / 界面退出”，进程存活 |
| ⑩ 通知 | **成功**，通知栏出现“拦截到崩溃 / 拦截到退出”，点击可进模块 UI |
| ⑪ 通知节流 | **成功**，同一进程 1.15 秒内写入两条记录，只收到 1 条通知；记录仍完整入库 |
| ⑫ 分类筛选 | **成功**，记录页“崩溃”筛选只显示 CRASH 记录 |
| ⑬ 应用页 | **成功**，按 A-Z 分组，拉丁名在前、中文名归入 `#`；点击应用进入该应用记录 |
| ⑭ 设置页 | **成功**，防护开关、实验性弹窗、语言、颜色、关于均可操作 |
| ⑮ 语言切换 | **成功**，跟随系统 / 繁体 / 简体 / 英语切换后立即重建界面并保持设置页 |
| ⑯ 颜色设置 | **成功**，默认、预设、自定义色相/饱和度应用后导航、开关、芯片、按钮同步变色 |
| ⑰ 静默守护 | **成功**，点击后防护保持开启、通知关闭，按钮变为“静默守护已开启”；再次点击恢复通知 |
| ⑱ 平板布局 | **成功**，`smallestScreenWidthDp >= 600` 时内容限宽 840dp 居中 |
| ⑲ 手表布局 | **成功**，454×454 @320 圆屏与方屏模拟下使用横向页签、紧凑卡片和可滚动页面 |

UI 实测：

- 首页、记录页、应用页、作用域页、设置页、记录详情抽屉均正常渲染
- 浅色 / 深色模式正常
- 底部导航五个槽位在 360dp 宽度下不拥挤
- 首页静默守护按钮在浅色 / 深色下图标与文字对比正常
- 平板与手表（圆屏 / 方屏）页面可滚动、无崩溃
- 作用域页能显示实际加载过的应用和加载次数
- 记录页可按 8 类筛选，应用筛选条可一键查看全部
- 应用页显示图标、包名、分类计数与总次数
- 详情可复制堆栈

> 测试期间发现并修复：
> - LSPatch 下 `AndroidAppHelper.currentApplication()` 返回 null，导致记录写不进 UI。已在 `Reporter.safeContext()` 增加 `Application.attach` 捕获 + `ActivityThread.currentApplication()` 反射兜底。
> - 上报改为后台线程，避免 Provider 慢时阻塞崩溃现场。
> - native `sigsetjmp` 必须在一个仍然存活的 native 帧里，改用 `runProtected(Runnable)` 包住受保护代码；但 ART 主线程上 `siglongjmp` 仍可能死锁，因此 native 恢复默认关闭。

---

## 9. 已知环境问题：LSPosed/Kitsune + Vector 加载崩溃

在 `emulator-5554` 的 **Kitsune System Mode + NeoZygisk + Vector** 环境里，启用本模块后，被作用域的 App（如闪退实验室）一启动就 native 崩溃：

```
Fatal signal 11 (SIGSEGV), code 2 (SEGV_ACCERR)
#01 art::ClassLinker::VerifyClass(...)
#03 art::ClassLinker::InitializeClass(...)
```

隔离结果：

- 崩溃发生在 `VectorLegacyBridge: Loading class com.xiaofiovo.lspguard.ModuleEntry` 之后、`handleLoadPackage` 之前
- 把入口改成**只打一行日志的最小模块**，仍然在同一地址崩溃
- 在 LSPosed 里**关闭模块**，闪退实验室立刻恢复正常
- 同一个 APK 用 LSPatch 嵌入时，Java/线程/退出/通知测试全部通过

结论：这是这套 **Vector legacy 模块加载器 + ART 校验器**的兼容性崩溃，不是模块 Hook 逻辑或目标 App 的问题。当前模拟器上模块已安装但**保持关闭**；需要换加载方式：

1. 用 LSPatch 嵌入目标 APK（已验证可用）
2. 换标准 LSPosed（不走 Vector/Kitsune System Mode），或升级/重装 Kitsune + Vector
3. 清理 LSPosed 的 oat/cache 后重启再试（需要 root）
4. 暂时保持模块关闭，App 可正常打开

---

## 10. 免责声明

本模块用于**调试、取证和个人设备上的容错**。吞异常不是修复 bug，可能掩盖真正的问题；请优先定位并修复原始崩溃。请勿用于绕过应用的安全机制、破解付费功能或违反当地法律法规。

---

## 11. 许可证

[MIT License](LICENSE) © 2026 XiaoFiOvO
