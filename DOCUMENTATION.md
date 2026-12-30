# Applied Synapse documentation

What each part does, where it goes and what you can set. The same information is in game,
as a chapter of AE2's guidebook.

Written for Minecraft 26.1.2 on NeoForge, the main version. The others work the same, apart from
support for mods that don't exist there. The [README](README.md#install) lists what each one needs.

Cards and modules from this mod work only in this mod's own parts, never in AE2's buses
or plane. This mod's parts do take some of AE2's own cards: the Speed Card in the Stock
Keeper, Rule Import and Export Buses and Harvesting Plane, the Redstone Card in the Rule
Import and Export Buses, and the Energy Card in the ME Ring.

## ME Stock Keeper

**What it does.** Keeps a set amount of an item loose and stores the surplus compressed.
Each rule has an item X, a target count Y of loose X, and a compressed form Z. Z and the
ratio come from a reversible pair of crafting recipes, for example 9 iron ingots to 1
iron block and back.

- Surplus of X above Y plus a margin is compressed into Z. This costs AE energy and takes
  time: the block has its own small crafting CPU and assembler, weaker than AE2's, that
  does one craft at a time (20 ticks by default, up to 4 Speed Cards). The screen shows
  the progress. The ingredients stay in the block until the craft ends, so breaking or
  unloading it loses nothing.
- When the network can do the same craft (a pattern and a free crafting CPU), the block
  asks AE2 for it and uses its own crafter only otherwise.
- It checks every few seconds, not every tick. After its chunk loads it waits 5 seconds first, so
  drives in chunks that load later do not look like missing items. What it unpacked or crafted for the
  network waits as long, so a crafting CPU that loads later still gets it.
- It works only where Minecraft lets machines work: in a chunk at the very edge of the loaded area, or on its way
  out, it rests until a player or a chunk loader is near again.
- It publishes decompression patterns (Z to X) to the crafting system and performs them
  with the same crafter, one at a time. Autocrafting, an export bus with a crafting card, or a player requesting X can
  then draw on Z.
- It never unpacks Z on its own, except for the optional per-rule "Refill from blocks"
  toggle. That toggle keeps Y loose X topped up from Z and pauses while any crafting job
  is running.
- Only one compression step is used. Further compression by other mods is ignored.
- It never tracks who made the blocks. All Z is the same item.
- Z stays inside the block but is listed as network storage, so the crafting system can
  use it.
- A rule can also set a maximum (hard cap). Above it, the extra is voided or exported.
  The owner picks which, per rule; export is the default. It counts the whole network,
  loose X plus what its Z is worth, and takes loose X first. It never takes loose X below
  Y plus the margin.
- Export goes into an inventory touching a face of the block. What does not fit stays on
  the network, where it was.
- What the block holds travels on the dropped block. An explosion never destroys that drop,
  and in creative mode a keeper with something inside still drops, like a shulker box.
- A rule can also "craft if short" (off by default): when loose X and Z together are
  below Y, the block gets the difference from autocrafting, or runs the network's crafting
  pattern in its own crafter. Its own crafter uses the first pattern whose ingredients are
  there, and substitutes if that pattern allows them. An order too big for the free crafting
  CPUs is made smaller, and the rest follows later.
- The screen says why a rule cannot do what is set: no pattern, nothing to craft with, no inventory
  that takes the extra, or no room in the network for what was made.

Example: a player autocrafts 300 iron blocks and uses all loose ingots. With the toggle
off, the blocks stay blocks, and loose ingots come back from new inflow or on demand.

**Where it goes.** A block placed on the ME network.

**Fluids.** Rules also handle fluids (right-click a rule slot with a bucket or fluid tank;
target, margin and maximum count whole buckets).

**Settings.** Per rule: item X, target Y, compressed form Z, and "Refill from blocks"
and "Craft if short" (both off by default), an optional maximum, and what happens above
it (export or delete). The margin (default 16) and the check interval
(default 100 ticks) are server settings, with the AE cost per item used and the ticks per craft. A target
can be at most 9,999,999.

**Counted twice.** Two storage buses on the same chest make AE2 count its contents twice.
The maximum and compressing go by what is really there: each block counts once, also a double
chest and what lies behind the interface of another network. When that is not above the maximum,
nothing is removed and the screen says why. Two blocks of other mods that show the same amount
may be one storage, so they count once too, until their amounts differ.

## Rule Filter

**What it does.** A card holding an ordered list of rules, similar to the filter list
of Mekanism's Logistical Sorter. Each rule either allows or denies. Rules are checked
top to bottom and the first rule that matches decides. If no rule matches, the item is
denied. Rule kinds:

- tag expression, for example `#c:armors & !#c:armors/horse`: `!` is NOT, `&` is AND, `|` is
  OR, parentheses group, and `*` is a wildcard inside a tag,
- mod id,
- enchanted (enchanted books count),
- damaged,
- not stackable,
- has any data component, or a chosen one,
- potion (anything with potion contents, so tipped arrows and water bottles count),
- a specific item.

An invert switch flips the no-match default, so an item that matches no rule is allowed.
That works as a "default output".

Examples:

- Deny the four netherite armor pieces (one item rule each), then allow `#c:armors`.
  All other armor passes. Order matters: the deny rules come first, because with allow
  `#c:armors` on top, netherite armor would match it and pass.
- A Rule Storage Bus on a gear chest, with a higher priority than the drives, allows
  enchanted, `#c:armors` and `#c:tools`. A mob farm's gear lands in the chest and the
  rest goes to the drives. `#c:armors` also takes horse, wolf and nautilus armor.

