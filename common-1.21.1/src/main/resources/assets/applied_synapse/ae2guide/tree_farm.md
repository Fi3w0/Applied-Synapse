---
navigation:
  parent: index.md
  title: Tree Farm
  icon: minecraft:oak_sapling
  position: 25
categories:
  - synapse devices
---

# Tree Farm

A small farm that fells a tree, stores the wood and plants the next sapling by itself. Turn the model around, and point
at a part to see its settings.

<GameScene zoom="4" interactive={true}>
  <ImportStructure src="assets/tree_farm.snbt" />

  <BoxAnnotation color="#dddddd" min="1 1 2" max="2 2 2.3">
    (1) Harvesting Plane, facing the sapling, with a Tree Feller Module.
  </BoxAnnotation>

  <BoxAnnotation color="#dddddd" min="1 1 0.7" max="2 2 1">
    (2) Formation Plane, facing the sapling. Filter: the sapling.
  </BoxAnnotation>

  <BoxAnnotation color="#dddddd" min="3.6 1.2 2.2" max="4 1.8 2.8">
    (3) Export Bus, facing the Interface. Filter: the sapling.
  </BoxAnnotation>

  <BoxAnnotation color="#dddddd" min="4 1 2" max="5 2 3">
    (4) Interface, left empty.
  </BoxAnnotation>

  <BoxAnnotation color="#dddddd" min="3.3 1.3 1" max="3.7 1.7 1.3">
    (5) Quartz Fiber, between the two cables.
  </BoxAnnotation>

  <BoxAnnotation color="#dddddd" min="2 1 1" max="3 2 2">
    (6) Growth Accelerator, with one end on the sapling and the other on the cable.
  </BoxAnnotation>

  <DiamondAnnotation pos="0.5 1.5 2.5" color="#00ff00">
    To your main network
  </DiamondAnnotation>

  <IsometricCamera yaw="215" pitch="40" />
</GameScene>

## What You Need

*   One <ItemLink id="applied_synapse:harvesting_plane" /> with a <ItemLink id="applied_synapse:tree_feller_module" />
*   One <ItemLink id="ae2:formation_plane" />, one <ItemLink id="ae2:export_bus" />, one <ItemLink id="ae2:interface" /> and one <ItemLink id="ae2:quartz_fiber" />
*   One <ItemLink id="ae2:growth_accelerator" />. The farm also works without it, much slower
*   Cables in two colors, so they do not join
*   Two free [channels](ae2:ae2-mechanics/channels.md) on your main network, and a stack of saplings in it

## Building It

1.  Plant a sapling on dirt or grass. Leave the space above the farm free, or the tree cannot grow.
2.  Run the first cable (cyan) from your main network past the sapling. Put the <ItemLink id="applied_synapse:harvesting_plane" /> (1) on it.
3.  Run the second cable (purple) along the other side. Put the <ItemLink id="ae2:formation_plane" /> (2) on it and set its filter to the sapling.
4.  Put the <ItemLink id="ae2:export_bus" /> (3) at the end of the first cable, set it to the sapling, and place the <ItemLink id="ae2:interface" /> (4) in front of it.
5.  Connect the <ItemLink id="ae2:interface" /> to the second cable.
6.  Put the <ItemLink id="ae2:quartz_fiber" /> (5) where both cables meet. It passes on power and keeps the networks apart.
7.  Put the <ItemLink id="ae2:growth_accelerator" /> (6) beside the sapling. Only its two
    ends take power: turn it until the cable connects.

**The <ItemLink id="ae2:interface" /> may touch the first network only through the <ItemLink id="ae2:export_bus" />.** If it also touches a cable, a
controller or a drive of that network, both networks become one and nothing gets planted.

## How It Works

A <ItemLink id="ae2:formation_plane" /> only places what is being stored in its network. That is why it has a small network of its own: the
<ItemLink id="ae2:export_bus" /> pushes saplings out of your storage into the <ItemLink id="ae2:interface" />, and the only place they can go is the ground.

The <ItemLink id="applied_synapse:harvesting_plane" /> fells the tree and picks up saplings and apples that fall nearby. An oak usually gives back more saplings than
it costs. Trees that need four saplings, such as dark oak, do not fit this farm.

## Making It Better

*   Each <ItemLink id="ae2:speed_card" /> in the <ItemLink id="applied_synapse:harvesting_plane" /> fells the tree faster.
*   For more trees, repeat the sapling and its two planes along both cables, about seven blocks apart. One <ItemLink id="ae2:export_bus" /> and
    one <ItemLink id="ae2:interface" /> are enough for a row. A plain cable carries eight channels.
*   Trees need light. Put a few lamps around the farm so it also grows at night.
