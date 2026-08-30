# Death with Wings

Military drones, aircraft, an isometric tactical map, remote strikes, and war-themed progression for Minecraft.

[English](#english) · [中文](#中文说明)

## Compatibility and download

| Minecraft | Loader | Java | Version |
|---|---|---|---|
| 1.20.1 | Forge 47.4.23 | 17 | `v20.1.0-forge` |

Download: [`death-with-wings-20.1.0-MC1.20.1-Forge47.4.23.jar`](releases/v20.1.0/death-with-wings-20.1.0-MC1.20.1-Forge47.4.23.jar)

> The 1.20.1 and 1.21.1 builds are not world- or network-compatible. Do not downgrade a world opened in Minecraft 1.21.1.

# English

## Remote-Control Helmets

The remote-control helmet is available as a standalone item and in seven variants corresponding to vanilla helmets. Combine the standalone item with any vanilla helmet, including the Turtle Shell, to craft the matching integrated version. While worn, it shows coordinates and biome on the HUD, and scans a living entity in the player's line of sight to show equipment, durability, enchantments, and active effects.

## “Vampire” Drone

While wearing any remote-control helmet, right-click the heavy bomber drone to control it. Use `Space`/`Shift` to ascend/descend, `W/S/A/D` to move, the mouse to aim, left click to drop a payload, `Tab` to switch bombs and propaganda, and `O` to exit after landing. It carries four bombs or ten propaganda materials. Right-click with bombs to reload, use a Drone Repair Kit to repair it, or remove the helmet and empty-hand right-click to recover it.

## FPV Drone

Wear a remote-control helmet and right-click with the FPV drone to launch it. Steer with the mouse. Base speed is 1; hold `W` for 1.5 speed at twice the battery drain. Collision or an empty battery causes an explosion.

## “TOLOKA” UUV

Deploy it only on or inside still water and right-click to control it. Use `Shift` to dive, `Space` to surface, `W/S` to move, `A/D` to turn, the mouse to look, and hold left click to self-destruct. The Lava Submersible works in water and lava with identical controls; craft it from seven Fire Resistance Potions, one Totem of Undying, and one regular “TOLOKA”.

## MiG-29

Right-click to pilot. `U` starts/stops the engine, `W/S` accelerates/decelerates, `Space` fires a missile, `Numpad 5/8` controls pitch, `Numpad 4/6` roll, `A/D` yaw, and `G` landing gear. Gain speed and raise the nose to take off. Lower the gear before landing and stop the engine before leaving. Unsafe landings or moving collisions cause a crash. Right-click with an aircraft missile to reload.

## Invaders and Freedom Fighters

Invaders are always hostile, have 20 health and 5 armor, and carry an AK-47. They begin spawning in most plains and forests after a player obtains a remote-control helmet, with twice the normal group size in Sunflower Plains. Killing one awards one point but no item drop.

Dropping propaganda near an invader may convert it into a freedom fighter. One nearby invader halves the chance; two or more prevent conversion. Use an Intercom and `Tab` to select:

- **Follow:** right-click a fighter to follow you.
- **Guard:** right-click to hold its position.
- **March:** select a fighter, then right-click a full block surface to set its destination.
- **Assembly March:** right-click a full block surface to send all nearby fighters there.

Freedom fighters attack player-hostile mobs. Feed them to restore hunger and enable healing. Right-click with armor to equip it; empty-hand right-click to retrieve it. Every ten hostile kills grants a level:

- **I:** 1.25× damage, Speed I, Health Boost I, Resistance I.
- **II:** 1.5× damage, Speed I, Health Boost II, Resistance II, Regeneration I.
- **III:** 2× damage, Speed II, Health Boost III, Resistance III, Regeneration II, Fire Resistance, Water Breathing, Slow Falling.

## Tryzub and AK-47

Tryzub's melee and thrown attacks ignore armor and deal 10 damage. Normal attacks consume no durability; it returns like Loyalty and cannot be enchanted. It prevents fatal damage five times, including `/kill` and void damage, granting 60 seconds of Fire Resistance, Regeneration III and Absorption V, plus 30 seconds of Resistance V and Speed II. Craft it with five Totems of Undying, three Enchanted Golden Apples, and a completely unused trident.

Combine Tryzub with one sheet of paper to craft the **Tryzub Emblem Banner Pattern**. Use it in a loom with any banner and dye like a vanilla banner-pattern item; banners carrying the emblem can also be applied to shields.

The AK-47 cannot be crafted. `Tab` switches semi/full-auto and `R` reloads. An invader discards its gun and flees when ammunition runs out; this is the only Survival acquisition method.

## Applications

Press `M` to open Applications. **Army** sells most mod items for kill points or money and unlocks reconnaissance/remote strikes. **Nomobank** provides fundraisers whose waiting time grows exponentially with the amount. Cancelling or completing one starts a three in-game-day cooldown. Players also receive `10000₴` daily.

## Isometric Map and Remote Strikes

Unlock **Reconnaissance and Remote Strikes** in Army to show the minimap. `Z` zooms; `I` opens the large map; middle-button dragging rotates it. Select a block and right-click to purchase an artillery, missile, or MLRS strike, or call a MiG-29—the only Survival acquisition method.

The live map normally updates at about 20 FPS. Video Settings provide a roughly 5 FPS mode or disable it entirely; disabling it also disables strikes. Another option prevents blocks destroyed by remote strikes from dropping items. On this 1.20.1 port, controlling any drone or piloting the MiG-29 forcibly hides the minimap and blocks `I`.

## Advancements, game rules, and commands

The mod adds 12 advancements.

| Rule (default `false`) | Effect when enabled |
|---|---|
| `invincibleDrone` | Drones are invincible. |
| `infiniteBombs` | “Vampire” payload is not consumed. |
| `infinitePower` | FPV drones fly indefinitely. |
| `fasterFPV` | FPV maximum speed becomes 3; requires `infinitePower`. |
| `infiniteMissiles` | MiG-29 missiles are unlimited. |

- `/addpoint <targets> <count>` — add points.
- `/addmoney <targets> <count>` — add money.

# 中文说明

## 遥控头盔

遥控头盔分为独立版及对应七种原版头盔的一体版。独立版可与任意原版头盔（包括海龟壳）合成。佩戴后 HUD 会显示坐标与群系；看向生物时还能显示其装备、耐久、附魔和状态效果。

## “吸血鬼”无人机

佩戴遥控头盔后右键进入操控。用 `空格/Shift` 升降，`W/S/A/D` 移动，鼠标控制视角，左键投放载荷，`Tab` 切换炸弹与宣传资料，降落后按 `O` 退出。最多携带四枚炸弹或十份宣传资料；手持炸弹右键补充弹药，维修套件修复，取下头盔后空手右键回收。

## FPV 与“TOLOKA”

佩戴遥控头盔手持 FPV 右键释放，以鼠标转向。基础速度 1，按住 `W` 加速至 1.5，但耗电翻倍；碰撞或断电会爆炸。

“TOLOKA”只能部署在静止水源表面或内部。用 `Shift` 下潜、`空格` 上浮、`W/S` 前后移动、`A/D` 转向，长按左键自毁。熔岩版可在水和熔岩中使用，由七瓶抗火药水、一个不死图腾和普通版合成。

## 米格-29

右键驾驶；`U` 启停发动机，`W/S` 加减速，`空格` 发射导弹，`小键盘 5/8` 控制俯仰，`小键盘 4/6` 控制滚转，`A/D` 控制偏航，`G` 收放起落架。达到速度后抬头起飞；降落前必须放下起落架，离开前必须关闭发动机。不安全降落或移动碰撞会坠毁。手持导弹右键补充弹药。

## 侵略者与自由战士

侵略者拥有 20 点生命、5 点护甲和 AK-47。玩家获得遥控头盔后才会在多数平原与森林生成，向日葵平原数量翻倍。击杀可得一点积分但不掉落物品。

宣传资料有概率将侵略者转化为自由战士；附近另有一个侵略者时概率减半，两个及以上时无法转化。对讲机按 `Tab` 切换跟随、驻守、行军和集结行军。自由战士会攻击敌对生物；喂食可恢复饱食度并促使回血，也可穿戴和取回护甲。每击杀十个敌对生物升级：

- **一级：**1.25 倍伤害、迅捷 I、生命提升 I、抗性提升 I。
- **二级：**1.5 倍伤害、迅捷 I、生命提升 II、抗性提升 II、生命恢复 I。
- **三级：**2 倍伤害、迅捷 II、生命提升 III、抗性提升 III、生命恢复 II、抗火、水下呼吸、缓降。

## Tryzub 与 AK-47

Tryzub 的近战和投掷攻击无视护甲并造成 10 点伤害，普通攻击不损耗耐久，自带类似忠诚的返回效果且无法附魔。它可抵挡五次致命伤害（包括 `/kill` 与虚空），并给予 60 秒抗火、生命恢复 III、伤害吸收 V，以及 30 秒抗性提升 V、迅捷 II。使用五个不死图腾、三个附魔金苹果和完全未使用的满耐久三叉戟合成。

将 Tryzub 与一张纸合成，可获得**Tryzub徽标旗帜图案**。它可像原版旗帜图案物品一样在织布机中与任意旗帜、染料搭配使用；带有该徽标的旗帜也可继续用于制作对应盾牌。

AK-47 无法合成；`Tab` 切换单发/连发，`R` 装弹。侵略者耗尽弹药后会丢枪逃跑，这是生存模式唯一获取方式。

## 应用程序、地图与远程打击

按 `M` 打开应用程序。**Army** 可用积分或金钱购买物品并解锁侦察/远程打击；**Nomobank** 可发起筹款，等待时间随金额呈指数增长，完成或取消后均冷却三个游戏日；每日收入为 `10000₴`。

解锁侦察及远程打击后显示小地图。`Z` 缩放，`I` 打开大地图，按住鼠标中键拖动可旋转。选中方块右键可调用火炮、导弹、多管火箭打击或米格-29；这是生存模式获取米格-29的唯一方式。

地图默认约 20 FPS 实时更新。视频设置中可选择约 5 FPS、关闭地图（同时关闭远程打击），或让打击摧毁的方块不掉落。在本 1.20.1 移植版中，操控任意无人机或驾驶米格-29时会强制隐藏小地图并禁止按 `I` 打开大地图。

## 进度、游戏规则与指令

模组添加了 12 个全新进度。

| 规则（默认均为 `false`） | 启用效果 |
|---|---|
| `invincibleDrone` | 无人机无敌。 |
| `infiniteBombs` | “吸血鬼”投弹不消耗载弹。 |
| `infinitePower` | FPV 无限飞行。 |
| `fasterFPV` | FPV 最高速度提升至 3，要求 `infinitePower`。 |
| `infiniteMissiles` | 米格-29无限发射导弹。 |

- `/addpoint <targets> <count>`：增加指定玩家的积分。
- `/addmoney <targets> <count>`：增加指定玩家的金钱。

## 1.20.1 port notes / 移植说明

This port retains the real-time map and remote strikes, pause-time drone-audio isolation, and a mod-owned seven-frame replacement for Minecraft 1.21's `small_gust` particle. Breeze and Bogged targeting entries are absent because those mobs do not exist in 1.20.1.

本移植保留实时地图、远程打击与暂停时的无人机音频隔离，并用模组自有七帧动画替代 1.21 的 `small_gust` 粒子。由于 1.20.1 不存在 Breeze 和 Bogged，对应目标条目不包含在此版本中。

## Build / 构建

Requires Java 17 / 需要 Java 17：

```powershell
.\gradlew.bat build
```

Output / 输出：`build/libs/death-with-wings-20.1.0.jar`

## Feedback and credits / 反馈与致谢

Use [GitHub Issues](issues) for reports and suggestions. All rights reserved. / 请通过 [GitHub Issues](issues) 报告问题或提出建议。保留所有权利。

Created by **Tryzub**, with assistance from **Codex**.