**Fluids.** The Rule Filter also handles fluids, using fluid tags. A bucket in the tag
picker also lists its fluid's tags.

**Tag picker.** The Rule Filter screen has a slot. Put any item in it and the screen
lists every tag that item has. Click a tag to add it as a rule.

**Where it goes.** The Rule Import, Export and Storage Buses only. It cannot go in AE2's
own buses: AE2 gives add-on cards no way to change how a bus moves items.

**Settings.** The rule list (each rule set to allow or deny, in order, up to 16 rules), the
invert switch and the tag picker slot. A rule whose text cannot be read never matches. It shows in
red, and so does one that names an item, mod, tag or component this game does not have.
Edited by using the card in the main hand.

**Recipe.** Advanced Card, Logic Processor and paper (shapeless).

## Rule Import Bus, Rule Export Bus and Rule Storage Bus

**What they do.** This mod's own bus parts, for the cases AE2's buses cannot cover. All
three take the Rule Filter and the Regulator Card. The Rule Import and Export Buses also
take the priority-bound setting. AE2's own buses are not changed, and keep working as
they do.

AE2 26.1.14 buses already have 18 filter slots (63 with Capacity Cards) and Speed Cards
up to 96 items per operation. The Rule buses add rules in place of long slot lists, and a
configurable speed in the same range as ExtendedAE's extended buses (8 times AE2's by
default), for more energy per operation. Use AE2 or ExtendedAE buses for everything else.

**Fluids.** The Rule buses also handle fluids, using fluid tags.

**Where they go.** On the ME network, like any bus part. A Rule Storage Bus on an ME
Interface shows that interface's whole network, as AE2's Storage Bus does. If the interface
stocks items itself, the bus sees only the interface's own slots.

**Settings.** The Rule Filter, an optional Regulator Card, and on the Import and Export
Buses up to 4 of AE2's Speed Cards, a Redstone Card and the priority bound. Without a Rule
Filter a bus moves nothing. Speed is AE2's (1 to 96 items per operation with Speed Cards)
times a server setting, 8 by default, at most 16. Each item or bucket moved by a Rule
Import or Export Bus costs 0.05 AE extra on top of AE2's cost (server setting). A Rule
Export Bus checks up to 4096 stored types per operation (server setting). The screen shows the last
move, or why the bus stands still.

**Recipes.** The matching AE2 bus, a Logic Processor and a Calculation Processor (shapeless).

## Regulator Card

**What it does.** A card that holds a number N and limits one Rule bus. N counts each
filtered item separately, not a total.

| Bus | Behaviour with the card |
|---|---|
| Rule Import Bus | Stops importing an item when N of it remain in the source inventory. |
| Rule Storage Bus | Stops filling the inventory with an item at N of it. |
| Rule Export Bus | Stops exporting an item when the target inventory holds N of it. |

**Where it goes.** The Rule buses only. It cannot go in AE2's own buses.

**Settings.** One number, N, from 0 to 9,999,999, set by using the card in the main hand.
Default 64 (server setting). For fluids N counts buckets.

**Recipe.** Advanced Card and a comparator (shapeless).

## Priority bounds

feature.

**What it does.** A Rule Import Bus only inserts into storage at or above a set priority.
A Rule Export Bus only extracts from storage at or below one.

**If AE2 changes.** AE2 has no API for this, so the setting reads AE2 internals. The
mod checks them at startup. If an AE2 update changed them, only priority bounds turn
off, with a line in the log, and the rest of the mod keeps working.

**Where it goes.** A setting on the Rule Import and Export Buses, not a card.

**Settings.** One priority bound per bus, off by default. When on, the number (default 0)
is typed beside the switch on the bus screen and may be below zero.

## P2P Manager card

**What it does.** Lists the network's P2P tunnels by name and frequency, in every dimension
it reaches. You can set a
frequency directly and move inputs. Move Input is off while an input of another tunnel type has the
frequency.

**Where it goes.** A hand-held card (`p2p_manager_card`), used like an advanced memory
card. Sneak and right-click an ME network block to bind it, then right-click to open the
tunnel list, with the clicked tunnel chosen. On another network's block it still opens the
bound one and a chat line says how to switch.

**Settings.** Per-tunnel name and frequency.

## Analog Level Emitter

**What it does.** Outputs redstone strength 0 to 15 for the stock of the configured item
or fluid: 0 at or below the lower bound, 15 at or above the upper bound, 1 to 14 in even
steps in between. With bounds 100 and 1100, a stock of 600 gives 8. If the upper bound is
not above the lower bound, it acts like a plain level emitter (15 at or above the upper
bound, else 0). With no item set, or without power, the signal is 0.

**Where it goes.** A cable part: a flat gauge with a staircase of bars. Like AE2's ME Level Emitter it needs
no channel and uses 1 AE/t.

**Settings.** The watched item or fluid (a filter slot), the lower bound (default 0) and
the upper bound (default 1000). For a fluid both are typed and shown in buckets, as in AE2's
ME Level Emitter; 0.75 is 750 mB. AE2's Memory Card copies all three.

**Recipe.** Shapeless: ME Level Emitter and a Redstone Comparator.

## Crafting Watchdog

**What it does.** Emits a full redstone signal while a crafting job has made no progress
and waited for the same things for a set time, and names what it waits for. It checks
every running job once a second. Any progress, a change in what the job waits for, a
pause or the job ending resets the timer. Its screen shows the job that has waited
longest, for how long, and either the item it waits to get back from a machine or "No
pattern could be pushed" when no pattern provider took the next step.

