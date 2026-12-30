---
navigation:
  parent: index.md
  title: Anillo ME
  icon: applied_synapse:me_ring
  position: 30
categories:
  - synapse ring
item_ids:
  - applied_synapse:me_ring
  - applied_synapse:auto_feed_card
  - applied_synapse:hud_card
  - applied_synapse:arrow_supply_card
  - applied_synapse:totem_backup_card
  - applied_synapse:rocket_supply_card
  - applied_synapse:quick_deposit_card
  - applied_synapse:recharge_card
  - applied_synapse:overflow_card
  - applied_synapse:loadout_card
  - applied_synapse:lamplighter_card
  - applied_synapse:signal_card
  - applied_synapse:dense_energy_card
  - applied_synapse:singularity_energy_card
  - applied_synapse:creative_energy_card
---

# El anillo ME

<ItemGrid>
  <ItemIcon id="applied_synapse:me_ring" />
</ItemGrid>

Tu red, en el dedo. Las tarjetas que pones en el anillo deciden lo que hace: darte de comer del almacenamiento, buscar
flechas, reponer un tótem gastado.

Para enlazarlo con una red, ponlo en la ranura de arriba a la derecha de una <ItemLink id="ae2:security_station" />, como
una [terminal inalámbrica](ae2:features/me-network/wireless-access.md). Funciona dentro del alcance de los puntos de acceso
de esa red.

Póntelo en la ranura del anillo, que se abre junto al peto cuando lo señalas, o haz clic derecho con él. Pulsa N para abrir su pantalla.

## Energía

El anillo guarda 200k AE. Cárgalo en un <ItemLink id="ae2:charger" />, cerca de un [pilón de carga](charging_pylon.md) o con una
tarjeta de recarga. Cada tarjeta activa gasta 1 AE/t mientras el anillo está al alcance de su red, y mover un objeto cuesta
10 AE.

La ranura de debajo del anillo admite una tarjeta de energía:

| Tarjeta | Batería | Con cuatro tarjetas activas |
|---|---|---|
| Ninguna | 200k AE | 40 minutos |
| <ItemLink id="ae2:energy_card" /> | 400k AE | 1,4 horas |
| <ItemLink id="applied_synapse:dense_energy_card" /> | 1,8M AE | 6 horas |
| <ItemLink id="applied_synapse:singularity_energy_card" /> | 13M AE | 45 horas |

## Tarjetas

El anillo tiene cuatro ranuras de tarjeta, y otra encima del anillo para la tarjeta de HUD ME. Haz clic en el nombre de una
tarjeta en la pantalla del anillo para encenderla o
apagarla, o en el ojo para la de HUD ME.

### Tarjeta de autoalimentación

<ItemGrid>
  <ItemIcon id="applied_synapse:auto_feed_card" />
</ItemGrid>

Come de tu red cuando tienes hambre. Haz clic en la comida pequeña junto a su nombre en la pantalla del anillo, o clic derecho
con la tarjeta en la mano, para elegir cómo:

- **Comer solo**: come cuando tu comida baja a 14, la más grande que quepa. Un servidor puede cambiar ese número.
- **Siempre lleno**: come en cuanto algo cabe, para que sigas curándote. Una tarjeta nueva empieza así.
- **Saturación inteligente**: espera a la comida que más dura, sin desperdiciar nada. Come antes si estás herido.

Pon comidas en la lista con un clic, o con mayús y clic. El botón de encima dice qué significa la lista: **No comer estas** o
**Solo comer estas**.

**Guardar caras** conserva la comida dorada, la que tiene el nombre de color y la que da efectos, de cualquier mod. Lo que
nombres en **Solo comer estas** se come igual. Las manzanas doradas y la comida que sienta mal se quedan siempre en la red.

<RecipeFor id="applied_synapse:auto_feed_card" />

### Tarjeta de HUD ME

<ItemGrid>
  <ItemIcon id="applied_synapse:hud_card" />
</ItemGrid>

Muestra tu red en el [HUD](hud.md) y te avisa ahí cuando termina una fabricación tuya. Tiene su propia ranura.

<RecipeFor id="applied_synapse:hud_card" />

### Tarjeta de suministro de flechas

<ItemGrid>
  <ItemIcon id="applied_synapse:arrow_supply_card" />
</ItemGrid>

Los arcos y ballestas cogen flechas de tu red cuando no llevas ninguna. Las flechas con efecto solo se usan si enciendes el
botón pequeño de la flecha, junto a la tarjeta.

<RecipeFor id="applied_synapse:arrow_supply_card" />

### Tarjeta de tótem de reserva

