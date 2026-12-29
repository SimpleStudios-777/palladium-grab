# Testing alone

You don't need a second person. `/grabdummy` adds a test player with a bad connection: 120 ping, with some wobble. It gets
grabbed, thrown and let go the way a real friend with lag would.

| Command | What it does |
|---|---|
| `/grabdummy spawn [ping]` | Adds the test player, with 120 ping if you don't name one |
| `/grabdummy struggle true` | They mash jump to break free |
| `/grabdummy walk true` | They walk around |
| `/grabdummy ping <ping>` | Changes their ping |
| `/grabdummy grabme` | They grab **you** with one hand and punch you |
| `/grabdummy grabme <animation> [body, feet or telekinesis]` | They hold you with any animation, to see it from the other side |
| `/grabdummy release` | They let go of you |
| `/grabdummy remove` | Removes them |

You need cheats or operator rights.

## Things to check

- Third person from the side and the front (F5), and first person
- Standing, hovering, fast flight and sharp turns
- A mob, like a zombie or an iron golem
- Being held yourself, with `grabme`
- Before you release your pack: a real friend over the internet

## Something is wrong

| Problem | What to look at |
|---|---|
| The power doesn't show up | The log says why. Often a missing comma. Then `/reload` |
| It looks like the two-hand grab instead of your own | The animation didn't load. The log says why |
| Nobody can be grabbed | PvP is off, `range` is too short, or they just broke free (`regrab_delay`) |
| X doesn't switch pages | Another mod uses X. Minecraft's own "Load Hotbar Activator" is already taken care of |
| A move does nothing | The grab's animation has no move with that name, or its `unlocking` condition names another grab |
