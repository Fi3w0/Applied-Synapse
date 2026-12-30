---
navigation:
  parent: index.md
  title: ME Crafting Queue
  icon: applied_synapse:me_crafting_queue
  position: 11
categories:
  - synapse crafting
item_ids:
  - applied_synapse:me_crafting_queue
---

# The Crafting Queue

<ItemGrid>
  <ItemIcon id="applied_synapse:me_crafting_queue" />
</ItemGrid>

All your crafting CPUs are busy and you want to order something else. With a Crafting Queue on the network, the
craft confirmation screen of any terminal shows **Queue** instead of a greyed-out Start. The job then starts by itself
when a [crafting CPU](ae2:features/auto-crafting.md) is free.

You can also open the block, search for something craftable and queue it there.

It requires a [channel](ae2:features/me-network/channels.md).

## Waiting Jobs

Waiting jobs do not reserve ingredients. The plan is made when the job starts, so if the ingredients are gone by
then, the job is dropped and the screen says what was missing.

A job too big for every CPU you own is not queued. It would wait forever.

Jobs do not start while the block's chunk is not ticking.

## Recipe

<RecipeFor id="applied_synapse:me_crafting_queue" />
