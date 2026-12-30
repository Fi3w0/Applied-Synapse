---
navigation:
  parent: index.md
  title: Terminal de emisores ME
  icon: applied_synapse:emitter_terminal
  position: 51
categories:
  - synapse tools
item_ids:
  - applied_synapse:emitter_terminal
---

# La terminal de emisores

<GameScene zoom="6" background="transparent">
  <ImportStructure src="assets/emitter_terminal.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

Lo que la <ItemLink id="ae2:pattern_access_terminal" /> hace con los patrones, pero con emisores de nivel. Lista cada
<ItemLink id="ae2:level_emitter" />, <ItemLink id="ae2:energy_level_emitter" /> y
<ItemLink id="applied_synapse:analog_level_emitter" /> de la red, para ponerles nombre y cambiar sus cantidades desde un solo
sitio.

Es una [subparte de cable](ae2:ae2-mechanics/cable-subparts.md) y necesita un [canal](ae2:ae2-mechanics/channels.md).

## La interfaz

*   Haz clic en un emisor para cambiar su nombre y su cantidad
*   Haz clic derecho para marcar dónde está, por si lo perdiste detrás de una pared
*   Marca varios y usa **Umbral en bloque** para ponerles a todos la misma cantidad

## Receta

<RecipeFor id="applied_synapse:emitter_terminal" />
