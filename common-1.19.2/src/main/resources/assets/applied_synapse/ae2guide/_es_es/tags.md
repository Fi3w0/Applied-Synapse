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

Una etiqueta es un grupo de objetos con nombre. Cuando una regla dice `#forge:ingots/iron`,
significa "cualquier objeto del grupo llamado `forge:ingots/iron`". El `#` solo indica que es
una etiqueta y no un objeto.

Una etiqueta puede contener otras etiquetas. `#forge:ores` contiene `#forge:ores/iron`,
`#forge:ores/gold` y demás, así que coincide con todos los minerales de todas ellas. A una
etiqueta así se le llama etiqueta paraguas.

Los mods y los datapacks llenan los grupos. Un mineral de un mod solo está en
`#forge:ores/iron` si su mod lo puso ahí.

## De quién es un nombre

La parte antes de los dos puntos es el espacio de nombres: quién es dueño del nombre.

- `minecraft:` es vanilla, por ejemplo `#minecraft:logs`.
- `forge:` es el conjunto compartido en Forge, para que los mods se pongan de acuerdo en
  nombres como `forge:ingots/iron`. Es el que más vas a usar.
- El espacio de nombres propio de un mod, como `somemod:`, tiene los grupos privados de ese
  mod.
- `c:` es el conjunto compartido en Fabric, y en NeoForge desde Minecraft 1.20.5. Una guía
  escrita para esos no encaja aquí: escribe `forge:` en su lugar y comprueba que la etiqueta
  existe.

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
| Mena de hierro | `#forge:ores/iron` | Mena de hierro de piedra y de pizarra profunda. |
| Todas las menas | `#forge:ores` | Incluye escombros ancestrales y mena de cuarzo del Nether. |
| Hierro en bruto | `#forge:raw_materials/iron` | El objeto, no el bloque de hierro en bruto. |
| Todo el metal en bruto | `#forge:raw_materials` | Solo cobre, oro y hierro en bruto en vanilla. |
| Lingotes de hierro | `#forge:ingots/iron` | |
| Bloques de hierro | `#forge:storage_blocks/iron` | Los bloques de hierro en bruto son `#forge:storage_blocks/raw_iron`. |
| Pepitas de hierro | `#forge:nuggets/iron` | |
| Gemas | `#forge:gems` | También fragmentos de amatista, cristales de prismarina y cuarzo. |
| Polvos | `#forge:dusts` | Polvo de redstone, polvo de piedra luminosa y fragmentos de prismarina en vanilla. |
| Armadura de jugador | `#forge:armors` | Incluye el caparazón de tortuga. Sin élitros. |
| Cascos | `#forge:armors/helmets` | Incluye el caparazón de tortuga. |
| Petos | `#forge:armors/chestplates` | Sin élitros. |
| Pantalones | `#forge:armors/leggings` | |
| Botas | `#forge:armors/boots` | |
| Espadas | `#forge:tools/swords` | |
| Picos | `#forge:tools/pickaxes` | |
| Hachas | `#forge:tools/axes` | |
| Palas | `#forge:tools/shovels` | |
| Azadas | `#forge:tools/hoes` | |
| Herramientas y armas | `#forge:tools` | Mucho más amplia que las herramientas, mira abajo. |
| Arcos | `#forge:tools/bows` | Las ballestas son `#forge:tools/crossbows`. |
| Semillas | `#forge:seeds` | Trigo, remolacha, sandía, calabaza. |
| Cultivos | `#forge:crops` | Trigo, zanahorias, patatas, remolacha y verrugas del Nether. |
| Troncos | `#minecraft:logs` | También madera, troncos sin corteza y tallos del Nether. |
| Solo troncos de la superficie | `#minecraft:logs_that_burn` | Sin tallos carmesí ni distorsionados. |
| Brotes | `#minecraft:saplings` | Incluye azaleas y el propágulo de mangle. |
| Pescado | `#minecraft:fishes` | Crudo y cocinado, y el pez globo. |
| Tintes | `#forge:dyes` | Los 16 tintes. |
| Discos de música | `#minecraft:music_discs` | |

`#forge:tools` contiene picos, hachas, palas, azadas, espadas, arco, ballesta, tridente, escudo y
caña de pescar. Las tijeras están en `#forge:shears`. La comida, las pociones y las cajas de shulker
no tienen etiqueta compartida en esta versión.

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

- Orden equivocado: permitir `#forge:ores` y luego denegar `#forge:ores/iron`. La mena de hierro
  coincide con la primera regla y se permite, así que la de denegar nunca cuenta. Pon
  primero la de denegar.
- Las etiquetas paraguas llegan más lejos de lo que esperas. `#forge:armors` incluye el caparazón
  de tortuga, y `#forge:tools` mueve espadas y arcos.
- Una etiqueta solo contiene lo que los mods y datapacks pusieron en ella. Si a
  `#forge:ores/iron` le falta un mineral de un mod, ese mod no lo etiquetó.
- Los datapacks y KubeJS pueden cambiar las etiquetas, así que una etiqueta puede ser
  distinta entre servidores.
- Los nombres de etiqueta son exactos: ninguna etiqueta se llama `#forge:ingots/*`. Pero en una
  regla del filtro de reglas, `*` es un comodín dentro del nombre de la etiqueta, así que
  `#forge:ingots/*` coincide con cualquier objeto de una etiqueta bajo `forge:ingots/`. La etiqueta
  paraguas `#forge:ingots` suele ser más sencilla.
- Para quien hace datapacks: en esta versión la carpeta de etiquetas va en plural,
  `data/<namespace>/tags/items/`, no `item/`.

## Ejemplos prácticos

**Granja de mobs.** Un bus de importación de AE2 saca todo del cofre de la granja. Un bus
de almacenamiento por reglas está en otro cofre para equipo, con más prioridad que tus
unidades, así que lo que acepta va ahí primero. Sus reglas:

1. permitir encantado
2. permitir `#forge:armors`
3. permitir `#forge:tools`

La armadura, las espadas, los arcos y todo lo encantado va al cofre de equipo. La carne
podrida, los huesos, las flechas y los lingotes de hierro no coinciden con ninguna regla,
se deniegan y van a las unidades. La armadura para caballo sin encantar también va
a las unidades.

**Línea de minerales.** Un bus de importación por reglas en el cofre que llena tu minero,
con estas reglas:

1. denegar `#forge:ores/iron`
2. permitir `#forge:ores`
3. permitir `#forge:raw_materials`

Entran todas las menas menos la de hierro, más el cobre, el oro y el hierro en bruto.

**Granja de árboles.** Un bus por reglas permite `#minecraft:logs` y otro permite
`#minecraft:saplings`, así los troncos y los brotes pueden ir a almacenamientos distintos.
Las hojas de roble y de roble oscuro también sueltan manzanas: permite el objeto
`minecraft:apple` en uno de los buses para recogerlas.
