# Palladium Grab

Palladium Grab is a tool for people who make superhero packs with [Palladium](https://modrinth.com/mod/threetag-palladium).
It adds grabbing as abilities you can put in any power: carry someone while flying, throw them, punch them while you hold
them, or slam them into the ground.

Both players play **one shared animation** that only the grabber controls. So nobody gets dragged along behind the hero,
and it stays together with lag too.

![Two-hand grab: standing, flying, charging a throw, throwing, slamming](images/two_hand.png)

It is made to be changed. Everything below is a setting or a small JSON file in your own pack, with no Java needed:

| You want to change | Look at |
|---|---|
| Damage, range, speed, who can be grabbed | [Abilities](Abilities.md) |
| How the grab looks | [Animations](Animations.md) |
| Sounds, particles, camera shake | [Effects](Effects.md) |
| How the held player gets free | [Breaking free](Breaking-Free.md) |
| What happens while holding, charging or being held | [Conditions](Conditions.md) |

The mod shows nothing on the screen by itself. Buttons, bars and messages are up to your pack.

**Start here:** [Getting started](Getting-Started.md)

It runs on Fabric for Minecraft 1.20.1, and works on players and mobs. The mod is open source under the
[MIT license](https://github.com/SimpleStudios-777/palladium-grab/blob/main/LICENSE): use it, change it and share it,
also in modpacks.
