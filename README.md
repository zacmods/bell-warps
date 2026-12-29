# Bell Warps

By **ZacMods**. A mod for Minecraft Java Edition 26.1, 26.1.1 or 26.1.2, for Fabric, NeoForge and Forge, that turns bells into warp points.

## How it plays

- **Ring a bell** (right-click it) to remember it. You'll see "New warp point discovered" in chat. The bell rings as normal.
- **Sneak + right-click a bell**, or press **B** (rebindable under Controls → Bell Warps), to open the warp menu.
- The menu lists every bell you've rung, with how far away each one is (or which dimension it's in). Each row has:
  - **Warp**: teleports you next to that bell, facing it. It shows "Here" for the bell you're standing at.
  - **Rename**: type a new name (up to 32 characters), then press Save.
  - **X**: forget the bell. Click it a second time ("Sure?") to confirm.
- Each player has their own list. It is saved in the world's data folder (not in player files) and you keep it when you die.
- If a bell has been broken, warping to it removes it from your list and tells you.
- You always land on solid ground with two blocks of headroom, and never in lava, fire or water.

Bells can't be crafted, so in survival nearly every bell you find will be a village bell.

## Server config

`config/bellwarps.json` is created on first launch:

| Setting | Default | What it does |
|---|---|---|
| `cooldownSeconds` | `5` | Wait time between warps. `0` turns it off. |
| `allowRemoteMenu` | `true` | If `false`, players must stand near one of their own bells to warp (bell-to-bell travel only). |
| `allowCrossDimension` | `true` | If `false`, players can only warp within their current dimension. |
| `maxWarps` | `50` | Most bells one player can remember. |

## Requirements

- Minecraft Java 26.1, 26.1.1 or 26.1.2, and Java 25
- One of:
  - **Fabric:** Fabric Loader 0.18.4+ and [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) 0.145.1+26.1 or newer
  - **NeoForge:** NeoForge 26.1.2.71 or newer (Minecraft 26.1.2 only)
  - **Forge:** Forge 64.1.0 or newer (Minecraft 26.1.2 only)

The mod must be installed on **both** the client and the server (or just the client in singleplayer).

## Building

You need JDK 25. From this folder run:

```
./gradlew build             # Fabric and NeoForge
./gradlew -p forge build    # Forge (a separate build, so the loaders' build tools don't clash)
```

On Windows use `gradlew.bat` instead of `./gradlew`. The jars are written to:

- `fabric/build/libs/bell-warps-fabric-1.0.0+26.1.jar`
- `neoforge/build/libs/bell-warps-neoforge-1.0.0+26.1.jar`
- `forge/build/libs/bell-warps-forge-1.0.0+26.1.jar`

Ignore the `-sources` jars. GitHub builds all three on every push and offers them as one download.

## Project layout

```
common/       Shared code and assets, compiled into every loader's jar
  src/main/java/com/zacmods/bellwarps/
    BellWarps.java            Server logic: bell clicks, packet handlers
    BellWarp.java             One saved bell (dimension, position, name) and its codecs
    BellWarpsData.java        Every player's bell list, saved with the world
    WarpTeleporter.java       Teleporting, safe-spot search, cooldowns
    BellWarpsConfig.java      config/bellwarps.json
    network/BellWarpsPayloads.java   All client/server packets
    platform/                 The small interface each loader fills in
    client/BellWarpsClient.java      Key, warp list, client-side bell click
    client/BellWarpScreen.java       The warp menu
fabric/       Fabric entry points, fabric.mod.json
neoforge/     NeoForge entry points, neoforge.mods.toml
forge/        Forge entry points, mods.toml (separate Gradle build)
```

## License

MIT. Copyright (c) 2026 ZacMods.
