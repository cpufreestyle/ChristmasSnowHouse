# 圣诞雪屋 · Christmas Snow House

[星鲸完整演示版 · 构建、投星板与录制说明](docs/PICO-STAR-DEMO.md)（可选参数 `-PstarDemo=true`，默认仍为三路投星）

PICO × TRAE「圣诞空间奇境」Vibe Coding 空间作品征集赛参赛作品。

一棵悬浮在真实房间里的微缩圣诞树，树下围着六个礼物盒。注视或点按礼物即可拆开，弹出 80 年代复古机甲玩具，并浮出一句圣诞祝福。主参赛包为 **MR**，扩展包为 **VR**。

## 作品亮点

- **MR 虚实同框**：主包运行于 PICO Volumetric WindowContainer / Shared Space，真实环境透出，雪屋悬浮在空间中。
- **无手柄主交互**：注视 dwell（约 0.9 秒）或点按拆礼物；Quest 3 无眼动追踪时使用头显中心射线注视。
- **拆礼物彩蛋**：六个礼物各藏一个重新生成的 80 年代复古机甲玩具，拆开后从盒子附近升起、放大并缓慢旋转；机甲正面朝向用户，颜色取对应礼物色并提亮。
- **VR 菜单与拖动**：Unity / Tuanjie 扩展包按手柄 B / Y 打开世界空间菜单，注视选项 0.65 秒确认；拆出玩具后，可用拇指 + 食指捏合，或手柄握持 / 扳机，把玩具拉到眼前舒适高度并拖动。
- **沉静感优先**：半透明 HUD、场景内反馈、不打断式面板；Unity 扩展包使用三层粒子增强飘雪。
- **双端一致**：同一套礼物布局、六句祝福和交互节奏，分别用 PICO Spatial SDK 与 Unity OpenXR 实现。

## 双端结构

| | 主参赛包 | 扩展包 |
| --- | --- | --- |
| 目录 | `app/` | `christmas-xr/` |
| 技术 | PICO Spatial SDK 6.3.4（Kotlin + Compose + Spatial ECS） | Unity OpenXR 1.14.0 / Tuanjie 2022.3.62t15（C#） |
| 形态 | **MR**：Volumetric WindowContainer，Shared Space，真实环境透出 | **VR**：纯色背景，全虚拟沉浸 |
| 包名 | `com.trae.pico.christmas` | `com.trae.christmasxr` |
| 产物 | `app-debug.apk`（约 52 MB，6 个 GLB 共约 17 MB） | `ChristmasSnowHouse.apk`（约 46 MB，6 个 FBX 共约 2.5 MB） |
| 验证 | PICO 模拟器 BreathPlanet_AVD；6 个 GLB 已打入 APK | Quest 3 真机复验通过（机甲朝向 / B/Y 菜单 / 捏合与手柄拖动）；圣诞树材质定稿 |

## 仓库结构

```text
.
├── app/                                  # PICO Spatial 主参赛包（MR）
│   ├── src/main/java/com/trae/pico/christmas/
│   │   ├── Main.kt                       # DefaultWindowContainer（MR 容器）
│   │   ├── content/ChristmasScene.kt      # 场景、礼物、雪花、玩具动画
│   │   └── content/HomeVolume.kt          # HUD、玩法说明、心愿单
│   ├── src/main/assets/models/            # 6 个玩具 GLB
│   └── src/main/AndroidManifest.xml       # Volumetric WindowContainer 配置
├── christmas-xr/                         # Unity OpenXR 扩展包（VR）
│   ├── Assets/Scripts/                    # 运行时脚本（含 VR 菜单与捏合拖动）
│   ├── Assets/Editor/                     # 批处理构建与清单注入
│   ├── Assets/Resources/Toys/             # 6 个玩具 FBX
│   ├── Assets/Resources/                  # AI 圣诞树模型
│   └── Assets/link.xml                    # IL2CPP 裁剪保护
└── 圣诞雪屋-策划书.md                     # 完整策划案、报名信息与风险待办
```

## 构建

### PICO Spatial 主包

```bash
./gradlew compileDebugKotlin
./gradlew assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

确认 GLB 已原样打入 APK：

```bash
unzip -l app/build/outputs/apk/debug/app-debug.apk | grep "assets/models"
```

### Unity / Tuanjie VR 扩展包

使用本机 Tuanjie 批处理构建：

```bash
"/Applications/Tuanjie/Hub/Editor/2022.3.62t15/Tuanjie.app/Contents/MacOS/Tuanjie" \
  -batchmode -quit \
  -projectPath christmas-xr \
  -buildTarget Android \
  -executeMethod ProjectBuilder.ConfigureAndBuild \
  -logFile /tmp/christmas-xr-build.log
