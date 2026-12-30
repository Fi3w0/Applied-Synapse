---
navigation:
  parent: index.md
  title: Etiquetas
  icon: minecraft:name_tag
  position: 70
categories:
  - synapse reference
---

# Etiquetas

Qué son las etiquetas de objetos y cuáles te interesan para un [filtro de reglas](rule_filter.md).

## Qué es una etiqueta

Una etiqueta es un grupo de objetos con nombre. Cuando una regla dice `#c:ingots/iron`,
significa "cualquier objeto del grupo llamado `c:ingots/iron`". El `#` solo indica que es
una etiqueta y no un objeto.

Una etiqueta puede contener otras etiquetas. `#c:ores` contiene `#c:ores/iron`,
`#c:ores/gold` y demás, así que coincide con todos los minerales de todas ellas. A una
etiqueta así se le llama etiqueta paraguas.

Los mods y los datapacks llenan los grupos. Un mineral de un mod solo está en
`#c:ores/iron` si su mod lo puso ahí.

## De quién es un nombre

La parte antes de los dos puntos es el espacio de nombres: quién es dueño del nombre.

- `minecraft:` es vanilla, por ejemplo `#minecraft:logs`.
- `c:` es el conjunto compartido en Fabric, para que los mods se pongan de acuerdo en nombres
  como `c:ingots/iron`. Es el que más vas a usar.
- El espacio de nombres propio de un mod, como `somemod:`, tiene los grupos privados de ese
  mod.
- `forge:` es el conjunto compartido en Forge. Una guía escrita para él no encaja aquí:
  escribe `c:` en su lugar y comprueba que la etiqueta existe.

Muchos mods de Fabric de esta versión escriben `c:iron_ores` en vez de `c:ores/iron`. Las
etiquetas de la chuleta de abajo incluyen esos nombres antiguos.

## Ver las etiquetas de un objeto

- En este mod: pon el objeto en la ranura del selector de etiquetas de la pantalla del
  filtro de reglas. Lista todas las etiquetas del objeto. Haz clic en una para añadirla
  como regla.
- EMI (un mod aparte) tiene una categoría de etiquetas en sus pantallas de recetas.
- Vanilla no puede. La información de F3+H muestra el id del objeto pero no las
  etiquetas, y `/tag` es para etiquetas de entidades, no de objetos.

## Chuleta

| Para mover esto | Escribe | Ojo |
|---|---|---|
| Mena de hierro | `#c:ores/iron` | Mena de hierro de piedra y de pizarra profunda. |
| Todas las menas | `#c:ores` | Incluye escombros ancestrales y mena de cuarzo del Nether. |
| Hierro en bruto | `#c:raw_materials/iron` | El objeto, no el bloque de hierro en bruto. |
| Todo el metal en bruto | `#c:raw_materials` | Solo cobre, oro y hierro en bruto en vanilla. |
| Lingotes de hierro | `#c:ingots/iron` | |
| Bloques de hierro | `#c:storage_blocks/iron` | Los bloques de hierro en bruto son `#c:storage_blocks/raw_iron`. |
| Pepitas de hierro | `#c:nuggets/iron` | |
| Gemas | `#c:gems` | También fragmentos de amatista, cristales de prismarina y cuarzo. |
| Polvos | `#c:dusts` | Polvo de redstone, polvo de piedra luminosa y fragmentos de prismarina en vanilla. |
| Armadura de jugador | `#c:armors` | Incluye el caparazón de tortuga. Sin élitros. |
| Cascos | `#c:armors/helmets` | Incluye el caparazón de tortuga. |
| Petos | `#c:armors/chestplates` | Sin élitros. |
| Pantalones | `#c:armors/leggings` | |
| Botas | `#c:armors/boots` | |
| Espadas | `#minecraft:swords` | |
| Picos | `#minecraft:pickaxes` | |
| Hachas | `#minecraft:axes` | |
| Palas | `#minecraft:shovels` | |
| Azadas | `#minecraft:hoes` | |
| Herramientas y armas | `#c:tools` | Mucho más amplia que las herramientas, mira abajo. |
| Arcos | `#c:tools/bows` | Las ballestas son `#c:tools/crossbows`. |
| Semillas | `#c:seeds` | Trigo, remolacha, sandía, calabaza. |
| Cultivos | `#c:crops` | Trigo, zanahorias, patatas, remolacha y verrugas del Nether. |
| Troncos | `#minecraft:logs` | También madera, troncos sin corteza y tallos del Nether. |
| Solo troncos de la superficie | `#minecraft:logs_that_burn` | Sin tallos carmesí ni distorsionados. |
| Brotes | `#minecraft:saplings` | Incluye azaleas y el propágulo de mangle. |
| Pescado | `#minecraft:fishes` | Crudo y cocinado, y el pez globo. |
| Tintes | `#c:dyes` | Los 16 tintes. |
| Discos de música | `#minecraft:music_discs` | |

