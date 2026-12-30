---
navigation:
  parent: index.md
  title: ME Stock Keeper
  icon: applied_synapse:me_stock_keeper
  position: 10
categories:
  - synapse crafting
item_ids:
  - applied_synapse:me_stock_keeper
---

# The Stock Keeper

<BlockImage id="applied_synapse:me_stock_keeper" p:powered="true" scale="8" />

The Stock Keeper keeps some of an item loose in your [network storage](ae2:ae2-mechanics/import-export-storage.md)
and packs the rest into blocks. Ask for 256 iron ingots and it leaves 256 ingots in your terminal, with everything
above that stored inside it as iron blocks.

The blocks still count as network storage. The Stock Keeper also provides the [pattern](ae2:items-blocks-machines/patterns.md)
to unpack them, so [autocrafting](ae2:ae2-mechanics/autocrafting.md) can turn them back into ingots when it needs to.

It requires a [channel](ae2:ae2-mechanics/channels.md).

## Rules

The top row has nine slots, one item each. Click a slot with an item, or drag one in from JEI. The slot
below shows the block it packs into. Right-click a slot to clear it.

Right-click with a bucket or tank to pick its fluid. Fluids cannot be packed, but the other settings work and
count in buckets.

An item only packs if the recipe goes both ways: nine or four into one, and one back into the same number.

A small margin (16 by default) above your number also stays loose, so the Stock Keeper is not packing and
unpacking the same ingots all day.

## Settings

Each rule has its own:

*   **Kept loose**: how many to leave unpacked
*   **Refill from blocks**: unpack blocks from the network when the loose amount drops too low. It waits while a crafting CPU is busy
*   **Craft if short**: order more when loose and packed together are not enough
*   **Maximum**: the most the network may hold, loose and packed together. Anything above it is exported into an
    inventory touching the Stock Keeper, or deleted, depending on the button beside the box

Be careful with delete. Deleted items are gone.

If a setting turns red, hover over it to see what it is missing.

## Crafting

The Stock Keeper has a small assembler inside, which does one craft at a time. If your network has a pattern for the
same thing and a free [crafting CPU](ae2:items-blocks-machines/crafting_cpu_multiblock.md), it uses those instead.

Breaking the block keeps what it has packed. Like a furnace, it stops when its chunk is not ticking.

## Upgrades

The Stock Keeper supports the following [upgrades](ae2:items-blocks-machines/upgrade_cards.md):

*   <ItemLink id="ae2:speed_card" /> makes its own crafts faster

Sneak-right-click with a <ItemLink id="ae2:memory_card" /> to copy the rules to another Stock Keeper.

## Recipe

<RecipeFor id="applied_synapse:me_stock_keeper" />
