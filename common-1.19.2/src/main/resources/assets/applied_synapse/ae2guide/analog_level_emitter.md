---
navigation:
  parent: index.md
  title: ME Analog Level Emitter
  icon: applied_synapse:analog_level_emitter
  position: 23
categories:
  - synapse devices
item_ids:
  - applied_synapse:analog_level_emitter
---

# The Analog Level Emitter

<ItemGrid>
  <ItemIcon id="applied_synapse:analog_level_emitter" />
</ItemGrid>

A <ItemLink id="ae2:level_emitter" /> is on or off. This one emits a signal from 0 to 15, depending on how much of an item
or fluid is in [network storage](ae2:features/me-network.md).

Set a lower and an upper bound. At the lower bound or below, the signal is 0. At the upper bound or above, it is 15. In
between, it rises evenly. Fluids count in buckets.

It is a [cable subpart](ae2:features/me-network/cables.md) and does not require a [channel](ae2:features/me-network/channels.md).
The signal comes out of the side it is placed on.

## Recipe

<RecipeFor id="applied_synapse:analog_level_emitter" />
