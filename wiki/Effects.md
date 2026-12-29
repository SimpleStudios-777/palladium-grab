# Effects

An effect is everything seen and heard at one moment: sounds, particles, camera shake. Files go here:

```
assets/<your pack>/palladium_grab/effects/<name>.json
```

Every ability has settings that take an effect, such as `"effect": "my_grab_pack:fire_throw"`. Press **F3 + T** to load
changes. `palladium_grab:none` turns an effect off.

## An example

```json
{
  "shake": [0.2, 0.7],
  "sounds": [
    { "sound": "minecraft:item.firecharge.use", "volume": 1, "pitch": [1.2, 0.7] }
  ],
  "rings": [
    { "size": [1, 2.4], "color": "#ff9a3c" }
  ],
  "particles": [
    { "particle": "minecraft:flame", "shape": "spray", "count": [6, 30], "speed": [0.1, 0.5] },
    { "particle": "minecraft:lava", "shape": "cloud", "count": 6, "spread": 0.3, "min_strength": 0.7 }
  ]
}
```

**One number or two:** effects have a strength from 0 to 1. A fully charged throw is 1, a quick tap is 0. With
`[6, 30]` a weak effect uses 6, a strong one uses 30. One number stays the same.

## Parts

All of them are optional, and each list can have as many entries as you like.

| Part | What it is |
|---|---|
| `shake` | Camera shake for players close by. `0.3` is a punch, `1` is a big slam |
| `sounds` | Sounds |
| `flashes` | The star where a hit lands |
| `rings` | Growing shockwave rings |
| `particles` | Any Minecraft or modded particles |
| `blocks` | Bits of the block at that spot, for slams and walls |

**Sounds**

| Setting | Default | What it does |
|---|---|---|
| `sound` | | Name of the sound, from Minecraft or your own pack |
| `volume`, `pitch` | `1` | One number or two |
| `pitch_variation` | `0` | How much higher or lower it can be each time |

**Flashes, rings, particles and blocks**

| Setting | Used by | Default | What it does |
|---|---|---|---|
| `size` | flashes, rings, dust | `1`, rings `1.5` | One number or two. In blocks for flashes and rings |
| `color` | flashes, rings, dust | `#ffffff` | A color, or `glow` for the color of the telekinesis |
| `particle` | particles | | Name of the particle, written like in the `/particle` command. `dust` uses `color` and `size` |
| `shape` | particles | `spray` | `spray` shoots out in the direction of the hit, `cloud` hangs around the spot, `circle` spreads out flat |
| `count` | particles, blocks | `10`, blocks `20` | How many |
| `speed` | particles, blocks | `0.3`, clouds `0`, blocks `0.25` | How fast. Below 0 sprays the other way |
| `spread` | particles, blocks | `0.5`, sprays `0` | How far apart they start |
| `up`, `forward` | all | `0` | Moves it up, or further in the direction of the hit, in blocks |
| `facing` | rings, sprays | the hit | A fixed direction, like `[0, 1, 0]` for up |

`min_strength` works on everything, sounds too: weaker effects leave that part out.

## The ones that come with the mod

| Effect | Played for | Strength |
|---|---|---|
| `grab`, `telekinesis_grab` | Grabbing someone | always 0 |
| `struggle` | Every press of the victim | How close they are to breaking free |
| `break_free` | Breaking free | always 1 |
| `swing` | Starting an attack or slam, and pushes that miss | 0 for attacks, 0.7 for slams, 1 for a miss |
| `hit`, `heavy`, `crush` | An attack landing | More with `damage` and `launch` |
| `push` | A throw or shove | The charge |
| `slam` | A slam or dive landing | More for a longer dive |
| `dive` | Starting a dive | always 1 |
| `wall` | Hitting a wall after a throw | The speed |
| `trail` | Every tick of a fast flight after a throw | The speed |
| `none` | Nothing | |

They are all [files too](https://github.com/SimpleStudios-777/palladium-grab/tree/main/src/main/resources/assets/palladium_grab/palladium_grab/effects),
so copy one as a start. To replace one for every pack, put your version in
`assets/palladium_grab/palladium_grab/effects/` of your pack or a resource pack. The pictures of the star, the ring and the
telekinesis glow are normal textures in `assets/palladium_grab/textures`.
