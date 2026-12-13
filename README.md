# Animation in Action - Fabric 1.21.1

Port of the Forge 1.8.9 (Fakepixel Skyblock) mod to **Minecraft 1.21.1 / Fabric**. Needs Fabric Loader 0.15.11+, Fabric API and Java 21.

Every rare drop in chat gets its own reveal animation: pop-in, spinning item (custom head or extruded 3D item), rarity-coloured rays and sparkles, name + rarity text, flash, sound. 204 drops, each with its own on/off switch and rarity override.

* `/aia` or **Right Shift** - config GUI
* `/aia test <id> [rarity]` - preview any drop (Tab completes ids/rarities)
* `/aia sound` - test the sound, `/aia debug` - log chat lines to `config/animationinaction/chatlog.txt`
* Config: `config/animationinaction/animationinaction.cfg` (same layout as the 1.8.9 file)

## Building
Push this folder to GitHub: the **Build mod** workflow runs, then download the artifact `AnimationInAction-Fabric-1.21.1` (the jar is inside).
Locally: `./gradlew build` (JDK 21+) -> `build/libs/AnimationInAction-Fabric-1.21.1-1.0.0.jar`.

## Notes
* Items flagged `pickup` in `drops.tsv` (Summoning Eye, Emperor's Skull, Dark Candy) get their animation when they land in your inventory - their chat line (if the server sends one) is ignored, so each drop animates exactly once. Item moves inside menus, closing a menu, throwing an item and picking it back up, joining a world and `/pickupstash` are ignored. Toggle: "Detect drops without chat message" in the config GUI (turn it off and these items use their chat line again).
* Player-head drops download their skin from textures.minecraft.net once and cache it in `config/animationinaction/skins/`. Until a skin is loaded a grey cube is shown.
* The two Fakepixel-only items (Shard of Pure Wisdom, Piece of Skyblock Code) use your real inventory copy if you have it, otherwise the bundled head.
