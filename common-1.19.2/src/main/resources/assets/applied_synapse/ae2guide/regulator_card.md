---
navigation:
  parent: index.md
  title: Regulator Card
  icon: applied_synapse:regulator_card
  position: 22
categories:
  - synapse devices
item_ids:
  - applied_synapse:regulator_card
---

# The Regulator Card

<ItemGrid>
  <ItemIcon id="applied_synapse:regulator_card" />
</ItemGrid>

A card with a number on it, for the [Rule Buses](rule_buses.md). Right-click with it to set the number, or click it in the
screen of a bus.

*   In an import bus, that many of each item are left behind
*   In an export bus, the target is filled up to that many of each item
*   In a storage bus, that many of each item are stored at most

Each item is counted on its own. With the number at 64, an export bus that allows `#forge:ingots` keeps 64 iron ingots *and*
64 gold ingots in the chest. Fluids count in buckets.

## Recipe

<RecipeFor id="applied_synapse:regulator_card" />
