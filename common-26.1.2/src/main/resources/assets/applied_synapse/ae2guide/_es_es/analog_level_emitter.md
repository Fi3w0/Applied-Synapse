---
navigation:
  parent: index.md
  title: Emisor de nivel analógico ME
  icon: applied_synapse:analog_level_emitter
  position: 23
categories:
  - synapse devices
item_ids:
  - applied_synapse:analog_level_emitter
---

# El emisor de nivel analógico

<GameScene zoom="6" background="transparent">
  <ImportStructure src="assets/analog_level_emitter.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

Un <ItemLink id="ae2:level_emitter" /> está encendido o apagado. Este emite una señal de 0 a 15 según cuánto haya de un objeto
o fluido en el [almacenamiento de la red](ae2:ae2-mechanics/import-export-storage.md).

Pon un límite inferior y uno superior. En el inferior o por debajo, la señal es 0. En el superior o por encima, es 15. Entre
los dos sube de forma regular. Los fluidos cuentan en cubos.

Es una [subparte de cable](ae2:ae2-mechanics/cable-subparts.md) y no necesita [canal](ae2:ae2-mechanics/channels.md). La señal
sale por el lado en el que está puesto.

## Receta

<RecipeFor id="applied_synapse:analog_level_emitter" />
