# 圣诞雪屋 · 午夜玩具奇境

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
