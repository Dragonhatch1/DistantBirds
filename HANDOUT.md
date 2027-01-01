# Distant Birds: project handout

For a fresh Claude Code session in the new mod folder. Follow the `CLAUDE.md` in that folder; this file adds the design, the decisions already made, and what was found in the Distant Horizons (DH) source.

## Where we left off (2027-01-01)

**Done, and confirmed in game by the user:** Milestones 1 and 2, the close-up textured goose, life-sized birds, the V formation, terrain routes, new flocks turning up as you travel, and distant birds staying visible in front of DH terrain with shaders on (trap 9, `ShaderDepth`), and no more pixelated edges on birds (`VanillaFade`).

**Built, but not yet tested in game.** Start here:
1. *Birds vanishing near the edge of the render distance.* The swap between the two versions moved from inside the edge to 24-32 blocks past it, with both versions drawn near the edge.
2. *Birds vanishing when the player flies up, and coming back on the way down.* The shader pack and DH fade everything vanilla by full 3D distance, so the fade is a sphere around the player. The swap ignored height. It now counts it.

3. *Distant birds too bright with shaders on.* They are now darkened to fit the pack (trap 10). Compare a flock with the terrain at noon, dusk and night, and in rain. `/distantbirds` rereads the brightness from the config file.
4. *Slow terrain searches.* **Recheck on the Main PC:** on the laptop they were still slow (2026-12-31), but it is a slower computer. They took 5-25 s before, and 59 s at worst, because `TerrainScanner` asked DH for 441 sections one at a time. It now asks for 4 at once, and checks unfinished sections less often (after 30 s, then 60 s, then every 120 s). Compare the log lines "Found ... routes", which give the reading and planning times separately, after joining and while flying fast. The laptop log shows why it was slow: reads mostly wait in line behind DH's own work. While DH was busy, 2-5 sections took 5-8 s, and 84 took 250 s. When it was calm, 53 took 1.3 s. If the Main PC is slow too, raise `READERS`: each round of reads waits in line once, so more at once means fewer rounds.
5. *Raptors:* golden eagle, bald eagle and red-tailed hawk. `/distantbirds 60 golden_eagle` (or `bald_eagle`, `red_tailed_hawk`) shows three up close, and `/distantbirds swap golden_eagle` tests the change between versions. Plain `/distantbirds` should list "Raptors over a summit" near hills. Check the lean, the gliding, and the look with shaders on and off.
6. *Night and rain.* `/time set 12000`, wait for sunset, and look away now and then: birds should leave without vanishing in plain view. `/time set 23000`: they should return soon after sunrise. `/toggledownfall`: fewer brown geese, and no snow geese or raptors, and the rest return afterwards.
7. *Biomes.* `/distantbirds biome` in a few biomes, then see whether the flocks that appear fit. Deserts should have raptors but no geese, and snow geese should stay out of snow. Best tested with BoP and RWG2 installed.
8. *Config.* In `config/distantbirds.cfg`, change `density`, `size` and the `species` switches, then run `/distantbirds`. Everything should apply without a restart.
9. *Gulls.* `/distantbirds 60 gull` shows nine up close, and `/distantbirds swap gull` tests the change between versions. Then run `/distantbirds` by a coast: groups of 5-9 should loop over the water.
10. *Murmuration.* `/distantbirds 60 starling` shows it in the sky. For a real one, set `murmurationChance=1` in the config, stand in plains in clear weather, use `/time set 11700` and then `/distantbirds`: the birds should stream up out of the ground, and back down about a minute and a half later. Check the frame rate, and that birds more than 48 blocks away look like small crosses with wings instead of plain bricks.
11. *Crows, ravens and herons.* `/distantbirds 60 crow` (or `raven`, `heron`) shows eight, two or one up close, and `/distantbirds swap crow` tests the change between versions. Then run `/distantbirds` in clear weather and again after `/toggledownfall`: there should be up to two groups of crows in clear weather and one in rain, and one of ravens in both, where the biomes suit them. Check that herons roughly follow rivers and swamps.
12. *Freed buffers and errors.* Removed birds now free their graphics buffers, and an error removes all birds until the next world or `/distantbirds`. Run `/distantbirds` many times and change dimension a few times: birds should come back each time, with no errors in the log.

To test the first two: run `/distantbirds swap`, watch the flock from the ground, then fly 200 blocks or more above it and come back down. Try it with shaders on and off. Birds should never blink out. Close to the edge a bird may look blocky for a moment, because both versions are drawn while one fades into the other.