**Where it goes.** A cable part: a small box with a red visor over a crafting grid. It needs no channel and
uses 1 AE/t.

**Settings.** The time before it fires, in seconds (default 60, from 1 to 3600), and an
optional job filter slot: with an item in it, only jobs that make that item are watched.
The input is named on the part's screen only, not in chat. AE2's Memory Card copies both
settings.

**Recipe.** Shapeless: ME Level Emitter and a Clock.

## Crafting queue

**What it does.** When every crafting CPU is busy, a new job waits in a queue and starts
when a CPU frees up. AE2 alone rejects the job with "This crafting CPU is busy!".
AE2 still picks the CPU (CPUs set to "players only" are left free for manual jobs). A
waiting job holds no items, so its plan is worked out again when a CPU frees up and can
still fail if the items are gone by then; the status line then names the item it lacks most,
how many, and how many other kinds. That line is saved, so it is still there when you come back or
after a restart. When it starts it belongs to the player who
queued it: the craft history logs it under their name and they get the notice when it is
done.

**Where it goes.** A block placed on the ME network (`me_crafting_queue`). When all CPUs
are busy, clicking Start on AE2's crafting confirmation screen also sends the job into an
online ME Crafting Queue on the network.
Like a furnace, it starts no job in a chunk at the very edge of the loaded area; the job waits.

**Settings.** The `crafting_queue` section of the server config: up to 32 jobs, a check
every 10 ticks and 50 AE per started job.

## Harvesting Plane

**What it does.** This mod's own plane part. It has upgrade slots for the Tree Feller
and Crop Harvester modules, AE2's Speed Card and the Range Card. It only breaks trees and
crops, and nothing in this mod makes a plane break other blocks faster or wider. AE2's
Annihilation Plane has no upgrade slots and is not changed, so these modules and the
Range Card do not work in it.

- Speed: AE2's own Speed Card, stacked in the plane.
- Area: the Range Card, stacked in the plane.
- Each card adds to the plane's energy cost. The balance stays vanilla-friendly: more
  energy, and slower than a hand-built farm.

**Where it goes.** On the ME network, like AE2's plane.

**Area.** One block high, at the block in front of the plane. Facing up or down it is a
square centred there; facing sideways it starts there and reaches forward. One block
without a Range Card, then 3x3, 5x5, 7x7 and 9x9. It takes one block at a time.

**Settings.** Six upgrade slots: up to 4 Speed Cards, up to 4 Range Cards, one of each
module. Server config `applied_synapse-server.toml`, section `harvesting_plane`: `ticks_per_block` (40, divided
by one plus the Speed Cards), `energy_per_block` (8 AE, added again for each card),
`radius_per_range_card` (1). It never loads chunks, asks protection mods before taking a
block, and leaves a block in place when the network has no room or power for it. One without room does
not hold up the others, and the screen says what the plane waits for. Like a furnace, the plane rests in
a chunk at the very edge of the loaded area, even while its field is loaded. The block
tag `applied_synapse:harvest_denied` lists blocks it never takes. Recipe: Annihilation
Plane, Engineering Processor and a diamond.

## Tree Feller module

**What it does.** When the Harvesting Plane breaks a log, it breaks the whole tree and
sends the drops into the network. It uses more energy, and breaking takes a long time. It
does not replant. The player sets up saplings with a Formation Plane or another mod's
placer.

**Where it goes.** The Harvesting Plane only.

**Settings.** A tree is a group of one kind of log, at or above the one in the plane's
area, touching at least `min_tree_leaves` (4) natural leaves. Logs without them count as a
building and stay. Nether stems count wart blocks instead. Groups over `max_tree_logs`
(256) are left alone. `break_leaves` (on) takes the natural leaves too; leaves a player
placed always stay. Saplings, apples and sticks (item tag `applied_synapse:tree_drops`) that
decaying leaves drop within `drop_radius` (4) blocks of the area are picked up too, except what a
player threw there; 0 leaves them. A log building that touches a tree of the same log can be taken with
it. Recipe: Advanced Card, Engineering Processor and a diamond axe.

## Crop Harvester module

**What it does.** One companion to the Tree Feller module. When the Harvesting Plane has
it, the plane breaks only mature crops, leaves young ones, and sends the drops into the
network. It handles every crop type itself, with no separate item per type. It uses more
energy and is slower, on the same balance as the Tree Feller. It replants only with the
Replant Module.

- Ground crops: wheat, carrots, modded age crops. Broken, unless a right click picks them, as with
  Farmer's Delight tomatoes: then the plant stays.
- Tall plants: sugar cane, bamboo, cactus, kelp. Broken above the base block. A flower on a
  cactus stops it from growing, so the flower is taken too.
- Gourds: melon and pumpkin. The fruit is broken and the stem stays.
- Bushes: sweet berries, cave vines and similar. Picked without breaking. Leaves that bear fruit are
  only ever picked.
- Crops of two blocks: the top goes first, once it is ripe. A root that makes new tops stays.
- Plants that bear further up, such as rice in water and tomatoes on ropes: the plane at the bottom
  block reaches the whole plant above it. The block tag `applied_synapse:harvest_above` lists them.

