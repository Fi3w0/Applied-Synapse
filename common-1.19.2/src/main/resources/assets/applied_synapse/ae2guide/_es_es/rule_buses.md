---
navigation:
  parent: index.md
  title: Buses de reglas
  icon: applied_synapse:me_rule_import_bus
  position: 20
categories:
  - synapse devices
item_ids:
  - applied_synapse:me_rule_import_bus
  - applied_synapse:me_rule_export_bus
  - applied_synapse:me_rule_storage_bus
---

# Buses de reglas

<ItemGrid>
  <ItemIcon id="applied_synapse:me_rule_import_bus" />
  <ItemIcon id="applied_synapse:me_rule_export_bus" />
  <ItemIcon id="applied_synapse:me_rule_storage_bus" />
</ItemGrid>

Funcionan como el <ItemLink id="ae2:import_bus" />, el <ItemLink id="ae2:export_bus" /> y el
<ItemLink id="ae2:storage_bus" />, pero lo que pasa lo decide un [filtro de reglas](rule_filter.md) y no una fila de ranuras.
"Todos los minerales menos el hierro" o "todo lo encantado" cabe en una tarjeta.

Sin un filtro de reglas no hacen nada.

Son [subpartes de cable](ae2:features/me-network/cables.md) y cada uno necesita un [canal](ae2:features/me-network/channels.md).

## Límite de prioridad

Los buses de importación y exportación pueden depender de la
[prioridad de almacenamiento](ae2:features/me-network.md). Con un límite de 10, el de importación solo llena
almacenamiento de prioridad 10 o más, y el de exportación solo saca del de prioridad 10 o menos.

Sirve para que una granja no llene tus unidades principales sin tener que montar una [subred](ae2:features/me-network/ad-hoc-networks.md).

El bus de almacenamiento tiene en su lugar un ajuste de prioridad normal.

## Mejoras

*   El [filtro de reglas](rule_filter.md) decide qué maneja el bus
*   La [tarjeta reguladora](regulator_card.md) limita la cantidad de cada objeto
*   <ItemLink id="ae2:speed_card" /> mueve más por operación (importación y exportación)
*   <ItemLink id="ae2:redstone_card" /> añade control por redstone (importación y exportación)

## Recetas

<RecipeFor id="applied_synapse:me_rule_import_bus" />

<RecipeFor id="applied_synapse:me_rule_export_bus" />

<RecipeFor id="applied_synapse:me_rule_storage_bus" />
