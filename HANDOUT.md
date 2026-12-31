# Distant Birds: project handout

For a fresh Claude Code session in the new mod folder. Follow the `CLAUDE.md` in that folder; this file adds the design, the decisions already made, and what was found in the Distant Horizons (DH) source.

**Your first job is Milestones 1 and 2 only. Then stop so the user can test in game.**

## 1. What we're building

A standalone, client-only Minecraft 1.7.10 Forge mod that makes the sky feel alive. Stand on a mountain, look across DH's terrain, and see birds flapping in the distance and passing between mountains.

The birds are scenery, not entities. They have no server side, packets, save data, collision or AI.

### Decided by the user
- A new standalone mod.
- The "DH boxes" style: blocky birds drawn through DH's own API, not a custom renderer.
- Mockup before code. That is done.

### Proposed, not yet confirmed
- Name `Distant Birds`, mod ID `distantbirds`, package `com.dragonhatch.distantbirds`. Confirm before creating files, because the ID and package are awkward to change later.
- The numbers in section 3. They are the mockup's defaults, and the user hasn't given final values. Make them all configurable.

## 2. References (Main PC paths)

| What | Where |
|---|---|
| Interactive mockup | `C:\Users\drago\Desktop\ClaudeReferences\DistantBirds-Mockups\index.html` |
| DH source | `C:\Users\drago\Desktop\ClaudeReferences\DistantHorizons-main` |
| Angelica source | `C:\Users\drago\Desktop\ClaudeReferences\Angelica-master` |
| Project template | `C:\Users\drago\Desktop\ClaudeReferences\ExampleMod1.7.10-master` |
| Vanilla source | `C:\Users\drago\Desktop\ClaudeReferences\minecraft-src` |

On the laptop, replace `C:\Users\drago` with `C:\Users\User`. The mockup and this handout are uncommitted, so they may not be there.

The mockup is the visual reference. Its script holds the bird shapes and colors (`model(...)`), wing motion (`wingY`), box posing (`boxPose`), and flock motion (`flocks`, `loopAt`). Port the ideas, not the code. Its terrain and fog are stand-ins and prove nothing about in-game rendering.

## 3. Design

### Starting values

| Setting | Default |
|---|---|
| Minimum wingspan on screen | 12 px, measured at 1080p and 70 FOV |
| Largest wingspan | 16 blocks |
| Groups in the sky | 6 |
| Wingbeats per second | 1.5 |
| Wing poses per beat | 6 |
| Headings | 16 (every 22.5 degrees) |
| Nearest bird | just beyond the vanilla render distance |

### Size scaling
A realistic bird is under 2 px wide at 800 blocks, so birds grow with distance:

```
pixelsPerBlock = 771 / distance          (1080p, 70 FOV)
wingspan = clamp(targetPx * distance / 771, realWingspan, maxWingspan)
```

Use the fixed 771 rather than the live FOV, so birds don't change size when the player zooms or sprints. Formation spacing scales with wingspan. Calculate one size per flock.

### Birds

| Bird | Behavior | Real wingspan |
|---|---|---|
| Snow geese (white) | V-formation, low through valleys | 1.7 |
| Geese (brown) | V-formation, high along the skyline | 1.7 |
| Raptors | 1-3 circling a peak, mostly gliding | 2.0 |
| Gulls | Loose looping groups over ocean | 1.4 |
| Starlings | Rare dusk murmuration, about 420 birds in the mockup | 0.4 |

**Color rule:** pale birds against land, dark birds against sky. Brown geese vanished against the hills in the mockup.

### Conditions
Fewer birds in rain, none at night, and the murmuration only around sunset. Overworld-like dimensions only: skip any with a ceiling or no sky light. Birds shouldn't pop in or out in plain view. Use looping routes, or start and end behind terrain or in fog.

## 4. How DH rendering works

Read from the local DH source, which is mod version 3.4.2-dev, API 7.4.0. The published 3.4.1.1-GTNH release reports those same two versions. Nothing here has been run in game.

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
2. **Vanilla terrain draws over this layer.** A bird inside the vanilla render distance disappears wherever loaded terrain is behind it. Keep birds beyond it.
3. **Don't rely on `DhApiLevelLoadEvent` to find the level.** In singleplayer it fires with the server-side wrapper. Safer: in `DhApiBeforeRenderEvent`, read `clientLevelWrapper`, get its register, and set up again when the register changes. Never cancel that event, because that stops DH rendering.
4. **Clear references on level unload.** Drop groups, wrappers and registers on world unload, dimension change and disconnect.
5. **Terrain lookups block.** `DhApi.Delayed.terrainRepo` waits on DH's data loading. Only call it from our own background thread, with a cache from `createSoftCache()`. Handle failed results, since ungenerated areas have no data. Never call it from the render thread.
6. **Box updates can be dropped.** DH clears its "changed" flag after an asynchronous rebuild, so a change made during one can be lost. For flapping, the next pose corrects it. Don't rely on a single update arriving.
7. **New groups appear a few frames late**, because an inactive group doesn't upload its boxes.
8. **Players can turn this off.** DH's `enableGenericRendering` setting disables all custom objects. If birds don't appear, check it first.

### Suggested drawing approach
Start with **one group per bird**. Move the origin every frame, and replace the boxes only when the wing pose, heading or size step changes. DH keeps showing the old boxes until the new ones are ready, so this shouldn't flicker.

Cost to watch: 60 birds at 1.5 beats and 6 poses is about 540 small rebuilds per second. If Spark shows that's too much, try pre-built groups for each pose and switch between them. They need warming up first because of trap 7.

Draw the murmuration as a few larger groups, never one group per starling.

### Close-up birds

Inside the vanilla terrain, birds switch from DH boxes to a smooth textured model (`BirdMesh`).

- `BirdLayer` is a client-only object in the world's weather effects, like lightning, so it draws with the entities. Don't use `RenderWorldLastEvent`: Angelica has already applied the shader pack by then.
- Angelica's own `WorldDrawStage` API would also work, but 2.2.54 and older don't have it.
- The switch happens at the edge of the vanilla chunks. Beyond that, our own model would show through DH mountains.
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

**1. Project skeleton.** Builds, with an optional DH hook that logs when DH is ready.

**2. One test bird. Stop here.** One goose flaps while slowly circling a point beyond the vanilla render distance. Add temporary config values for distance, height and size. The user checks:
- Does it appear, and do DH mountains hide it?
- Does it flap without flickering or vanishing?
- Does DH fog affect it?
- Does it look right with shaders off, and with a shader pack on?
- Does it survive a dimension change, a relog and switching worlds?

If shaders or hiding fail here, rethink the approach before building more.

**3. Flocks.** Snow geese in valleys, geese along the skyline, and circling raptors, with routes from DH terrain read on a background thread. Add size scaling.

**4. Conditions and config.** Time of day, rain, biomes, density, size and a switch per species.

**5. Gulls and the murmuration.** Measure the murmuration with Spark before settling on a bird count.

**Later, if wanted:** seasonal migration tied to the user's Seasonal Changes mod, and nearby birds, which would need our own renderer.

## 7. Working rules

- The user tests in game. **Do not open the dev client.** Building with Gradle is fine.
- Don't commit or push without permission.
- Ask which computer is in use at startup: 1 for Main PC, 2 for Laptop.
- Review code against section 11 of `CLAUDE.md` before calling a milestone done. State what wasn't tested.
