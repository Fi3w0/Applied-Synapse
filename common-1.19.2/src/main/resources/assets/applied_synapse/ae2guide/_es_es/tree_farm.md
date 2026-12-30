---
navigation:
  parent: index.md
  title: Granja de árboles
  icon: minecraft:oak_sapling
  position: 25
categories:
  - synapse devices
---

# Granja de árboles

Una granja pequeña que tala un árbol, guarda la madera y planta sola el siguiente brote.

![La granja de árboles vista desde arriba, con sus partes numeradas.](assets/tree_farm.png)

*   (1) Plano de cosecha, mirando al brote, con un módulo de tala.
*   (2) Plano de formación, mirando al brote. Filtro: el brote.
*   (3) Bus de exportación, mirando a la interfaz. Filtro: el brote.
*   (4) Interfaz, vacía.
*   (5) Fibra de cuarzo, entre los dos cables.

## Qué necesitas

*   Un <ItemLink id="applied_synapse:harvesting_plane" /> con un <ItemLink id="applied_synapse:tree_feller_module" />
*   Un <ItemLink id="ae2:formation_plane" />, un <ItemLink id="ae2:export_bus" />, una <ItemLink id="ae2:interface" /> y una <ItemLink id="ae2:quartz_fiber" />
*   Cables de dos colores, para que no se unan
*   Dos [canales](ae2:features/me-network/channels.md) libres en tu red principal, y un montón de brotes en ella

## Cómo se construye

1.  Planta un brote en tierra o hierba. Deja libre el espacio de encima, o el árbol no podrá crecer.
2.  Lleva el primer cable (cian) desde tu red principal hasta pasar el brote. Pon en él el <ItemLink id="applied_synapse:harvesting_plane" /> (1).
3.  Lleva el segundo cable (morado) por el otro lado. Pon en él el <ItemLink id="ae2:formation_plane" /> (2) y filtra el brote.
4.  Pon el <ItemLink id="ae2:export_bus" /> (3) al final del primer cable, elige el brote, y coloca la <ItemLink id="ae2:interface" /> (4) delante.
5.  Conecta la <ItemLink id="ae2:interface" /> al segundo cable.
6.  Pon la <ItemLink id="ae2:quartz_fiber" /> (5) donde se juntan los dos cables. Pasa la energía y mantiene las redes separadas.

**La <ItemLink id="ae2:interface" /> solo puede tocar la primera red a través del <ItemLink id="ae2:export_bus" />.** Si también toca un cable, un controlador o una
unidad de esa red, las dos redes se vuelven una y no se planta nada.

## Cómo funciona

Un <ItemLink id="ae2:formation_plane" /> solo coloca lo que se guarda en su red. Por eso tiene una red pequeña propia: el <ItemLink id="ae2:export_bus" /> saca
brotes de tu almacenamiento hacia la <ItemLink id="ae2:interface" />, y el único sitio al que pueden ir es el suelo.

El <ItemLink id="applied_synapse:harvesting_plane" /> tala el árbol y recoge los brotes y manzanas que caen cerca. Un roble suele devolver más brotes de los que cuesta.
Los árboles que necesitan cuatro brotes, como el roble oscuro, no sirven para esta granja.

## Cómo mejorarla

*   Con cada <ItemLink id="ae2:speed_card" />, el <ItemLink id="applied_synapse:harvesting_plane" /> tala más rápido.
*   Para tener más árboles, repite el brote y sus dos planos a lo largo de los cables, cada siete bloques más o menos. Un
    <ItemLink id="ae2:export_bus" /> y una <ItemLink id="ae2:interface" /> bastan para una fila. Un cable normal lleva ocho canales.
*   Los árboles necesitan luz. Pon unas lámparas alrededor para que también crezca de noche.
