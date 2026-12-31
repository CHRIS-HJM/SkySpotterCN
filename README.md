# 天际雷达 (SkySpotterCN)

为中国航空摄影爱好者（飞友）设计的极简原生 Android 稀有航班雷达。

- **作者**：哈基马
- **问题反馈 QQ**：`1950172140`

## 核心功能

- **极简双主题界面**：Apple 风格极简交互，仅保留「浅色」与「纯黑 OLED 深色」两套主题（支持跟随系统）。
- **稀有度分级雷达**：按稀有度分色标注（金·传说 / 紫·史诗 / 蓝·稀有 / 灰·常规），内置国内常见特殊彩绘与稀有机型库，支持自定义关注注册号/航班号自动置顶。
- **机场雷达与进近看板**：内置 22 个国内及港澳台热门拍机机场，查看预计降落的稀有航班、预计到达时间（ETA）、当前方位/距离/高度与进度。
- **免配置即用 + 进阶扩展**：内置双路 ADS-B 实时源及高德 / Carto / OSM 地图源（自动处理 GCJ-02 纠偏），进阶用户可自由接入自定义 XYZ 瓦片地图与私有 ADS-B 接口。
- **无语音纯音效提醒**：支持分稀有度自定义提醒音效（内置 4 款极简音效 + 本地音频导入）。
- **锁屏实时状态卡片**：后台常驻锁屏通知卡片，直接查看置顶或最近稀有飞机的当前状态与 ETA，支持快捷切换与停止。
- **问题反馈窗口**：在设置页「关于与反馈」中可直接复制 QQ（`1950172140`）、一键复制附带环境信息的反馈模板或拉起 QQ 联系。

## 本地编译（Windows PowerShell）

```powershell
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-21.0.9.10-hotspot"
$env:ANDROID_HOME = "C:\Android\Sdk"
& "C:\Android\gradle\gradle-8.11.1\bin\gradle.bat" assembleDebug --no-daemon
Copy-Item "app\build\outputs\apk\debug\app-debug.apk" "SkySpotterCN-v1.0.0.apk" -Force
```

## Git 更新与推送指引

如需同步到 GitHub / Gitee 等远程仓库，只需关联一次远程地址后即可随时 `git push`：

```powershell
git remote add origin <你的仓库地址.git>
git push -u origin main
```
