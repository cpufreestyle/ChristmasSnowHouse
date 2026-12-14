# 圣诞雪屋：星鲸奇遇

版本：星讯三路 1.2。

适用于 PICO Space Pro 全空间手势体验。需 Android 15（API 35）、arm64-v8a、PICO Spatial 运行环境。该调试版使用独立安装标识，与 1.1 及原 PR #1 包并存，最高分也单独保存。不是 Quest 或普通手机 APK。

## 安装和启动

设备已允许调试、电脑能通过 adb 连接时：

```
adb install -r Toyverse-PICO-Routes-1.2-V2Fun-arm64-debug.apk
adb shell am start -n com.trae.pico.christmas.routes/com.trae.pico.christmas.platform.LaunchActivity
```

## 一局怎么玩

身边留出安全的抬手空间，面向礼盒静候光环亮满。左右手分别捏住金环，向两边拉开。鲸岛升起后，任一只手捏住星星即可开始 45 秒挑战。**先捏住，左右移手看光路，再抬手松开。** 不必伸长手臂去够远方的玩具。

| 光路 | 动作 | 命中反馈 |
|---|---|---|
| 中 · 星鲸 | 直接向上抬手松开 | 鲸跃、水纹；从别路返回星鲸，额外 +100 |
| 左 · 列车 | 向左移约一掌再抬手松开 | 小火车疾驰亮灯，连投额外 +50 / +100 / +150，第三档封顶 |
| 右 · 金铃 | 向右移约一掌再抬手松开 | 金铃摇摆，树灯起伏；普通 +50，获得双星奖励的那一颗 +200 |

首次完成三条路线，额外 +300，点亮极光星桥，小列车从桥上穿过。单手可完成；也可以只走一条路，依然能解锁五件礼物和北辰星冠。第三路是额外目标，不是通关门槛。

- 捏住后左右横移 6.2 厘米即换路。三目标以开场朝向为准，位于前方，后两波偏移过大时收回一点。光轨随移动预览，松手时锁定。
- 基础分每颗 100；4 秒内连续投中，倍率最多 5。准确且有足够幅度的神投 +150。双手同时持星、相差不超过 180 毫秒松手且分别命中时，仅后结算的一颗额外 +200。这个基础双星奖励与金铃路线奖励可叠加。
- 前五次成功投递依次唤醒松林和驯鹿、雪屋、列车、发条伙伴、飞天雪橇。之后神投或获双星奖励的星各计一枚碎片，每颗至多一枚。集齐三枚升起北辰星冠。
- 到点停止接收新投掷，先结算在飞星星，再锁定分数和记录。结算约 2 秒后，张开任一只手，再捏住约 1 秒重玩。

## 工程

基于 hhhh124hhhh/ChristmasSnowHouse @ aedc5d563c0dfbca6eb645f997efa22ebffe2892（cpufreestyle/ChristmasSnowHouse PR #1）的 1.1 冻结源码。沿用原作模型及 ACE-Step 生成的《星尘奇境》；列车、金铃和星桥使用 V2Fun 生成的 GLB，已减面、压缩贴图并调整尺寸和朝向。四个提示音由 tools/make_foley.py 合成。tools/make_toys.py 会覆盖这三个模型，仅在需要恢复程序化原型时运行。APK 内已有资源，构建不需要重新生成。此分支只修改原生 PICO 工程；未改动原 PR 的 Unity 工程、网页版或演示素材。

JDK 17，Android SDK / Build Tools 35，Gradle 8.13，PICO Spatial BOM 6.3.4。运行：

```
./gradlew -ProutesPreview=true :app:assembleDebug :app:testDebugUnitTest
```

Windows 使用 gradlew.bat。默认不加 -ProutesPreview=true 时保留原项目包名；需要 x86_64 模拟器版本可另外传 -Pemulator=true。重建包使用本机调试签名，不保证能直接覆盖这里的调试包。不要在没有备份时卸载旧包。

## 验证结果

[预发布版 APK 和模型下载](https://github.com/hhhh124hhhh/ChristmasSnowHouse/releases/tag/pico-v1.2-v2fun-preview)。该标签指向替换模型前的源码，预发布 APK 内的三件模型与本分支一致。

- 34 项 JVM 测试通过（33 项专项测试及 1 项示例测试）。已核对 arm64 调试签名和包内模型。
- PICO Emulator 6.3.0 使用模拟双手拆礼、投星，确认列车和金铃可见，星路 3/3 后星桥出现，单局得分 1950。
- 模拟器中偶发手部追踪中断，过桥小列车会被栏杆和文字部分遮挡。
- 尚未使用头显实测。真实房间中的可读性、手部追踪、声音混合、帧率和发热仍待验证。游戏不包含房间扫描或真实家具遮挡。
