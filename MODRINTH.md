<p align="center"><i>Give your ME network some nerves.</i></p>

<p align="center"><img src="https://cdn.modrinth.com/data/cached_images/ec6b5bebdcc4fcb1d621e50e922fca671b9729ab.webp" alt="The Holo Terminal opening its hologram" width="560"></p>

An add-on for [Applied Energistics 2](https://modrinth.com/mod/ae2). A block that keeps your
ingots loose and packs the rest, buses that follow rules, a station that locks your network,
and a ring that brings the network with you.

It sits next to ExtendedAE instead of repeating it, and it stays close to vanilla: no
infinite farms, no overpowered gear, and everything runs on AE power.

| Minecraft | Loader | Java | Applied Energistics 2 |
|---|---|---|---|
| 26.4.1 | NeoForge | 25 | 26.4.1-alpha |
| 26.3 | NeoForge | 25 | 26.3.3-alpha |
| 26.2 | NeoForge | 25 | 26.2.1-alpha |
| 26.1.2 | NeoForge 26.1.2.130+ | 25 | 26.1.14-beta |
| 1.21.1 | NeoForge | 21 | 19.2.20 |
| 1.20.1 | Forge, Fabric | 17 | 15.4.12 |
| 1.19.2 | Forge, Fabric | 17 | 12.9.12 (Forge), 12.9.9 (Fabric) |

Needs AE2 and [GuideME](https://modrinth.com/mod/guideme), on the client and on the server.
GuideME is not needed on Fabric or on 1.19.2, where AE2 has the guide built in.
On Fabric you also need [Fabric API](https://modrinth.com/mod/fabric-api) and [Forge Config API Port](https://modrinth.com/mod/forge-config-api-port).
AE2 has no Fabric build newer than 1.20.1.

> **Applied Energistics 2 is still an alpha or beta on 26.x**. Back up your world first.

---

## Storage and buses

<p align="center"><img src="https://cdn.modrinth.com/data/cached_images/5ca8d46eaf89c3daec5bd71a7bdc64e12bd74e4d.webp" alt="The Stock Keeper screen, set to keep 100 iron ingots loose" width="640"></p>

- **ME Stock Keeper**: keep 256 iron ingots loose and turn the rest into blocks, all in one
  machine. Autocrafting can still use what's inside the blocks. It can also cap an item and
  export or delete the extra.
- **Rule Import, Export and Storage Bus**: buses that follow a list of rules in place of
  slots.
- **Rule Filter**: allow or deny by tag, mod, enchantment, damage and more. Put an item in it
  and it lists every tag that item has, so you never have to look one up.
- **Regulator Card**: stops a Rule bus at the number you set, counted for each item.
- **P2P Manager Card**: every P2P tunnel on the network in one list, by name and frequency.
- **Analog Level Emitter**: redstone from 0 to 15, depending on how much you have.

## Crafting

- **ME Crafting Queue**: when every CPU is busy, the job waits its turn. No more "This
  crafting CPU is busy!".
- **Crafting Watchdog**: gives a redstone signal when a job is stuck, and tells you what it's
  waiting for.

## Farming

<p align="center"><img src="https://cdn.modrinth.com/data/cached_images/4ff576f7b974ea0f5cbd4ae91db6cccb6fee1111.webp" alt="A Harvesting Plane cutting ripe wheat and planting it again" width="600"></p>

- **Harvesting Plane**: harvests whole trees and ripe crops straight into the network, with
  modules for each. It never breaks anything else.

## Security

<p align="center"><img src="https://cdn.modrinth.com/data/cached_images/f6b1d8d1ea5390635e2f2e9bfe90e42ae2fe009e.webp" alt="The Security Station screen with trusted players and the log" width="640"></p>

- **Security Station**: locks the network to you and the players you trust, and logs who took
  what. Strangers can't open it, break it, or sneak a hopper under your drives.
- **Community Terminal**: a terminal for guests, with only the items you share and daily
  limits if you want them.
- **Encrypted Storage Cell**: seals any cell. Off your network it reads as empty.

## ME Ring

<p align="center"><img src="https://cdn.modrinth.com/data/cached_images/e5c59780c50324473c757bbd8a569c0de2878c0a.webp" alt="The ME Ring screen with its cards, battery and waypoints" width="640"></p>

A ring with its own slot next to your armor, linked to your network. It holds four
function cards. The ME HUD Card, the Signal Card and a bigger battery have slots of their own:

| Card | What it does |
|---|---|
| Auto-feed | eats from the network when you're hungry |
| Totem Backup | puts a new totem in your hand after one pops |
| Arrow Supply, Rocket Supply | ammo and elytra rockets from the network |
| Quick Deposit | one key sends your inventory home |
| Overflow | pickups go to the network when your inventory is full |
| Loadout | saves your hotbar and refills it |
| Lamplighter | lights dark spots as you walk |
| Recharge | charges the ring, and the terminal inside, while you're in range |
| ME HUD | battery, storage, CPUs, problems and a compass on your screen |
| Signal | reach the network from any distance and dimension |

A wireless terminal fits in the ring too. Its key keeps working, and it uses the ring's connection.

It has its own HUD too. Press `H` if you want the vanilla one back. Hold `Left Alt` to see every panel.

<p align="center"><img src="https://cdn.modrinth.com/data/cached_images/5c562801153bfe595cafefc0f49b3ecd922d4edc.webp" alt="The ring linking to the network and its HUD opening" width="720"></p>

## Tools and the rest

<p align="center"><img src="https://cdn.modrinth.com/data/cached_images/60b5efd6bd30fc689d7c3eb25273d6ff0ac7c30a.webp" alt="The Synapse Wrench with its gear turning" width="480"></p>

- **Synapse Wrench**: a wrench that is also a pickaxe, an axe and a weapon.
- **Network Scanner**: outlines broken devices through walls, even in unloaded chunks.
- **Holo Terminal**, **Emitter Terminal**, **Charging Pylon** and **Anchor Checker**.
- Two plushies. One of them is me, the other one puffs up when you poke it.

<p align="center"><img src="https://cdn.modrinth.com/data/cached_images/afa94a75651063e1bb4890aa69ffce69fc4097b8.webp" alt="The Fi3w0 plush next to a pufferfish plush that puffs up" width="480"></p>

---

## Works with

JEI, Jade, ExtendedAE, Advanced AE, AE2WTLib, Curios, FTB Chunks, JourneyMap, AppleSkin
and Xaero's Minimap. None of them is required.

## For server owners

| | |
|---|---|
| `/synapse census` | the server's networks by size, item types, CPUs and busiest devices |
| `/synapse problems <pos>` | what's wrong with a network |
| `applied_synapse-server.toml` | speeds, costs and ranges for every part |
| `applied_synapse_toggles.json` | turn off any item or feature, without a restart |

The access log is also written to a file for each day, in your world folder.

## FAQ

**Do players need it on the client?**
Yes, on both sides, like AE2 itself.

**Can I add it to a world I already have?**
Yes. Nothing is locked or changed until you place something. If you take the mod out later,
its blocks and items go with it, so empty your Stock Keepers and unseal your cells first.

**Do the cards work in AE2's own buses?**
No, only in this mod's parts. The other way round, AE2's Speed, Redstone and Energy Cards do
work in ours.

**Do I have to use the ring's HUD?**
No. Press `H`, or turn it off in the client config.

**Fabric?**
Yes, on 1.20.1 and 1.19.2. AE2 has no Fabric build for newer versions.

**Where do I report a bug?**
On the issue tracker, with your `latest.log`.

## Credits

Designed and directed by Fi3w0, the one in plush form, and tested on a live survival server.

Thanks to the Applied Energistics 2 team for the mod all of this plugs into.

MIT license, so put it in any modpack you like. If you want to support the mod, there's my
[Ko-fi](https://ko-fi.com/fi3w0).
