# Death with Wings — Forge 1.20.1 Port

**Death with Wings** is a Minecraft Forge 1.20.1 mod about military drones and warfare. This source tree is the Java 17 / Forge 47.4.23 backport of the original Minecraft 1.21.1 release.

The in-development 1.0.0 port corrects the 1.20.1 camera-axis conversion used by the live isometric map, halves the rendered width and height of the custom small-gust particle, restores the complete 12-entry advancement tree using the Minecraft 1.20.1 icon/NBT schema, and blocks both map views while controlling a drone or piloting the MiG-29.

It adds remote-control helmets, several controllable drones, a MiG-29 aircraft, remote strike support, invaders, freedom fighters, special weapons, an application-style in-game menu, an isometric tactical map, and related progression/game-rule systems.

## Main features

- Remote-control helmets with a custom HUD.
- Controllable "Vampire" bomber drone.
- FPV drone with battery and impact detonation mechanics.
- "TOLOKA" underwater vehicle and lava submersible variant.
- MiG-29 aircraft with missiles, landing gear, custom flight HUD, and crash logic.
- Invaders and recruitable freedom fighters.
- Intercom commands for freedom fighters.
- AK-47, bombs, propaganda materials, Tryzub, and other military-themed items.
- Army and Nomobank application menus.
- Isometric tactical map and remote strike calls.
- New advancements, game rules, and commands.

## Supported version

- Minecraft: **1.20.1**
- Loader: **Forge 47.4.23 or newer 47.x**
- Java: **17**

The 1.20.1 and 1.21.1 builds are not network-compatible. Do not downgrade a world that has already been opened in Minecraft 1.21.1.

## Port notes

- The remote-control helmet HUD uses Forge 1.20.1 overlays.
- Item data is stored with the 1.20.1 NBT format.
- The live isometric tactical map and remote-strike selection remain available.
- The pause-time drone audio isolation is retained. Its Mixin has separate development and production mapping targets, but the suppression condition is unchanged.
- Minecraft 1.21's `small_gust` particle is replaced by a mod-owned equivalent seven-frame sprite animation.
- Breeze and Bogged targeting entries are absent because those mobs do not exist in Minecraft 1.20.1.

## Build

```powershell
.\gradlew.bat build
```

The built mod jar is generated under:

```text
build/libs/
```

## Manual and validation

The release package contains the English gameplay manual and a Chinese port/validation report. The port has been compiled and reobfuscated successfully, and its client has reached the title screen on Forge 47.4.23. A complete dedicated-server world test still requires the server owner to accept Mojang's EULA.

## Feedback

Please use GitHub Issues to report bugs, request improvements, or discuss balancing.

## Credits

Created by Tryzub with assistance from Codex.
