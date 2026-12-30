---
navigation:
  parent: index.md
  title: ME Ring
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

# The ME Ring

<ItemGrid>
  <ItemIcon id="applied_synapse:me_ring" />
</ItemGrid>

Your network, on your finger. The cards you put in the ring decide what it does: feed you from storage, find arrows,
replace a used totem.

To pair it with a network, put it in the slot at the top right of an <ItemLink id="ae2:security_station" />, as you would a
[wireless terminal](ae2:features/me-network/wireless-access.md). It works within range of the access points of that network.

Wear it in the ring slot, which opens next to your chestplate when you point at it, or right-click with it. Press N to open its screen.

## Power

The ring holds 200k AE. Charge it in a <ItemLink id="ae2:charger" />, near a [Charging Pylon](charging_pylon.md), or with a
Recharge Card. Each active card uses 1 AE/t while the ring is in range of its network, and moving an item costs 10 AE.

The slot below the ring takes one energy card:

| Card | Battery | With four active cards |
|---|---|---|
| None | 200k AE | 40 minutes |
| <ItemLink id="ae2:energy_card" /> | 400k AE | 1.4 hours |
| <ItemLink id="applied_synapse:dense_energy_card" /> | 1.8M AE | 6 hours |
| <ItemLink id="applied_synapse:singularity_energy_card" /> | 13M AE | 45 hours |

## Cards

The ring has four card slots, and one more above the ring for the ME HUD Card. Click the name of a card in the ring's
screen to turn it on or off, or the eye for the ME HUD Card.

### Auto-feed Card

<ItemGrid>
  <ItemIcon id="applied_synapse:auto_feed_card" />
</ItemGrid>

Eats from your network when you get hungry. Click the small food beside its name in the ring's screen, or right-click with
the card in your hand, to choose how:

- **Auto eat**: eats when your food falls to 14, the biggest food that fits. A server can change that number.
- **Always full**: eats as soon as something fits, so you keep healing. A new card starts with this one.
- **Smart saturation**: waits for the food that lasts longest, so nothing is wasted. It eats earlier when you are hurt.

Click foods into the list, or shift-click them. The button above it says what the list means: **Never eat these** or
**Eat only these**.

**Save expensive** keeps golden food, food with a coloured name and food that gives effects, of any mod. Food you name under
**Eat only these** is eaten anyway. Golden apples and food that makes you sick always stay in the network.

<RecipeFor id="applied_synapse:auto_feed_card" />

### ME HUD Card

<ItemGrid>
  <ItemIcon id="applied_synapse:hud_card" />
</ItemGrid>

Shows your network on the [HUD](hud.md), and tells you there when a craft you asked for is done. It has a slot of its own.

<RecipeFor id="applied_synapse:hud_card" />

### Arrow Supply Card

<ItemGrid>
  <ItemIcon id="applied_synapse:arrow_supply_card" />
</ItemGrid>

Bows and crossbows take arrows from your network when you carry none. Tipped arrows are only used if you turn on the small
arrow button next to the card.

<RecipeFor id="applied_synapse:arrow_supply_card" />

### Totem Backup Card

<ItemGrid>
  <ItemIcon id="applied_synapse:totem_backup_card" />
</ItemGrid>

Puts a new totem in your offhand after one saves you, or back in its old slot if your offhand is full. It costs 1,000 AE
and works once every 5 minutes, so do not stay in the lava. If it cannot replace a totem right away, it does so as soon as it can.

<RecipeFor id="applied_synapse:totem_backup_card" />

### Rocket Supply Card

<ItemGrid>
  <ItemIcon id="applied_synapse:rocket_supply_card" />
</ItemGrid>

Keeps 16 rockets in your offhand while you glide. Rockets with a firework star are not used.

<RecipeFor id="applied_synapse:rocket_supply_card" />

### Quick Deposit Card

<ItemGrid>
  <ItemIcon id="applied_synapse:quick_deposit_card" />
</ItemGrid>

Press I to send your inventory to the network. Your hotbar, armor and offhand stay.

<RecipeFor id="applied_synapse:quick_deposit_card" />

### Recharge Card

<ItemGrid>
  <ItemIcon id="applied_synapse:recharge_card" />
</ItemGrid>

Slowly charges the ring from your network while you are in range, and the terminal inside it.

<RecipeFor id="applied_synapse:recharge_card" />

### Overflow Card

<ItemGrid>
  <ItemIcon id="applied_synapse:overflow_card" />
</ItemGrid>

When your inventory is full, items you walk over go to the network.

<RecipeFor id="applied_synapse:overflow_card" />

### Loadout Card

<ItemGrid>
  <ItemIcon id="applied_synapse:loadout_card" />
</ItemGrid>

Sneak and press the period key (.) to save your hotbar. After that, the same key refills it from the network. Slots that hold something else are
left alone, and a worn tool counts as the same tool.

<RecipeFor id="applied_synapse:loadout_card" />

### Lamplighter Card

<ItemGrid>
  <ItemIcon id="applied_synapse:lamplighter_card" />
</ItemGrid>

Places a torch from the network at your feet when you walk through a dark cave or building. It leaves open sky alone. Sneak
to hold it back.

<RecipeFor id="applied_synapse:lamplighter_card" />

## Wireless Terminal

Put a [wireless terminal](ae2:features/me-network/wireless-access.md) in the slot left of the ring. Its key opens it as
if you carried it, and it uses the ring's connection, so you do not link it or give it cards for range. It keeps its own battery and
settings, and stays linked to the same network when you take it out.

Terminals of add-ons fit too. A Universal Terminal gives you all the terminals in it.

## Signal Card

<ItemImage id="applied_synapse:signal_card" scale="2" />

Goes in the slot right of the ring. The ring, and the terminal inside, then reach your network from any distance and any
dimension. While you are out of normal range this costs the ring 10 AE/t.

The card loads no chunks. Your base has to stay loaded, for example with a <ItemLink id="ae2:spatial_anchor" />.

<RecipeFor id="applied_synapse:signal_card" />

## Energy Cards

<ItemGrid>
  <ItemIcon id="applied_synapse:dense_energy_card" />
  <ItemIcon id="applied_synapse:singularity_energy_card" />
</ItemGrid>

The Dense Energy Card adds eight batteries and the Singularity Energy Card adds 64. They only fit in the ring.

<RecipeFor id="applied_synapse:dense_energy_card" />

<RecipeFor id="applied_synapse:singularity_energy_card" />

## Waypoints

Type a name in the ring's screen and press **Add** to save where you stand. The ring holds 16 waypoints and shows them on
the HUD's compass, and on your [map mod](integrations.md) if you have one.

Press the comma key (,) to mark the block you are looking at for everyone with a ring on the same network. Marks last 5 minutes.

## Lockdown

If the network's [Security Station](security_station.md) is yours, **Lock network** in the ring's screen closes every
terminal to everyone but you, wherever you are in range.

## Recipe

<RecipeFor id="applied_synapse:me_ring" />
