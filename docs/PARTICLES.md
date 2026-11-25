# Particles

ClaudeLib particles: immutable effects, precomputed shapes and tick-based animations (ban, kick,
freeze, ...) with two backends. Obtain the service with `ClaudeLib.api().particles()`.
Java API plus the `[particle]` / `[particle_animation]` actions (see [ACTIONS.md](ACTIONS.md)).

## Backends

| `ParticleBackend` | Thread | How | Needs |
|---|---|---|---|
| `AUTO` (default) | — | `PACKET` when packetevents is installed, else `BUKKIT` | — |
| `BUKKIT` | main | `Player#spawnParticle` per viewer | — |
| `PACKET` | **async** | raw particle packets via packetevents, written without flushing and flushed once per viewer per frame | `packetevents` plugin |

Why `PACKET` is light on the server:
- frame math (shapes, rotations, colours) and packet encoding run **off the main thread**;
- nothing exists on the server: no entities, no world access, no events (`writePacketSilently`);
- each viewer gets one network flush per frame instead of one per particle;
- frames are skipped entirely while nobody is within `viewDistance`; viewer lists are refreshed
  on the main thread every 5 ticks (and when a followed entity changes world);
- a frame is capped at 5000 particles; with `interval(2)` an animation costs half.

`BUKKIT` keeps working everywhere. Asking for `PACKET` without packetevents logs one warning and
falls back to `BUKKIT`; check `particles().isAvailable(ParticleBackend.PACKET)`. Add
`softdepend: [packetevents]` to your `plugin.yml` so packetevents enables first.

## One-shot effects and shapes

<!-- snippet:particle-basic -->
```java
ParticleService particles = ClaudeLib.api().particles();
Location feet = player.getLocation();

// One-shot effects for players within 32 blocks (packets via packetevents when installed).
particles.spawn(ParticleEffect.of(Particle.HEART).count(5).spread(0.4), player.getEyeLocation());
particles.draw(ParticleEffect.dust(Color.AQUA, 1f), Shape.circle(1.5, 40), feet);
particles.draw(ParticleEffect.dust(0xFF55FF, 1.2f), Shape.heart(1.2, 50).face(feet.getYaw(), 0),
        feet.clone().add(0, 2.6, 0), List.of(player));        // only this player sees it
```

`ParticleEffect` is a record: `of(particle)`, `of(particle, data)`, `dust(color|rgb, size)`,
`dustTransition(from, to, size)`, `block(particle, material|blockData)`, `item(stack)`; copies with
`count(n)`, `offset(x, y, z)`, `spread(r)`, `speed(s)`, `directional(dx, dy, dz, speed)` (count 0,
flies in that direction), `data(obj)`, `force(true)` (long distance, 512 blocks). Wrong or missing
data throws `IllegalArgumentException` when the effect is created.

`Shape` is an immutable point list (Y up, angles in degrees), in drawing order:

| Factory | Plane | Notes |
|---|---|---|
| `point()`, `of(x, y, z, ...)`, `of(List<Vector>)`, `empty()` | — | |
| `line(from, to, points)`, `path(corners, pointsPerSegment)` | 3D | from start to end |
| `circle(r, points)`, `arc(r, startDeg, endDeg, points)`, `disc(r, points)` | XZ | `disc` is filled |
| `polygon(sides, r, pointsPerSide)`, `star(spikes, outer, inner, pointsPerEdge)` | XZ | outlines |
| `sphere(r, points)` | 3D | even Fibonacci spread, centred |
| `helix(r, height, turns, points)` | 3D | rises from y=0 |
| `cube(size, pointsPerEdge)` | 3D | wireframe, centred |
| `cross(size, pointsPerArm)`, `heart(size, points)` | XY | face +Z; `face(yaw, pitch)` turns them |
| `lightning(height, segments, jitter, pointsPerSegment, seed)` | 3D | from `(0, height, 0)` down to the origin |

Transforms return new shapes: `translate`, `scale(f)`, `scale(x, y, z)`, `rotateX/Y/Z(deg)`,
`face(yaw, pitch)`, `plus(other)`, `portion(from, to)`. Build shapes **once** (fields, constants)
and transform them per frame; transforms are cheap array copies.

## Animations

