---
navigation:
  parent: index.md
  title: Comandos de servidor
  icon: minecraft:command_block
  position: 72
categories:
  - synapse reference
---

# Comandos de servidor

Para operadores.

## Encontrar redes pesadas

`/synapse census` lista las redes ME más grandes del servidor, con su dueño, su posición y sus dispositivos más activos. Añade
`types`, `cpus` o `busy` para ordenar por otra cosa. Usa antes `/ae2 tickmonitor true` si quieres tiempos reales.

## Encontrar problemas

`/synapse problems <x> <y> <z>` muestra lo que encontraría un [escáner de red](network_scanner.md) en la red de esa posición.

## Apagar cosas

`/synapse toggle set <feature> false` apaga un objeto o una función sin reiniciar. Ya no se puede fabricar, colocar ni usar, y
los que ya están puestos dejan de funcionar. No se quita nada del mundo.

*   `/synapse toggle list` muestra lo que está apagado
*   `/synapse toggle reload` vuelve a leer el archivo después de editarlo

El archivo es `serverconfig/applied_synapse_toggles.json`, en la carpeta del mundo. Además de cada objeto, tiene
`priority_bounds`, `ring_lockdown`, `census_command`, `waypoints`, `team_marks`, `network_map`, `intrusion_alert`,
`access_log` y `broken_pattern_check`.

## Ajustes

Las velocidades, los costes y los límites están en `applied_synapse-server.toml`.
