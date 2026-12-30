---
navigation:
  parent: index.md
  title: Tarjeta reguladora
  icon: applied_synapse:regulator_card
  position: 22
categories:
  - synapse devices
item_ids:
  - applied_synapse:regulator_card
---

# La tarjeta reguladora

<ItemGrid>
  <ItemIcon id="applied_synapse:regulator_card" />
</ItemGrid>

Una tarjeta con un número, para los [buses de reglas](rule_buses.md). Haz clic derecho con ella para poner el número, o haz
clic en ella en la pantalla de un bus.

*   En un bus de importación, se dejan ahí esas unidades de cada objeto
*   En un bus de exportación, el destino se llena hasta esas unidades de cada objeto
*   En un bus de almacenamiento, se guardan como mucho esas unidades de cada objeto

Cada objeto se cuenta por separado. Con el número en 64, un bus de exportación que permite `#forge:ingots` mantiene 64 lingotes de
hierro *y* 64 de oro en el cofre. Los fluidos cuentan en cubos.

## Receta

<RecipeFor id="applied_synapse:regulator_card" />
