---
navigation:
  parent: index.md
  title: Server Commands
  icon: minecraft:command_block
  position: 72
categories:
  - synapse reference
---

# Server Commands

For operators.

## Finding Heavy Networks

`/synapse census` lists the biggest ME networks on the server, with their owner, position and busiest devices. Add `types`,
`cpus` or `busy` to sort by something else. Run `/ae2 tickmonitor true` first if you want real timings.

## Finding Problems

`/synapse problems <x> <y> <z>` prints what a [Network Scanner](network_scanner.md) would find on the network at that position.

## Turning Things Off

`/synapse toggle set <feature> false` switches off an item or feature without a restart. It can no longer be crafted,
placed or used, and the ones already placed stop working. Nothing is removed from the world.

*   `/synapse toggle list` shows what is off
*   `/synapse toggle reload` reads the file again after you edit it

The file is `serverconfig/applied_synapse_toggles.json` in the world folder. Besides every item, it has `priority_bounds`,
`ring_lockdown`, `census_command`, `waypoints`, `team_marks`, `network_map`, `intrusion_alert`, `access_log` and
`broken_pattern_check`.

## Settings

Speeds, costs and limits are in `applied_synapse-server.toml`.
