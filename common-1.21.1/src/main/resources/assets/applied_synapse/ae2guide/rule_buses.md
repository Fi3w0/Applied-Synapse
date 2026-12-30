---
navigation:
  parent: index.md
  title: Rule Buses
  icon: applied_synapse:me_rule_import_bus
  position: 20
categories:
  - synapse devices
item_ids:
  - applied_synapse:me_rule_import_bus
  - applied_synapse:me_rule_export_bus
  - applied_synapse:me_rule_storage_bus
---

# Rule Buses

<Row gap="10">
<GameScene zoom="4" background="transparent">
  <ImportStructure src="assets/rule_import_bus.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>
<GameScene zoom="4" background="transparent">
  <ImportStructure src="assets/rule_export_bus.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>
<GameScene zoom="4" background="transparent">
  <ImportStructure src="assets/rule_storage_bus.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>
</Row>

These work like the <ItemLink id="ae2:import_bus" />, <ItemLink id="ae2:export_bus" /> and
<ItemLink id="ae2:storage_bus" />, but a [Rule Filter](rule_filter.md) decides what goes through instead of a row of
filter slots. "All ores except iron" or "anything enchanted" is one card.

Without a Rule Filter they do nothing.

They are [cable subparts](ae2:ae2-mechanics/cable-subparts.md) and each requires a [channel](ae2:ae2-mechanics/channels.md).

## Priority Bound

The import and export buses can be tied to [storage priority](ae2:ae2-mechanics/import-export-storage.md). With a bound of 10,
the import bus only fills storage with priority 10 or higher, and the export bus only takes from storage with
priority 10 or lower.

Use it to keep a farm's output out of your main drives without building a [subnetwork](ae2:ae2-mechanics/subnetworks.md).

The storage bus has a normal priority setting instead.

## Upgrades

*   [Rule Filter](rule_filter.md) decides what the bus handles
*   [Regulator Card](regulator_card.md) limits how much of each item
*   <ItemLink id="ae2:speed_card" /> moves more per operation (import and export)
*   <ItemLink id="ae2:redstone_card" /> adds redstone control (import and export)

## Recipes

<RecipeFor id="applied_synapse:me_rule_import_bus" />

<RecipeFor id="applied_synapse:me_rule_export_bus" />

<RecipeFor id="applied_synapse:me_rule_storage_bus" />
