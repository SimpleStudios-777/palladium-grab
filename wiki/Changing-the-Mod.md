# Changing the mod itself

You only need this if settings and files aren't enough. The mod is open source under the MIT license, so you can change
anything and share the result.

## Building

You need a Java 17 JDK. Get the project with `git clone https://github.com/SimpleStudios-777/palladium-grab.git`, then
run `./gradlew build`. The mod ends up in `build/libs`.

## Where things are

| Folder | What's in it |
|---|---|
| `src/main/java/.../ability` | The abilities and conditions, with all their settings |
| `src/main/java/.../grab` | What happens on the server: who is held, throws, attacks, breaking free |
| `src/main/java/.../dummy` | The test player |
| `src/client/java/.../client` | Drawing the pair, animations, effects |
| `src/main/resources/assets/palladium_grab/palladium_grab` | The animations and effects |
| `test-hero`, `template-pack` | The two packs |
| `tools` | The animation viewer, and scripts that make the animations and textures |
| `wiki` | These pages |

The most important idea is in `GrabFrame`: the victim is drawn attached to the grabber's *drawn* body. Palladium leans a
flying body only while drawing it, so anything that follows the player's real position looks disconnected.

## Tests

| Command | What it checks |
|---|---|
| `./gradlew runServerTests` | Every move and setting on a server. No window |
| `./gradlew runClientCheck` | That all changes to Minecraft fit, and that every animation and effect file loads. No window |
| `./gradlew runReleaseCheck` | The same with the finished jar and the real Palladium jar. No window |
| `./gradlew runGametest`, `runGametestMoves1`, `runGametestMoves2`, `runGametestEscape` | Opens the game, plays by itself and saves screenshots under `run` |
| `./gradlew runGametestHost` and `runGametestGuest`, together | Two games with a delayed connection between them |

Put your packs next to `test-hero` and add the folder to `packFolders` in `build.gradle` to check them too.

## Using it from Java

Other mods can call `GrabManager.grab`, `release`, `struggle`, `getVictim` and `isGrabbing`, and `GrabMoves.startCharge`,
`releaseCharge`, `attack` and `slam`. All of them run on the server.

## Helping out

Ideas, bug reports and pull requests are welcome on
[GitHub](https://github.com/SimpleStudios-777/palladium-grab/issues). For a bug, add your log and the power file.
