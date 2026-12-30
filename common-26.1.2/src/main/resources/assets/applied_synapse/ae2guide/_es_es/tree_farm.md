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

Una granja pequeña que tala un árbol, guarda la madera y planta sola el siguiente brote. Gira el modelo y señala una
pieza para ver cómo se configura.

<GameScene zoom="4" interactive={true}>
  <ImportStructure src="assets/tree_farm.snbt" />

  <BoxAnnotation color="#dddddd" min="1 1 2" max="2 2 2.3">
    (1) Plano de cosecha, mirando al brote, con un módulo de tala.
  </BoxAnnotation>

  <BoxAnnotation color="#dddddd" min="1 1 0.7" max="2 2 1">
    (2) Plano de formación, mirando al brote. Filtro: el brote.
  </BoxAnnotation>

  <BoxAnnotation color="#dddddd" min="3.6 1.2 2.2" max="4 1.8 2.8">
    (3) Bus de exportación, mirando a la interfaz. Filtro: el brote.
  </BoxAnnotation>

  <BoxAnnotation color="#dddddd" min="4 1 2" max="5 2 3">
    (4) Interfaz, vacía.
  </BoxAnnotation>

  <BoxAnnotation color="#dddddd" min="3.3 1.3 1" max="3.7 1.7 1.3">
    (5) Fibra de cuarzo, entre los dos cables.
  </BoxAnnotation>

  <BoxAnnotation color="#dddddd" min="2 1 1" max="3 2 2">
    (6) Acelerador de crecimiento, con un extremo en el brote y el otro en el cable.
  </BoxAnnotation>

  <DiamondAnnotation pos="0.5 1.5 2.5" color="#00ff00">
    A tu red principal
  </DiamondAnnotation>

  <IsometricCamera yaw="215" pitch="40" />
</GameScene>

## Qué necesitas

*   Un <ItemLink id="applied_synapse:harvesting_plane" /> con un <ItemLink id="applied_synapse:tree_feller_module" />
*   Un <ItemLink id="ae2:formation_plane" />, un <ItemLink id="ae2:export_bus" />, una <ItemLink id="ae2:interface" /> y una <ItemLink id="ae2:quartz_fiber" />
*   Un <ItemLink id="ae2:growth_accelerator" />. La granja también funciona sin él, pero mucho más despacio
*   Cables de dos colores, para que no se unan
*   Dos [canales](ae2:ae2-mechanics/channels.md) libres en tu red principal, y un montón de brotes en ella

## Cómo se construye

1.  Planta un brote en tierra o hierba. Deja libre el espacio de encima, o el árbol no podrá crecer.
2.  Lleva el primer cable (cian) desde tu red principal hasta pasar el brote. Pon en él el <ItemLink id="applied_synapse:harvesting_plane" /> (1).
3.  Lleva el segundo cable (morado) por el otro lado. Pon en él el <ItemLink id="ae2:formation_plane" /> (2) y filtra el brote.
4.  Pon el <ItemLink id="ae2:export_bus" /> (3) al final del primer cable, elige el brote, y coloca la <ItemLink id="ae2:interface" /> (4) delante.
5.  Conecta la <ItemLink id="ae2:interface" /> al segundo cable.
6.  Pon la <ItemLink id="ae2:quartz_fiber" /> (5) donde se juntan los dos cables. Pasa la energía y mantiene las redes separadas.
7.  Pon el <ItemLink id="ae2:growth_accelerator" /> (6) junto al brote. La energía solo entra por
    sus dos extremos: gíralo hasta que el cable se conecte.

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
