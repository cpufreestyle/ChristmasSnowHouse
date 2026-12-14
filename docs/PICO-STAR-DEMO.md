# 星鲸完整演示版

默认构建使用 [三路投星](PICO-STAR-ROUTES.md)。添加 `-PstarDemo=true` 可切换到视频中的自动瞄准模式，松开星星后沿贝塞尔曲线飞向鲸头。两种模式共享入口，独立选择场景和资源。无需重新生成模型、配置 V2FUN 密钥或安装剪辑工具即可构建。

## 在 Windows 上运行

从仓库根目录执行下列 PowerShell 命令。先按主项目说明配置 Android SDK 和 PICO 依赖，启动 PICO 模拟器，再用 `adb devices` 确认序列号。

```powershell
.\gradlew.bat -PstarDemo=true -Pemulator=true :app:assembleDebug :app:testDebugUnitTest
python scripts/demo/verify-apk.py demo
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start -n com.trae.pico.christmas.demo/com.trae.pico.christmas.platform.LaunchActivity
```

演示调试包使用 `com.trae.pico.christmas.demo`，可与默认版本并存。真机调试省略 `-Pemulator=true`。两种构建共用 APK 输出路径，切换前请先安装或另存。正式构建沿用主包名，不包含调试广播接收器。

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
python scripts/demo/verify-apk.py routes
```

## 完整一局

1. 首次运行允许手部追踪，对准礼盒等光环亮满。双手捏住金环并向外拉，观察暖光增强、盒身震颤和金色星尘。
2. 捏住金星，上抬至少 2 厘米后松开。第一颗星开始计时，45 秒共三波。双手同时投喂可触发双星连击。
3. 观察松林、雪屋、列车、机器人与雪橇依次出现。第 4 次命中时，机器人在轨道左下外侧用 0.6 秒弹出。检查星鲸返场时的间距，以及摆尾时鲸背的稳定性。

## 调试与录制

安装 Python 3 和 Tk，设置 `PICO_TEST_CLIENT` 为模拟器提供的 `emulator-test-server-client` 目录。使用手势前，开启模拟器测试服务和眼手模式。默认设备为 `emulator-5554`。预览命令可通过 `PICO_EMULATOR` 指定其他序列号。

```powershell
python scripts/demo/throwpad.py
python scripts/demo/throwpad.py --preview 2
```

投星板窗口获得焦点时，按 1 重新开盒，按 2 投喂并亮灯，按 3 触发双星。预览局不写最高分。命令行预览只需要 ADB。手势测试可点击投星板顶部拉环按钮，随后在左、双、右三个区域上划约 30 像素。

以下命令在礼盒就绪时执行。剪辑使用 FFmpeg、NumPy、Pillow 和 Windows 字体。录屏输出到 `logs/`，剪辑输出到 `release/`。剪辑时间、音效和结算文字按原录制局编排，换局后请核对实际命中节点和分数。音乐与铃声为视频后期混音。

```powershell
python scripts/demo/capture-bili.py (Get-Command adb).Source
python scripts/demo/bili.py
python scripts/demo/bili-cover.py
# 另起一局录制竖屏版
python scripts/demo/capture-dust.py (Get-Command adb).Source gold
python scripts/demo/cut-stardust.py
```

## 资源和参数

- `app/src/starDemo/java/com/trae/pico/christmas/content/demo/StarDemoScene.kt` 包含抓取范围、抬手阈值、飞行时间、光照、粒子和机器人机位。演示专用资源位于 `app/src/starDemo/assets`，灯光贴片、接触阴影和配乐复用 main 资源。
- `scripts/demo/swim.cjs` 顶部可以调整 swimSpeed、tailAmplitude 和 maskStart。用 Node.js 安装 @gltf-transform/core 4.x 后执行 `node scripts/demo/swim.cjs` 和 `node scripts/demo/check-rig.cjs`，再重新构建。生成机器人光环的 robot-halo.cjs 还需要 sharp。
- `pico-look.py` 和 `pico_lighting.py` 处理材质与反射探针，`stardust.py` 生成两套暖金粒子，依赖 NumPy、Pillow、trimesh。修改生成器前建议先记录资源差异。
- 礼盒参考图在 `art/gift-v2/reference.png`。仅在需要重新生成时使用 `node scripts/demo/gift-v2.mjs`，它会把参考图发送至 V2Fun，读取环境变量 V2FUN_API_KEY 并可能消耗额度。也可自行提供 `art/gift-v2/gift.glb`。从根目录用 Blender 4.3 后台运行 bake-gift.py，再用安装了 OpenCV 和 NumPy 的 Python 运行 pack-gift.py。任务编号和高模仅保存在本地。
