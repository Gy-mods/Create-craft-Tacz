# Create: craft Tacz

Craft every gun, attachment and ammo of [Timeless and Classics Zero](https://modrinth.com/mod/timeless-and-classics-zero)
with [Create](https://modrinth.com/mod/create) machines.

- **Gun packs work too**, even the ones made for Minecraft 1.20.1 that have lost their recipes on 1.21.1.
- **Use the metals of your Create world**: brass instead of gold, zinc instead of copper, lead instead of iron and more.
- **Change every recipe** in simple text files, sorted by gun pack.

![Ammo being mixed on the left, a deployer building an AKM on the right](https://raw.githubusercontent.com/Gy-mods/Create-craft-Tacz/main/docs/images/machines.jpg)

## The Gunsmith Filter

Craft it from an **empty iron ammo box** and a **list filter**.

It is a list filter that already contains everything TaCZ and your gun packs add. Right-click to open it, then click an
item to switch it on (green outline) or off (red outline). The normal filter settings are there as well: allow-list or
deny-list, respect or ignore data. It works in the filter slot of every Create block.

<img src="https://raw.githubusercontent.com/Gy-mods/Create-craft-Tacz/main/docs/images/filter-gui.png" alt="The Gunsmith Filter screen" width="420">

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

### Alternatives

These materials can replace the vanilla ones. You can also mix them, for example 30 iron ingots and 8 lead ingots for an
AKM that needs 38.

| Vanilla | Alternative | From |
|---|---|---|
| Copper | Zinc | Create |
| Gold | Brass | Create |
| Iron | Lead | [Create Nuclear](https://modrinth.com/mod/createnuclear) |
| Lapis Lazuli | Thorium Dust | Create Nuclear |
| Nether Quartz | Nitrate | Create Nuclear |
| Blaze Rod | Uranium Powder | Create Nuclear |
| Diamond | Platinum | [Create Propulsion: Simulated](https://modrinth.com/mod/create-propulsion-simulated) |

![The tooltip of a filter for the AKM: 38 iron or lead ingots, 6 lapis lazuli or thorium dust, 10 logs](https://raw.githubusercontent.com/Gy-mods/Create-craft-Tacz/main/docs/images/alternatives.png)

You can remove these or add your own, see below.

## Changing the recipes

When a world loads, the mod reads the recipes of all your gun packs and writes them into `config/create_craft_tacz`. Open
the files with any text editor, save your changes and type `/reload` in the game.

If there is a mistake in a file, the chat tells you the line (on a server only operators see this), and the file explains
the problem right next to it. In multiplayer only the files on the server count.

### One material everywhere: `materials.toml`

This file has a line for every material in all of your gun packs. Write other items behind it and they can be used too.
A `-1` removes the original:

```toml
# iron or lead or zinc
iron_ingot = "createnuclear:lead_ingot, create:zinc_ingot"

# only brass, no gold
gold_ingot = "create:brass_ingot, -1"

# not needed any more
leather = "-1"
```

Item tags like `#c:ingots/lead` work as well.

### One single recipe: the folder `allrecipes`

Here every gun pack has its own file with all of its recipes. The first line of each file says which gun pack it is.

```toml
[gun.ak47]  ## AKM
"38 iron_ingot" = "createnuclear:lead_ingot"
"6 lapis_lazuli" = "createnuclear:thorium_dust"
"10 #minecraft:logs" = ""

[ammo.9mm]  ## 9mm Bullet
makes = 50
"10 copper_ingot" = "create:zinc_ingot"
"2 gunpowder" = ""
```

- Change the numbers, the materials or the alternatives behind them, and add or delete lines as you like.
- To get the original recipe back, delete the recipe together with its name.
- To switch a recipe off, delete only the lines below its name.

A recipe you have changed stays that way. All the others follow their gun pack and `materials.toml`.

The files only change the Create recipes. TaCZ's own gunsmith table stays as it is.

### With a data pack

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

Minecraft 1.21.1 with NeoForge 21.1.219 or newer, Create 6.0.10 or newer, and TaCZ 1.2.0 or newer.

These mods are optional:

- [JEI](https://modrinth.com/mod/jei) shows all recipes.
- [LesRaisins Tactical Equipments](https://modrinth.com/mod/lr-tactical): its melee weapons, grenades and medicine, and
  those of gun packs, are built like guns. They have their own tab in the Gunsmith Filter.
- [Create: Dreams & Desires](https://modrinth.com/mod/create-dreams-and-desires): its Golden Mixer can make ammo too.
- Create Nuclear and Create Propulsion: Simulated for the alternatives above.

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
