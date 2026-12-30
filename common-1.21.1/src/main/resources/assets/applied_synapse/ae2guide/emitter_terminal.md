---
navigation:
  parent: index.md
  title: ME Emitter Terminal
  icon: applied_synapse:emitter_terminal
  position: 51
categories:
  - synapse tools
item_ids:
  - applied_synapse:emitter_terminal
---

# The Emitter Terminal

<GameScene zoom="6" background="transparent">
  <ImportStructure src="assets/emitter_terminal.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

What the <ItemLink id="ae2:pattern_access_terminal" /> does for patterns, for level emitters. It lists every
<ItemLink id="ae2:level_emitter" />, <ItemLink id="ae2:energy_level_emitter" /> and
<ItemLink id="applied_synapse:analog_level_emitter" /> on the network, so you can rename them and change their amounts in one
place.

It is a [cable subpart](ae2:ae2-mechanics/cable-subparts.md) and requires a [channel](ae2:ae2-mechanics/channels.md).

## The UI

*   Click an emitter to change its name and amount
*   Right-click it to outline where it is, for the ones you lost behind a wall
*   Tick several and use **Bulk threshold** to give them all the same amount

## Recipe

<RecipeFor id="applied_synapse:emitter_terminal" />