```

产物：`christmas-xr/Builds/ChristmasSnowHouse.apk`

## 资产说明

- 圣诞树与 6 个玩具均由 V2Fun 文生 3D API 生成。
- 圣诞树材质定稿：Unity 侧统一为 `Unlit/Texture` + 原色贴图（轻微提亮 1.02），忽略场景光照；离线按 Unlit 渲染核验，与扁平卡通场景一致，不再采用重生成备选方案。
- 首版玩具模型经离线渲染确认是坏网格（碎片状），已废弃；新版 6 个完整机甲重新生成并逐个渲染检查通过。
- 玩具在 Blender 中抽减到约 4000 面，贴图压缩到 1024px；PICO 侧 6 个 GLB 保留贴图，共约 17 MB。
- Unity 侧导出 FBX，6 个模型共约 2.5 MB；运行时用对应礼物色的亮色 Unlit 材质覆盖，并面向头显当前位置。
- 玩具为 **致敬向同人造型，非官方授权角色**。公开传播时统一使用「80 年代复古机甲玩具」表述，避免直接使用具体 IP 名称。

## 当前验证状态

- PICO Spatial 版：PICO 模拟器已跑通；APK 中 6 个 GLB 打包确认通过。
- Unity / Quest 3 版：2026-12-15 真机复验通过——机甲朝向、手柄 B / Y 菜单开关、拇指 + 食指捏合与手柄握持 / 扳机拖动均正常，缩放已修正。
- 圣诞树材质已定稿：`Unlit/Texture` 原色贴图，离线渲染核验通过，与场景平涂风格一致。
- 已知遗留：6 个机甲模型在真机上呈单色，需后续修复材质以还原礼物色。
- 待办：连接 PICO 真机后验证 Spatial 版玩具加载与弹出动画；补录作品演示视频（作品页版 + 社媒竖版）；上架 PICO Vibe Lab。

## 安全提醒

制作过程中曾在对话中暴露过 GitHub 个人访问令牌与 V2Fun API Key。仓库本身不包含这些凭据；如相关密钥仍然有效，请立即吊销并重新生成。

## 赛事信息

- 赛事：PICO × TRAE「圣诞空间奇境」Vibe Coding 空间作品征集赛
- 话题：`#PICO×TRAE 圣诞空间奇境#`
- 主仓库：https://github.com/cpufreestyle/ChristmasSnowHouse
- 详细策划：[圣诞雪屋-策划书.md](./圣诞雪屋-策划书.md)

---

## 协作者扩展：午夜玩具奇境（PICO 主包当前版本）

> 由协作者 hhhh124hhhh 通过 PR #1 合并。`app/` 当前激活的场景为「午夜玩具奇境」；原「圣诞雪屋」MR 场景保留在 `SnowHouseScene.kt`，如需切换可在 `Main.kt` 中改用 `SnowHouseScene`。


[观看 32 秒竖屏演示](demo/guide.mp4?raw=true) · PICO 模拟器录制，使用模拟客厅和合成手势。背景音乐《星尘奇境》由本地 ACE-Step 生成。

## PICO 应用

在仓库根目录配置 Android SDK 35、JDK 17 和项目所需的 PICO Spatial SDK 依赖。在 Windows PowerShell 中运行以下命令。

```powershell
.\gradlew.bat :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.trae.pico.christmas/.platform.LaunchActivity
```

允许手部追踪。面向红色礼盒，等光环亮满，再捏住左右金环向外拉。开盒时开始播放配乐。跟随示范手捏住星星，抬手松开。首次抓星开启 45 秒挑战，双手可同时投掷。星鲸每波绕场一次，连续投喂会唤醒雪屋、火车和发条机器人。

### PICO 模拟器

在 PICO Emulator 6.3.0 中开启本地 Test Server 和 UI 控制，选择眼手模式（eye_hand）。准备带 Tk 的 Python 3。将环境变量 `PICO_TEST_CLIENT` 指向包含模拟器 client.py 的目录。模拟器使用 80° 视场、右眼视角，手势坐标按该配置校准。

```powershell
python scripts/throwpad.py
```

等光环亮满后，点击投星板顶部的拉开礼盒按钮。看到星鲸后，从投星板左手、双手或右手的星星向上拖动约 150 像素并松开。每次松开会发送一组完整的模拟手势。模拟器窗口本身的鼠标点击不会触发捏合。

## 网页试玩

在仓库根目录运行 `python -m http.server 8000 --bind 127.0.0.1 --directory web`，打开 [本机试玩页](http://127.0.0.1:8000/forge.html)。也可以用 Python 3 生成单文件离线版。

```powershell
python -X utf8 scripts/bundle-forge.py
```

打开 `release/Guide/Toyverse.html`，点开礼盒，按住星星向上拖动再松开。右上角可静音。网页版使用鼠标或触屏，采用星空背景。PICO 版使用头部朝向和手势追踪。

## 验证范围

PICO 版已在模拟器测试。真机透视、手势精度和性能仍需验证。轨道阴影与车灯是虚拟效果，未实现真实家具的扫描与遮挡。本次改动不涉及 christmas-xr 下的 Unity 工程。