<!-- snippet:particle-animation -->
```java
Shape ring = Shape.circle(1, 32);
Shape bolt = Shape.lightning(8, 6, 0.5, 5, 7L);
ParticleEffect cyan = ParticleEffect.dust(Color.fromRGB(0x00E5FF), 1.2f);
ParticleAnimation shock = ParticleAnimation.builder()
        .stage(0, 20, f -> f.draw(cyan, ring.scale(2.5 - 2 * f.progress()).rotateY(f.tick() * 9), 0, 0.1, 0))
        .stage(20, 25, f -> f.draw(ParticleEffect.of(Particle.ELECTRIC_SPARK), bolt, 0, f.progress()))
        .at(25, f -> f.spawn(ParticleEffect.of(Particle.EXPLOSION))
                .sound(Sound.sound(Key.key("entity.lightning_bolt.thunder"), Sound.Source.MASTER, 0.6f, 1.5f)))
        .backend(ParticleBackend.AUTO)                       // PACKET if packetevents is installed
        .build();
particles.register(this, "shock", shock);                    // YAML: "[particle_animation] claudeexample:shock"
ParticleTask task = particles.play(this, shock, ParticleTarget.follow(player));
task.whenDone(t -> player.sendMessage("Shock done, cancelled: " + t.isCancelled()));
```

- A **stage** draws during ticks `[from, to)`: `stage(from, to, r)`, `at(tick, r)` (one tick),
  `frame(r)` (whole animation), `include(otherAnimation, startTick)` (compose presets).
- `duration(ticks)` defaults to the end of the last finite stage; `duration(0)` with only `frame(...)`
  plays until cancelled; `loop(true)` restarts after the duration. `interval(n)` draws every n ticks
  (a stage still fires on its first tick). `viewDistance(blocks)` (default 32), `backend(...)`.
- In a renderer, `ParticleFrame` gives `tick()`, `stageTick()`, `progress()` (0..1 within the stage),
  `totalProgress()`, the origin (`x() y() z() yaw() pitch() world() origin()`), `viewers()`, `random()`,
  and draws **relative to the origin**: `spawn(effect[, dx, dy, dz])`, `draw(effect, shape[, dx, dy, dz])`,
  `draw(effect, shape, from, to)` (part of the shape, e.g. `0, f.progress()` grows it), `sound(sound)`.
- `play(owner, animation, ParticleTarget.at(loc) | ParticleTarget.follow(entity[, dx, dy, dz])[, viewers])`.
  A followed animation stops when the entity is removed, dies or quits. `ParticleTask`: `cancel()`,
  `isRunning()`, `isCancelled()`, `elapsed()`, `backend()`, `whenDone(t -> ...)` (main thread, also on
  cancel, not when your plugin disables).
- Your running and named animations are removed when your plugin disables.

**Threading.** With `PACKET`, renderers run off the main thread. Use only the frame, shapes, effects and
your own immutable data inside them; never read or change the world, entities or inventories there.
`sound(...)` is safe (played on the main thread). Call `ParticleService` methods on the main thread.

## Presets (ban animation)

<!-- snippet:particle-ban -->
```java
target.setWalkSpeed(0f);                                     // keep them in the cage
ClaudeLib.api().particles()
        .play(this, ParticlePresets.ban(), target.getLocation())   // 80 ticks, stays in place
        .whenDone(t -> {                                     // main thread
            target.setWalkSpeed(0.2f);
            if (!t.isCancelled() && target.isOnline()) {
                target.ban(reason, (Date) null, null, true);
            }
        });
```

| Preset | Named key | Length | What |
|---|---|---|---|
| `ParticlePresets.ban()` / `ban(color)` | `claudelib:ban` | 80 ticks | dark spirals close in under a spinning red X, lightning strikes, shockwave, iron cage drops |
| `kick()` | `claudelib:kick` | 30 ticks | knockback puff, expanding orange rings, angry clouds |
| `freeze()` | `claudelib:freeze` | 50 ticks | icy spiral, ice cube forms and shatters |
| `celebrate()` | `claudelib:celebrate` | 40 ticks | rainbow double helix, fireworks, totem sparkles |
| `teleport()` | `claudelib:teleport` | 30 ticks | purple rings swirl inwards, burst of light |
| `aura(color)` | `claudelib:aura` (aqua) | loops | rotating ring at the feet and two orbiting sparks |

Customise a preset with `toBuilder()`: `ParticlePresets.ban().toBuilder().viewDistance(64).backend(ParticleBackend.BUKKIT).build()`.

From YAML menus or `ActionScript`s:
```yaml
click_commands:
  - "[particle_animation] claudelib:celebrate -follow"
  - "[particle] totem_of_undying -c:30 -s:0.5 -speed:0.3"
```

`/claudelib dump-registry` lists named animations (`particle_animations`) and backend availability
(`particle_backends`).
