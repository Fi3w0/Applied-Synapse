---
navigation:
  parent: index.md
  title: Terminal comunitaria
  icon: applied_synapse:community_terminal
  position: 41
categories:
  - synapse security
item_ids:
  - applied_synapse:community_terminal
---

# La terminal comunitaria

<GameScene zoom="6" background="transparent">
  <ImportStructure src="assets/community_terminal.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

Una [terminal](ae2:items-blocks-machines/terminals.md) para invitados. Solo ven los objetos que has hecho públicos, y pueden
sacarlos y fabricarlos. Meter, pueden meter cualquier cosa. También sirve para desconocidos en una red con
[estación de seguridad](security_station.md).

Es una [subparte de cable](ae2:ae2-mechanics/cable-subparts.md) y necesita un [canal](ae2:ae2-mechanics/channels.md).

## Ajustes

El engranaje lo ve quien puso la terminal, o todos los jugadores de confianza si hay una estación de seguridad.

*   **Objetos públicos**: haz clic en una ranura con un objeto para compartirlo
*   **Por objeto al día** y **En total al día**: cuánto puede sacar cada invitado. Deja la casilla vacía para no poner límite

Los límites vuelven a cero a medianoche, hora del servidor.

Cualquiera puede abrir el registro con el botón del libro.

## Receta

<RecipeFor id="applied_synapse:community_terminal" />
