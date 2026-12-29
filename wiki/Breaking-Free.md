# Breaking free

By default a held player gets free by mashing jump. Every press counts, and they slowly lose progress when they stop. Mobs
don't get free unless you allow it.

These settings go on the [grab](Abilities.md#grab):

| Setting | Default | What it does |
|---|---|---|
| `escape_presses` | `12` | Presses it takes. `0` means they can't get free |
| `escape_by_jumping` | `true` | Whether mashing jump counts |
| `escape_decay` | `1` | Presses lost every second |
| `mob_escape_time` | `0` | Ticks until a mob gets free by itself. `0` means never |
| `break_free_push` | `0.6` | How hard both are pushed apart. `0` means not at all |
| `regrab_delay` | `20` | Ticks before they can be grabbed again |
| `struggle_effect` | `palladium_grab:struggle` | [Effect](Effects.md) for every press. Its strength goes up as they get closer |
| `break_free_effect` | `palladium_grab:break_free` | Effect when they get free |

A grab can also end by itself with `max_time` and `drop_damage`.

## Your own way out

Turn off jumping and give people the `palladium_grab:struggle` ability. It works with any key, cooldown or condition
Palladium has.

On the grab:

```json
"escape_by_jumping": false,
"escape_presses": 10
```

In the power of whoever should be able to get free:

```json
"wriggle_out": {
  "type": "palladium_grab:struggle",
  "title": "Wriggle Out",
  "presses": 10,
  "conditions": {
    "unlocking": { "type": "palladium_grab:being_held" },
    "enabling": { "type": "palladium:action", "cooldown": 200 }
  }
}
```

With `presses` at 10 they are out right away, once every 10 seconds. With a lower number they need several tries.
