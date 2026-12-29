# Conditions

Use these in the `unlocking` or `enabling` conditions of **any** Palladium ability, not only the ones from this mod.

| Condition | True while | Settings |
|---|---|---|
| `palladium_grab:holding_someone` | The player holds someone | `animation`: only count this grab. `min_escape`: only count once the victim is this close to breaking free |
| `palladium_grab:being_held` | The player is being held | `min_escape`: only count once they are this close to breaking free |
| `palladium_grab:charging` | The player charges a [push](Abilities.md#push) | `min`, `max`: only count between these two |

`min_escape`, `min` and `max` go from `0` to `1`. `0.5` is half.

## Lock moves until someone is held

```json
"unlocking": { "type": "palladium_grab:holding_someone", "animation": "palladium_grab:one_hand" }
```

## Show the charge your own way

Palladium has abilities for overlays, sounds, particles and more. Turn them on with `charging`. This plays a sound once the
throw is fully charged:

```json
"charged_sound": {
  "type": "palladium:play_sound",
  "hidden": true,
  "sound": "minecraft:block.note_block.pling",
  "conditions": {
    "enabling": { "type": "palladium_grab:charging", "min": 1 }
  }
}
```

For a bar, make a few pictures and one `palladium:gui_overlay` ability for each: the first with `"min": 0, "max": 0.33`,
the next with `"min": 0.33, "max": 0.66`, and so on. The [Palladium docs](https://docs.threetag.net) list the settings of
its own abilities.

## Do something while being held

```json
"enabling": { "type": "palladium_grab:being_held" }
```

The one being held needs a power with that ability. Being held doesn't give them one.