<ItemGrid>
  <ItemIcon id="applied_synapse:totem_backup_card" />
</ItemGrid>

Te pone un tótem nuevo en la mano secundaria después de que uno te salve, o en su hueco de antes si la tienes ocupada. Cuesta
1.000 AE y funciona una vez cada 5 minutos, así que no te quedes en la lava. Si no puede reponerlo al momento, lo hace en cuanto pueda.

<RecipeFor id="applied_synapse:totem_backup_card" />

### Tarjeta de suministro de cohetes

<ItemGrid>
  <ItemIcon id="applied_synapse:rocket_supply_card" />
</ItemGrid>

Mantiene 16 cohetes en tu mano secundaria mientras planeas. No usa los que llevan estrella de fuegos artificiales.

<RecipeFor id="applied_synapse:rocket_supply_card" />

### Tarjeta de depósito rápido

<ItemGrid>
  <ItemIcon id="applied_synapse:quick_deposit_card" />
</ItemGrid>

Pulsa I para mandar tu inventario a la red. La barra rápida, la armadura y la mano secundaria se quedan contigo.

<RecipeFor id="applied_synapse:quick_deposit_card" />

### Tarjeta de recarga

<ItemGrid>
  <ItemIcon id="applied_synapse:recharge_card" />
</ItemGrid>

Carga el anillo poco a poco con tu red mientras estás a su alcance, y también el terminal que lleva dentro.

<RecipeFor id="applied_synapse:recharge_card" />

### Tarjeta de desbordamiento

<ItemGrid>
  <ItemIcon id="applied_synapse:overflow_card" />
</ItemGrid>

Con el inventario lleno, los objetos que pisas van a la red.

<RecipeFor id="applied_synapse:overflow_card" />

### Tarjeta de equipamiento

<ItemGrid>
  <ItemIcon id="applied_synapse:loadout_card" />
</ItemGrid>

Agáchate y pulsa la tecla del punto (.) para guardar tu barra rápida. Después, la misma tecla la rellena desde la red. No toca las ranuras con otra cosa,
y una herramienta gastada cuenta como la misma.

<RecipeFor id="applied_synapse:loadout_card" />

### Tarjeta de farolero

<ItemGrid>
  <ItemIcon id="applied_synapse:lamplighter_card" />
</ItemGrid>

Coloca una antorcha de la red a tus pies cuando andas por una cueva o un edificio a oscuras. A cielo abierto no hace nada.
Agáchate para que espere.

<RecipeFor id="applied_synapse:lamplighter_card" />

## Terminal inalámbrico

Pon un [terminal inalámbrico](ae2:features/me-network/wireless-access.md) en la ranura a la izquierda del anillo. Su tecla
lo abre como si lo llevaras encima, y usa la conexión del anillo: no hace falta vincularlo ni darle tarjetas de alcance. Conserva su
batería y sus ajustes, y sigue vinculado a la misma red cuando lo sacas.

También caben los terminales de otros mods. Con un terminal universal tienes todos los que lleve.

## Tarjeta de señal

<ItemImage id="applied_synapse:signal_card" scale="2" />

Va en la ranura a la derecha del anillo. El anillo, y el terminal que lleva, llegan entonces a tu red desde cualquier distancia y
dimensión. Mientras estás fuera del alcance normal, le cuesta al anillo 10 AE/t.

La tarjeta no carga chunks. Tu base tiene que seguir cargada, por ejemplo con un <ItemLink id="ae2:spatial_anchor" />.

<RecipeFor id="applied_synapse:signal_card" />

## Tarjetas de energía

<ItemGrid>
  <ItemIcon id="applied_synapse:dense_energy_card" />
  <ItemIcon id="applied_synapse:singularity_energy_card" />
</ItemGrid>

La tarjeta de energía densa suma ocho baterías y la de singularidad suma 64. Solo caben en el anillo.

<RecipeFor id="applied_synapse:dense_energy_card" />

<RecipeFor id="applied_synapse:singularity_energy_card" />

## Puntos de ruta

Escribe un nombre en la pantalla del anillo y pulsa **Añadir** para guardar dónde estás. El anillo guarda 16 puntos y los
muestra en la brújula del HUD y en tu [mod de mapa](integrations.md), si tienes uno.

Pulsa la tecla de la coma (,) para marcar el bloque que miras para todos los que lleven un anillo de la misma red. Las marcas duran 5 minutos.

## Bloqueo

Si la [estación de seguridad](security_station.md) de la red es tuya, **Bloquear red** en la pantalla del anillo cierra todas
las terminales a todos menos a ti, estés donde estés dentro del alcance.

## Receta

<RecipeFor id="applied_synapse:me_ring" />