`#c:tools` contiene picos, hachas, palas, azadas, espadas, arco, ballesta, tridente, escudo y
caña de pescar. Las tijeras están en `#c:shears`. La comida está en
`#c:foods`, las pociones en `#c:potions` y las cajas de shulker en `#c:shulker_boxes`.

Esto no son etiquetas. Son tipos de regla del filtro de reglas:

| Para mover esto | Regla |
|---|---|
| Objetos encantados | encantado |
| Objetos dañados | dañado |
| Objetos que no se apilan | no apilable |
| Objetos con datos extra, como un nombre propio | con datos |
| Todo lo de un mod | mod |
| Un objeto exacto | objeto |

## Cómo deciden las reglas

- Las reglas se comprueban desde arriba. La primera regla que coincide con un objeto
  decide, permitir o denegar. Las reglas de debajo ya no se miran para ese objeto.
- Si no coincide ninguna regla, el objeto se deniega. El botón **Resto: denegar** lo
  cambia a **Resto: permitir**, y entonces se permite lo que no coincide con ninguna regla.
- Por eso una regla de denegar tiene que ir encima de la regla de permitir más amplia a la
  que le abre un hueco.

## Errores típicos

- Orden equivocado: permitir `#c:ores` y luego denegar `#c:ores/iron`. La mena de hierro
  coincide con la primera regla y se permite, así que la de denegar nunca cuenta. Pon
  primero la de denegar.
- Las etiquetas paraguas llegan más lejos de lo que esperas. `#c:armors` incluye el caparazón
  de tortuga, y `#c:tools` mueve espadas y arcos.
- Una etiqueta solo contiene lo que los mods y datapacks pusieron en ella. Si a
  `#c:ores/iron` le falta un mineral de un mod, ese mod no lo etiquetó.
- Los datapacks y KubeJS pueden cambiar las etiquetas, así que una etiqueta puede ser
  distinta entre servidores.
- Los nombres de etiqueta son exactos: ninguna etiqueta se llama `#c:ingots/*`. Pero en una
  regla del filtro de reglas, `*` es un comodín dentro del nombre de la etiqueta, así que
  `#c:ingots/*` coincide con cualquier objeto de una etiqueta bajo `c:ingots/`. La etiqueta
  paraguas `#c:ingots` suele ser más sencilla.
- Para quien hace datapacks: en esta versión la carpeta de etiquetas va en plural,
  `data/<namespace>/tags/items/`, no `item/`.

## Ejemplos prácticos

**Granja de mobs.** Un bus de importación de AE2 saca todo del cofre de la granja. Un bus
de almacenamiento por reglas está en otro cofre para equipo, con más prioridad que tus
unidades, así que lo que acepta va ahí primero. Sus reglas:

1. permitir encantado
2. permitir `#c:armors`
3. permitir `#c:tools`

La armadura, las espadas, los arcos y todo lo encantado va al cofre de equipo. La carne
podrida, los huesos, las flechas y los lingotes de hierro no coinciden con ninguna regla,
se deniegan y van a las unidades. La armadura para caballo sin encantar también va
a las unidades.

**Línea de minerales.** Un bus de importación por reglas en el cofre que llena tu minero,
con estas reglas:

1. denegar `#c:ores/iron`
2. permitir `#c:ores`
3. permitir `#c:raw_materials`

Entran todas las menas menos la de hierro, más el cobre, el oro y el hierro en bruto.

**Granja de árboles.** Un bus por reglas permite `#minecraft:logs` y otro permite
`#minecraft:saplings`, así los troncos y los brotes pueden ir a almacenamientos distintos.
Las hojas de roble y de roble oscuro también sueltan manzanas: permite el objeto
`minecraft:apple` en uno de los buses para recogerlas.