**Next, in this order:**
1. Take a Spark profile (the user put this off on 2026-12-31). Performance hasn't been measured.
2. Whatever the user finds while testing. All planned milestones are built.

**Known problems**
- With the shader pack already on, joining a world can crash inside NVIDIA's driver (`nvoglv64.dll`). The cause is unknown. Workaround: join with shaders off, then turn them on.
- A bird just past the edge can briefly show through a DH hill in front of it.
- Leaving a world during a search can log a harmless DH error, "getTerrainDataColumnArray operation canceled", up to 4 times.

**Never tested:** multiplayer, a dedicated server, and DH versions other than 3.4.1.1.

**On another computer:** the DH dev jar isn't in git. Put it in `libs/` before building (section 5).

## 1. What we're building

A standalone, client-only Minecraft 1.7.10 Forge mod that makes the sky feel alive. Stand on a mountain, look across DH's terrain, and see birds flapping in the distance and passing between mountains.

The birds are scenery, not entities. They have no server side, packets, save data, collision or AI.

### Decided by the user
- A new standalone mod.
- The "DH boxes" style: blocky birds drawn through DH's own API, not a custom renderer.
- Mockup before code. That is done.

### Settled since
- Name `Distant Birds`, mod ID `distantbirds`, package `com.xyrth.distantbirds`, author Xyrth.
- The numbers in section 3 started as the mockup's defaults. Flock density, bird size and species are in the config.

## 2. References (Main PC paths)

| What | Where |
|---|---|
| Interactive mockup | `C:\Users\drago\Desktop\ClaudeReferences\DistantBirds-Mockups\index.html` |
| DH source | `C:\Users\drago\Desktop\ClaudeReferences\DistantHorizons-main` |
| Angelica source | `C:\Users\drago\Desktop\ClaudeReferences\Angelica-master` |
| Project template | `C:\Users\drago\Desktop\ClaudeReferences\ExampleMod1.7.10-master` |
| Vanilla source | `C:\Users\drago\Desktop\ClaudeReferences\minecraft-src` |

On the laptop, replace `C:\Users\drago` with `C:\Users\User`. The mockup is outside this repository, so it may not be there.

The mockup is the visual reference. Its script holds the bird shapes and colors (`model(...)`), wing motion (`wingY`), box posing (`boxPose`), and flock motion (`flocks`, `loopAt`). Port the ideas, not the code. Its terrain and fog are stand-ins and prove nothing about in-game rendering.

## 3. Design

### Starting values

| Setting | Default |
|---|---|
| Bird size | Real wingspan at every distance, times `size` from the config |
| Groups in the sky | Up to 10: 3 of each goose, 2 of raptors and 2 of gulls, times `density` from the config |
| Wingbeats per second | 1.5 |
| Wing poses per beat | 6 |
| Headings | 16 (every 22.5 degrees) |

### Size
Birds keep one fixed size at every distance, so they shrink and grow naturally as the player moves. An earlier version enlarged distant birds to stay 12 px wide. The user dropped it because a bird that stays the same size as you approach ruins the sense of distance.

Life-sized birds are therefore small far away: a goose is about 7 px wide at 176 blocks, 3 px at 400 and under 2 px at 800 (1080p, 70 FOV). Place birds near enough to be seen.

### Birds

| Bird | Behavior | Real wingspan |
|---|---|---|
| Snow geese (white) | V-formation, low through valleys | 1.7 |
| Geese (brown) | V-formation, high along the skyline | 1.7 |
| Golden and bald eagles | 1-3 circling a peak, mostly gliding | 2.0 |
| Red-tailed hawks | The same | 1.3 |
| Gulls | Loose looping groups over ocean | 1.4 |
| Starlings | Rare dusk murmuration, about 420 birds in the mockup | 0.4 |
| Crows | 4-8 in a loose group, low over the countryside, fewer in rain | 0.95 |
| Ravens | 1-2 along ridges, flapping and gliding in turn, also in rain | 1.3 |
| Grey heron | Alone, low along rivers and over swamps | 1.85 |

**Color rule:** pale birds against land, dark birds against sky. Brown geese vanished against the hills in the mockup.

### Conditions
Fewer birds in rain, none at night, and the murmuration only around sunset. Overworld-like dimensions only: skip any with a ceiling or no sky light. Birds shouldn't pop in or out in plain view. Use looping routes, or start and end behind terrain or in fog.

