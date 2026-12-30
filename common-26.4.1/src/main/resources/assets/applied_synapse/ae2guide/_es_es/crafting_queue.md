---
navigation:
  parent: index.md
  title: Cola de fabricación ME
  icon: applied_synapse:me_crafting_queue
  position: 11
categories:
  - synapse crafting
item_ids:
  - applied_synapse:me_crafting_queue
---

# La cola de fabricación

<BlockImage id="applied_synapse:me_crafting_queue" p:powered="true" scale="8" />

Todas tus CPU de fabricación están ocupadas y quieres encargar otra cosa. Con una cola de fabricación en la red, la pantalla
de confirmación de cualquier terminal muestra **A la cola** en vez de un botón gris. El trabajo empieza solo cuando queda
libre una [CPU de fabricación](ae2:items-blocks-machines/crafting_cpu_multiblock.md).

También puedes abrir el bloque, buscar algo fabricable y ponerlo en la cola desde ahí.

Necesita un [canal](ae2:ae2-mechanics/channels.md).

## Trabajos en espera

Los trabajos en espera no reservan ingredientes. El plan se hace al empezar, así que si para entonces ya no hay
ingredientes, el trabajo se descarta y la pantalla dice qué faltaba.

Un trabajo demasiado grande para todas tus CPU no entra en la cola. Esperaría para siempre.

No empieza ningún trabajo mientras el chunk del bloque no esté activo.

## Receta

<RecipeFor id="applied_synapse:me_crafting_queue" />
