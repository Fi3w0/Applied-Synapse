---
navigation:
  parent: index.md
  title: Escáner de red
  icon: applied_synapse:network_scanner
  position: 53
categories:
  - synapse tools
item_ids:
  - applied_synapse:network_scanner
---

# El escáner de red

<ItemGrid>
  <ItemIcon id="applied_synapse:network_scanner" />
</ItemGrid>

Marca todo lo que va mal en una red, a través de las paredes.

Agáchate y haz clic derecho en un dispositivo para enlazar el escáner con su red, y luego llévalo en la mano. Haz clic derecho
al aire para ver una lista en el chat. Tiene batería, que se recarga en un <ItemLink id="ae2:charger" />.

Solo puedes enlazarlo con redes en las que has construido.

## Contornos

| Color | Problema |
|---|---|
| Rojo | Sin [canal](ae2:features/me-network/channels.md) |
| Rosa | Un <ItemLink id="ae2:pattern_provider" /> con un patrón cuya receta ya no existe |
| Naranja | Un trabajo de fabricación atascado. Se marca la CPU entera |
| Amarillo | Un proveedor de patrones que no puede meter nada en su máquina |
| Azul | Un proveedor de patrones que espera su resultado o una señal de redstone |
| Morado | Un bus de importación del que la red no acepta nada, casi siempre porque está llena |
| Cruz gris | Un dispositivo en un chunk sin cargar, donde se vio por última vez |

La mayoría aparecen tras 30 segundos sin cambios.

## Receta

<RecipeFor id="applied_synapse:network_scanner" />
