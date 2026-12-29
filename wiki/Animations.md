# Animations

One animation file has the moves of **both** players, so they can never get out of step. Files go here:

```
assets/<your pack>/palladium_grab/animations/<name>.json
```

Use one with `"animation": "<your pack>:<name>"` on a grab. Press **F3 + T** in the game to load changes.

## The animation viewer

You don't need to start Minecraft to work on an animation. Download the
[project](https://github.com/SimpleStudios-777/palladium-grab/archive/refs/heads/main.zip), unzip it and open
`tools/animation-viewer/index.html` in your browser. Open a file or paste it in, and see every change as you type. Blue is
the grabber, orange is the victim.

It doesn't show swinging, looking around or your skin, so check the final version in the game.

## Change one that comes with the mod

1. Copy it from [the mod's animations](https://github.com/SimpleStudios-777/palladium-grab/tree/main/src/main/resources/assets/palladium_grab/palladium_grab/animations):
   `two_hand`, `one_hand`, `telekinesis`, `foot`, `shove` (pushing without a grab) or `thrown`.
2. Put it in your pack's folder under a new name.
3. Change it, and use the new name in your power.

To replace the mod's own version for every pack, keep the name and put it in
`assets/palladium_grab/palladium_grab/animations/` of your pack or a resource pack.

## A small example

```json
{
  "hold": {
    "length": 40,
    "grabber": {
      "left_arm": { "0": [-117, 17, 0], "20": [-119, 15, 0], "40": [-117, 17, 0] }
    },
    "victim": {
      "position": [-0.13, 0.25, 0.65],
      "rotation": [-8, 0, 0],
      "right_leg": { "0": [5, 0, 4], "20": [-10, 0, 4], "40": [5, 0, 4] }
    }
  }
}
```

This is a complete grab. The hero holds someone up with the left arm, and one of their legs kicks. The starter pack has a
[bigger one](https://github.com/SimpleStudios-777/palladium-grab/blob/main/template-pack/My%20Grab%20Pack/assets/my_grab_pack/palladium_grab/animations/overhead.json).

## Clips

| Clip | When it plays | If left out |
|---|---|---|
| `grab` | Once, when the hero grabs someone | Starts with `hold` right away |
| `hold` | On a loop, on the ground | |
| `hover` | On a loop, in the air | Same as `hold` |
| `fly` | On a loop, in fast flight | Same as `hover` |
| `first_person_hold` | What the hero sees in first person | Same as `hold` |
| `first_person_fly` | The same, in fast flight | Same as `fly` |
| `moves` | A list of moves by name | |

Palladium already leans a flying body forward. Your `fly` clip is added to that, so don't lean it yourself.

Every clip has a `length` in ticks, and a `grabber` and a `victim` with their body parts.

## Body parts

`head`, `chest`, `right_arm`, `left_arm`, `right_leg`, `left_leg`. The grabber also has `body`, which turns everything at
once, victim included.

Write either one pose, or a list of keyframes with the time in ticks:

```json
"head": [10, 0, 0],
"right_arm": { "0": [-90, 0, 0], "10": [-120, 0, 0], "20": [-90, 0, 0] }
```

The three numbers are degrees:

| | First | Second | Third |
|---|---|---|---|
| Arms and legs | `-90` points forward, `-180` points up | Turns it left and right | Above 0 moves it to the right. For arms hanging down, `10` lifts the right arm away from the body and `-10` the left one |
| `head` | Above 0 looks down | Above 0 looks right | Tilts it |
| `body` | Above 0 leans forward | Above 0 turns right | Tilts it |

A part can also move out of its place, in pixels to the right, up and forward:

```json
"right_arm": { "rotation": [-90, 0, 0], "move": [0, 0, 2] }
```

Parts you leave out keep doing what Minecraft does with them. That's useful for the grabber's legs, which then keep walking.

## Where the victim is

| Part of `victim` | What it does |
|---|---|
| `position` | Right, up and forward from the grabber, in blocks |
| `rotation` | First: below 0 leans back, `-90` lies on the back, `90` lies face down. Second: turns them. Third: tilts them |

At `[0, 0, 0]` for both, the victim stands inside the grabber, facing them. `[0, 0, 0.7]` is right in front.

Mobs are moved to fit: bigger ones are held further out, smaller ones higher up. Only mobs shaped like a player, such as
zombies and skeletons, move their arms and legs. Others are held without a pose.

## Smooth or sharp

Movement flows through the keyframes. A fourth value changes how one is reached:

```json
"right_arm": { "0": [40, 0, 0], "7": [-95, 0, 0, "in"] }
```

| Value | How it gets there |
|---|---|
| `"in"` | Speeds up. Good for punches |
| `"out"` | Slows down |
| `"smooth"` | Both |
| `"linear"` | Always the same speed |

## Moves

Moves play once on top of the hold.

```json
"moves": {
  "headbutt": {
    "length": 14,
    "impact": 6,
    "grabber": {
      "head": { "0": [0, 0, 0], "3": [-35, 0, 0], "6": [30, 0, 0, "in"], "14": [0, 0, 0] }
    },
    "victim": {
      "head": { "6": [0, 0, 0], "8": [-40, 0, 0, "out"], "14": [0, 0, 0] }
    }
  }
}
```

Now `"clips": ["headbutt"]` works on an [attack](Abilities.md#attack). A [push](Abilities.md#push) looks for `charge` and
`throw`, and a [slam](Abilities.md#slam) for `slam` and `dive`, unless you tell them other names.

| Setting | Default | What it does |
|---|---|---|
| `impact` | `0` | The tick where the hit lands. The part before it is stretched to fit the ability's `windup` |
| `fade_in`, `fade_out` | `2`, `4` | Ticks to blend from the hold and back to it |
| `exact` | `false` | With `true`, the victim's `position` and `rotation` are used as they are. Otherwise they are added to the hold |
| `shake` | `2` | For charging: how much the arms shake when fully charged, in degrees |

A move called `first_person_headbutt` replaces `headbutt` for the one doing it, in first person.

## Settings for the whole file

| Setting | Default | What it does |
|---|---|---|
| `look` | none | Parts of the grabber that point where they look, like `["right_arm"]` |
| `sway` | `1` | How much the victim's body swings along when the hero moves. `0` is stiff |
| `first_person` | `true` | In first person the pair normally follows the camera, so the hero can see who they hold. `false` keeps the victim where they really are |

If you leave out the victim's `head`, a held player can still look around.

## Thrown

`thrown_animation` uses only the `hold` clip and only the `victim`. The first number of `rotation` is how far they tip over
backwards in the direction they fly, `-90` is flat on their back.

## When hands don't line up

Guessing arm angles is the slow part. [`tools/make-animations.js`](https://github.com/SimpleStudios-777/palladium-grab/blob/main/tools/make-animations.js)
is the script that made the mod's own animations. There you say which spot on the victim a hand holds, and it works out the
angles. It needs [Node.js](https://nodejs.org).

If an animation doesn't load, the game's log says which file and what is wrong with it.