Modded crops use automatic detection with JSON overrides (see Config below). The
detection order is: a JSON override, `CropBlock` at max age, pitcher crops (lower half),
sweet berry bushes at max age, a `berries` property, column plants, gourd fruit, a
torchflower on farmland, and other plants with an `age` property at its maximum. Anything
else is not harvested, and neither is a plant that would give nothing.

**Where it goes.** The Harvesting Plane only.

**Settings.** Speed, area and energy come from the plane and its cards. Tall plants are cut
from the top, one block at a time, and the base stays. Recipe: Advanced Card,
Engineering Processor and a diamond hoe.

## Replant Module

**What it does.** With the Crop Harvester module in the same Harvesting Plane, each crop
taken is planted again with one seed from the drops, or from the network when the drops
have none. Tall plants, stems and bushes stay in place anyway. Recipe: Advanced Card and
wheat seeds.

## Range Card

**What it does.** A card that adds area to the Harvesting Plane. It stacks. Each card
adds to the plane's energy cost.

**Where it goes.** The Harvesting Plane only. It does not work in AE2's planes or buses.

**Settings.** Each card adds `radius_per_range_card` (1) to the radius, up to 4 cards.
Recipe: Advanced Card, Ender Pearl and a Wireless Booster.

## Security Station

**What it does.** A block that locks an ME network to its owner and the players they
trust. Nothing changes for anyone until it is placed.

- The player who places it is the owner. The owner and server operators open its screen,
  which shows Players (the trusted list, and the players online who can be added with one
  click), the access log and the lockdown control on one page. Up to 32 trusted players;
  only players who are online can be added. A member who changed their Minecraft name is
  shown under the new one from their next right-click on the network.
- Once it is on a network, only the owner and trusted players can open the network's
  screens: terminals, wireless terminals, pattern encoding, drives, interfaces and every
  other AE2-style screen. Everyone else can only use Community Terminals, without a wrench
  or network tool in hand. Strangers cannot break the network's blocks or place devices
  next to it.
- Nor can strangers place anything that holds or moves items (hoppers, droppers, chests, pipes) next to them, since a
  hopper pulls the cells out of a drive. Hoppers of the owner, of trusted players and from before the station keep working.
  A hopper minecart, whose sender nobody knows, takes no cells out of a guarded drive, ME Chest or IO Port.
- Explosions, withers and the ender dragon do not break a guarded network's blocks.
- Devices that were on the network when the station was placed stay members. A device
  added later by a player who is not trusted is not connected: its link to the network is
  cut (nothing is broken or dropped) and the player gets a message.
  The link comes back by itself when the owner trusts that player, or when the station is
  broken, switched off or taken away by Spatial IO. Between two guarded networks, both owners have to trust the other.
- Wireless items that move things without a screen (magnet, restock and import cards, armor
  that feeds its wearer, a stack dropped on a wireless terminal) work only for the owner and
  trusted players too. Another network that shows this one through a storage bus on an ME
  Interface stays open: whoever built it made it public.
- Access log: every take and insert by a player is recorded (player, item, amount, time),
  through a terminal, a Conversion Monitor, an ME Ring or a wireless item without a screen. What a Crafting
  Terminal takes by itself, to fill its grid again after a craft or for a recipe picked in JEI, counts too. Repeated moves of the same item by the same player within 5
  seconds merge into one line. The station keeps the newest 500 lines; its screen shows
  the newest 200, with a search by player or item. An item heavy with data (over 1 KiB, such
  as a full shulker box or a long book) is kept as the plain item with its name.
- Craft history: the same log records crafting requests: who, what, how many, when, and
  later whether the job finished or was cancelled. Jobs started by machines are not
  recorded.
- Log file: every line is also written to `<world>/applied_synapse/access_log/`, one file
  per day (`access-YYYY-MM-DD.log`, tab separated, with a header). Files are never deleted
  by the mod. Writing happens off the server thread, once a second.

**Where it goes.** Next to any cable or device of the network. It needs no channel and
uses 2 AE/t.

**Settings.** The trusted list. Only the owner and operators can break it; its blast
resistance is that of obsidian. With two stations on one network the first one placed
guards and the other stands by. A station placed by a machine has no owner and does
nothing. If the station is broken, the lock lifts. While the station's chunk is not
loaded the network is not guarded. Server config, section `security`:
`station_log_lines` (500), `terminal_log_lines` (100), `merge_seconds` (5) and `log_file`
(true). Recipe: four iron ingots, an Engineering Processor, a Logic Processor, two Quartz
Glass and a 16k ME Storage Component.

## Community Terminal

**What it does.** A terminal that shows only the items its managers marked public. Anyone
can take public items, put any item in, and request autocrafts of public items. On a
network with a Security Station it is the one screen strangers can open. It works with or
without a Security Station.

- Managers set up the public list (36 slots, exact items) and the limits in a settings
  page. The managers are the trusted players on a guarded network, or else the player who
  placed the terminal.
- Two daily limits per player: one per item and one in total. Each is off at 0. Fluids
  count in buckets. Managers are not limited, deposits are never limited, and crafts do
  not count. The day changes at midnight, real time, on the server.
- A log page, open to everyone, shows who took or put in what at this terminal (the
  newest 100 lines) and how much of today's limit the player has used.
- View cells are not shown. The crafting status button follows the trust list on a
  guarded network, because it can cancel every job.

**Where it goes.** A terminal part on the network.

**Settings.** The public list and the two limits. Recipe: ME Terminal and a book.

## Encrypted cells

**What they do.** The Encrypted Storage Cell seals any storage cell that works in an ME
Drive, those of other add-ons too, with everything in it. It can only be read on a network guarded by its owner's Security
Station. Anywhere else it shows nothing and takes nothing, so a stolen cell is useless.

