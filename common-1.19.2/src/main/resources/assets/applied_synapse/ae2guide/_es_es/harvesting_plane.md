---
navigation:
  parent: index.md
  title: Plano de cosecha ME
  icon: applied_synapse:harvesting_plane
  position: 24
categories:
  - synapse devices
item_ids:
  - applied_synapse:harvesting_plane
  - applied_synapse:tree_feller_module
  - applied_synapse:crop_harvester_module
  - applied_synapse:replant_module
  - applied_synapse:range_card
---

# El plano de cosecha

<ItemGrid>
  <ItemIcon id="applied_synapse:harvesting_plane" />
</ItemGrid>

Un plano para granjas. Tala los árboles y recoge los cultivos maduros que tiene delante y los mete en el
[almacenamiento de la red](ae2:features/me-network.md). No rompe nada más, así que, a diferencia de un
<ItemLink id="ae2:annihilation_plane" />, no se comerá tu suelo.

Necesita al menos un módulo para hacer algo. Si la red está llena o sin energía, los cultivos se quedan donde están.

Es una [subparte de cable](ae2:features/me-network/cables.md) y necesita un [canal](ae2:features/me-network/channels.md).

## Módulo de tala

<ItemGrid>
  <ItemIcon id="applied_synapse:tree_feller_module" />
</ItemGrid>

Tala el árbol entero, hojas incluidas, cuando uno de sus troncos está a su alcance. No toca los troncos sin hojas naturales,
así que tu cabaña está a salvo. También sirve para los hongos enormes del Nether.
También recoge los brotes, manzanas y palos que las hojas dejan caer cerca.

No planta. La [granja de árboles](tree_farm.md) enseña a hacerlo con piezas de AE2.

<RecipeFor id="applied_synapse:tree_feller_module" />

## Módulo de cosecha de cultivos

<ItemGrid>
  <ItemIcon id="applied_synapse:crop_harvester_module" />
</ItemGrid>

Recoge los cultivos cuando están maduros. La caña de azúcar, el bambú, el cactus y las algas se cortan por encima del bloque
de abajo, las sandías y calabazas se recogen sin tocar el tallo, y las bayas sin romper el arbusto.

También sirve para los cultivos de otros mods. Lo que recogerías a mano, como los tomates o las uvas, se recoge y la planta
se queda. Para el arroz y las plantas trepadoras, pon el plano a la altura del bloque de abajo: llega a lo que crece encima.

<RecipeFor id="applied_synapse:crop_harvester_module" />

## Módulo de replantado

<ItemGrid>
  <ItemIcon id="applied_synapse:replant_module" />
</ItemGrid>

Vuelve a plantar lo que recoge el módulo de cosecha. La semilla sale de lo recogido, o de tu red si no había ninguna.

<RecipeFor id="applied_synapse:replant_module" />

## Tarjeta de alcance

<ItemGrid>
  <ItemIcon id="applied_synapse:range_card" />
</ItemGrid>

Amplía el área: 3x3 con una tarjeta, y luego 5x5, 7x7 y 9x9 con cuatro. El área mide un bloque de alto.

<RecipeFor id="applied_synapse:range_card" />

## Mejoras

*   Los módulos de arriba, uno de cada
*   Tarjeta de alcance, hasta cuatro
*   <ItemLink id="ae2:speed_card" /> hace que trabaje más rápido

Las tarjetas de velocidad y de alcance suben la energía que gasta por bloque.

## Receta

<RecipeFor id="applied_synapse:harvesting_plane" />
