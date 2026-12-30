---
navigation:
  parent: index.md
  title: ME Crafting Watchdog
  icon: applied_synapse:crafting_watchdog
  position: 12
categories:
  - synapse crafting
item_ids:
  - applied_synapse:crafting_watchdog
---

# The Crafting Watchdog

<GameScene zoom="6" background="transparent">
  <ImportStructure src="assets/crafting_watchdog.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

The Crafting Watchdog emits a redstone signal when an [autocrafting](ae2:ae2-mechanics/autocrafting.md) job is stuck.
Its screen names the item the job is waiting for, which is usually enough to find the machine that jammed.

A job counts as stuck when nothing about it has changed for a while, 60 seconds unless you change it. Slow machines
may need more. Paused jobs are ignored.

It is a [cable subpart](ae2:ae2-mechanics/cable-subparts.md) and does not require a [channel](ae2:ae2-mechanics/channels.md).
The signal comes out of the side it is placed on, as with a <ItemLink id="ae2:level_emitter" />.

## Settings

*   The time before a job counts as stuck
*   **Watch only this job**: put an item in the slot to ignore every other job

## Recipe

<RecipeFor id="applied_synapse:crafting_watchdog" />