- It binds to its owner the first time it sits in a drive or ME Chest of a guarded
  network: the owner of that network's station.
- On a network with no station, or a station of someone else, it is locked. The IO Port
  cannot read it either.
- Sneak and use it to take the plain cell back out, with its contents. Only the owner can
  do this (or anyone, while it is not bound yet).

**Where they go.** In drives and ME Chests, like AE2 cells.

**Settings.** None. The key is the owner, not the network, so rebuilding a base does not
lock you out. It costs 0.5 AE/t more than the cell inside. Recipe: any storage cell
and an Engineering Processor, shapeless; the processor is used up.

## ME Ring

**What it does.** A wearable ring linked to an ME network.

- Link: put the ring in an ME Wireless Access Point, as with a wireless terminal.
- Power: a 200,000 AE battery, charged in an AE2 Charger, by the Recharge card or by the
  Charging Pylon. Energy cards make the battery bigger (see Ring power below). Each
  active function card costs 1 AE/t while the ring is online, and every item the ring
  moves costs 10 AE.
- Range: it works only within range of an ME Wireless Access Point of its network, like
  a wireless terminal.
  Add-on cards that let wireless terminals reach further from that access point, or from
  another dimension, count for the ring too.
- Signal Card: in its own slot, right of the ring. The ring reaches its network from any distance and dimension, for
  10 AE/t more (`signal_card_energy`) while nothing else would. It loads no chunks: the access point's chunk must be
  loaded. Recipe: Advanced Card, Engineering Processor, two Wireless Boosters and a Quantum Entangled Singularity, shapeless.
- Wireless terminal: the slot left of the ring takes one, of AE2 or of an add-on built on AE2's, such as AE2WTLib's
  Universal Terminal. Its keys open it there, before one in the inventory. It takes over the ring's link and keeps it
  when taken out, reaches as far as the ring, and runs on its own battery. The Security Station's rules apply to it.
  With AE2WTLib, magnet and restock work from the ring too.
- Cards: 4 slots for function cards, each of which fits once. The battery card, the ME HUD Card and the
  Signal Card have slots of their own.
- Look: a small 3D band on the hand that holds no main item. Its fluix line and crystal
  light up for half a second when a card fires.
- Boot: on equip and on login, a short "linking to network" sequence on screen with a
  soft amethyst chirp, high when online, low when not.

**Where it goes.**

- Its own slot, always: an equipment slot in the inventory menu (survival and creative)
  beside the armor, kept in a player attachment. The ring screen opens with a key only (N);
  with no ring worn, a held ring goes into the slot first. Right-clicking with a ring in
  hand wears it.
- The ring slot is hidden until the mouse is on the chestplate slot or carries a ring; it opens beside the chestplate.
- Curios is not needed for anything. With it, the Curios ring slot works too, through the item tag `curios:ring`. The
  Curios code is one class, loaded only when Curios is present. Only one ring works: the
  own slot wins, and a Curios ring works only while the own slot is empty.
- On death the ring in its own slot goes with the inventory, unless `keepInventory` is on: it falls with it, or into
  the grave of a grave mod.

**Settings.** The ring screen has an on and off switch per card, the tipped arrow switch
and the waypoint list. Battery, costs and card numbers are in the `ring` section of the
server config. Recipe: four gold ingots, two Engineering Processors, a fluix pearl and an ME Wireless Receiver.

### Function cards

| Card | Behaviour |
|---|---|
| Auto-feed | Eats one food from ME per second at most. Three modes on the card: Auto eat (at 14 food or less, the biggest food that does not overfill you, or the smallest if all do), Always full (the default: as soon as something fits, and below 18 also what is too big, so healing goes on) and Smart saturation (waits for the food with the most saturation to fit; at 10 or less, or hurt below 18, the best that fits now). A list of 18 foods is never eaten, or is all that is eaten. Save expensive, on by default, keeps golden food, food with a coloured name and food that gives effects, unless it is named under Eat only these. The page opens from the ring screen or with the card in hand. Food in the item tag `applied_synapse:auto_feed_denied` (rotten flesh, spider eyes, poisonous potatoes, pufferfish, chorus fruit, suspicious stew and golden apples) always stays, and so does an item with food points that nobody can eat. Bowls and bottles go back to ME. |
| ME HUD | Shows the widgets under ME HUD below. |
| Arrow supply | When a bow or crossbow finds no arrows, one arrow moves from ME into the inventory and is shot. Plain arrows first, then spectral, then tipped ones only if the ring screen allows them (off by default). |
| Totem backup | After a totem pops, puts a new one from ME in the offhand, or in the slot of the used one when the offhand is full. 1,000 AE and a 5 minute cooldown, which logging out or dying does not reset. A totem used during the cooldown, out of range or with none stored is replaced as soon as that is possible; dying or logging out ends the wait. |
| Rocket supply | While you glide with an elytra, keeps 16 rockets in the offhand. Only rockets without firework stars, the kind already in hand or else the longest flight. |
| Quick deposit | A key (I) sends the main inventory, not the hotbar, armor or offhand, into ME. |
| Recharge | Tops up the ring by 40 AE/t from network energy while in range, and the terminal inside by as much. |
| Overflow | With the inventory full, items the player walks over go into ME, at the usual cost per item. Items still on their pickup delay or reserved for someone else stay. |
| Loadout | Sneaking, its key (the period, `.`) saves the hotbar on the ring; the key alone refills it from ME. Slots with another item stay as they are, a worn tool counts as the same tool, and items that hold other items are not saved. |
| Lamplighter | Once a second, puts a torch from ME at the player's feet where block light is 0 and sky light below 8. Placed as the player, so claims apply. Sneaking holds it back. |

