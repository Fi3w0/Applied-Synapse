---
navigation:
  parent: index.md
  title: Tags
  icon: minecraft:name_tag
  position: 70
categories:
  - synapse reference
---

# Tags

What item tags are, and the ones you will want in a [Rule Filter](rule_filter.md).

## What a tag is

A tag is a named group of items. When a rule says `#forge:ingots/iron`, it means "any item
in the group called `forge:ingots/iron`". The `#` only tells you it is a tag, not one item.

A tag can hold other tags. `#forge:ores` holds `#forge:ores/iron`, `#forge:ores/gold` and so on, so
it matches every ore in all of them. A tag like that is called an umbrella tag.

Mods and datapacks fill the groups. A modded ore is only in `#forge:ores/iron` if its mod
put it there.

## Who owns a name

The part before the colon is the namespace: who owns the name.

- `minecraft:` is vanilla, for example `#minecraft:logs`.
- `forge:` is the shared set on Forge, so mods agree on names like `forge:ingots/iron`. You
  will use it most.
- A mod's own namespace, like `somemod:`, holds that mod's private groups.
- `c:` is the shared set on Fabric, and on NeoForge since Minecraft 1.20.5. A guide written
  for those does not fit here: write `forge:` for it, and check that the tag exists.

## Finding an item's tags

- In this mod: put the item in the tag picker slot of the Rule Filter screen. It lists
  every tag the item has. Click one to add it as a rule.
- EMI (a separate mod) has a Tags category in its recipe screens.
- Vanilla cannot do it. F3+H tooltips show the item id but no tags, and `/tag` is for
  entity tags, not item tags.

## Cheat sheet

| To move this | Write | Watch out |
|---|---|---|
| Iron ore | `#forge:ores/iron` | Stone and deepslate iron ore. |
| Every ore | `#forge:ores` | Includes ancient debris and nether quartz ore. |
| Raw iron | `#forge:raw_materials/iron` | The item, not the block of raw iron. |
| All raw metal | `#forge:raw_materials` | Only raw copper, gold and iron in vanilla. |
| Iron ingots | `#forge:ingots/iron` | |
| Iron blocks | `#forge:storage_blocks/iron` | Raw iron blocks are `#forge:storage_blocks/raw_iron`. |
| Iron nuggets | `#forge:nuggets/iron` | |
| Gems | `#forge:gems` | Also amethyst shards, prismarine crystals and quartz. |
| Dusts | `#forge:dusts` | Redstone, glowstone dust and prismarine shards in vanilla. |
| Player armor | `#forge:armors` | Includes the turtle shell. No elytra. |
| Helmets | `#forge:armors/helmets` | Includes the turtle shell. |
| Chestplates | `#forge:armors/chestplates` | No elytra. |
| Leggings | `#forge:armors/leggings` | |
| Boots | `#forge:armors/boots` | |
| Swords | `#forge:tools/swords` | |
| Pickaxes | `#forge:tools/pickaxes` | |
| Axes | `#forge:tools/axes` | |
| Shovels | `#forge:tools/shovels` | |
| Hoes | `#forge:tools/hoes` | |
| Tools and weapons | `#forge:tools` | Much wider than tools, see below. |
| Bows | `#forge:tools/bows` | Crossbows are `#forge:tools/crossbows`. |
| Seeds | `#forge:seeds` | Wheat, beetroot, melon, pumpkin. |
| Crops | `#forge:crops` | Wheat, carrots, potatoes, beetroot, nether wart. |
| Logs | `#minecraft:logs` | Also wood, stripped logs and nether stems. |
| Overworld logs only | `#minecraft:logs_that_burn` | No crimson or warped stems. |
| Saplings | `#minecraft:saplings` | Includes azaleas and the mangrove propagule. |
| Fish | `#minecraft:fishes` | Raw and cooked, and pufferfish. |
| Dyes | `#forge:dyes` | All 16 dyes. |
| Music discs | `#minecraft:music_discs` | |

`#forge:tools` holds pickaxes, axes, shovels, hoes, swords, bow, crossbow, trident, shield and
fishing rod. Shears are in `#forge:shears`. Food, potions and shulker boxes have no shared tag in
this version.

These are not tags. They are rule kinds of the Rule Filter:

| To move this | Rule |
|---|---|
| Enchanted items | enchanted |
| Damaged items | damaged |
| Items that do not stack | not stackable |
| Items with extra data, such as a custom name | has data |
| Everything from one mod | mod |
| One exact item | item |

## How the rules decide

- Rules are checked from the top. The first rule that matches an item decides, allow
  or deny. Later rules are not checked for that item.
- If no rule matches, the item is denied. The **Else: deny** button flips that to
  **Else: allow**, so an item no rule matches is allowed.
- So a deny rule must sit above the wider allow rule it cuts a hole in.

## Gotchas

- Wrong order: allow `#forge:ores`, then deny `#forge:ores/iron`. Iron ore matches the first
  rule and is allowed, so the deny rule never counts. Put the deny first.
- Umbrella tags reach further than you expect. `#forge:armors` includes the turtle shell, and
  `#forge:tools` moves swords and bows.
- A tag holds only what mods and datapacks put in it. If a modded ore is missing from
  `#forge:ores/iron`, that mod did not tag it.
- Datapacks and KubeJS can change tags, so a tag can differ between servers.
- Tag names are exact: no tag is called `#forge:ingots/*`. In a Rule Filter rule, though, `*`
  is a wildcard inside a tag name, so `#forge:ingots/*` matches any item in a tag under
  `forge:ingots/`. The umbrella `#forge:ingots` is usually simpler.
- For datapack makers: in this version the tag folder is plural, `data/<namespace>/tags/items/`,
  not `item/`.

## Worked examples

**Mob farm.** An AE2 Import Bus pulls everything out of the farm's chest. A Rule
Storage Bus sits on a separate gear chest, with a higher priority than your drives, so
the items it accepts go there first. Its rules:

1. allow enchanted
2. allow `#forge:armors`
3. allow `#forge:tools`

Armor, swords, bows and anything enchanted go to the gear chest. Rotten flesh, bones,
arrows and iron ingots match no rule, are denied, and go to the drives. Unenchanted horse
armor goes to the drives too.

**Ore line.** A Rule Import Bus on the chest your miner fills, with these rules:

1. deny `#forge:ores/iron`
2. allow `#forge:ores`
3. allow `#forge:raw_materials`

Every ore except iron ore comes in, plus raw copper, gold and iron.

**Tree farm.** One Rule bus allows `#minecraft:logs`, another allows
`#minecraft:saplings`, so logs and saplings can go to different storage. Oak and dark
oak leaves also drop apples: allow the item `minecraft:apple` on one of the buses to catch them.
