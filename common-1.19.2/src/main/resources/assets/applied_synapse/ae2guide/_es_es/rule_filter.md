---
navigation:
  parent: index.md
  title: Filtro de reglas
  icon: applied_synapse:rule_filter
  position: 21
categories:
  - synapse devices
item_ids:
  - applied_synapse:rule_filter
---

# El filtro de reglas

<ItemGrid>
  <ItemIcon id="applied_synapse:rule_filter" />
</ItemGrid>

Una tarjeta con una lista de hasta 16 reglas para los [buses de reglas](rule_buses.md). Haz clic derecho con ella para editar
la lista, o haz clic en ella en la pantalla de un bus.

Las reglas se leen desde arriba y gana la primera que coincide. Para coger todos los minerales menos el hierro, pon antes la
excepción:

1. denegar `#forge:ores/iron`
2. permitir `#forge:ores`

Lo que no coincide con ninguna regla se deniega. El botón **Resto** lo cambia a permitir.

## Tipos de regla

| Regla | Coincide con |
|---|---|
| Etiqueta | Una [etiqueta](tags.md) de objeto o fluido, como `#forge:ingots`. Se pueden combinar: `#forge:armors & !#forge:armors/boots` |
| Mod | Todo lo de un mod |
| Objeto | Un objeto o fluido |
| Encantado | Objetos y libros encantados |
| Dañado | Objetos que han perdido durabilidad |
| No apilable | Objetos que se apilan de 1 en 1 |
| Con datos | Objetos con datos extra, como un nombre propio |
| Poción | Pociones de cualquier tipo y flechas con efecto |

En una regla de etiqueta, `&` es y, `|` es o, `!` es no, y `*` vale por cualquier texto.

Una regla en rojo no puede coincidir nunca. Pasa el ratón por encima para ver por qué.

## Selector de etiquetas

Haz clic en el selector con un objeto para ver sus etiquetas, y luego en una etiqueta para añadirla como regla. Un cubo
muestra también las de su fluido. El objeto te lo quedas.

## Receta

<RecipeFor id="applied_synapse:rule_filter" />