AE2WTLib already has pickup to ME (Magnet Card) and restock, so the ring does not repeat
them.

### Ring power

The ring has four slots for function cards, one battery slot, which takes a single energy card, and one slot for the ME HUD
Card. While the ME HUD shows a finished craft, AE2's own toast for it stays away.
Four active cards use 4 AE/t while the ring is online.

| Card | Behaviour |
|---|---|
| None | One battery, 200,000 AE: about 40 minutes with four active cards. |
| Energy Card (AE2's own) | +1 battery, 400,000 AE in total: about 1.4 hours. |
| Dense Energy Card | +8 batteries, 1.8 million AE: about 6 hours. Ring only. Recipe: four Energy Cards and an Engineering Processor. |
| Singularity Energy Card | +64 batteries, 13 million AE: about 45 hours. Ring only. Recipe: four Dense Energy Cards, a Singularity and an Engineering Processor. |
| Creative Energy Card | Infinite energy. Creative-only, no survival recipe. |

### Ring features that are not cards

- Boot sequence: see above.
- Waypoints: up to 16 per ring, saved on the ring. Add the current spot by name in the
  ring screen (or with a key, unbound by default); they show on the HUD compass.
- Team marks: a key (the comma, `,`) marks the block you look at, up to 64 blocks away, and removes
  your mark when you look near it again. Up to 3 marks per player, gone after 5 minutes
  and on restart. Everyone wearing a ring on the same network sees them on the compass
  (with no Security Station on the network, everyone with access counts as trusted). They
  stay when the network is joined to another one or cut in two; after a cut they belong to
  the half with the Wireless Access Point of the ring that made them.
- Remote lockdown: the owner of the network's Security Station can lock every terminal on
  it to themselves from the ring (10 AE, key unbound by default) or from the station.

## Charging Pylon

**What it does.** A block for the base. Every half second it charges the rings, AE2
wireless terminals, portable cells and any other AE2 powered item carried or worn by
players within 6 blocks, at up to 2,000 AE/t per item, from network energy.

**Where it goes.** A block on the ME network. It needs no channel and draws 2 AE/t.
Right-click shows whether it is online and its range.

**Settings.** Range, charge rate and idle draw in the `charging_pylon` section of the
server config. With a Security Station on the network it charges only trusted players;
without one it serves anyone in range.
Recipe: fluix crystals, an ME Wireless Receiver, iron, an AE2 Charger and an Energy Cell.

## Cyber HUD and ME HUD

**What it does.** A worn ring puts a holographic HUD over the view, in place of the vanilla
health, food, armour, air, mount health, experience, jump bar, locator bar, hotbar and
crosshair. Health and armour stand on a leaning pane in the lower left corner, food, mount
and air on one in the lower right. While all is well only a thin bar is left of each, and the
hotbar is the item in hand over nine small marks; a change, a low value or the **show all**
key (hold Left Alt) opens them. Effects, boss bars, item names and the rest stay vanilla; the chat
moves up over the health pane. A spectator and someone looking through another entity get the
vanilla HUD.

**Crosshair.** Four thin corners and a small lens tell what you aim at: a block your tool can
mine, one it cannot, how far a block is broken, a mob, the attack charge, a drawn bow,
crossbow or trident, a block you can build against, something that opens, and network devices (working,
no power, no channel, a crafting CPU at work, a terminal, a part of this mod, a crop or tree in
front of a Harvesting Plane of your network, a device with a problem).

With the **ME HUD card** it also shows:

- the ring's battery, cells (full/all) and crafting CPUs (busy/all),
- the problem count (the same scan as the Network Scanner, but no stuck crafting CPU while jobs wait in a
  Crafting Queue), lockdown or a missing link,
- supply left in ME for the active ring cards (food, arrows, rockets, totems). One that goes
  down shows itself for a moment,
- a thin compass with your waypoints and team marks, and the name and distance of the one you
  look at.

The numbers sit in the upper corners or over the health and food panes; Shift+H switches.

**Notices.** One at a time, urgent ones first: ring or network energy low, link lost or back,
lockdown, new problem, intruder, waypoint saved or reached, team mark, and a craft you ordered
that is done.

**Settings.** The HUD key (H) or `replace_vanilla` in the client config switches back to the
vanilla bars; compass, numbers and notices stay. Also in the `hud` section: `popups`,
`panels` (`CORNERS` or `BOTTOM`), `compass` and `world_beacons`. F1 hides it all.

## Network problem finder

The item is the Network Scanner.

**What it does.** An item you hold. It outlines, visible through walls, devices that
have problems on a network:

- crafting jobs that are stuck (making no progress for the configured time),
- pattern providers that cannot push, or are waiting on their machine,
- stuck buses: an import bus (AE2's or ours) whose network takes none of what waits in front
  of it, or a Rule bus holding items it could not deliver. An export bus in front of a full
  inventory is normal and not listed. A scan looks at 32 import buses, so on a network with more
  of them a change can show a few scans later,
- devices without a channel,
- devices in unloaded chunks.

The server works out the problems and sends the positions to your client, which only
draws the outlines. Nothing is computed on the client. AE2 removes devices in unloaded
chunks from the network, so the server keeps a small per-network record of the devices
it last saw. When devices drop out because their chunk unloaded, the finder outlines
their last known position, marked "unloaded".

**Broken pattern check.** Part of the finder and its command. After a datapack or KubeJS
reload, it lists encoded patterns whose recipe no longer exists or no longer matches, and names
up to three per provider, also when several providers sit on one cable.

It is made for networks built hidden under a base with wireless connectors. A command
shows the same view as a fallback. Operators can scan any network, to help a player.

**Where it goes.** An item you carry, plus a command.

**Settings.** The `network_scanner` section of the server config: one scan a second at
20 AE, a 100,000 AE battery, outlines up to 64 blocks away, `owner_only` (true) and stuck
after 30 seconds. The command `/synapse problems <pos>` shows the same list for any network
you may scan (and for any network when run by an operator).

## Emitter Terminal

**What it does.** Lists the level emitters on the network, in every dimension it reaches. You can rename emitters and
edit their thresholds in bulk. Thresholds of emitters that watch a fluid are in buckets, in
the bulk field too: 5 means 5 items or 5 buckets.

**Where it goes.** A terminal part on the network.

**Settings.** Per-emitter name and threshold. With ExtendedAE installed it also lists its
Threshold Level Emitter, with both bounds.

## Holo Terminal

**What it does.** A terminal that projects its screen as a floating hologram above a
small base block. It works the same as a terminal.

**Where it goes.** A block on the ME network.

**Settings.** Those of its screen, which AE2's Memory Card copies to another terminal. Click the
base or the hologram to open it. View cells have no place on it, as on AE2's own terminals in this
version. Rendering risk: a floating screen in the world is drawn outside the normal GUI, and it may clash with
shaders or look different between setups. Not tested with shaders.

## Synapse Wrench

Wrench, weapon, pickaxe and axe in one item, id `synapse_wrench`. 5 attack damage at a sword's speed, 3,122 durability, mining level and speed
of an iron pickaxe and an iron axe, strips logs and scrapes copper like an axe, repaired with fluix crystals. In the tag `c:tools/wrench`, which AE2, Create and Mekanism read. It takes melee
enchantments, Unbreaking, Mending, Silk Touch and Efficiency up to level 3 (anvil and enchanting table stop there), never Fortune. Recipe: an AE2 quartz wrench, a netherite ingot, three
fluix blocks and two engineering processors.

## Anchor Checker

**What it does.** A hand tool that shows whether the chunk you are in is kept loaded by a
Spatial Anchor, and whose anchor it is.

**Where it goes.** An item you carry.

**Settings.** None.

## Network census command

`/synapse census`.

**What it does.** An admin command that lists the server's networks with their size,
item types, crafting CPUs and busiest devices, to find laggy bases.

**Where it goes.** A server command: `/synapse census` (operators only).

**Settings.** `/synapse census [size|types|cpus|busy] [limit]`, operators only. It shows
10 networks by default and 100 at most.

## Admin feature toggles

**What it does.** A JSON config and a command let a server admin disable any feature or
item of the mod. A disabled thing still exists and still shows, so worlds and recipes do
not break, but it cannot be used or crafted.

**Where it goes.** The config file and a server command. See Config below.

**Settings.** One switch per item, block and part, plus `priority_bounds`, `ring_lockdown`,
`census_command`, `waypoints`, `team_marks`, `network_map`, `intrusion_alert`, `access_log` and
`broken_pattern_check`. Autocrafting stops making a disabled item too, also from patterns
encoded earlier; a job already running ends normally. A Molecular Assembler with a pattern
of its own and Advanced AE's Quantum Crafter stop making it as well. A switched-off
Stock Keeper takes no new unpacking jobs, and what it stores can still be taken. Fluid rules, tooltips and the guidebook
have no switch of their own.

## Plushes

- Fi3w0 plush: a decorative figure of the author. It faces you when placed, in eight directions. Right-click it for a squeak, a chime and a burst of
  glowing pixels. Shapeless: one each of Lime Stained Glass Pane,
  Pufferfish, Clock, Amethyst Shard, Prismarine Shard, Fluix Crystal and White Wool.
- Pufferfish plush: a decorative plush. Right-click it and it puffs up, then deflates
  after a few seconds. Recipe: 8 pufferfish around one white wool. ExtendedAE's `fishbig`
  plush is the same ring with an empty middle, so the two do not clash.

## Integrations

All integrations are optional and none is needed to play. Curios is not
needed either: the ring has its own slot.

**Network on the minimap.** Drives, crafting CPUs and the Security Station appear as
small markers, and devices with problems show in red.

**AppleSkin.** Under the ring's HUD its icons would sit where the vanilla hunger bar was, so
they are hidden there. The food pane shows the same facts instead: saturation as a thin line,
and what the food in your hand would restore. With the HUD off, AppleSkin draws as usual.

**Advancements.** The mod has its own tab with 20 goals. Most come with an item. Five come from
doing something: wearing the ring, a totem replaced by the Totem Backup Card, a lockdown, a
whole tree felled by a Harvesting Plane while its owner is online, and poking the pufferfish.
Data packs can change or remove them (`applied_synapse:main/...`).

**Jade readouts.** For this mod's parts: a Stock Keeper's rules, a Rule bus's last moved
item, and why a device is stuck, also a Harvesting Plane without energy or room in the network. More detail shows with the ring on. The mod also
ships a Jade theme, and keeps Jade's box below the ring HUD's compass and popups.

**One waypoint list.** Ring waypoints and team marks show in the map mod. FTB Chunks keeps one
waypoint per block: where you already have your own, yours stays and the ring's is not added.

**Base intrusion alert.** When the Security Station sees a player who is not trusted near
the network, the HUD shows a warning with their direction. The range is configurable in
`applied_synapse-server.toml` under `[security]` (`intrusion_alert_range`, default 24
blocks, 0 to disable).

**Built-in fallback.** With no map mod installed, marks show as small beacons in the
world, plus a compass strip on the HUD.

**JEI, ExtendedAE and Advanced AE.** JEI shows the encrypted cell recipe and drags items into
ghost slots. ExtendedAE's Threshold Level Emitter shows in the Emitter Terminal, and the
Security Station also stops parts placed with its packing tape. Jobs on Advanced AE's Quantum
Computer count for the queue, the watchdog, the craft log and the map.

**Xaero's Minimap.** It has no public API. One class puts the ring's waypoints and team marks in the
list Xaero keeps for other mods, and keeps the ring HUD's corner panes off the minimap. Network devices
are not shown there. If Xaero's classes change, it logs one line and turns itself off. Client tested
beside Xaero's Minimap 26.6.2, Jade and JEI together.

**Limits.** No map mod can be themed from code, so the minimap cannot be restyled. Only
this mod's own layers and info rows inside FTB Chunks can carry the look.

## Guidebook

Every item has a page. The
pages are a chapter of AE2's own guidebook, so there is no second book to find.

**Chapter "Tags, explained".** A short practical page on item tags, written for players
who forget how they work. It covers what a tag is and what an umbrella tag is, the
namespaces (`minecraft:`, `c:`, a mod's own, and the old `forge:`, which 26.1 ignores),
how to find an item's tags (the Rule Filter's tag picker, EMI's Tags category), a cheat
sheet of "to move this, write that" with what each tag also catches, how allow, deny and
first match work, common gotchas, and worked examples for a mob farm, an ore line and a
tree farm.

## Config

Part settings are in `applied_synapse-server.toml` (one section per part;
a change counts without a restart, `check_interval_ticks` of the Crafting Queue once its chunk loads again) and the client config; admin toggles are in
`<world>/serverconfig/applied_synapse_toggles.json`.

**Config screen.** The mod list's Config button opens every setting of both files, named and
explained in English and Spanish. It is NeoForge's own screen: the server file can only be
changed there in single player, with a world open and not shared on the LAN.

**Admin toggles.** A JSON file with one on/off entry per feature or item, plus a command
to change them without a restart. Disabled things stay registered and visible, but
cannot be used or crafted.

**Crop JSON.** Built for the Crop Harvester module, reloaded with `/reload`:

- a NeoForge data map, `data/applied_synapse/data_maps/block/crop_override.json`, keyed by
  block or block tag: `property`, `min` (the value that means mature, 1 or more) and optional `pick`
  (right click instead of breaking). The server log names an override its block can never meet,
  such as a misspelled property,
- a deny list, the block tag `applied_synapse:harvest_denied`. It comes with the roots and young
  plants of Farmer's Delight and its add-ons that still grow into something else,
- the block tag `applied_synapse:harvest_above`, for plants whose crop is on the blocks above.

An override is needed only for blocks that do not show ripeness as an `age` property, or for mods
that name the property something else.

## Items and blocks

### Blocks

Sneak and right-click with a wrench takes any of the network blocks down into the
inventory (along with any installed upgrades). On a guarded network that needs trust, and a
Security Station comes down only for its owner or an operator. Without sneaking, a wrench
turns the Holo Terminal. A name given on an anvil stays with the five network blocks (the
two plushes have no block entity). AE2's Memory Card copies a Stock Keeper's rules and Speed
Cards to another one, not the items inside.

- ME Stock Keeper
- ME Crafting Queue
- Security Station
- Holo Terminal
- Charging Pylon
- Fi3w0 plush
- Pufferfish plush

### Cable parts

- Rule Import Bus
- Rule Export Bus
- Rule Storage Bus
- Harvesting Plane
- Analog Level Emitter
- Crafting Watchdog
- Emitter Terminal
- Community Terminal

### Cards and modules

- Rule Filter
- Regulator Card
- P2P Manager card
- Range Card
- Crop Harvester module
- Tree Feller module
- Replant Module

### Ring and ring cards

- ME Ring
- Function cards (10): Auto-feed, ME HUD, Arrow supply, Totem backup, Rocket supply,
  Quick deposit, Recharge, Overflow, Loadout, Lamplighter
- Signal Card
- Energy cards (3): Dense Energy Card, Singularity Energy Card, Creative Energy Card

### Tools

- Anchor Checker
- Synapse Wrench
- Network Scanner

### Storage

- Encrypted Storage Cell (one item that seals any AE2 cell size)

### Features that are not items

- Network census command.
- Admin feature toggles.
- Access log and craft history (part of the Security Station).
- Broken pattern check (part of the Problem Finder and its command).
- Boot sequence, waypoints, team marks and remote lockdown (ring features).
- Priority bounds (a setting on the Rule Import and Export Buses).
- Fluids support in Stock Keeper rules, the Rule buses and the Rule Filter.
- The ME HUD widgets (shown by the ME HUD card).
- Integrations: minimap markers, Jade readouts and theme, one waypoint list, intrusion
  alert, built-in fallback.
- Crop JSON overrides and the other config files.
- Guidebook, with the "Tags, explained" chapter.
