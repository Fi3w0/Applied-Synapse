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
- `c:` es el conjunto compartido que usan NeoForge y Fabric, para que los mods se pongan de
  acuerdo en nombres como `c:ingots/iron`. Es el que más vas a usar.
- El espacio de nombres propio de un mod, como `somemod:`, tiene los grupos privados de ese
  mod.
- `forge:` es el nombre antiguo del conjunto compartido. NeoForge se pasó a `c:` en
  Minecraft 1.20.5, y 26.1 ya no lee `forge:`. Una regla con una etiqueta `forge:` no
  coincide con nada.

Fabric usa los mismos nombres `c:`, pero ahí una etiqueta puede contener cosas distintas.
Una guía de Fabric es una pista, no una prueba.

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
| Polvos | `#c:dusts` | Solo polvo de redstone y de piedra luminosa en vanilla. |
| Toda la armadura | `#c:armors` | También armadura para caballo, para lobo y para nautilo. |
| Armadura de jugador | `#c:armors/humanoid` | Incluye el caparazón de tortuga. Sin élitros. |
| Cascos | `#minecraft:head_armor` | Incluye el caparazón de tortuga. |
| Petos | `#minecraft:chest_armor` | Sin élitros. |
| Pantalones | `#minecraft:leg_armor` | |
| Botas | `#minecraft:foot_armor` | |
| Espadas | `#minecraft:swords` | |
| Picos | `#minecraft:pickaxes` | |
| Hachas | `#minecraft:axes` | |
| Palas | `#minecraft:shovels` | |
| Azadas | `#minecraft:hoes` | |
| Lanzas | `#minecraft:spears` | |
| Herramientas y armas | `#c:tools` | Mucho más amplia que las herramientas, mira abajo. |
| Armas cuerpo a cuerpo | `#c:tools/melee_weapon` | Espadas, hachas, lanzas, maza, tridente. |
| Armas a distancia | `#c:tools/ranged_weapon` | Arco, ballesta, tridente. |
| Pociones | `#c:potions` | Pociones normales, arrojadizas y persistentes. Sin flechas con efecto. |
| Semillas | `#c:seeds` | Trigo, remolacha, sandía, calabaza, plantorcha, vaina de planta odre. |
| Cultivos | `#c:crops` | Aquí la sandía y la calabaza son los bloques, no las rodajas. |
| Troncos | `#minecraft:logs` | También madera, troncos sin corteza y tallos del Nether. |
| Solo troncos de la superficie | `#minecraft:logs_that_burn` | Sin tallos carmesí ni distorsionados. |
| Brotes | `#minecraft:saplings` | Incluye azaleas y el propágulo de mangle. |
| Comida | `#c:foods` | Más amplia de lo que crees, mira abajo. |
| Carne cruda | `#c:foods/raw_meat` | Filete, chuleta de cerdo, pollo, conejo y cordero crudos. Sin pescado. |
| Pescado crudo | `#c:foods/raw_fish` | Incluye el pez globo. |
| Tintes | `#c:dyes` | Los 16 tintes. |
| Cajas de shulker | `#c:shulker_boxes` | Todos los colores y la normal. |
| Discos de música | `#c:music_discs` | |

Lo que contienen las amplias:

- `#c:tools`: picos, hachas, palas, azadas, espadas, lanzas, arco, ballesta, tridente,
  maza, escudo, tijeras, mechero, caña de pescar y pincel.
- `#c:foods`: la comida de siempre, más manzanas doradas, carne podrida, ojos de araña,
  patatas venenosas, pez globo, frascos con miel, tarta y frascos ominosos.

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
- Las etiquetas paraguas llegan más lejos de lo que esperas. `#c:armors` mueve la armadura
  para caballo, y `#c:tools` mueve espadas y arcos.
- Una etiqueta solo contiene lo que los mods y datapacks pusieron en ella. Si a
  `#c:ores/iron` le falta un mineral de un mod, ese mod no lo etiquetó.
- Los datapacks y KubeJS pueden cambiar las etiquetas, así que una etiqueta puede ser
  distinta entre servidores.
- Los nombres de etiqueta son exactos: ninguna etiqueta se llama `#c:ingots/*`. Pero en una
  regla del filtro de reglas, `*` es un comodín dentro del nombre de la etiqueta, así que
  `#c:ingots/*` coincide con cualquier objeto de una etiqueta bajo `c:ingots/`. La etiqueta
  paraguas `#c:ingots` suele ser más sencilla.
- Para quien hace datapacks: en 26.1 la carpeta de etiquetas va en singular,
  `data/<namespace>/tags/item/`, no `items/`.

## Ejemplos prácticos

**Granja de mobs.** Un bus de importación de AE2 saca todo del cofre de la granja. Un bus
de almacenamiento por reglas está en otro cofre para equipo, con más prioridad que tus
unidades, así que lo que acepta va ahí primero. Sus reglas:

1. permitir encantado
2. permitir `#c:armors`
3. permitir `#c:tools`

La armadura, las espadas, los arcos y todo lo encantado va al cofre de equipo. La carne
podrida, los huesos, las flechas y los lingotes de hierro no coinciden con ninguna regla,
se deniegan y van a las unidades. La armadura para caballo, si la suelta un mob, también va
al cofre de equipo.

**Línea de minerales.** Un bus de importación por reglas en el cofre que llena tu minero,
con estas reglas:

1. denegar `#c:ores/iron`
2. permitir `#c:ores`
3. permitir `#c:raw_materials`

Entran todas las menas menos la de hierro, más el cobre, el oro y el hierro en bruto.

**Granja de árboles.** Un bus por reglas permite `#minecraft:logs` y otro permite
`#minecraft:saplings`, así los troncos y los brotes pueden ir a almacenamientos distintos.
Las hojas de roble y de roble oscuro también sueltan manzanas: permite `#c:foods/fruit` en
uno de los buses para recogerlas.
