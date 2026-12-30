---
navigation:
  parent: index.md
  title: ME Security Station
  icon: applied_synapse:me_security_station
  position: 40
categories:
  - synapse security
item_ids:
  - applied_synapse:me_security_station
---

# The Security Station

<ItemGrid>
  <ItemIcon id="applied_synapse:me_security_station" />
</ItemGrid>

Locks a network to you and the players you trust, and writes down who takes what.

The player who places it owns the network. Everyone else can no longer open its terminals, drives or other devices, break
them, or connect their own. The one exception is the [Community Terminal](community_terminal.md).

Strangers cannot place hoppers, chests or pipes against the network either, and explosions do not break it, so nobody gets the
cells out of your drives.

It does not require a [channel](ae2:features/me-network/channels.md). It guards the network while its chunk is loaded.

## Trust

Click a player under **Online** to trust them, and under **Trusted** to remove them.

A device placed by a stranger stays disconnected until you trust them. Devices that were there before the station keep
working.

## Lockdown

**Lock network** closes every terminal to everyone but you, trusted players included. You can also do this from an
[ME Ring](me_ring.md).

## Log

The log shows what was taken, inserted and crafted, and by whom. Type a player or an item to search it.

## Recipe

<RecipeFor id="applied_synapse:me_security_station" />
