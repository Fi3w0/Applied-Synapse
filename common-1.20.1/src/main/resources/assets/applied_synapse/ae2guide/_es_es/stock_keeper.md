---
navigation:
  parent: index.md
  title: Guardián de existencias ME
  icon: applied_synapse:me_stock_keeper
  position: 10
categories:
  - synapse crafting
item_ids:
  - applied_synapse:me_stock_keeper
---

# El guardián de existencias

<BlockImage id="applied_synapse:me_stock_keeper" p:powered="true" scale="8" />

El guardián de existencias deja sueltos unos cuantos objetos en el
[almacenamiento de la red](ae2:ae2-mechanics/import-export-storage.md) y comprime el resto en bloques. Pídele 256 lingotes de
hierro y verás 256 lingotes en tu terminal; lo que pase de ahí lo guarda dentro como bloques de hierro.

Los bloques siguen contando como almacenamiento de la red. El guardián también aporta el
[patrón](ae2:items-blocks-machines/patterns.md) para deshacerlos, así que la
[autofabricación](ae2:ae2-mechanics/autocrafting.md) puede volver a convertirlos en lingotes cuando los necesite.

Necesita un [canal](ae2:ae2-mechanics/channels.md).

## Reglas

La fila de arriba tiene nueve ranuras, una por objeto. Haz clic en una ranura con un objeto o arrástralo desde JEI. La
ranura de debajo muestra en qué bloque se comprime. Haz clic derecho en una ranura para vaciarla.

Haz clic derecho con un cubo o un tanque para elegir su fluido. Los fluidos no se comprimen, pero los demás ajustes
funcionan y cuentan en cubos.

Un objeto solo se comprime si la receta va en los dos sentidos: nueve o cuatro en uno, y uno en la misma cantidad.

Por encima de tu número también queda suelto un pequeño margen (16 por defecto), para que el guardián no pase el día
comprimiendo y deshaciendo los mismos lingotes.

## Ajustes

Cada regla tiene los suyos:

*   **Mantener sin comprimir**: cuántos dejar sin comprimir
*   **Rellenar desde bloques**: deshace bloques de la red cuando quedan pocos sueltos. Espera mientras haya una CPU de fabricación ocupada
*   **Fabricar si falta**: encarga más cuando no bastan los sueltos y los comprimidos juntos
*   **Máximo**: lo más que puede haber en la red, entre sueltos y comprimidos. Lo que sobre se exporta a un inventario
    pegado al guardián o se borra, según el botón que hay junto a la casilla

Cuidado con borrar: lo borrado no vuelve.

Si un ajuste se pone rojo, pasa el ratón por encima para ver qué le falta.

## Fabricación

El guardián lleva dentro un pequeño ensamblador que hace un trabajo cada vez. Si tu red tiene un patrón para lo mismo y una
[CPU de fabricación](ae2:items-blocks-machines/crafting_cpu_multiblock.md) libre, usa eso.

Al romper el bloque se conserva lo que tiene comprimido. Como un horno, se para cuando su chunk no está activo.

## Mejoras

El guardián acepta estas [mejoras](ae2:items-blocks-machines/upgrade_cards.md):

*   <ItemLink id="ae2:speed_card" /> acelera su propia fabricación

Agáchate y haz clic derecho con una <ItemLink id="ae2:memory_card" /> para copiar las reglas a otro guardián.

## Receta

<RecipeFor id="applied_synapse:me_stock_keeper" />
