---
navigation:
  parent: index.md
  title: Rule Filter
  icon: applied_synapse:rule_filter
  position: 21
categories:
  - synapse devices
item_ids:
  - applied_synapse:rule_filter
---

# The Rule Filter

<ItemGrid>
  <ItemIcon id="applied_synapse:rule_filter" />
</ItemGrid>

A card with a list of up to 16 rules for the [Rule Buses](rule_buses.md). Right-click with it to edit the list, or
click it in the screen of a bus.

Rules are read from the top and the first one that matches wins. To take every ore except iron, put the exception
first:

1. deny `#forge:ores/iron`
2. allow `#forge:ores`

Anything no rule matches is denied. The **Else** button changes that to allowed.

## Kinds of Rules

| Rule | Matches |
|---|---|
| Tag | An item or fluid [tag](tags.md), such as `#forge:ingots`. You can combine them: `#forge:armors & !#forge:armors/boots` |
| Mod | Everything from one mod |
| Item | One item or fluid |
| Enchanted | Enchanted items and books |
| Damaged | Items that have lost durability |
| Not stackable | Items that stack to 1 |
| Has data | Items with extra data, such as a custom name |
| Potion | Potions of any kind, and tipped arrows |

In a tag rule, `&` means and, `|` means or, `!` means not, and `*` stands for any text.

A red rule can never match. Hover over it to see why.

## Tag Picker

Click the tag picker with an item to list its tags, then click a tag to add it as a rule. A bucket lists the tags of its
fluid too. You keep the item.

## Recipe

<RecipeFor id="applied_synapse:rule_filter" />