## 4. How DH rendering works

Read from the local DH source, which is mod version 3.4.2-dev, API 7.4.0. The published 3.4.1.1-GTNH release reports those same two versions.

### Why we use DH's API
- Vanilla's far plane is twice the render distance, so normally drawn birds get clipped.
- DH draws terrain with its own depth buffer and copies only color to the screen. Birds drawn in `RenderWorldLastEvent` would show through DH mountains.
- DH's custom objects are drawn after its opaque terrain and before its fog, so they should get mountain hiding and haze. Angelica also hooks this pass for shader packs.

### Main API pieces
Package root: `com.seibel.distanthorizons.api`

- `DhApi.events.bind(EventClass.class, handler)` is available immediately.
- Everything in `DhApi.Delayed` is **null** until `DhApiAfterDhInitEvent` fires.
- `DhApi.Delayed.customRenderObjectFactory.createRelativePositionedGroup("DistantBirds:Goose", origin, boxes)` makes a group. The name must contain exactly one colon.
- `levelWrapper.getRenderRegister()` gives the per-level register, with `add(group)` and `remove(id)`. It can return null.
- `group.setOriginBlockPos(...)` moves a group cheaply, with no rebuild.
- `group.triggerBoxChange()` is required after changing boxes.
- `group.setPreRenderFunc(...)` runs every frame, even while the group is inactive.

Good examples to copy from:
- DH: `CloudRenderHandler`, and `addGenericDebugObjects()` in `GenericRenderHandler`
- Angelica: `LodRendererEvents.setupEventHandlers()`, for binding DH events on 1.7.10

