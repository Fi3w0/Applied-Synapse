---
navigation:
  parent: index.md
  title: Network Scanner
  icon: applied_synapse:network_scanner
  position: 53
categories:
  - synapse tools
item_ids:
  - applied_synapse:network_scanner
---

# The Network Scanner

<ItemGrid>
  <ItemIcon id="applied_synapse:network_scanner" />
</ItemGrid>

Outlines everything that is wrong with a network, through walls.

Sneak-right-click a device to link the scanner to its network, then hold it in your hand. Right-click in the air for a list in
chat. It has a battery, which you can recharge in a <ItemLink id="ae2:charger" />.

You can only link it to networks you have built on.

## Outlines

| Color | Problem |
|---|---|
| Red | No [channel](ae2:features/me-network/channels.md) |
| Pink | A <ItemLink id="ae2:pattern_provider" /> with a pattern whose recipe no longer exists |
| Orange | A stuck crafting job. The whole crafting CPU is outlined |
| Yellow | A pattern provider that cannot push into its machine |
| Blue | A pattern provider waiting for its result or for redstone |
| Purple | An import bus the network takes nothing from, usually because storage is full |
| Grey cross | A device in a chunk that is not loaded, where it was last seen |

Most of these show up after 30 seconds without change.

## Recipe

<RecipeFor id="applied_synapse:network_scanner" />
