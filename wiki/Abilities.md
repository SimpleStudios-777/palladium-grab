# Abilities

Every move is its own ability, so a power only needs the ones it wants. All settings are optional.

- [Grab](#grab)
- [Push](#push): throw or shove
- [Attack](#attack): punch, kick, crush
- [Slam](#slam): into the ground, or a dive from the air
- [Hold distance](#hold-distance): telekinesis, closer and farther
- [Struggle](#struggle): for the one being held
- [Being thrown](#being-thrown)

Times are in ticks. 20 ticks are one second. Speeds are in blocks per tick.

## Grab

`palladium_grab:grab` grabs whoever the player looks at. Using it again lets go. Using a *different* grab while holding
someone switches the hold.

| Animation | Style | Moves in it |
|---|---|---|
| `palladium_grab:two_hand` | `body` | `charge`, `throw`, `slam`, `dive` |
| `palladium_grab:one_hand` | `body` | `charge`, `throw`, `slam`, `dive`, `punch`, `hook`, `uppercut` |
| `palladium_grab:telekinesis` | `telekinesis` | `charge`, `throw`, `crush` |
| `palladium_grab:foot` | `feet` | `charge`, `throw`, `slam`, `dive`, `kick` |

![One hand](images/one_hand.png)
![Telekinesis](images/telekinesis.png)
![Foot](images/foot.png)

| Setting | Default | What it does |
|---|---|---|
| `animation` | `palladium_grab:two_hand` | One from the table above, or [your own](Animations.md) |
| `style` | `body` | Where the victim is: `body` (attached to the hero's body), `feet` (lies under the hero, and hangs below in the air) or `telekinesis` (floats where the hero looks) |
| `effect` | `palladium_grab:grab` | [Effect](Effects.md) when someone is grabbed |

**Who can be grabbed**

| Setting | Default | What it does |
|---|---|---|
| `range` | `4` | Reach in blocks |
| `aim_assist` | `0.35` | How far next to someone the hero can aim and still grab them, in blocks. Helps against players with a high ping |
| `grab_players`, `grab_mobs` | `true` | Whether players and mobs can be grabbed |
| `max_size` | `3` | Anything wider or taller, in blocks, can't be grabbed |
| `max_health` | `0` | Anything with more maximum health can't be grabbed. `0` means no limit |

Players can't be grabbed on servers with PvP turned off, or by someone on their own team if friendly fire is off.

**While holding**

| Setting | Default | What it does |
|---|---|---|
| `max_time` | `0` | Longest hold in ticks. `0` means no limit |
| `carry_speed` | `1` | Walking and flying speed. `0.5` is half |
| `drop_damage` | `0` | The hero lets go after taking this much damage. `0` means never |
| `victim_can_attack` | `false` | Whether the victim can hit back |
| `squeeze_damage` | `0` | Damage over time |
| `squeeze_interval` | `20` | Ticks between squeezes |

**Telekinesis**

| Setting | Default | What it does |
|---|---|---|
| `distance` | `4` | How far away they float at first |
| `min_distance`, `max_distance` | `2`, `10` | Limits for [hold distance](#hold-distance) |
| `glow` | `true` | Whether energy glows around the victim |
| `glow_color` | `#6cf27a` | Its color. Effects can use it too |

Settings for getting out of a grab are on [Breaking free](Breaking-Free.md).

## Push

`palladium_grab:push` charges while the key is held, and throws on release. Give it a `palladium:held` condition.

```json
"throw": {
  "type": "palladium_grab:push",
  "title": "Hold to Throw",
  "list_index": 1,
  "charge_time": 40,
  "max_power": 3.0,
  "conditions": { "enabling": { "type": "palladium:held" } }
}
```

| Setting | Default | What it does |
|---|---|---|
| `charge_time` | `30` | Ticks until it is fully charged |
| `min_power`, `max_power` | `0.5`, `2.4` | Speed of a quick tap, and fully charged |
| `min_damage`, `max_damage` | `0`, `3` | Damage of a quick tap, and fully charged |
| `without_grab` | `true` | Whether it also shoves someone nearby who isn't held |
| `range` | `4` | Reach for that, in blocks |
| `animation` | `palladium_grab:shove` | Animation for that. When holding someone, the grab's own animation is used |
| `charge_clip`, `throw_clip` | `charge`, `throw` | Which moves of the animation to play |
| `effect` | `palladium_grab:push` | [Effect](Effects.md) on whoever is thrown |
| `miss_effect` | `palladium_grab:swing` | Effect when nobody is there |

It also has the settings from [being thrown](#being-thrown), with a `wall_damage` of `6`.

Nothing on screen shows the charge. If you want a bar, a sound or particles, see the `charging` condition in
[Conditions](Conditions.md).

## Attack

`palladium_grab:attack` hits the victim. With a `palladium:held` condition it keeps going while the key is down, with
`palladium:action` it hits once.

```json
"punch": {
  "type": "palladium_grab:attack",
  "title": "Punch",
  "list_index": 2,
  "clips": ["punch", "hook"],
  "damage": 3,
  "conditions": {
    "unlocking": { "type": "palladium_grab:holding_someone", "animation": "palladium_grab:one_hand" },
    "enabling": { "type": "palladium:held" }
  }
}
```

| Setting | Default | What it does |
|---|---|---|
| `clips` | `["punch"]` | Moves of the grab's animation to play, one after the other |
| `damage` | `3` | Damage per hit |
| `windup` | `7` | Ticks before the hit lands. The animation speeds up or slows down to match |
| `recovery` | `5` | Ticks after a hit before the next one |
| `launch` | `0` | Above 0, the hit knocks them out of the hold at this speed |
| `effect` | `palladium_grab:hit` | [Effect](Effects.md) where the hit lands. `palladium_grab:heavy` and `palladium_grab:crush` also fit |
| `swing_effect` | `palladium_grab:swing` | Effect when the attack starts |

It also has the settings from [being thrown](#being-thrown), with a `wall_damage` of `3`. They only matter with `launch`.

## Slam

`palladium_grab:slam` slams the victim into the ground. In the air, the hero dives down with them first. It doesn't work
with telekinesis.

| Setting | Default | What it does |
|---|---|---|
| `damage` | `6` | Damage to the victim |
| `damage_per_block` | `0.4` | Extra damage for every block of a dive |
| `max_damage` | `16` | The most a long dive can do |
| `splash_damage` | `3` | Damage to others close to the impact |
| `radius` | `3` | How far that reaches, in blocks |
| `windup` | `11` | Ticks before a slam on the ground lands |
| `dive_height` | `2.2` | Higher than this above the ground, in blocks, it becomes a dive |
| `dive_speed` | `1.8` | Speed of a dive |
| `keep_holding` | `false` | Whether the victim stays grabbed |
| `clip`, `dive_clip` | `slam`, `dive` | Which moves of the animation to play |
| `effect` | `palladium_grab:slam` | [Effect](Effects.md) where it lands |
| `swing_effect` | `palladium_grab:swing` | Effect when a slam on the ground starts |
| `dive_effect` | `palladium_grab:dive` | Effect when a dive starts |

## Hold distance

`palladium_grab:hold_distance` moves a telekinesis victim while it is on.

| Setting | Default | What it does |
|---|---|---|
| `speed` | `0.25` | Blocks per tick. Above 0 moves them away, below 0 pulls them closer |

## Struggle

`palladium_grab:struggle` is for the one *being held*. It brings them closer to breaking free. See
[Breaking free](Breaking-Free.md).

| Setting | Default | What it does |
|---|---|---|
| `presses` | `1` | How much it helps, counted in jump presses |

## Being thrown

Push and attack share these settings for what happens after someone is sent flying.

| Setting | Default | What it does |
|---|---|---|
| `wall_damage` | | Damage for hitting a wall at full speed |
| `wall_effect` | `palladium_grab:wall` | [Effect](Effects.md) for that |
| `thrown_animation` | `palladium_grab:thrown` | [Animation](Animations.md#thrown) for how they look in the air |
| `trail_effect` | `palladium_grab:trail` | Effect played every tick while they fly fast |
