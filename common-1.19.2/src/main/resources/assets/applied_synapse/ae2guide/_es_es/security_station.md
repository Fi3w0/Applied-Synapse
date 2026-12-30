---
navigation:
  parent: index.md
  title: Estación de seguridad ME
  icon: applied_synapse:me_security_station
  position: 40
categories:
  - synapse security
item_ids:
  - applied_synapse:me_security_station
---

# La estación de seguridad

<ItemGrid>
  <ItemIcon id="applied_synapse:me_security_station" />
</ItemGrid>

Cierra una red para ti y los jugadores en los que confías, y apunta quién se lleva qué.

El jugador que la coloca es el dueño de la red. Los demás ya no pueden abrir sus terminales, unidades ni otros dispositivos, ni
romperlos, ni conectar los suyos. La única excepción es la [terminal comunitaria](community_terminal.md).

Los desconocidos tampoco pueden poner tolvas, cofres ni tuberías junto a la red, y las explosiones no la rompen, así que nadie saca
las celdas de tus unidades.

No necesita [canal](ae2:features/me-network/channels.md). Protege la red mientras su chunk esté cargado.

## Confianza

Haz clic en un jugador de **En línea** para confiar en él, y en uno de **De confianza** para quitarlo.

Un dispositivo puesto por un desconocido queda desconectado hasta que confíes en él. Los que ya estaban antes de la estación
siguen funcionando.

## Bloqueo

**Bloquear red** cierra todas las terminales a todos menos a ti, también a los jugadores de confianza. También puedes hacerlo
desde un [anillo ME](me_ring.md).

## Registro

El registro muestra qué se sacó, se metió y se fabricó, y quién lo hizo. Escribe un jugador o un objeto para buscar.

## Receta

<RecipeFor id="applied_synapse:me_security_station" />
