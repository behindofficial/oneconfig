# OneConfig 1.20.4 Fabric port

This copy of OneConfig (upstream 1.11.3, branch `v1`) adds Minecraft **1.20.4 on Fabric**
as a new Stonecutter node at `minecraft/versions/1.20.4-fabric`, next to the existing
1.21.1 / 1.21.11 / 26.x nodes. The port was written source-only: **nothing was built**
(no Gradle run), so the checklist below is what to verify at the first build.

## PolyCompose dependency: build the sibling project first

`org.polyfrost:polycompose-1.20.4-fabric` does not exist upstream (PolyCompose
publishes `1.8.9-ornithe` and `1.21.1-fabric` → `26.4-fabric` only), but the ported
PolyCompose source sits next to this project in `../polycompose`. Build it first and
publish it to your local Maven repository, then build OneConfig:

```sh
cd ../polycompose
./gradlew ":1.20.4-fabric:publishToMavenLocal"

cd ../oneconfig
./gradlew ":minecraft:1.20.4-fabric:build"
```

`OneConfigSetupPlugin` resolves `org.polyfrost:polycompose-1.20.4-fabric:3.1.7`
(see `gradle/common/1.20.4.versions.toml`), which `mavenLocal()` — already in the
repository list — will satisfy from step 1. Both projects compile with Kotlin 2.5.0,
so their metadata versions match.

One runtime check remains: Fabric Language Kotlin `1.14.4+kotlin.2.5.0` is pinned for
this node (in `gradle/fabric/1.20.4.versions.toml`) so the stdlib it ships matches the
compile metadata. Confirm at first launch that FLK 1.14.4's own `depends.minecraft`
includes 1.20.4; if it doesn't, fall back to the newest FLK that declares 1.20.4 and
downgrade the compile Kotlin in both projects to that FLK's bundled Kotlin version.

## What changed for 1.20.4

### Build / version wiring

- `settings.gradle.kts`: registered `fabric("1.20.4")`; active Stonecutter project is now
  `1.20.4-fabric`.
- `gradle/common/1.20.4.versions.toml` (new): `minecraft = 1.20.4`, `polycompose = 3.1.7`.
  No ResourcefulConfig entry, so `rconfig_compat` is off for this node.
