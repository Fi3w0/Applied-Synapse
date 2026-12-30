---
navigation:
  parent: index.md
  title: ME Harvesting Plane
  icon: applied_synapse:harvesting_plane
  position: 24
categories:
  - synapse devices
item_ids:
  - applied_synapse:harvesting_plane
  - applied_synapse:tree_feller_module
  - applied_synapse:crop_harvester_module
  - applied_synapse:replant_module
  - applied_synapse:range_card
---

# The Harvesting Plane

<ItemGrid>
  <ItemIcon id="applied_synapse:harvesting_plane" />
</ItemGrid>

A plane for farms. It cuts trees and picks ripe crops in front of it and puts them into
[network storage](ae2:features/me-network.md). It breaks nothing else, so unlike an
<ItemLink id="ae2:annihilation_plane" /> it will not eat your floor.

It needs at least one module to do anything. If the network is full or out of power, the crops stay where they are.

It is a [cable subpart](ae2:features/me-network/cables.md) and requires a [channel](ae2:features/me-network/channels.md).

## Tree Feller Module

<ItemGrid>
  <ItemIcon id="applied_synapse:tree_feller_module" />
</ItemGrid>

Cuts down the whole tree when one of its logs is in reach, leaves included. Logs without natural leaves are left alone,
so your log cabin is safe. Huge nether fungi work too.
Saplings, apples and sticks that decaying leaves drop nearby are picked up as well.

It does not plant. The [tree farm](tree_farm.md) shows how to do that with AE2's own parts.

<RecipeFor id="applied_synapse:tree_feller_module" />

## Crop Harvester Module

<ItemGrid>
  <ItemIcon id="applied_synapse:crop_harvester_module" />
</ItemGrid>

Picks crops when they are ripe. Sugar cane, bamboo, cactus and kelp are cut above the bottom block, melons and pumpkins
are taken off their stems, and berries are picked without breaking the bush.

Crops from other mods work too. What you would pick by hand, like tomatoes or grapes, is picked and the plant stays. For
rice and climbing plants, put the plane level with the bottom block: it reaches what grows above.

<RecipeFor id="applied_synapse:crop_harvester_module" />

## Replant Module

<ItemGrid>
  <ItemIcon id="applied_synapse:replant_module" />
</ItemGrid>

Plants a crop again after the Crop Harvester has taken it. The seed comes out of the drops, or from your network if there
was none.

<RecipeFor id="applied_synapse:replant_module" />

## Range Card

<ItemGrid>
  <ItemIcon id="applied_synapse:range_card" />
</ItemGrid>

Makes the area bigger: 3x3 with one card, then 5x5, 7x7 and 9x9 with four. The area is one block high.

<RecipeFor id="applied_synapse:range_card" />

## Upgrades

*   The modules above, one of each
*   Range Card, up to four
*   <ItemLink id="ae2:speed_card" /> makes it work faster

Speed and Range Cards raise the power used per block.

## Recipe

<RecipeFor id="applied_synapse:harvesting_plane" />
