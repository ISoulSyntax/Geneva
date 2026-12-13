# CBC The Geneva Convention (`cbc_gc`)

Chemical warfare and industrial chemistry for Minecraft **1.21.1 / NeoForge**.
A port of the original **CBC: Chemical Warfare** mod.

Real substances with real behaviour: boiling point drives how far and how thick the vapour
is, density drives the dose range, and the chemistry defines the crafting chains. Acids,
gases, explosives and chemical warfare agents flow as fluids, evaporate, poison on contact
and on inhalation, burn and detonate.

## Original mod

| | |
|---|---|
| **Mod** | [CBC: Chemical Warfare](https://www.curseforge.com/minecraft/mc-mods/cbc-chemical-warfare) |
| **Author** | **Ruby** — [CurseForge](https://www.curseforge.com/members/itsruby05/projects) · [Modrinth](https://modrinth.com/user/Ruby) · [Discord](https://discord.com/users/451712241222549515) |
| **Original version** | 0.50 (Forge, Minecraft 1.20.1) |
| **License** | Academic Free License v3.0 |

This project is a NeoForge 1.21.1 port of that mod. All credit for the original design,
concept and content goes to Ruby.

## Port

| | |
|---|---|
| **Author** | **White_250** · [Discord](https://discord.com/users/536197108089487382) |

## Requirements

| | |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1+ |
| Java | 21 |
| **Create** | 6.0+ — required |
| Create: Big Cannons | optional — gas mask, fluid shells |
| Scorched Guns | optional — bullet-triggered detonations |
| Create: Diesel Generators | optional — fermentation recipes |
| JEI | optional — recipe category for `cbc_gc:aluminum_mixing` |
| Curios | optional — gas mask in the `head` slot, S.E.V.A. air tank in the `back` slot |

## Building

```bash
./gradlew build
```

The output jar is written to `build/libs/`.

## Getting started in survival

- Right-click a stripped log or stripped wood with one aluminium ingot.
  This uses Create's item application, just like brass casing. The resulting
  aluminium casing has hardness 3 and blast resistance 12.
- Make the filter basin with mechanical crafters. Connect rotation at the rear.
  Right-click with an empty hand to take output, or sneak-right-click to remove
  the current cartridge and then spare inputs. Goggles show why a batch stopped.
- Craft a laboratory journal from a book, paper and linen fabric. Pick up a
  printed sheet and left-click a page. Right-click a sheet for its menu.
  A medical card (paper, red dye and an ink sac) shows the current user's data.

### First aid

Use Create mechanical crafters to build the autoclave, pharmaceutical reactor,
tablet press and packer. All take rotation from the rear. Take a loose tablet
or pack eight identical tablets with a blister blank. The foil shows how many
remain. JEI lists the different production routes and in-game indications.
Favipiravir and lamivudine target different viral groups. All tablets can be
taken regardless of diagnosis. Penicillin V has no effect until bacteria are
implemented. For immediate relief, use a sterile ampoule filled by a Create
spout. Right-click in air with an ampoule and an empty syringe in opposite
hands. Shift-right-click to inject yourself, or right-click another player.
The dressing kit stops bleeding.
Respiratory and cardiac crises each require their own support kit. Check the
medical card for medication timers.

Dextromethorphan and tranexamic acid also come in capsules. Supply granules
and a shell to the packer. All forms of a drug share a residual load; repeated
doses can impair the liver and kidneys. Right-click a medical couch with
an empty hand to lie down without sleeping. Shift to get up. Mount the
side-rail IV drip on the pillow end and right-click it with a
saline bag for two minutes of assisted recovery. At full liver or kidney damage,
rest on the couch for three minutes to stabilize, or one minute with IV care.
See [PHARMACY.md](PHARMACY.md).

## Bio workbench laboratory

**Current development status (2026-12-13):** see `CURRENT_STATUS.md` for the
latest implemented features, manual acceptance boundaries and documentation map.
Release automation (2026-12-06): see [`PUBLISHING.md`](PUBLISHING.md) for
tag/manual dry runs, platform IDs/secrets and first-release approval.
Real publishing is disabled by default; no initial release has been published.
Latest owner revision: sprint 10/6/2 s, standing recovery 6/10/14 s (walking ×2),
0.5 s recovery delay, jump costs and exhaustion slowdown; full-injury critical
states and separate support kits. Ordinary native GUI cursor
inertia is limited to the active Minecraft window. See the top of
`ORGAN_SYSTEMS.md`; **246 JUnit and 438/438 GameTest passed**.
Client acceptance of this revision is pending.
Older test counts elsewhere in this README describe historical runs.
Organ consequences are now connected: conditional respiratory stamina,
world/GUI pointer inertia, proportional maximum-health/natural-regeneration
reduction and fractional food assimilation. The inspector includes authoritative
per-organ test buttons; these deliberately modify the selected host's real injury.
Latest feature run and final UI hit-box cleanup rerun:
**244 JUnit and 433/433 GameTest passed**. Client visual acceptance is still pending.
The next-stage reversible organ foundation is now connected: six persistent
host systems, separate disruption/injury, online recovery and an inspector tab.
It does not add direct organ damage-over-time; see `ORGAN_SYSTEMS.md`.
Latest full offline run with this foundation: **234 JUnit and 425/425 GameTest passed**.
Earlier counts below are retained as stage history.

**Live infection:** server-persisted NBT v6 disease records use accumulated
online time, incubation/latency, individual symptom delays and gradual growth.
There is no automatic four-hour/168-hour expiry or offline catch-up.
Symptom checks use **3 active online minutes (3600 ticks at 20 TPS)**.
Initial dormancy and equal activity/rest cycles are connected; symptom clocks
pause in rest, immune work/pair learning run at half rate, contagion and assays remain active.
Operators can use `/cbc_gc bio`
to assign an assembled sample, inspect, clear or simulate elapsed age.
Infection survives death without age rollback. Weighted acquired immune pairs,
gradual clearance, memory decay and a 15-online-minute nonlethal symptom grace
period after respawn are implemented; innate pairs remain unchanged.
`cbc_gc:progression_debug` opens a live inspector with cards, meters,
symptoms, immune memory and full debug identifiers (creative/operator only).
Viewing is read-only; explicit organ test buttons now change real organ state.
Latest full run: **221 JUnit and 416/416 GameTest**. Following the client-only
background rendering fix, **222 JUnit passed**; GameTest were not rerun for that fix.
The owner's screenshots confirm readable inspector cards; this is not full gameplay acceptance.
**All 23 symptom effects work at I–V**, including breathing, the existing organ-failure symptom,
neurological attacks, vomiting, convulsions and unconsciousness. The three new
animations are sent to nearby observers too; see `ANIMATED_SYMPTOMS.md`.
Photophobia and thin skin are event-driven. See `SYMPTOMS_STATUS.md`.
See `BIO_INFECTION.md` for commands and `BIO_STATUS.md` for all remaining modules.
Latest fluid/bio/physics regression: **278/278 GameTest, 45/45 JUnit** with Sable2.0.6 /
Aeronautics1.3.2, and257/257 without them. See `SABLE_BIO_COMPATIBILITY.md` for
tested coordinate, contamination, assembly and persistence behavior and limitations.
Ship-fluid contact, swimming travel, chemical vapor and peroxide detonation fixes
and regression coverage: `SABLE_CHEMISTRY_COMPATIBILITY.md`.
Blood analysis now consumes a tube specimen, not a syringe. Right-click with a
syringe and tube in opposite hands to transfer blood/pathogen both ways. Used tubes
retain blood-route contamination until equipment antiseptic cleaning; see `BLOOD_TUBES.md`.
General airborne levels I–V: 15/25/35/45/55% per roll, 15-second cooldown,
4/4/4/5/6-block radius for carriers and bioaerosol clouds. Other routes are unchanged.
The held transmission debugger shows timers, dose, protection/blocking reasons
and real check notifications; right-click a carrier to finish incubation (operator/creative).
General air/contact/object/water/blood routes, persistent contamination, direct
95% injections, dirty needles, biofilters and medical masks are implemented.
See `BIO_TRANSMISSION.md` for exact rules, provisional recipes and remaining limits.
The new industrial UV lamp starts off; one Create electron tube powers it for
30 real minutes, with a goggles countdown. Direct UV treats depot items in30-second
cycles and halves airborne dose within6 blocks without stacking. UV resistance
gives5–25% survival per completed cycle. See `UV_LAMP.md` for limits and tests.

The catalogue now contains **48 modules**, including a physical livestock route
obtainable from chicken, sheep and cow blood. **Live livestock transmission works**:
3-block aerosol and collision contact, 5–25% chance, 30/15-second route/strain
cooldowns. General air/contact routes are separate and now implemented.
See `LIVESTOCK_TRANSMISSION.md`. Light-symptom suppression is implemented.

The physical catalogue includes **48 modules**, with 13 adaptation,
stealth and lifecycle modules obtainable from blood analysis, without crafting.
All have matching pixel icons and I–V descriptions. Approved biome and disease
course calculations are available; online course timing, dormancy/cycles and
diagnostic items/assays are connected. Some biome/diagnostic-interference mechanics
and disinfection machines remain unfinished. See `PROGRESSION_MODULES.md`,
`DIAGNOSTICS.md` and `BIO_INFECTION.md` for the exact boundary.
Chemical resistance has been merged into antiseptic resistance, covering chemical
disinfectants including antiseptics. Legacy data migrate without adding two bonuses;
Equipment treatment now rolls 2/4/6/8/10% survival per resistant strain without
revealing contamination or outcome. All syringes/tubes are single items; old stacks
split without item loss. See `ANTISEPTIC_RESISTANCE.md` and `EQUIPMENT_DISINFECTION.md`.

All **23 rewritten symptom modules** have physical items, matching pixel icons
and level descriptions. **Module crafting was removed:** blood analysis with
tier-I/II/III nucleotides unlocks light / light+medium / all symptom groups.
Initial group weights are 70/25/5; physical module level is rolled separately.
The module list scrolls and persisted losses use a 64-bit mask.
**All 23 live symptoms are implemented.** See `SYMPTOM_MODULES.md`.

The complete physical chassis catalogue now has **6 genomes, 6 capsids,
4 envelopes and 4 surface structures**, each with its own texture and recipe.
**ssRNA-RT has an absolute maximum of 3 modules, including a required blood-route
module; no other transmission route is permitted.** See `FULL_CHASSIS.md` for
all statistics, IDs, compatibility rules and remaining infection-effect work.

The Bio Workbench (`cbc_gc:bio_workbench`) has a 1×1 footprint and is 2.3
blocks high. Leave three blocks of vertical clearance and connect a Create
shaft to the **rear of the base**. The drive uses 12 SU per RPM. At 20 TPS
an operation takes 10 seconds at 256 RPM, or 20 seconds at 128 RPM. Stopping
or overstressing the shaft pauses the arms and preserves partial work.
Old 3×3 workbenches use the same controller and inventory; unused side
cells are released when the corresponding chunks load.

The workbench installs **physical module items**, one per module ID. Its
three inputs show loaded/required amounts: one empty tube, four amino acid
kits per assembly and one nucleotide kit per installed module by default.
Kits are spent from the bench at start. Successful assembly consumes the chassis and modules. Failure
checks each item separately: amino kit quality protects all four chassis parts
(including the genome), nucleotide quality protects modules. Basic/purified/
precision loss chances are 100/50/20%, conditional on failure. Quality adds no
assembly success bonus. Failed assembly keeps the empty receiving tube.

Insert a physical module instead of a blood tube in the biomolecular extractor
to upgrade it. Levels I–IV cost 1/2/3/4 nucleotide kits by default; V is the cap.
Upgrades succeed with 90/70/50/30% probability; a failed upgrade may destroy its
module according to nucleotide quality, otherwise the old level is retained.
Operations save their fixed outcome and lock inputs while running. Initial costs
are configurable in the world's `serverconfig/cbc_gc-bio-server.toml`.
See `BIO_PROGRESSION.md` for IDs and limits.

Kit production now uses the existing aluminum basin/mixer: crops or organic
scraps make `cbc_gc:organic_concentrate`; this feeds amino kits, while nucleotide
kits use a separate existing-resource recipe. Both kit types can be upgraded to
purified and precision quality. All 20 chassis parts and the Bio Workbench
have crafting recipes. These are provisional abstract game recipes, not real
laboratory procedures. Exact IDs, inputs and timing parameters: `BIO_RECIPES.md`.

Syringe handling skill now grows only from successful mob samples (not players
or self-sampling), at thresholds 0/20/40/80/160/320. Damage chance decreases from
100% to 10%; intermediate defaults 82/64/46/28 are provisional and configurable
under `syringe_skill` in `cbc_gc-bio-server.toml`. A painless roll still gives a
sample. The skill survives respawn and is shown in the syringe tooltip; it never
changes module drops, blood donation limits or assembly statistics.

`cbc_gc:blood_analyzer` now processes one supported mob blood syringe plus
nucleotide kits into **one random module and the returned empty syringe**.
Connect Create rotation at the back, free both output slots and press Analyze.
The selected module and progress survive saving/reloading. Player blood and
unsupported sources are rejected without spending anything. Starting pools for
18 mobs, level weights (50/28/14/6/2), cost (one kit), and time (200 ticks at 256 RPM)
are provisional server-configurable values, not finalized progression balance.
The analyzer and its nucleotide consumables now both have survival recipes.

Modules have original hexagonal pictograms. Kits use triangular flasks marked
I/II/III: blue nucleotides, dark-green amino acids. Regenerate their 32px pixel
textures with `python tools/generate_bio_icons.py` (no external dependencies).

## Flamethrower

`cbc_gc:flamethrower` is a standalone 3D napalm weapon with an integrated
**4000 mB** tank. Keep the offhand empty and hold right click: a short ignition
delay is followed by a pressure ramp and a widening stream (up to 16 blocks).
Sneak-right-click a fluid tank to refill, or sneak-right-click with a napalm
bucket in the inventory. Create's normal item-fluid capability also works.
The crafting recipe produces an empty weapon; creative mode can fire without fuel.

Discharge consumes 8 mB/tick. Continuous fire overheats the weapon after roughly
8 seconds, followed by a short lockout; releasing the trigger cools it. Fuel and
heat appear on the weapon's tilted instrument panel, with moving analog needles
and live numeric readings; there is no weapon HUD overlay. Hits are server-authoritative and stop at walls; burning
napalm uses the mod's existing effects. World ignition respects `doFireTick` and
placement cancellation. Flammable surfaces ignite on the first working contact
tick. There are no free source-fluid blocks produced by firing.

The first visual version has custom animated cores/flame tongues, embers, soot,
emissive particles, idle sway and firing vibration, plus 8 original synthesized
sound events (14 clips). Density and camera shake are adjustable in
`cbc_gc-flamethrower-client.toml`. Moving block lighting, a heat-refraction shader
and sustained-contact timber charring are implemented (details and limits below).
The stream uses a low combustion roar rather than a high hiss. Sparse smoke is
emitted only near the far end of the flame, above a brighter yellow-orange core.
Particle size is halved and particle count doubled at each quality setting. A
narrow pressure jet opens into a ragged terminal flame. The long metal body,
single lower bottle, perforated muzzle and hose loop follow the supplied visual
reference; the main shell uses Create's industrial iron texture.
Turning the weapon uses a client-side history of the stream rather than spawning
a complete straight beam per network packet. Small, interpolated portions bend
with the muzzle; near flames fade before distant flames. The per-second particle
budget remains bounded independently of FPS, with bounded catch-up after lag.
Basic mode retains the earlier server packet rate.
With `extendedPackets=true`, client aim samples are now sent to the server (up
to 40/s by default). The server validates the active weapon and rate limits,
builds a collision-checked curved stream, and sends that authoritative path back
to nearby clients. Hits and displayed stream use the same server path. Disable
this option to return to the previous client-visual/straight-server-trace scheme.

Direct jet contact also damages health and armor: defaults are **3 health points
every 2 ticks**, plus **40 durability per equipped armor piece** on a successful
direct hit. The jet has its own damage type so vanilla invulnerability frames
do not silently discard the configured rapid hits. Armor still reduces health
damage; napalm burning remains a separate existing effect. Multiple segments or
aim packets do not multiply damage to one target in an interval.

Server config: `config/cbc_gc-flamethrower-common.toml`. OP level 2 commands save
and apply immediately, synchronizing the network mode to connected clients:

```text
/cbc_gc flamethrower status
/cbc_gc flamethrower config extendedPackets true
/cbc_gc flamethrower config extendedPackets false
/cbc_gc flamethrower config aimPacketsPerSecond 40
/cbc_gc flamethrower config flowSegments 8
/cbc_gc flamethrower config directDamage 3
/cbc_gc flamethrower config damageIntervalTicks 2
/cbc_gc flamethrower config armorDamage 40
```

Limits: aim rate 20–80/s, path segments 2–16, damage 0–100 health points,
damage interval 1–20 ticks, extra armor wear 0–1000. Zero damage disables direct
jet damage (not napalm burning); zero armor wear disables only the bonus wear.
Higher aim rate/segment counts increase network/server work; disabling extended
packets does not disable the separate configurable contact damage.

Flamethrower effects:
- `dynamicLight=true` in the client config propagates real moving block light
  along the stream using the vanilla light engine (up to 32 sources, updated
  once per tick, occluded by walls). No invisible world blocks are placed.
  This uses Minecraft's normal block-light colour, not coloured RGB lighting.
- `heatDistortion=true` enables a separate depth-masked refraction post shader
  around the jet (at most eight projected samples), including with Iris packs.
  World depth/projections are captured after particles; refraction runs on the
  resolved main image after pack composition, before HUD/screens. Framebuffers
  and viewport are restored after depth capture. Shader compilation failure
  disables only refraction, not firing; resource reload, pack changes or a new
  manual test retry compilation. It does not replace the pack's active post chain.
- Sustained direct contact chars vanilla flammable logs and planks after
  `charContactTicks=20` contact ticks. Heat expires after 40 ticks without contact;
  multiple packets/players cannot multiply progress in one tick. Charred wood
  persists and drops itself; log axes are preserved. Machines, inventories,
  stone, modded blocks and nether wood are not converted. `doFireTick`, player
  permissions, break and place protection events are respected.

```text
/cbc_gc flamethrower config charBlocks false
/cbc_gc flamethrower config charContactTicks 20
```

Dynamic lighting currently follows the jet, not detached burning puddles.
Our original fire sprites remain the default, including with an active Iris pack.
`shaderVanillaParticles=false` is the default in the client config. Set it to true
only to manually opt into vanilla flame/smoke on our curved stream for a broken
pack. Iris presence alone is not a render failure. This fallback is not an
automatic visibility test and does not change hits, fuel or particle budgets.
Flame emission raises only block light, not
the sky-light channel. Stream simulation/aim sending runs once per frame,
independently of Iris world/shadow render stages.

### First-equip effect check

The first time the local player selects the flamethrower in the **main hand**,
a transparent, non-pausing confirmation screen previews a harmless eight-block
stream in the actual world/shader pipeline. It does not open for inventory
presence alone, nor at the title screen. Drag the open scene with LMB to look
towards an unobstructed area. There is no fuel use, damage, ignition or C2S aim
traffic from the preview (the surrounding multiplayer world is not paused).

Compare **Our effects**, **No heat haze** (our particles) and **Vanilla fallback**.
After watching for two seconds, confirm “Looks correct — save”. Choices are
stored locally per pack name (and separately for no pack) in
`config/cbc_gc-flamethrower-profiles.json`. Confirmed packs do not prompt again,
including after rejoining; a new pack is unconfirmed. Saved choices override the
manual vanilla-particle fallback switch; `heatDistortion` remains a gameplay
master switch. The test itself previews the selected mode, including haze.

“Later”/Escape does not save a decision and does not immediately reopen the UI;
re-equip to try again. `/cbc_gc_flame_test` repeats the check manually and can
change an existing choice. Closing/death/logout clears the preview. This is
**human confirmation**, not automatic proof of visible particles or correct
lighting. Scene depth and shader-specific lighting still require visual review.

Gas colours are baked into 22 sprites with neutral white vertex colours and
ordinary ambient lighting, rather than tinted vertices that some packs mistake
for emissive redstone/ender particles. Existing agent colours/opacity are
preserved. See `tools/generate_vapor_palette.py` when adding agent colours.

Some path-traced/voxel-lighting packs ignore vanilla block light for surface
illumination. The moving-light engine cannot force those packs to accept a
temporary non-block emitter; no invisible luminous blocks are placed as a
workaround. Such packs still require pack-specific lighting support/settings.
Visual appearance and shader-pack compatibility still need in-game evaluation.
See `COMPATIBILITY.md` for the Sodium/Iris/Flywheel check, upstream JAR warnings
and the remaining visual test checklist. Rendering mods belong on the client,
not the dedicated server; the GameTest preparation task filters these JARs out.
Assets/audio: `tools/generate_flamethrower_assets.py`; audio generation needs
numpy + soundfile only, not Minecraft runtime dependencies.

### Redstone flamethrower stand

`cbc_gc:flame_stand` is a craftable industrial mount. Place it looking in the
desired firing direction (horizontal), then use a flamethrower on it to transfer
that exact weapon and its fuel/heat to the mount. Sneak + empty-hand use retrieves
it; ordinary empty-hand use shows fuel/heat. Use a napalm bucket to refill a full
1000 mB when there is room. Installation transfers one weapon even in creative.

A redstone signal starts the six-tick warmup and fires straight forwards.
Removing the signal, retrieving/breaking the mount, an empty tank or a blocked/
submerged muzzle stops it. It consumes eight mB per working tick even with a
creative owner. Heat rises normally, and overheating locks it out for 60 ticks;
with a continuous signal it resumes after cooling and warming up again.

Mounted and handheld weapons share server damage, armor wear, napalm, charring,
wall checks, `doFireTick` and protection events. The installer is stored as the
permission/damage owner using a per-mount unspawned FakePlayer, never a globally
shared ticking fake entity. No C2S aim is used by mounts. Their S2C effects share
our particles, shader profiles, heat haze, moving light and positional roar.
The mount's actor explicitly follows vanilla PvP/team rules instead of
NeoForge FakePlayer's unconditional `canHarmPlayer=false`. Other players remain
protected by disabled PvP/friendly fire. The installer's own jet is a self-hazard,
including with PvP disabled; direct self-hits use an environmental damage source
so ServerPlayer's second player-source gate cannot silently cancel them. This
does not bypass creative, spectator, spawn protection or ordinary invulnerability.
Mounted items retain their components across saves and drop exactly once when
the mount is broken. Dismantling is also how to change its firing direction.

The increased default direct damage is 3 instead of 2 health points (+50%);
burning and the 40-point armor wear are unchanged. Existing servers with a custom
saved `directDamage` keep their setting; set it to 3 with the command above.

## Syringes and blood samples

`cbc_gc:syringe` collects a blood sample with **use/right-click on a living mob
or player**, including hostile mobs. **Sneak + use** without an entity target
collects your own blood. Sampling is server-authoritative, has normal entity
interaction reach, and deals up to **3 health points (1.5 hearts)** without
knockback. It leaves at least one health point (half a heart); donors already
at that minimum cannot be sampled. Needle damage bypasses armor/shields without
wearing them out, while ordinary damage immunity/protection remains effective. A rejected
damage attempt produces no sample, consumes no syringe and does not use up the
donor's donation. Nonlethal damage is clamped again after damage modifiers.
Sampling other players respects PvP/team protection; self-sampling does not
require PvP. Existing cancelled entity-interaction protection is respected.

Empty and filled syringes are individual items. The collector has a
one-second anti-spam cooldown. Each mob
can be sampled **once per individual lifetime**, even after healing or saving/
reloading; previous-version samples count too. Players can donate once every
**five minutes (6000 server ticks)**, shared across collectors and including
self-sampling. The deadline persists across logout/reload and player respawn.

Each sample preserves the donor's entity-type ID, individual UUID/name, colour
and collection game-time in a persistent/network-synchronized `blood_sample`
component. The blood mask inside the original syringe texture uses that colour:
creeper bright green, enderman dark purple with near-black shading, player red.
Every vanilla mob type has an explicit fictional game colour (including golems,
undead and bosses); modded species get a stable namespace-aware fallback.
Sheep wool, dyed shulkers and tropical-fish base colours also affect the sample;
later dye/appearance changes do not alter already collected blood.
`tools/generate_syringe_assets.py` regenerates the original art/models/recipe.

Craft one syringe diagonally from an iron nugget (top-right), glass pane (centre)
and iron ingot (bottom-left), or find it in our creative tab. The pharmacy
autoclave only processes dressing blanks and ceramic vessels.

## Test tubes

The Bio Workbench has one empty tube receiver. Successful synthesis transfers the
receiver to the output as a non-stackable pathogen tube carrying its strain and
genome data. Old reagent slots are reserved for save compatibility. On opening
an idle workbench, their contents are returned to the player.
The rear kinetic input has a recessed socket with a rotating shaft face.
Both side panels have a yellow biohazard triangle.
During synthesis the three arm dispensers visibly fill the central tube.
Later portions mix by volume using pigment-style colour blending (yellow + blue
becomes green); level and colour freeze when the shaft stops. This is a visual
preview only, not a new chemical fluid or a change to recipe consumption.
The workbench loops the user-supplied `ABSTRACT SOUNDSCAPE Sci-Fi Machinery 02`
recording during powered synthesis (full6.648s, mono44.1kHz Vorbis). Its loudness
is matched to Create's cogs, with playback gain now30% above the earlier isolated-cog calibration
and normal16-block attenuation. The separate completion bell is unchanged.
Convert again with `python tools/generate_bio_workbench_audio.py <source.mp3>`
(ffmpeg or imageio-ffmpeg); the old synthesized mechanism is no longer generated.

`cbc_gc:test_tube` holds **250 mB** of any NeoForge fluid. Empty and filled tubes
do not stack. Craft **two** from five glass blocks (`G G / G G /  G `).
Right-click a tank to fill
or empty it; Create Spouts and Item Drains also work. Right-click a world fluid
source with an empty tube to sample it. **World sampling consumes the whole source
block**; tanks transfer the exact amount without this loss.

The diagonal 2D sprite shows the contained fluid's colour, with clearer glass
and enhanced colour contrast. Filled tubes shatter
on landing after Q, player inventory drops, or breaking a container. The spill
is a **low flowing fluid, never a newly placed source**, and dissipates naturally
without a source feeding it. Empty tubes remain normal dropped items. Fluids
without a placeable flowing world block can be stored, but are lost on shattering.
Existing potions and bottle recipes are unchanged.

**Explosive contents:** nitroglycerin and acetone peroxide tubes detonate on
landing instead of leaving liquid. Explosion radius uses the configured puddle
power × cube root of the fraction of a bucket (250 mB = 0.25).
Our volatile substances also release an immediate dense gas burst above the
impact point (full tube: radius 2 blocks, peak concentration 0.65), in addition
to the flowing puddle's normal evaporation. Smaller fills emit less gas;
nonvolatile substances do not gain a gas cloud. Gas uses our gas field and its
existing protection/configuration rules, not CBC clouds.

## Running tests

```bash
# pure Java unit tests (reaction table, filter lifetime, gas math, S.E.V.A. air rates)
./gradlew test

# in-game GameTests (filter, hazmat, S.E.V.A., chlorine quenching, acid damage, reactions, gas field)
./gradlew runGameTestServer
```

GameTests need the local mod jars in `run/client/mods/`; the Gradle task copies them into
`run/gameTestServer/mods/` and creates `eula.txt` automatically. Unit tests do not need
any external mod.

## Gas field configuration

Vapour is simulated as a sparse 3D concentration field, not as a per-player block scan.
The config file is `config/cbc_gc-common.toml`, section `[gas_field]`.

| Key | Default | What it does |
|---|---:|---|
| `enabled` | `true` | `false` returns to the legacy model: a one-block vapour layer above each source, sampled by a line-of-sight ray. |
| `updateIntervalTicks` | `5` | **Main performance knob.** Ticks between diffusion/decay updates: `5` = 4 Hz, `10` = 2 Hz (about half the CPU), `20` = 1 Hz, `1` = every tick. |
| `cellSize` | `1` | Side of one gas cell in blocks. `1` = exact block boundaries; gas cannot cross a stone wall. `2`/`4` are cheaper but a wall inside a cell may leak because the whole cell is one volume. Changing it clears all gas once. |
| `diffusion` | `0.35` | Fraction of a cell's gas that spreads to its six neighbours per update. `0.0` disables spreading. |
| `spreadMultiplier` | `1.0` | Global scale for the per-substance spread distance. `1.0` = tuned defaults (+2..4 blocks); `0.7` = shorter, `1.5` = longer. |
| `decayMultiplier` | `1.0` | Scales every gas half-life. `2.0` = stays twice as long, `0.5` = dissipates twice as fast. |
| `buoyancy` | `0.25` | How strongly light gases rise and heavy gases sink. `0.0` = symmetric diffusion. |
| `emissionPerSourcePerSecond` | `0.4` | Concentration added per second by one fluid source block; a 10-block puddle adds 10× this. |
| `emissionPerMachinePerSecond` | `0.5` | Concentration added per second by one running aluminium mixer. |
| `activeRadiusChunks` | `4` | Only chunks within this many chunks of a player are simulated (4 = 64 blocks). |
| `maxActiveCellsPerLevel` | `8192` | Hard budget of non-empty cells per update per dimension. Nearby chunks are processed first. |
| `exposureIntervalTicks` | `10` | How often entities are checked for exposure (independent of diffusion). |
| `particleIntervalTicks` | `10` | How often visible smoke is emitted (purely visual). |
| `particleReachBlocks` | `20` | No particles are emitted for cells farther than this from a player. |
| `particleDensity` | `1.0` | Multiplier for smoke particle count; `0` disables particles. |
| `exposureThreshold` | `0.03` | Minimum concentration before an entity is affected. |
| `particleThreshold` | `0.02` | Minimum concentration before a cell emits visible smoke. |
| `debugThreshold` | `0.05` | Minimum concentration at which gas cells are drawn as translucent boxes. Raise for only dense gas, lower for faint tails. |
| `maxAgentsPerCell` | `3` | Maximum distinct substances tracked in one cell. |

> **Upgrading an existing config:** `cellSize` is kept from the file. Set it to `1` to get
> exact block walls. Changing `cellSize` clears the current gas field once.

### Example presets

| Situation | `updateIntervalTicks` | `cellSize` | `activeRadiusChunks` | `maxActiveCellsPerLevel` | `particleDensity` |
|---|---:|---:|---:|---:|---:|
| Singleplayer / small private server | `5` | `1` | `4` | `8192` | `1.0` |
| 10–30 players, modest CPU | `10` | `1` | `3` | `4096` | `0.7` |
| Large public server, gas is secondary | `20` | `2` | `2` | `2048` | `0.25` |
| Debugging / screenshots only | `2` | `1` | `6` | `16384` | `2.0` |

### Gas rendering

F10 toggles the translucent cell overlay and saves `legacyBlocksVisible` locally.
Only subscribed clients receive overlay updates (192 blocks, up to 4096 cells,
nearest first, every 10 ticks). Switching worlds discards the previous view.
The overlay is independent of particles and server simulation:

- box bounds = exact cell bounds used by diffusion and exposure;
- only cells with concentration above `debugThreshold` are drawn (default `0.05`; lower
  it to inspect weaker wisps, raise it to see only dense gas);
- colour = the substance's effect colour;
- opacity and brightness grow with concentration;
- one box per substance if a cell contains several gases.

The small vapour particles are separate: they come from the normal particle system and
`particleReachBlocks` / `particleDensity`, so the cloud still looks like smoke up close.

### Wind

Wind moves gas downwind; it does not push players or entities. **Below Y = 62 wind is
ignored**: underground gas is moved only by diffusion and buoyancy, so tunnels and closed
rooms do not leak gas downwind. It is set per dimension by command (permission level 2) and
is not persisted across server restarts:

```mcfunction
# direction is one of the eight compass points; strength is 0..10
/cbc_gc wind set east 0.5        # gentle wind to the east
/cbc_gc wind set north 2.0       # strong wind to the north
/cbc_gc wind set southeast 1.0   # diagonal wind

/cbc_gc wind get                 # print current wind
/cbc_gc wind clear               # calm (turns random wind off)

/cbc_gc wind random on           # enable random wind
/cbc_gc wind random off          # disable random wind
/cbc_gc wind random status       # is it enabled?
```

Valid directions: `south`, `southeast`, `east`, `northeast`, `north`, `northwest`,
`west`, `southwest`. Strength `0` also clears the wind. Wind is applied only when the gas
field is enabled and only inside the active area around players.

**Random wind** changes every 2, 5, 10 or 30 minutes (the interval is re-rolled each time).
Direction is one of the eight compass points; strength is random with a bias:

- ~18% calm;
- ~37% weak (0.5–2);
- ~30% medium (2–5);
- ~15% strong (5–10).

Manual `wind set` or `wind clear` turns random wind off. Random state is not persisted
across server restarts.

### Gas analyzer

The **Gas Analyzer** works passively: keep it anywhere in your inventory and it scans the
gas field, showing a small semi-transparent black panel in the top left corner.

- The panel lists **presence only**, e.g. `Detected: chlorine` — no counts.
- A short ping plays when a new substance appears.
- If no gas is around, the panel says `Clear`.
- There is no right-click action while it lies in the inventory; the item is passive.
- Gas below `particleThreshold` (default `0.02`) is ignored.

**Radius:** take the analyzer in your hand and right-click to cycle **4 → 8 → 16 → 32**
blocks. The current radius is stored on the item, shown in the tooltip and in the panel
header.

Craft (shaped):

```
B G B
B M B
B T B
```

- `B` = `create:brass_sheet`
- `G` = `minecraft:glass_pane`
- `M` = `create:precision_mechanism`
- `T` = `create:electron_tube`

### S.E.V.A. suit

**S.E.V.A.** — *Special Environmental Ventilation Armor* (RU: «Система Единого
Воздушного Аккумулирования»), a sealed-circuit suit for work inside gas clouds and
acid pools.

- **Full set** — helmet, chestplate, leggings and boots. A single piece does nothing.
- **Air tank** goes into the Curios `back` slot and only works with the S.E.V.A.
  chestplate.
- **Sealed circuit** — a full set plus a charged tank stops every vapour and every gas,
  allows breathing under water and protects the skin from acids **at any depth**
  (unlike the hazmat suit, which only protects while the liquid stays below the first
  leg block). Sulfuric acid does not corrode the suit.
- **Air is the limit** — protection ends when the tank is empty. A full tank gives
  **10 minutes** in a gas cloud or under water (1.5 air per second; one Create air
  unit is one second of breathing). The HUD and the tooltip show the suit time
  (`10:00` for a full tank), not Create's raw 900 units.
- **Helmet analyzer** — the helmet has a built-in gas analyzer. **Shift+right-click**
  the helmet in hand to cycle the scan radius 4 -> 8 -> 16 -> 32 blocks (default 32).
- **HUD** — the remaining air is shown next to the hotbar; below one minute it blinks.
- **Tank block** — the tank is also a block: two elongated netherite-style cylinders
  with a connector in the middle, where the shaft enters. It is charged by rotation
  like a Create backtank (a gear on top) and right-clicked with an empty hand to put
  it into the Curios `back` slot. Breaking the block empties the tank; an anvil name
  is kept.

Crafting: **S.E.V.A. alloy** = 1 `create:sturdy_sheet` + 1 `cbc_gc:aluminum_ingot` +
1 `cbc_gc:silicon_crystal` (shapeless). The armour pieces are shaped from the alloy; the
tank is `S S / C / S S` with `S` = `create:sturdy_sheet` and `C` =
`create:copper_backtank`.

### Composite armor plate

The S.E.V.A. composite armor plate is made in four stages:

1. **Superheated mixing** — 2 `aluminum_dust` + 1 `quicklime_dust` + 1 `sulfur_dust` +
   **coal** (not charcoal) + 500 mB `sulfuric_acid` -> a purified aluminosilicate
   intermediate + 250 mB carbon monoxide. Drain the gas from the basin yourself.
2. **Framework and preform** — the intermediate + 2 `aluminum_ingot` + 1
   `silicon_crystal` in a heated basin -> framework. Then a **sequenced assembly**:
   two deployers with `aluminum_hose` and a spout with 500 mB **glycerol** -> preform.
3. **Quenching** — an encased fan blowing through a **chlorine block** turns the
   preform into the quenched base (`cbc_gc:chlorine_quenching`). The chlorine is not
   consumed.
4. **Pressing and passivation** — a sequenced assembly of press + deployer (bolt),
   repeated 4 times -> composite plate. Then a separate spout with 50 mB
   `peracetic_acid` -> the passivated S.E.V.A. composite plate. Bolt: an iron sheet
   above an iron nugget. The chlorine quench has its own JEI category.

### Measured load

The GameTest probe (`gasFieldPerformanceProbe`) logs diffusion/decay cost on the dev
machine. It is not a universal benchmark, but it shows the order of magnitude:

| Cloud size | Median per update | Max per update |
|---|---:|---:|
| 675 cells (typical cloud) | ~2–6 ms | ~8 ms |
| 9,081 cells (hits the 8192 budget) | ~7.3 ms | ~10.4 ms |

The probe warms up the JIT before measuring; the first cold pass can take 12–20 ms.
Updates happen every `updateIntervalTicks` (5 ticks = 4 Hz by default). For comparison, a
server tick is 50 ms. If a large cloud causes spikes, lower `maxActiveCellsPerLevel` to
`4096` or set `updateIntervalTicks = 10`; both roughly halve the cost. Particle emission is
separately capped at 512 cells per pass.

### Tuning for performance

- Start with `updateIntervalTicks`. Doubling it roughly halves the diffusion cost.
- If a server has many players spread over a large area, lower `activeRadiusChunks` and/or
  `maxActiveCellsPerLevel`.
- `cellSize = 4` reduces the number of cells by ~64× compared with `1`, at the cost of
  coarse walls: a wall inside a 4-block cell can leak. Use `1` unless the server cannot
  afford it.
- `particleDensity = 0` keeps the gameplay gas but removes all smoke particles.
- `enabled = false` is the emergency fallback to the legacy system.
- The field is not saved to the world: gas disappears when a chunk unloads or the server
  stops. This is intentional and keeps saves small.

Developer notes, architecture, design decisions and the full requirements list live in
[`PROJECT_CONTEXT.md`](PROJECT_CONTEXT.md). The latest project audit is in
[`AUDIT.md`](AUDIT.md).

## License

Licensed under the **Academic Free License v3.0** (AFL 3.0).
The full license text is in [`LICENSE`](LICENSE).

The Gradle/MDK scaffolding in this repository is derived from the
[NeoForged MDK](https://github.com/NeoForged/MDK) and remains under its MIT license,
see [`TEMPLATE_LICENSE.txt`](TEMPLATE_LICENSE.txt).