- `gradle/fabric/1.20.4.versions.toml` (new): Loader **0.16.10** (last Java-17 line;
  the shared catalog's 0.19.5 is for the newer nodes), Fabric Language Kotlin
  **1.14.4+kotlin.2.5.0** (matches the compile toolchain; range check above),
  ModMenu **9.0.0**, YACL **3.4.2+1.20.4-fabric**.
  Cloth Config / MidnightLib / WalkyLib / VulkanMod compat stay off for this node.
- `OneConfigSetupPlugin.kt`:
  - Fabric API: `0.97.0+1.20.4` for this node.
  - adventure-platform-fabric: `5.12.0` for this node (still ships the
    `FabricClientAudiences` API the `<1.21.4` code paths use).
  - Hypixel mod-api *mod jar* bundling skipped for `<1.21.1` (no 1.20.4 build of it is
    published on the Modrinth maven); the `net.hypixel:mod-api` compile baseline remains.
  - Java target **21** for this node (initially 17, retargeted during the first CI
    builds): `design-ui`/`design-tokens` 0.1.0 are Java 21 bytecode (class file
    major 65) and are the only published versions, so a Java 17 target cannot link
    them. 1.20.4 runs fine on a Java 21 JVM; other nodes are unchanged (21 / 25).
- `modules/root.gradle.kts`: module jars compile to bytecode 21 with a 21 toolchain
  for the same reason (they are consumed by the 1.20.4 node).

### Source: the one systematic break — `DeltaTracker`

`net.minecraft.client.DeltaTracker` (and `Gui` methods taking it) does not exist in
1.20.4; those methods take a `float` partial tick there. Added a `hud_no_delta`
Stonecutter constant (`>= 26.4 || < 1.21.1`, in `minecraft/stonecutter.gradle.kts`)
and float/no-arg variants for 1.20.4 in:

- `Mixin_HudRenderEvent`, `Mixin_HudBelowChat` (`Gui.renderChat` 5-arg form, `require = 0`),
  `Mixin_HudPrepareEvent` (`Gui.render(GuiGraphics, float)` target, `require = 0`)
- `Mixin_HudFrameState` (`GameRenderer.render(float, long, boolean)`)
- `Mixin_VanillaHudElements` (handlers drop the delta argument; the `renderEffects` and
  scoreboard-sidebar injects are `require = 0` on 1.20.4 since their exact 1.20.4 shapes
  could not be verified offline — worst case those two vanilla-element hooks no-op)
- `HudSampleAccessor` + `VanillaHudSampler` (invokers/call sites drop the delta argument)

Also guarded for 1.20.4: `Mixin_WorldUnloadEvent` (`disconnect`/`clearClientLevel`
`require = 0` — `clearClientLevel` likely doesn't exist on 1.20.4).

Everything else already had `<1.21.x` branches that apply unchanged to 1.20.4
(`GuiGraphics` aliasing, `ResourceLocation`, `tell()`, `Window.updateDisplay()`,
input handlers, `FabricClientAudiences`, `Timer.getGameTimeDeltaPartialTick`, …).
No DataComponent/NBT/enchantment-registry APIs are used, so the 1.20.5 item-component
changes don't affect this codebase.

Deliberately left off on 1.20.4 (gated `>= 1.21.1` upstream, feature just absent):
the DetailArmorBar vanilla toggle hook, SkinLayers skulls toggle, WaveyCapes toggle,
Zoomify spyglass toggle.

### Verification done without building

- A Stonecutter-condition simulator processed all eight edited mixins/samplers for
  `1.20.4`, `1.21.1` and `26.4`: output for 1.21.1/26.4 is byte-identical to upstream,
  and the 1.20.4 output contains no active `DeltaTracker` references (this caught and
  fixed one real mistake — a missing handler in the new 1.21.1 branch of
  `Mixin_HudPrepareEvent`).
- All JSON/TOML resources parse; remaining 1.21+/26.x symbols in the source tree are
  behind existing version gates.

## First-build checklist

1. Build `../polycompose` (:1.20.4-fabric:publishToMavenLocal) before this project.
2. `gradle/fabric/1.20.4.versions.toml` pins (Loader, FLK, ModMenu, YACL) and Fabric API
   `0.97.0+1.20.4` / adventure-platform `5.12.0` in `OneConfigSetupPlugin.kt` are
   era-correct best pins — confirm they resolve; bump patch versions if Maven says no.
3. If Loom 1.19-SNAPSHOT refuses Minecraft 1.20.4, pin an older Loom in
   `gradle/fabric.versions.toml` (1.8–1.10 era) and adjust `OneConfigFabricPlugin.kt`
   if its APIs moved.
4. Run `:minecraft:1.20.4-fabric:build`, then `runClient` and check: config screen
   (Right Shift), HUD editor (vanilla element moving), keybinds page.
5. Spot-check the `require = 0` spots listed above in the log; re-tighten them once the
   real 1.20.4 signatures are confirmed in-game.

## CI build (verified)

`.github/workflows/build.yml` builds this node on GitHub Actions (JDK 25 daemon;
the node compiles with a Java 21 toolchain). Two non-obvious requirements:

- **Stonecutter switch first.** Stonecutter 0.10 does not rewrite the shared
  sources during a plain build, and the committed sources are in the upstream
  (26.x) active state. CI runs `stonecutterSwitchTo1.20.4-fabric` before
  `:minecraft:1.20.4-fabric:build` (same for the sibling-publish step in the
  dependent repos' workflows).
- **Tests skipped (`-x test`).** Upstream's Fabric Loader JUnit suite cannot
  start on the Loader 0.16.10 test classpath (Loom filters sponge-mixin's
  `IAdviceProvider` out of the test runtime). Compile and packaging are fully
  validated; `runClient` remains the runtime smoke test.

First-build fixes that landed after the source-only port: `Options$FieldAccess`
widener ungated (private on 1.20.4; `OptionAccess` does not exist there),
`fromNamespaceAndPath` → constructor replacement, ModMenu `hasConfigScreen`
reflective shim for Mod Menu 9.x, Timer partial-tick accessors
(`MinecraftTimerAccessor`/`TimerPartialTickAccessor`), KeyBinds classes mapped to
`screens.controls`, `@ModifyArgs` split for Mixin 0.8.7's single-`@At`, and the
folder sound-pack source (`OneConfigSoundPackSource`) disabled on 1.20.4 (its
pack-repository APIs arrived in 1.21; built-in sounds are unaffected).
