<div align="center">

<img src="assets/page/banner.png" width="900" alt="Applied Synapse">

### Give your ME network some nerves.

[![Modrinth](https://img.shields.io/badge/Modrinth-download-00AF5C?style=for-the-badge&logo=modrinth&logoColor=white)](https://modrinth.com/mod/applied-synapse)

[![Build](https://github.com/Fi3w0/Applied-Synapse/actions/workflows/build.yml/badge.svg)](https://github.com/Fi3w0/Applied-Synapse/actions/workflows/build.yml)
![Minecraft](https://img.shields.io/badge/Minecraft-1.19.2_to_26.4.1-62B47A?style=flat-square)
![Loaders](https://img.shields.io/badge/NeoForge_·_Forge_·_Fabric-7a4fd0?style=flat-square)
[![License](https://img.shields.io/badge/license-MIT-23a094?style=flat-square)](LICENSE)
[![Ko-fi](https://img.shields.io/badge/Ko--fi-support-ff5e5b?style=flat-square&logo=kofi&logoColor=white)](https://ko-fi.com/fi3w0)

[**Install**](#install) · [**What's in it**](#whats-in-it) · [**ME Ring**](#me-ring) · [**Servers**](#for-server-owners) · [**Documentation**](DOCUMENTATION.md) · [**Changelog**](CHANGELOG.md)

</div>

An add-on for [Applied Energistics 2](https://modrinth.com/mod/ae2). A block that keeps your
ingots loose and packs the rest, buses that follow rules, a station that locks your network,
and a ring that brings the network with you.

It sits next to ExtendedAE instead of repeating it, and it stays close to vanilla: no
infinite farms, no overpowered gear, and everything runs on AE power.

![Stock Keeper, Holo Terminal and Security Station in front of a controller](assets/holo-terminal.jpg)

## What's in it

<table>
<tr>
<td width="50%" valign="top">
<img src="assets/page/stock-keeper.jpg" width="100%" alt="The Stock Keeper screen, set to keep 100 iron ingots loose"><br>
<b>Storage and buses</b><br>
The <b>ME Stock Keeper</b> keeps 256 iron ingots loose and turns the rest into blocks, all in
one machine. The <b>Rule buses</b> follow a list of rules in place of slots.
</td>
<td width="50%" valign="top">
<img src="assets/page/security-station.jpg" width="100%" alt="The Security Station screen with trusted players and the log"><br>
<b>Security</b><br>
The <b>Security Station</b> locks the network to you and the players you trust, and logs who
took what. Strangers can't open it, break it, or sneak a hopper under your drives.
</td>
</tr>
<tr>
<td width="50%" valign="top">
<img src="assets/page/crops.gif" width="100%" alt="A Harvesting Plane cutting ripe wheat and planting it again"><br>
<b>Farming</b><br>
The <b>Harvesting Plane</b> harvests whole trees and ripe crops straight into the network. It
never breaks anything else.
</td>
<td width="50%" valign="top">
<img src="assets/page/hologram.gif" width="100%" alt="The Holo Terminal opening its hologram"><br>
<b>Terminals and tools</b><br>
A terminal that opens as a hologram, a scanner that outlines broken devices through walls,
and a wrench that is also a pickaxe, an axe and a weapon.
</td>
</tr>
</table>

<details>
<summary><b>Every block, part and tool</b></summary>

<br>

| | What it does |
|---|---|
| **ME Stock Keeper** | keeps a set amount of an item loose and packs the rest. Autocrafting can still use what's inside the blocks. It can also cap an item and export or delete the extra |
| **Rule Import, Export and Storage Bus** | buses that follow a list of rules in place of slots |
| **Rule Filter** | allows or denies by tag, mod, enchantment, damage and more. Put an item in it and it lists every tag that item has |
| **Regulator Card** | stops a Rule bus at the number you set, counted for each item |
| **P2P Manager Card** | every P2P tunnel on the network in one list, by name and frequency |
| **Analog Level Emitter** | redstone from 0 to 15, depending on how much you have |
| **ME Crafting Queue** | when every CPU is busy, the job waits its turn |
| **Crafting Watchdog** | a redstone signal when a job is stuck, and what it's waiting for |
| **Harvesting Plane** | harvests trees and ripe crops, with a module for each |
| **Security Station** | locks the network and logs who took what |
| **Community Terminal** | a terminal for guests, with only the items you share and daily limits if you want them |
| **Encrypted Storage Cell** | seals any cell. Off your network it reads as empty |
| **Network Scanner** | outlines broken devices through walls, even in unloaded chunks |
| **Emitter Terminal** | every level emitter on the network in one list |
| **Holo Terminal** | a terminal that opens as a hologram |
| **Charging Pylon** | charges the rings and AE2 gear of players nearby |
| **Anchor Checker** | tells you if a Spatial Anchor keeps this chunk loaded, and whose it is |
| **Synapse Wrench** | a wrench that is also a pickaxe, an axe and a weapon |
| **Plushies** | one of them is me, the other one puffs up when you poke it |

Each one is explained in [DOCUMENTATION.md](DOCUMENTATION.md).

</details>

## ME Ring

<img src="assets/page/ring-hud.gif" width="100%" alt="The ring linking to the network and its HUD opening">

A ring with its own slot next to your armor, linked to your network. It holds four function
cards. The ME HUD Card, the Signal Card and a bigger battery have slots of their own, and so
does a wireless terminal, which then uses the ring's connection.

| Function card | What it does |
|---|---|
| **Auto-feed** | eats from the network when you're hungry |
| **Totem Backup** | puts a new totem in your hand after one pops |
| **Arrow Supply**, **Rocket Supply** | ammo and elytra rockets from the network |
| **Quick Deposit** | one key sends your inventory home |
| **Overflow** | pickups go to the network when your inventory is full |
| **Loadout** | saves your hotbar and refills it |
| **Lamplighter** | lights dark spots as you walk |
| **Recharge** | charges the ring, and the terminal inside, while you're in range |

| Card with its own slot | What it does |
|---|---|
| **ME HUD** | battery, storage, CPUs, problems and a compass on your screen |
| **Signal** | reach the network from any distance and dimension |

<details>
<summary><b>Default keys</b></summary>

<br>

| Key | Action |
|---|---|
| <kbd>N</kbd> | Open the ring |
| <kbd>I</kbd> | Quick deposit |
| <kbd>.</kbd> | Refill the hotbar, or save it while sneaking |
| <kbd>,</kbd> | Place or remove a team mark |
| <kbd>H</kbd> | Switch between the ring's HUD and the vanilla one |
| <kbd>Shift</kbd> <kbd>H</kbd> | Move the HUD's numbers |
| <kbd>Left Alt</kbd> | Hold to see every HUD panel |

Saving a waypoint and the remote lockdown have no key until you set one.

</details>

## Install

| Minecraft | Loader | Java | Applied Energistics 2 |
|---|---|---|---|
| 26.4.1 | NeoForge | 25 | 26.4.1-alpha |
| 26.3 | NeoForge | 25 | 26.3.3-alpha |
| 26.2 | NeoForge | 25 | 26.2.1-alpha |
| 26.1.2 | NeoForge 26.1.2.130+ | 25 | 26.1.14-beta |
| 1.21.1 | NeoForge | 21 | 19.2.20 |
| 1.20.1 | Forge, Fabric | 17 | 15.4.12 |
| 1.19.2 | Forge, Fabric | 17 | 12.9.12 (Forge), 12.9.9 (Fabric) |

1. Install [Applied Energistics 2](https://modrinth.com/mod/ae2) and
   [GuideME](https://modrinth.com/mod/guideme). GuideME is not needed on Fabric or on 1.19.2,
   where AE2 has the guide built in.
2. On Fabric, also install [Fabric API](https://modrinth.com/mod/fabric-api) and
   [Forge Config API Port](https://modrinth.com/mod/forge-config-api-port).
3. Put the Applied Synapse jar for your version in `mods/`, on the client **and** on the server.

> [!WARNING]
> Applied Energistics 2 is still an alpha or beta on 26.x. Back up your world first.

**Works with** JEI, Jade, ExtendedAE, Advanced AE, AE2WTLib, Curios, FTB Chunks, JourneyMap,
AppleSkin and Xaero's Minimap. None of them is required.

## For server owners

| | |
|---|---|
| `/synapse census` | the server's networks by size, item types, CPUs and busiest devices |
| `/synapse problems <pos>` | what's wrong with a network |
| `applied_synapse-server.toml` | speeds, costs and ranges for every part |
| `applied_synapse_toggles.json` | turn off any item or feature, without a restart |

The access log is also written to a file for each day, in your world folder. Every setting is
in the [config section](DOCUMENTATION.md#config).

## Documentation

| | |
|---|---|
| [DOCUMENTATION.md](DOCUMENTATION.md) | every part, card, command and setting |
| [CHANGELOG.md](CHANGELOG.md) | what changed in each version |
| [CONTRIBUTING.md](CONTRIBUTING.md) | how to build, test and send a change |
| [docs/testing.md](docs/testing.md) | the unit, server and client tests |
| [AI.md](AI.md) | how AI is used in this project |
| [SECURITY.md](SECURITY.md) | how to report an exploit in private |

In game, every item has a page in AE2's guidebook, in English and Spanish.

<details>
<summary><b>Build it yourself</b></summary>

<br>

```sh
git clone https://github.com/Fi3w0/Applied-Synapse && cd Applied-Synapse
./gradlew :neoforge-26.1.2:build   # one version
./gradlew build                    # all nine
```

You need JDK 25. Gradle fetches the older ones itself. Each jar ends up in the `build/libs`
folder of its module.

| Folder | What's in it |
|---|---|
| `core/` | the logic without Minecraft, and its unit tests |
| `common-<version>/` | the Minecraft and AE2 code for one Minecraft version |
| `neoforge-<version>/`, `forge-<version>/`, `fabric-<version>/` | the loader side, and its tests |

</details>

## Join in

<table>
<tr>
<td width="50%" valign="top">

**Found a bug, or have an idea?**<br>
[Open an issue](https://github.com/Fi3w0/Applied-Synapse/issues/new/choose) with your
`latest.log`. Pull requests are welcome too, see [CONTRIBUTING.md](CONTRIBUTING.md).

</td>
<td width="50%" valign="top">

**Like the mod?**<br>
Give the repo a star, or [buy me a coffee on Ko-fi](https://ko-fi.com/fi3w0).

</td>
</tr>
</table>

## Credits

Designed and directed by Fi3w0, the one in plush form, and tested on a live survival server.
I made the code and textures together with AI tools, see [AI.md](AI.md).

Thanks to the Applied Energistics 2 team for the mod all of this plugs into.

MIT, see [LICENSE](LICENSE). My other mods are in [Fiw-Mods](https://github.com/Fi3w0/Fiw-Mods).
