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

A tag is a named group of items. When a rule says `#c:ingots/iron`, it means "any item
in the group called `c:ingots/iron`". The `#` only tells you it is a tag, not one item.

A tag can hold other tags. `#c:ores` holds `#c:ores/iron`, `#c:ores/gold` and so on, so
it matches every ore in all of them. A tag like that is called an umbrella tag.

Mods and datapacks fill the groups. A modded ore is only in `#c:ores/iron` if its mod
put it there.

## Who owns a name

The part before the colon is the namespace: who owns the name.

- `minecraft:` is vanilla, for example `#minecraft:logs`.
- `c:` is the shared set that NeoForge and Fabric both use, so mods agree on names like
  `c:ingots/iron`. You will use it most.
- A mod's own namespace, like `somemod:`, holds that mod's private groups.
- `forge:` is the old name for the shared set. NeoForge switched to `c:` in Minecraft
  1.20.5, and 26.1 no longer reads `forge:`. A rule on a `forge:` tag matches nothing.

Fabric uses the same `c:` names, but a tag can hold different things there. A Fabric
guide is a hint, not proof.

## Finding an item's tags

- In this mod: put the item in the tag picker slot of the Rule Filter screen. It lists
  every tag the item has. Click one to add it as a rule.
- EMI (a separate mod) has a Tags category in its recipe screens.
- Vanilla cannot do it. F3+H tooltips show the item id but no tags, and `/tag` is for
  entity tags, not item tags.

## Cheat sheet

| To move this | Write | Watch out |
|---|---|---|
| Iron ore | `#c:ores/iron` | Stone and deepslate iron ore. |
| Every ore | `#c:ores` | Includes ancient debris and nether quartz ore. |
| Raw iron | `#c:raw_materials/iron` | The item, not the block of raw iron. |
| All raw metal | `#c:raw_materials` | Only raw copper, gold and iron in vanilla. |
| Iron ingots | `#c:ingots/iron` | |
| Iron blocks | `#c:storage_blocks/iron` | Raw iron blocks are `#c:storage_blocks/raw_iron`. |
| Iron nuggets | `#c:nuggets/iron` | |
| Gems | `#c:gems` | Also amethyst shards, prismarine crystals and quartz. |
| Dusts | `#c:dusts` | Only redstone and glowstone dust in vanilla. |
| All armor | `#c:armors` | Also horse, wolf and nautilus armor. |
| Player armor | `#c:armors/humanoid` | Includes the turtle shell. No elytra. |
| Helmets | `#minecraft:head_armor` | Includes the turtle shell. |
| Chestplates | `#minecraft:chest_armor` | No elytra. |
| Leggings | `#minecraft:leg_armor` | |
| Boots | `#minecraft:foot_armor` | |
| Swords | `#minecraft:swords` | |
| Pickaxes | `#minecraft:pickaxes` | |
| Axes | `#minecraft:axes` | |
| Shovels | `#minecraft:shovels` | |
| Hoes | `#minecraft:hoes` | |
| Spears | `#minecraft:spears` | |
| Tools and weapons | `#c:tools` | Much wider than tools, see below. |
| Melee weapons | `#c:tools/melee_weapon` | Swords, axes, spears, mace, trident. |
| Ranged weapons | `#c:tools/ranged_weapon` | Bow, crossbow, trident. |
| Potions | `#c:potions` | Potion, splash and lingering bottles. No tipped arrows. |
| Seeds | `#c:seeds` | Wheat, beetroot, melon, pumpkin, torchflower, pitcher pod. |
| Crops | `#c:crops` | Melon and pumpkin here are the blocks, not slices. |
| Logs | `#minecraft:logs` | Also wood, stripped logs and nether stems. |
| Overworld logs only | `#minecraft:logs_that_burn` | No crimson or warped stems. |
| Saplings | `#minecraft:saplings` | Includes azaleas and the mangrove propagule. |
| Food | `#c:foods` | Wider than you think, see below. |
| Raw meat | `#c:foods/raw_meat` | Beef, porkchop, chicken, rabbit, mutton. No fish. |
| Raw fish | `#c:foods/raw_fish` | Includes pufferfish. |
| Dyes | `#c:dyes` | All 16 dyes. |
| Shulker boxes | `#c:shulker_boxes` | All colours and the plain one. |
| Music discs | `#c:music_discs` | |

What the wide ones hold:

- `#c:tools`: pickaxes, axes, shovels, hoes, swords, spears, bow, crossbow, trident,
  mace, shield, shears, flint and steel, fishing rod and brush.
- `#c:foods`: the usual food, plus golden apples, rotten flesh, spider eyes, poisonous
  potatoes, pufferfish, honey bottles, cake and ominous bottles.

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

- Wrong order: allow `#c:ores`, then deny `#c:ores/iron`. Iron ore matches the first
  rule and is allowed, so the deny rule never counts. Put the deny first.
- Umbrella tags reach further than you expect. `#c:armors` moves horse armor, and
  `#c:tools` moves swords and bows.
- A tag holds only what mods and datapacks put in it. If a modded ore is missing from
  `#c:ores/iron`, that mod did not tag it.
- Datapacks and KubeJS can change tags, so a tag can differ between servers.
- Tag names are exact: no tag is called `#c:ingots/*`. In a Rule Filter rule, though, `*`
  is a wildcard inside a tag name, so `#c:ingots/*` matches any item in a tag under
  `c:ingots/`. The umbrella `#c:ingots` is usually simpler.
- For datapack makers: on 26.1 the tag folder is singular, `data/<namespace>/tags/item/`,
  not `items/`.

## Worked examples

**Mob farm.** An AE2 Import Bus pulls everything out of the farm's chest. A Rule
Storage Bus sits on a separate gear chest, with a higher priority than your drives, so
the items it accepts go there first. Its rules:

1. allow enchanted
2. allow `#c:armors`
3. allow `#c:tools`

Armor, swords, bows and anything enchanted go to the gear chest. Rotten flesh, bones,
arrows and iron ingots match no rule, are denied, and go to the drives. Horse armor, if
a mob drops it, goes to the gear chest too.

**Ore line.** A Rule Import Bus on the chest your miner fills, with these rules:

1. deny `#c:ores/iron`
2. allow `#c:ores`
3. allow `#c:raw_materials`

Every ore except iron ore comes in, plus raw copper, gold and iron.

**Tree farm.** One Rule bus allows `#minecraft:logs`, another allows
`#minecraft:saplings`, so logs and saplings can go to different storage. Oak and dark
oak leaves also drop apples: allow `#c:foods/fruit` on one of the buses to catch them.