### Traps
1. **Boxes can't rotate.** Each heading and wing pose needs its own set of axis-aligned boxes. `boxPose` in the mockup does this without leaving holes in the flat shape.
2. **Vanilla terrain draws over this layer.** A bird inside the vanilla render distance disappears wherever loaded terrain is behind it. That is why close birds are drawn by us (see "Close-up birds").
3. **Don't rely on `DhApiLevelLoadEvent` to find the level.** In singleplayer it fires with the server-side wrapper. Safer: in `DhApiBeforeRenderEvent`, read `clientLevelWrapper`, get its register, and set up again when the register changes. Never cancel that event, because that stops DH rendering.
4. **Clear references on level unload.** Drop groups, wrappers and registers on world unload, dimension change and disconnect.
5. **Terrain lookups block.** `DhApi.Delayed.terrainRepo` waits on DH's data loading. Only call it from our own background thread, with a cache from `createSoftCache()`. Handle failed results, since ungenerated areas have no data. Never call it from the render thread.
6. **Box updates can be dropped.** DH clears its "changed" flag after an asynchronous rebuild, so a change made during one can be lost. For flapping, the next pose corrects it. Don't rely on a single update arriving.
   **Removed groups keep their buffers.** `register.remove(id)` doesn't free them, so `Bird.detach` also closes the group. `close()` isn't in the API (DH's own class is `Closeable`), and fails on a group that was never drawn.
7. **New groups appear a few frames late**, because an inactive group doesn't upload its boxes.
8. **Players can turn this off.** DH's `enableGenericRendering` setting disables all custom objects. If birds don't appear, check it first.
9. **With shaders on, custom objects get the wrong depth.** DH limits the near clip plane to 7.5 blocks in `dhProjectionMatrix`, which custom objects use. Angelica draws the terrain with `nearClipPlane`, which has no limit. Terrain up to several times farther away than a bird then hides it. `ShaderDepth` corrects the projection from `setPreRenderFunc`, which gets DH's real parameters (events only get a copy). DH never calls the function from `setPostRenderFunc`, so don't rely on it.

10. **With shaders on, custom objects may get no light.** Angelica passes on their sky light but not their shading, and a pack may ignore both. Eclipse draws them as glowing (`DH_generic.fsh`): color x `Emissive_Brightness`, day and night, where sunlit terrain gets about 1.3-2 and shaded terrain 0.2-0.4. `ShaderLight` darkens the box colors instead, by time of day, rain, and whether the bird is seen from above or below. The config value `distantBirdBrightness` (default 0.6) was calculated for Eclipse with `Emissive_Brightness=4`. Other packs may need another value, or 0 to turn this off. Terrain shadows don't fall on distant birds.

### Suggested drawing approach
Start with **one group per bird**. Move the origin every frame, and replace the boxes only when the wing pose or heading changes. DH keeps showing the old boxes until the new ones are ready, so this shouldn't flicker.

Cost to watch: 60 birds at 1.5 beats and 6 poses is about 540 small rebuilds per second. If Spark shows that's too much, try pre-built groups for each pose and switch between them. They need warming up first because of trap 7.

Draw the murmuration as a few larger groups, never one group per starling.

### Close-up birds

Inside the vanilla terrain, birds switch from DH boxes to a smooth textured model (`BirdMesh`).

- `BirdLayer` is a client-only object in the world's weather effects, like lightning, so it draws with the entities. Don't use `RenderWorldLastEvent`: Angelica has already applied the shader pack by then.
- Angelica's own `WorldDrawStage` API would also work, but 2.2.54 and older don't have it.
- The switch happens 24-32 blocks *past* the render distance (`Bird.chooseVersions`). Vanilla terrain covers a DH bird even when the terrain is behind it, and reaches up to 23 blocks past the render distance. Much farther out, our own model would show through DH mountains.
- From where vanilla starts to fade (`VanillaFade`), both versions are on, because our model fades out along with everything vanilla. Without shaders DH does that, starting nearer when the player moves fast. With shaders the pack may do it near the render distance (Eclipse does, in `all_solid.fsh`, from 0.98 to 1.03 of `far`, which newer Angelica versions report as one chunk less than the render distance).
- Don't turn the boxes on any nearer than that. They stick out around the smooth model as grey and black squares, which looks like pixelated edges. Both used to be on from half the render distance.
- Those fades use full 3D distance, so they form a **sphere**, while chunks are loaded by horizontal distance. So `close` is decided by horizontal distance, and `distant` by 3D distance.
- Eclipse also hides DH objects nearer than 128 blocks, or wherever vanilla terrain was drawn (`DH_generic.fsh`).
- `BirdMesh` and `BirdModel` share their proportions and wingbeat. Textures come from `make_textures.py` in the mockups folder.

## 5. Project setup

- Copy the GTNH ExampleMod and rename it. Don't change its Minecraft, Forge, Gradle or Java versions.
- No mixins should be needed. Leave `usesMixins = false`.
- DH is optional: use `after:distanthorizons` in `@Mod`, check `Loader.isModLoaded("distanthorizons")`, and keep all DH code in separate classes that load only when DH is present. Without DH, the mod loads and does nothing.
- Client-only: set `acceptableRemoteVersions = "*"`, and make sure a dedicated server can load it without touching client classes.

Dependencies (latest versions when checked on 2026-12-31):

```groovy
devOnlyNonPublishable("com.github.GTNewHorizons:Angelica:2.2.62:dev")
devOnlyNonPublishable("com.github.GTNewHorizons:spark:1.0.7:dev")
```

**DH isn't on the GTNH Maven** under the names tried. Its GitHub release has a dev jar: `DistantHorizons-3.4.1.1-GTNH-dev.jar`, from https://github.com/GTNewHorizons/DistantHorizons/releases/tag/3.4.1.1-GTNH. Ask the user to put it in `libs/`, then add:

```groovy
devOnlyNonPublishable(rfg.deobf(project.files("libs/DistantHorizons-3.4.1.1-GTNH-dev.jar")))
```

Check these before relying on them:
- That the project compiles against that jar with the template's Java settings.
- What it needs at runtime. DH's readme lists lwjgl3ify 3.0.15 or higher, GTNHLib and UniMixins, so the plain Java 8 dev client probably won't run it.

Add the DH jar to `.gitignore`. It's about 48 MB and isn't ours to redistribute.

## 6. Milestones

**1. Project skeleton. Done.** Builds, with an optional DH hook that logs when DH is ready.

**2. One test bird. Done.** One goose flaps while slowly circling a point beyond the vanilla render distance. Add temporary config values for distance, height and size. The user checks:
- Does it appear, and do DH mountains hide it?
- Does it flap without flickering or vanishing?
- Does DH fog affect it?
- Does it look right with shaders off, and with a shader pack on?
- Does it survive a dimension change, a relog and switching worlds?

If shaders or hiding fail here, rethink the approach before building more.

**3. Flocks. Built, raptors not yet tested in game.** Snow geese in valleys, geese along the skyline, and circling raptors, with routes from DH terrain read on a background thread.

Up to two snow goose and two brown goose flocks of 7-13 birds fly around the player, and up to two groups of 1-3 raptors.
- `flight` package, no Minecraft or DH: `RoutePlanner` walks along valleys or ridges in a `HeightMap` and builds a closed `Route` with safe heights.
- `TerrainScanner` reads DH's saved heights every 8 blocks into chunk-sized cells, for `RouteFinder`'s thread, using 4 reader threads. It remembers them, and never triggers generation.
- `FlockManager` starts and retires flocks out of sight (`Sightline`: hidden by terrain, behind the camera, or over 400 blocks away). It plans around the point the player is heading for, because around the player themselves new flocks almost only started behind them. Only the first flocks in a world may start in view.
- `Raptors` is a `Flock` that circles a summit from `RoutePlanner.planCircle`: the highest point within 64 blocks, at least 12 blocks above the land around it, and 90-300 blocks away. Flat land has none, so summits are only looked for every 30 s. Raptors use one fixed gliding pose besides the 6 of the wingbeat, and always circle the same way, so the lean is part of the model. The approved mockup is `raptors.html`, and `RaptorTextures.java` beside it paints the textures (both in `ClaudeReferences\DistantBirds-Mockups`, made on the laptop).
- `/distantbirds` finds new routes and lists them in chat. `/distantbirds <blocks> [bird]` and `/distantbirds swap [bird]` fly one test loop.

**4. Conditions and config.** Time of day, rain, biomes, density, size and a switch per species.

Done, not yet tested in game: night and rain (`Conditions`). No birds from sunset (tick 12786) to sunrise (23215). In rain, one flock of brown geese, and no snow geese or raptors. Birds still leave and return out of sight, but once it's dark they may also vanish from 100 blocks away. Test loops ignore these rules.

Done, not yet tested in game: biomes (`BirdBiomes`). It goes by Forge's `BiomeDictionary` tags, so Biomes O' Plenty (BoP), RWG2 and other mods work without a list, with a few exceptions by name. `TerrainScanner` keeps the birds of each cell, also far outside the loaded chunks, and `RoutePlanner` uses them. Geese need about 70% of the path they first plan to be where they live (the smoothed loop can have less, 55% at worst in tests). Raptors live at their summit. `/distantbirds biome` tells which birds live where the player stands. An unknown biome allows every bird.

| Bird | Where (tags) | Not in |
|---|---|---|
| Snow geese | `PLAINS`, `SWAMP`, `RIVER`, or `COLD` with `WASTELAND` | `SNOWY` (white on white), `HOT`, `DRY` with `SANDY`, `DENSE` |
| Brown geese | `PLAINS`, `SWAMP`, `RIVER`, `FOREST`, `HILLS`, `COLD` | `HOT`, `JUNGLE`, `SANDY` |
| Golden eagles | Summits in `MOUNTAIN`, `HILLS`, `COLD`, `DRY` | `JUNGLE`, `SWAMP` |
| Bald eagles | Summits in `CONIFEROUS`, `RIVER`, `WATER`, or `FOREST` with `COLD` or `WET` | `HOT`, `DRY` |
| Red-tailed hawks | Summits in `PLAINS`, `SAVANNA`, `SANDY`, `FOREST` | `SNOWY`, `JUNGLE` |
| Gulls | `OCEAN`, `BEACH` | `SNOWY` (white on white) |
| Starlings | `PLAINS`, `SWAMP`, `RIVER` | `HOT`, `SNOWY`, `SANDY`, `DENSE`, `MOUNTAIN` |
| Crows | `FOREST`, `PLAINS`, `SWAMP`, `RIVER`, `HILLS` | `HOT`, `SANDY`, `JUNGLE` |
| Ravens | `COLD`, `MOUNTAIN`, `HILLS`, `CONIFEROUS` | `HOT`, `SANDY`, `SWAMP`, `JUNGLE` |
| Herons | `SWAMP`, `RIVER` | `HOT`, `SNOWY`, `SANDY`, `MOUNTAIN` |

- No birds: `NETHER`, `END`, `MUSHROOM`, or `SPOOKY` with `DEAD` or `MAGICAL`. `OCEAN` and `JUNGLE` have no birds but gulls, and gulls need `OCEAN` or `BEACH`. So inland jungle and frozen ocean stay empty.
- Trap: Forge stores the `WATER` tag as `OCEAN` and `RIVER`. BoP's marshes and lakes have it, so `OCEAN` only counts without `RIVER`.
- RWG2 (2.0.6) has only 30 biomes of its own, such as `Cold Plains` and `Hot Desert`, and adds BoP's. Its mountains are terrain shapes, not biomes, so summits must keep coming from the height map.
- Exceptions by name: BoP's `Land of Lakes` has no tags, its `Coral Reef` and `Kelp Forest` look like lakes, and its `Crag` is `SPOOKY` but has golden eagles.

Done, not yet tested in game: config (`Config`). `density` (0-2) multiplies the flock limits in `Conditions`, but leaves at least one flock of each kind that would be flying. `size` (0.5-3) multiplies the real wingspans, and flocks then also start and end that much farther away. `species` has a switch for each `BirdModel`, so a new bird gets one by itself. `/distantbirds` reads the file again. `size` replaced the temporary test wingspan. In tests on hilly terrain, density 2 found room for 104 of 160 routes, and geese stayed 4.7 blocks above the ground at size 3 (13.8 at size 1). There is no in-game settings screen.

**5. Gulls and the murmuration.** Measure the murmuration with Spark before settling on a bird count.

Done, not yet tested in game: gulls (`Gulls`, `GullMesh`, `Habitat.SEA`). Groups of 5-9 circle over the sea or a beach, preferably within 80 blocks of land. Each gull flies its own loops around a slowly drifting center, in its own height layer. They share the raptors' circle size and texture layout. In rain there is one group instead of two. `BirdModel.Kind` replaced the `raptor` flag. The texture comes from `GullTextures.java`, and `gulls-preview.png` shows the result, both in `ClaudeReferences\DistantBirds-Mockups`.

Done, not yet tested in game: the murmuration (`Murmuration`, `StarlingBoxes`, `StarlingMesh`, `Habitat.FIELD`). 420 starlings over open country, on a third of clear evenings (`murmurationChance`), from tick 11675 to 13210. `Conditions` decides it from the day number, so it stays the same after joining again. `density` changes the number of birds, not the number of murmurations.

- Moving a DH box group is free, but each group is a draw call and each change to its boxes an upload. So the birds are 60 rigid clusters of 7, which overlap and slide through each other. Each cluster makes its boxes again every 4 seconds, only to follow the light.
- It streams up out of the ground and back down (`leave`, `hasLeft`), so it may start and end in view.
- At normal render distances most of it counts as close. Full models took about 3.5 ms a frame there, so birds more than 48 blocks away are plain boxes, which took 0.2 ms when each bird was one box. Both were measured outside the game, without OpenGL. Each bird is now two boxes (`StarlingBoxes.shape`): a body crossed by a wing bar, as "Bold wings" in `murmuration.html` in the mockups folder. That isn't measured yet. **Measure it with Spark before raising `CLUSTERS`.**
- The texture comes from `StarlingTextures.java`, and `starlings-preview.png` shows it from 180 blocks away, both in `ClaudeReferences\DistantBirds-Mockups`.

**6. Rain birds.** Done, not yet tested in game: crows, ravens and grey herons (`LooseFlock`, `CrowMesh`, `RavenMesh`, `HeronMesh`, `Habitat.WOODS`, `RIDGE` and `WETLAND`).

- In clear weather there are two groups of crows, one of ravens and one heron. In rain there is one of each.
- They fly the same kind of terrain loops as geese, and are planned before them, because the many geese would take the room. Only 40% of a heron's path has to be over wetland, because rivers are narrow.
- The approved mockup is `rainbirds.html` in `ClaudeReferences\DistantBirds-Mockups`. It also paints the textures: they are its "Close-up texture" canvases, saved as they are. They share the raptors' layout, and the heron's legs use a corner that those leave empty. The user doesn't want mallards.
- In tests outside the game, on 40 generated landscapes, every flock found a route in rain, geese and raptors found as many as before within one route, and planning took about a third longer (54 to 73 ms).

**Later, if wanted:** seasonal migration tied to the user's Seasonal Changes mod, and nearby birds, which would need our own renderer.

## 7. Working rules

- The user tests in game. **Do not open the dev client.** Building with Gradle is fine.
- Don't commit or push without permission.
- Ask which computer is in use at startup: 1 for Main PC, 2 for Laptop.
- Review code against section 11 of `CLAUDE.md` before calling a milestone done. State what wasn't tested.
