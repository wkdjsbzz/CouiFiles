# CouiFiles

一个用 **COUI 17**（ColorOS 17 风格的 Compose Multiplatform 组件库）写的 Android 文件管理器。
纯 Compose 实现，没有 XML 布局、没有 Material 主题。

An Android file manager built entirely with **COUI 17**, the ColorOS 17 Compose component kit.

![screenshot](docs/screenshot.png)

## 功能

- 浏览内部存储，顶栏显示大标题和当前相对路径，返回键逐级回退
- 文件列表：COUI 卡片 + 分隔线，目录优先；按类型显示图标与大小／修改时间
- 排序：名称、大小、修改时间、类型，支持升序／降序，可显示隐藏文件
- 搜索：与顶栏联动的搜索栏（和 ColorOS 设置里的搜索同样的交互），用于过滤当前文件夹
- 文件操作：新建文件夹、重命名、复制、剪切、粘贴、删除、分享、用其他应用打开、属性
- 深浅色跟随系统；顶栏 glow 与毛玻璃对话框（运行时不支持 RuntimeShader 时自动回退为不透明面板）

## 构建

要求：

- JDK 17+
- Android SDK Platform 37（`compileSdk 37`、`targetSdk 36`、`minSdk 33`）
- Gradle 8.11.1、AGP 8.9.1、Kotlin 2.4.10

```bash
# 先在 local.properties 里写 sdk.dir=/path/to/android-sdk
gradle assembleRelease
# 产物：app/build/outputs/apk/release/app-release-unsigned.apk
```

仓库里不含签名密钥，请用自己的 keystore 签名：

```bash
apksigner sign --ks your.keystore --out CouiFiles.apk app-release-unsigned.apk
```

依赖（Maven Central）：

```
io.github.suqi8.coui.kmp:coui-ui-android:2.1.0
io.github.suqi8.coui.kmp:coui-preference-android:2.1.0
io.github.suqi8.coui.kmp:coui-icons-android:2.1.0
io.github.suqi8.coui.kmp:coui-blur-android:2.1.0
```

## 权限

`MANAGE_EXTERNAL_STORAGE`（所有文件访问权限）。首次启动会引导到系统设置里授权，没有它只能看到受限目录。

## 实现要点

- 每个页面都是 `CouiPageScaffold`（`ui/CouiPage.kt`）：折叠大标题、顶栏 glow、页面 backdrop（供对话框和菜单模糊），沿用 COUI 示例的骨架。卡片一律 `Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)`。
- **必须提供 `NavigationEventDispatcherOwner`**：COUI 的 `TopAppBarSearchBar`、对话框等通过 `NavigationBackHandler`（androidx.navigationevent）注册返回键。宿主 Activity 需要往视图树上挂一个 root dispatcher，否则进页面就会抛
  `IllegalStateException: No NavigationEventDispatcher was provided via LocalNavigationEventDispatcherOwner`：

  ```kotlin
  private val navigationOwner = ActivityNavigationOwner(onBackInvokedDispatcher)

  override fun onCreate(savedInstanceState: Bundle?) {
      super.onCreate(savedInstanceState)
      window.decorView.setViewTreeNavigationEventDispatcherOwner(navigationOwner)
      setContent { FileManagerApp() }
  }
  ```

  `ActivityNavigationOwner` 内部：`NavigationEventDispatcher().apply { addInput(OnBackInvokedDefaultInput(dispatcher)) }`，把系统返回键接进这个 dispatcher。
- 大目录按 40 行分块，每块一张 `Card` + `CardListGroup`：既让 `LazyColumn` 保持懒加载，又不破坏圆角和分隔线。
- 行尾「更多」按钮位于页面录制层内部，需要 `LocalCOUIMaterialEffectEnabled provides false`；否则它会自采样页面 backdrop，出现一圈灰底。

## 目录结构

```
app/src/main/java/com/daji/filemgr/
├── MainActivity.kt        # 入口，注册 NavigationEventDispatcherOwner
├── FileManagerApp.kt      # COUITheme + 状态栏图标明暗
├── Fs.kt                  # 目录枚举、排序、复制／移动、格式化
└── ui/
    ├── CouiPage.kt        # 页面骨架（Scaffold / 顶栏 / 滚动）
    ├── CouiBlur.kt        # backdrop 与模糊桥接
    └── BrowserPage.kt     # 浏览器页面、行、菜单、对话框
```

## 许可

MIT，见 [LICENSE](LICENSE)。COUI 组件库版权归其作者所有。
