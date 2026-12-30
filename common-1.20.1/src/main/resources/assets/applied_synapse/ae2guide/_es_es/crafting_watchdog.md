---
navigation:
  parent: index.md
  title: Vigilante de fabricación ME
  icon: applied_synapse:crafting_watchdog
  position: 12
categories:
  - synapse crafting
item_ids:
  - applied_synapse:crafting_watchdog
---

# El vigilante de fabricación

<GameScene zoom="6" background="transparent">
  <ImportStructure src="assets/crafting_watchdog.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

El vigilante de fabricación emite una señal de redstone cuando un trabajo de
[autofabricación](ae2:ae2-mechanics/autocrafting.md) se atasca. Su pantalla dice qué objeto está esperando el trabajo, y con eso
casi siempre se encuentra la máquina atascada.

Un trabajo cuenta como atascado cuando lleva un rato sin que cambie nada: 60 segundos, si no lo cambias. Las máquinas lentas
pueden necesitar más. Los trabajos en pausa no cuentan.

Es una [subparte de cable](ae2:ae2-mechanics/cable-subparts.md) y no necesita [canal](ae2:ae2-mechanics/channels.md). La señal
sale por el lado en el que está puesto, como en un <ItemLink id="ae2:level_emitter" />.

## Ajustes

*   El tiempo hasta que un trabajo cuenta como atascado
*   **Vigilar solo este trabajo**: pon un objeto en la ranura para ignorar los demás

## Receta

<RecipeFor id="applied_synapse:crafting_watchdog" />
