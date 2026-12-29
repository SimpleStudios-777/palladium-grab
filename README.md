# Palladium Grab

A tool for people who make superhero packs with [Palladium](https://modrinth.com/mod/threetag-palladium). It adds grabbing
as abilities you can put in any power: carry someone while flying, throw them, punch them while you hold them, or slam them
into the ground.

![Two-hand grab: standing, flying, charging a throw, throwing, slamming](wiki/images/two_hand.png)

Usually a grabbed player hangs behind or in front of the hero, because Palladium only leans a flying body while *drawing*
it. Palladium Grab attaches the victim to the drawn body instead. Both players play one shared animation that only the
grabber controls, so it looks right in flight and stays together with lag.

**[Read the wiki](wiki/Home.md)** · [Getting started](wiki/Getting-Started.md) · [Abilities](wiki/Abilities.md) · [Animations](wiki/Animations.md) · [Effects](wiki/Effects.md)

## What you get

- **Four grabs:** two hands, one hand, telekinesis and feet, each with animations for standing, hovering and fast flight
- **Moves:** charged throws, punches, kicks, slams, and dives from the air
- **Your own look:** every animation, sound and particle is a small JSON file in your pack. No Java needed
- **An animation viewer:** [`tools/animation-viewer/index.html`](tools/animation-viewer/index.html) shows your changes as you type, without Minecraft
- **Settings for everything else:** damage, range, speed, who can be grabbed, how they break free
- **Nothing on the screen:** no bars or messages of its own. Conditions let your pack add what it wants
- **A test player** with 120 ping, so you can try it alone

It works on players and mobs.

## Quick start

You need Minecraft 1.20.1 with Fabric, Fabric API and Palladium 4.5 or newer.

1. Get the mod from [Releases](https://github.com/SimpleStudios-777/palladium-grab/releases) and put it in `mods`.
2. Get `My-Grab-Pack.zip` from the same page and unzip it into `addonpacks`.
3. In a world with cheats, type `/superpower set my_grab_pack:my_hero` and `/grabdummy spawn`.
4. Look at the test player and press **V** to grab. Hold **B** and let go to throw.

Then change the files of that pack. [Getting started](wiki/Getting-Started.md) explains each of them.

A grab in a power looks like this:

```json
"grab": {
  "type": "palladium_grab:grab",
  "title": "Grab",
  "list_index": 0,
  "animation": "palladium_grab:one_hand",
  "conditions": { "enabling": { "type": "palladium:action", "cooldown": 10 } }
}
```

## Building it yourself

`./gradlew build` with a Java 17 JDK puts the mod in `build/libs`. [Changing the mod itself](wiki/Changing-the-Mod.md) shows
where everything is and how to run the tests.

## License

[MIT](LICENSE). Use it, change it and share it, also in modpacks and in your own mods. Palladium is made by
[ThreeTAG](https://threetag.net) and has its own license. This project isn't made by them.
