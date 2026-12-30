---
navigation:
  parent: index.md
  title: Community Terminal
  icon: applied_synapse:community_terminal
  position: 41
categories:
  - synapse security
item_ids:
  - applied_synapse:community_terminal
---

# The Community Terminal

<GameScene zoom="6" background="transparent">
  <ImportStructure src="assets/community_terminal.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

A [terminal](ae2:items-blocks-machines/terminals.md) for guests. They see only the items you made public, and can take and craft
those. They can put anything in. It also works for strangers on a network with a [Security Station](security_station.md).

It is a [cable subpart](ae2:ae2-mechanics/cable-subparts.md) and requires a [channel](ae2:ae2-mechanics/channels.md).

## Settings

The cog is there for whoever placed the terminal, or for every trusted player if there is a Security Station.

*   **Public items**: click a slot with an item to share it
*   **Per item a day** and **In total a day**: how much each guest may take. Leave a box empty for no limit

The limits reset at midnight, server time.

Everyone can open the log with the book button.

## Recipe

<RecipeFor id="applied_synapse:community_terminal" />
