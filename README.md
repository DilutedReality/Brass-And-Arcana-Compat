<p align="center"><img src="docs/logo.png" width="160" alt=""></p>

# Brass & Arcana: Compat Fixes

**Download:** [CurseForge](https://www.curseforge.com/minecraft/mc-mods/brass-arcana-compat-fixes)

**Fixes for mods that don't work well together, made for the Brass & Arcana modpack.**

Big modpacks run into crashes, error floods and odd behaviour that only happen when two mods meet. This mod fixes the ones the Brass & Arcana pack and its sister pack ran into, from server crashes on Sable ships to fishing bobbers pushed away by Create: Atmospherics' waves. Every fix only acts when the mod it is for is installed, so it can go into any pack that has some of these mods.

## Crashes and errors fixed
- **Sable:** mobs and projectiles with missing collision data no longer crash the server.
- **Loconautics:** right-clicking blocks works on dedicated servers again.
- **Distant Horizons with Chunky:** no "Chunky is not loaded" crash when creating or loading a world.
- **PneumaticCraft's wrench** on a Create belt, the **Ars Elemental Rainbow Prism Lens** and far-away shots with **TaCZ Tactical Breaching** no longer close the game.
- **Create: Renxin** no longer stops a dedicated server at startup.
- **Three add-on hooks written for another version** of the mod they patch are skipped instead of stopping the game: TACZ-addon's Gun Smith Table hook, and Fracture Point 3.0.0-PT2's gun-HUD ammo count and JEI category order. Only what those hooks add is lost; the rest of each mod keeps working. This needs MixinSquared.
- **PneumaticCraft oil lakes** no longer break Distant Horizons' far terrain.
- **Shoulder Surfing near Sable ships:** no more thousands of error lines a minute.
- **Stopping a server or leaving a world** no longer hangs in "Saving worlds" while chunks are still generating.
- **GeckoLib animations** with a stray word or a dangling operator play instead of being dropped (Mowzie's Mobs and others).
- **Leaving a world** no longer errors when a mod asks about ladders at that moment.

## Gameplay fixes
- **Create: Atmospherics:** waves no longer push fishing bobbers away, and items in their first 3 seconds (fresh catches and drops) ignore the waves. A flying item heading for a nearby player who holds a fishing rod is steered to where that player is now, so catches don't land short of a moving boat. Dry rooms and caves below sea level are no longer treated as sea. A boat in a wave trough no longer gets underwater fog.
- **Gravestone:** graves keep your full XP. A player who dies on a Sable ship (an airship or a sailing ship) gets the grave on board, not on the ground below. This is the same fix as dactyl's Gravestone and Sable Compatibility Patch; when that mod is installed, it does the job instead.
- **Sable Waves:** the tide clock and the almanac read Create: Atmospherics' tides.
- **Sable Waves and Create: Atmospherics on new land:** both look at random spots around players and ships for water, sea level, weather and greenhouses. When the land there was still being generated, the whole server stood still until it was ready, over and over. Now they skip land that isn't ready yet (Create: Atmospherics 2.1.1 does most of this itself). Arriving on new land can still pause the server for some seconds, because Minecraft itself waits for the land you arrive on.
- **Sable with SSRD (Separate Sable Render Distance):** ships stay visible from far away instead of vanishing when the land under them unloads: as far as your SSRD distance reaches, at most 2048 blocks unless the server changes it. The server and the player both need SSRD and this mod (2.7.3 or later). The server keeps these ships and the land under them loaded, which uses more memory. A ship that is only seen from afar is paused: it holds its place, nothing on it runs, and to other mods it looks stored. On ships more than 160 blocks away, small animated blocks (cogs, shafts, chests, beds) are not drawn, to save frame rate. Loconautics trains, Create Deep Seas submarines that are imploding or were crushed, and ships over the same land as one of these are left to Sable, so they are not visible from afar.
- **WATUT on moving ships:** the effects around other players glide instead of jittering.
- **Held items own their keys:** while you hold an item from TaCZ, LR Tactical or TaCZ Tactical Breaching (guns, ammo, attachments), or from Mekanism, Mekanism Tools, ProjectE or Create Radar, a key that mod uses goes to it and not to other mods' actions on the same key. Minecraft's own actions keep the key, and so do actions that a mod files under a group named like Minecraft's own (`key.categories.…`).
- **Iris Veil Compat 0.4.0:** under shader packs, Create Aeronautics' Levitite leaves out its faint ghost layers (they showed as solid pink shells around ships). With Complementary's Colored Lighting on, Levitite casts its shadow again.
- **Create on Sable ships:** moving parts stay visible under shader packs. Next to Sable, Ocuwheel 1.0.2 is switched off, because its shader for parts on ships does not compile; `/ocuwheel enable` turns it back on until the game is restarted. After shaders are switched on or off, chunks are rebuilt once so no parts stay invisible.
- **Weather Glass with Create: Atmospherics and Ars Nouveau:** without a shader pack, the ground around you no longer turns invisible when it rains or storms.
- **Immersive Portals:** ships finish crossing a portal, and Distant Horizons no longer rebuilds far terrain near portals.
- **Create: Atmospherics' End rescue:** a server can keep the End's void deadly. Start the server once so that `config/gg_compat_fixes-server.toml` appears, set `staysDeadly = true` under `[endVoid]` in it and restart the server. Players who fall in are then no longer carried back up. A worn glider then no longer opens by itself over the void either; opening it yourself still works. It is off unless you turn it on, and players on the server need this mod too (2.7.4 or later).

## Your settings survive modpack updates
A launcher that updates a modpack puts the pack's new `config` files in place of yours, and your own settings are gone. This mod carries them over: video and shader settings, shader choice, minimap, camera, tooltips, JEI options and bookmarks, and the settings of other mods whose file name ends in `-client`.
- What you changed yourself stays, and what the new pack changed takes its new value. Where both changed the same setting, yours counts. A setting the new pack's file no longer has is left out. If a mod's settings file has moved on to a new layout, your values go into the new file one by one, and `last-update.txt` names any that could not come along. A shader pack's own options belong to one version of that shader pack: when the modpack brings a newer version of it, they start from the modpack's again.
- It works from the second pack version with this mod on, because it needs a copy of your settings from before the update. If you add the mod to a pack you already play, what you had changed in the pack's files by then counts as the pack's own.
- The copies are in the folder `kept-settings`, next to `config`. `last-update.txt` in there lists what was carried over, and `before-update` has your old files. Nothing is sent anywhere.
- To switch it off, put an empty file named `off.txt` into `kept-settings`.
- **For pack makers:** put the lines your pack wants in `options.txt` (for example the resource packs that are on) into `config/gg_compat_fixes/default-options.txt` and leave `options.txt` out of the pack. New players start with those lines, and updates leave everyone's keys, video and sound settings alone. Also put a file `config/gg_compat_fixes-kept-settings.txt` with one word in it into your pack, for example the pack's name. Some launchers, the CurseForge app among them, write an update over the old folder, and this file is how the mod notices. Leave the folder `kept-settings` and the file `config/gg_compat_fixes/this-install.txt` out of your pack; the mod makes both in each game.

## Requirements
- Minecraft 1.21.1 with NeoForge 21.1.
- Install it on the server and on every player's game: some fixes are for the server, some for the game. Works in singleplayer too. Next to Sable and SSRD it has settings and a command for far ships: `config/gg_compat_fixes-common.toml`, and `/farships`, `/farships on` and `/farships off` for operators. Next to Create: Atmospherics it has the End void setting: `config/gg_compat_fixes-server.toml`. It registers one empty network message, which is never sent: it only tells the server that a player's game has this version.
- No other mod is required. Each fix only acts when its mod is installed, and a game without that mod logs no warning about it.
- Each fix is written for the mod version listed under Tested with. If a mod changes in a later version, that one fix is skipped and the game still starts.

## Tested with
NeoForge 21.1.265 and 21.1.268, with no other mods (singleplayer and a dedicated server), and with the whole Brass & Arcana pack on a dedicated server. In the pack (where a mod was updated, both versions): Sable 2.0.6 and 2.0.7, Separate Sable Render Distance 2.1.1, Create 6.0.10, Create: Atmospherics 2.0.0 to 2.1.1, Distant Horizons 3.3.3 to 3.5.0, Chunky 1.4.23, Gravestone 1.0.40, Loconautics 0.1.3 to 0.1.5, Create Deep Seas 3.4.8, Sable Waves 2.29.0 to 3.0.0, Shoulder Surfing 5.3.1 and 5.4.0, WATUT 1.2.7, GeckoLib 4.9.3 and 4.9.6, Mowzie's Mobs 1.8.2, Weather Glass 0.6.2 and 0.6.3, Ars Nouveau 5.14.0, and Iris Veil Compat 0.4.0 with Complementary Unbound r5.10.1 + Euphoria Patches 1.11.7 (Colored Lighting on) and Complementary Reimagined r5.10.1. In the sister pack: TaCZ 1.2.0-hotfix, TACZ-addon 1.2.0-hotfix, LR Tactical 0.4.4, Fracture Point 3.0.0-PT2, PneumaticCraft: Repressurized 8.2.24, TaCZ Tactical Breaching 1.0.7, Create: Renxin 1.0.0, ProjectE 1.1.0, Create Radar 0.4.9.4, JEI 19.70, Ars Elemental 0.7.10.4 and Ocuwheel 1.0.2. The Immersive Portals fixes are written for version 6.0.7, which is in neither pack at the moment.

## Credits
Made for the Brass & Arcana modpack and shared so everyone can use it. It is not affiliated with the mods it fixes. MIT licence.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

## Bug reports
Please report problems in the [issues](https://github.com/DilutedReality/Brass-and-Arcana-Compat/issues): say which mods and versions you have, and add your `latest.log`, plus the crash report if the game or server crashed. For ships that vanish or don't stop: start the server with `-Dgg.farships.debug=true`, which logs when a ship pauses and wakes up. `-Dgg.farships.leave=<start of a ship's id>` leaves one ship to Sable.

## The source
The mod's code is in `src/main/java/gg/compat/weather2fix`. The package keeps its first name from when the mod only fixed Weather2 portals.
- `Weather2PortalFix`: the mod's entry point. It starts `addons/FlywheelWatch` and `WeatherGlassDepth` on the player's game. Next to Sable and SSRD it also starts far ships (`ships/FarShips`) with their settings, the `/farships` command and one empty network message that is never sent.
- `MixinGate`: which fix needs which mod. A fix whose mod is not installed is skipped before it loads, so the game logs no warning about it.
- `kept/SettingsKeeper`: carries a player's own settings over a modpack update. `MixinGate` starts it, because that runs before the game reads `options.txt` and before mods read their settings. `kept/ConfigText` exchanges single values in TOML, JSON and `key = value` files, and `kept/DefaultOptions` handles the pack's own `options.txt` lines. None of the three uses the game's code.
- `EndVoid`: the server setting that keeps the End's void deadly next to Create: Atmospherics.
- `StaleMixinCanceller`: skips other add-ons' patches written for another version of the mod they patch (through MixinSquared).
- The other classes in that folder hold the logic the fixes call: `AtmosTides`, `AtmosDryPocket`, `AtmosCameraWave`, `GraveXp`, `LoadedLand`, `SableCollisionGuard`, `SableDistance`, `ShipPortalKeepAlive`, `StopGuard`, `WeatherGlassDepth`, `addons/`, `keys/` and `ships/` (ships that stay visible from far away).
- `mixin/<area>/`: the fixes, one folder per mod or area. Each folder has its own `gg_compat_<area>.mixins.json` in `src/main/resources`.

### Adding a fix
Put the mixin in the matching `mixin/<area>/` folder, list it in that area's `gg_compat_<area>.mixins.json`, and add it with the mod's id to `MixinGate.NEEDS`. Then start a game with no other mods and check that the log has no warning from gg_compat.

## Building
The repository uses NeoForge's ModDevGradle. You need Java 21.

1. Run `gradlew.bat build` on Windows (`./gradlew build` on Linux or macOS). The first build downloads Gradle, Minecraft 1.21.1 and NeoForge 21.1.265, so it takes a few minutes.
2. The jar is written to `build/libs/gg-compat-fixes-1.21.1-<version>.jar`.

The code is compiled against Minecraft 1.21.1 with Mojang's names, NeoForge and the libraries it ships (Mixin, MixinExtras, ASM, JOML, SLF4J, Netty, fastutil), and the jars of the mods some fixes call directly. Gradle downloads those jars by itself. They are only used to compile against: none of them is packed into the mod or needed when the game runs.
- From Modrinth: Sable 2.0.6, Create: Atmospherics 2.0.0, Distant Horizons 3.3.3, Gravestone 1.0.40, WATUT 1.2.7, GeckoLib 4.9.3 and Immersive Portals for (Neo)Forge 6.0.7.
- From CurseForge (through CurseMaven): Sable Waves 2.29.0.
- From their authors' Maven repositories: Sable Companion 1.6.0 (the library Sable 2.0.6 carries inside its jar) and MixinSquared 0.3.7-beta.1.

The exact versions are in `build.gradle`. When you change the mod's version, change it in both `gradle.properties` (`mod_version`) and `neoforge.mods.toml`. The jar's manifest gets `Implementation-Title: gg_compat_fixes` and that version.
