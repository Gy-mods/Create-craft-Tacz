# Create: craft Tacz

Craft every gun, attachment and ammo of [Timeless and Classics Zero](https://modrinth.com/mod/timeless-and-classics-zero)
with [Create](https://modrinth.com/mod/create) machines. Gun packs work too, even the ones made for Minecraft 1.20.1 that
have lost their recipes on 1.21.1.

![Ammo being mixed on the left, a deployer building an AKM on the right](docs/images/machines.jpg)

## The Gunsmith Filter

Craft it from an **empty iron ammo box** and a **list filter**.

It is a list filter that already contains everything TaCZ and your gun packs add. Right-click to open it, then click an
item to switch it on (green outline) or off (red outline). The normal filter settings are there as well: allow-list or
deny-list, respect or ignore data. It works in the filter slot of every Create block.

<img src="docs/images/filter-gui.png" alt="The Gunsmith Filter screen" width="420">

## Making ammo

1. Put a Mechanical Mixer above a Basin, and a **lit Blaze Burner** below it.
2. Put the Gunsmith Filter into the filter slot of the Basin, with the ammo you want switched on.
3. Throw in the ingredients.

Many ammo types need the same ingredients, so nothing is mixed without a Gunsmith Filter in the Basin.

## Building guns and attachments

1. Put a Deployer two blocks above a Depot, pointing down.
2. Switch on **exactly one** gun or attachment in the Gunsmith Filter and lay it on the Depot.
3. Give the Deployer the ingredients, in any order.

The gun appears on the Depot and the filter stays there, ready for the next one. Wear Engineer's Goggles and look at the
Depot to see which parts are still missing.

- **Automation:** above a blueprint, the Deployer only accepts parts it still needs. One hopper or mechanical arm with
  mixed ingredients is enough. Hoppers and funnels take the finished gun off the Depot, but never the filter.
- **Assembly lines** work as well: let the filter ride along a belt below several Deployers with one ingredient each.
- Taking a half-finished filter off the Depot gives you the parts back.

## Which ingredients?

The same as at TaCZ's gunsmith table. [JEI](https://modrinth.com/mod/jei) shows them all (press R on an item in the
Gunsmith Filter), and so does the tooltip of a filter with one gun or attachment switched on.

- Recipes too big for a Basin are divided. For example, .50 BMG needs 110 copper ingots, so it is made in halves.
- Items without any recipe in their gun pack get a standard cost for their type of weapon.

### Changing a recipe

This mod follows the gunsmith table, so changing a `tacz:gun_smith_table_crafting` recipe in a data pack changes the Create
recipe too. To change only the Create recipe, add your own file, for example
`data/create_craft_tacz/recipe/gunsmith_assembly/attachment/tacz/stock_psg.json`:

```json
{
  "type": "create_craft_tacz:gunsmith_assembly",
  "ingredients": [
    { "ingredient": { "tag": "c:ingots/iron" }, "count": 20 },
    { "ingredient": { "item": "create:precision_mechanism" }, "count": 1 }
  ],
  "result": {
    "id": "tacz:attachment",
    "components": { "minecraft:custom_data": { "AttachmentId": "tacz:stock_psg" } }
  }
}
```

Guns go into `gunsmith_assembly/gun/<pack>/<name>.json`. Ammo goes into `ammo_mixing/<pack>/<name>.json`, written like a
normal `create:mixing` recipe but with the type `create_craft_tacz:ammo_mixing`.

## Requirements

Minecraft 1.21.1 with NeoForge 21.1.219 or newer, Create 6.0.10 or newer, and TaCZ 1.2.0 or newer. JEI is optional.

## Building it yourself

You need Java 21. The finished mod ends up in `build/libs`.

```
gradlew build
gradlew runClient            starts the game with the mod
gradlew runGameTestServer    runs the in-game tests; gun packs in run-gametest/tacz are tested too
```

## License

[MIT](LICENSE). Create and TaCZ belong to their authors. This mod contains none of their files, it only uses what is
already in your game.
