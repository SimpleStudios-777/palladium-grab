# Getting started

You need Minecraft 1.20.1 with Fabric, [Fabric API](https://modrinth.com/mod/fabric-api),
[Palladium](https://modrinth.com/mod/threetag-palladium) 4.5 or newer, and Palladium Grab in your `mods` folder.

If you have never made a Palladium pack, read the [Palladium docs](https://docs.threetag.net) first. This wiki only covers
the grabbing part.

## 1. Copy the starter pack

Download `My-Grab-Pack.zip` from [Releases](https://github.com/SimpleStudios-777/palladium-grab/releases) and unzip it into
the `addonpacks` folder of your game. `pack.mcmeta` has to be right inside the pack's folder.

```
addonpacks/
  My-Grab-Pack/
    pack.mcmeta
    data/my_grab_pack/palladium/powers/my_hero.json          the power
    assets/my_grab_pack/palladium_grab/animations/overhead.json   its own animation
    assets/my_grab_pack/palladium_grab/effects/fire_throw.json    its own effect
```

## 2. Try it

Start a world with cheats on and type:

```
/superpower set my_grab_pack:my_hero
/grabdummy spawn
```

Look at the test player and press **V** to lift them over your head. Hold **B** and let go to throw them.

![The starter pack's overhead lift](images/overhead.png)

## 3. Make it yours

Rename `my_grab_pack` everywhere: the two folders with that name, and inside the files, `pack.mcmeta` too. Then change what you like.

- After changing a **power**, type `/reload`.
- After changing an **animation** or **effect**, press **F3 + T**.

You don't have to restart the game for either.

## A grab in an existing power

Add this to the `abilities` of your power:

```json
"grab": {
  "type": "palladium_grab:grab",
  "title": "Grab",
  "list_index": 0,
  "animation": "palladium_grab:two_hand",
  "conditions": {
    "enabling": { "type": "palladium:action", "cooldown": 10 }
  }
}
```

`list_index` is the spot in Palladium's ability bar: 0 to 4 are the first page (V, B, N, M and comma), 5 to 9 the second,
and so on. Players switch pages with X.

There is also a [test hero](https://github.com/SimpleStudios-777/palladium-grab/tree/main/test-hero) with every move on
four pages, also under Releases. Become it with `/superpower set palladium_grab_test:hero`. Its power file is a good place to copy from.

Next: [Abilities](Abilities.md)
