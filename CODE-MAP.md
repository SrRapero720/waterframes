<!-- CODE-MAP V2.1 -->
# CODE-MAP: WaterFrames

Reference map of this repository for agents. Read it before every task and keep it current: when a task changes
behavior, API, layout or rules, update the matching section (never leave it describing the old code).
Mapped on 2026-11-01 against `3.0.0-alpha.1` (`ALPHA`), multiloader since 2026-11-04 on branch `1.21.1` (Minecraft 1.21.1,
NeoForge 21.1.244, Fabric Loader 0.20.1 (requires `fabricloaderrange` >=0.19) + Fabric API 0.116.17, WaterMedia 3.0.4,
WaterConfig 1.0.0.1, WaterUI 1.0.0, Java 21 toolchain, Gradle 9.6, ModDevGradle 2.0.142, Loom 1.17.21). Symbol names are
exact; line numbers are omitted on purpose.
Legend: ⚠ gotcha or hard rule, ↪ reuse pointer ("to do X use Y").

## NOTEPAD

Quick session notes, pending tasks and reminders (owner and agents).

- 2026-12-03: the five release secrets exist. `CURSEFORGE_SESSION` and `CURSEFORGE_AUTHORS_USER` are browser cookies
  of authors.curseforge.com, renew both when the description sync answers 401 or 403.
- 2026-12-16: `notas/UI-SPEC.md` still names the spec WaterUI (title and identity lines). Renaming it to NeXusUI waits for
  the owner (§0 "Never edit UI-SPEC.md").

## SCRAPPED IDEAS

- WaterVision as its own mod (2026-12-14): cancelled by the owner. Its 0.1 alpha commands (`/playvideo`, `/playoverlay`)
  live in WaterFrames and the mod is declared incompatible (`WVCompat` and the Media tab hand-off are gone).
- Public `PlayerAPI.checkSite(URI)` for servers (2026-11-22): rejected by the owner, the server's WaterMedia site lists
  will reach clients through the waterconfig sync and clients keep judging links. `MediaPlayer.checkSite` stays
  package-private.

## 0. Project declarations

- **Changelog: YES.** `CHANGELOG.md` at the root follows the user ruleset "CHANGELOG AND VERSIONING": one `# 📦` header
  per version, no blank lines between entries, entries ordered ⚙️ ✨ 🛠️ 🐛 🌐, non-technical wording. `changelogText`
  in `build.gradle` cuts the file at the first blank line, so versions are separated by exactly one blank line.
  The changelog stays uncommitted on code changes and only lands in version bump commits together with the `modversion`
  and `versiontype` lines of `gradle.properties`.
  ⚠ Port branches (`1.20.1`) merge this file as it is: a port is one entry here, never a changelog of its own.
- **Branch model (2026-11-22): merge, never rebase.** Shared with Chloride and the MDK template.
  - `1.21.1` is the master. A version branch is its parent plus a single port commit: `1.21.1` → `1.20.1`. The
    WaterFrames 2 branches (`26.2`, `1.20.1-fabric`, `1.21.1-fabric`) stay outside the chain.
  - New work lands on master and reaches a version branch through a merge of its parent. The adaptation to that
    Minecraft version goes in the merge commit or right after it. ⚠ A version branch is never rebased, cherry-picked
    into or rewritten.
  - A port commit stays surgical: same files, names and order as its parent, every needless difference turns into a
    conflict of every later merge.
  - The bump commit is made on master only. Its tag releases master and the head of every branch of `releasebranches`.
  - A replaced branch is parked with the `-old` suffix, never deleted.
- **Versioning:** `modversion=x.y.z-<type>.w` (`3.0.0-alpha.1`), `versiontype` one of `ALPHA`, `BETA`, `STABLE`.
  The root `build.gradle` refuses a `modversion` that does not match its `versiontype`.
- **Build layout:** the scripts follow the multiloader template of the MDK (`A:\dev\java\mdk`, branch
  `1.21.1-multiloader`): same root `build.gradle`, same key names in `gradle.properties`, same CI. Only the blocks named
  in "Build and metadata" (§3) differ, so a change to the shared part belongs in the template first.
- **Special rules of this project**
  - Multiloader without Architectury: `common` holds the whole mod against vanilla, `neoforge` and `fabric` are thin
    loader layers (see §8). ⚠ No loader class in `common/**`: it compiles on NeoForm alone, so a leak fails right there.
  - Two mods in one jar: `waterframes` (`me.srrapero720.waterframes`, side BOTH) and the client toolkit `waterui`
    (`me.srrapero720.waterui`, side CLIENT). Fabric keeps one mod per jar, so there `waterframes` `provides` `waterui`.
    ⚠ INVARIANT: `grep me.srrapero720.waterframes` under every `waterui/**` (common and loader packages) stays
    empty; WaterFrames extends the toolkit from `client/ui/**` and registers its tags in `ScreenWidgets`.
  - Naming (owner, 2026-12-16): the code keeps the WaterUI name (`me.srrapero720.waterui`, mod id `waterui`), while
    the `.ui` spec and its public identity are NeXusUI, the name future implementations of the spec carry.
  - `notas/UI-SPEC.md` is the normative format of the `.ui` documents; the code homologates to it. Behaviour added by the
    implementation ahead of the spec is logged in `notas/UI-OUTSPEC.md` (Spanish) until the owner folds it into the spec.
    ⚠ Never edit `notas/UI-SPEC.md` without the owner's permission.
  - ⚠ HARD RULE, side annotations are banned: no `@OnlyIn`/`Dist` (NeoForge dropped `@OnlyIn` in 1.21.5), no
    `@Environment`/`EnvType` (Fabric), no `FMLEnvironment.dist` / `FabricLoader.getEnvironmentType()` side checks and no
    `@EventBusSubscriber`. `Dist` appears only in `@Mod(dist = Dist.CLIENT)`, which declares a NeoForge client entry
    (the twin of Fabric's `client` entrypoint), never a stripping marker. The side guard is the loader client entries
    plus the class loading rules of §8 "Side safety"; listeners are added by code in the loader entries.
  - ⚠ Loader hooks: a loader extension method that common code needs is declared in the common class as a plain method
    WITHOUT `@Override`. Each loader compiles the common sources against its own classpath, so it binds there and stays
    inert on the other loader. Current hooks: `DisplayBlock.canConnectRedstone`, `RemoteControl.canDisableShield`,
    `DisplayRenderer.getRenderBoundingBox` (NeoForge), `DisplaySound.getStream` (NeoForge) / `getAudioStream` (Fabric
    `FabricSoundInstance`). A port must re-check every one: a renamed hook stops binding without a compile error.
  - Saved worlds matter: the five block entity types (`waterframes:frame|projector|tv|big_tv|tv_box`) and the
    `DisplayData` NBT keys are compatibility surfaces even though the code is ALPHA.
  - WaterMedia and its binaries come from JitPack (`com.github.SrRapero720:watermedia`, `:watermedia-binaries`) and
    3.0.2 is the oldest version accepted (`watermediarange`). Its sources live at `A:\dev\java\watermedia` with their own `CODE-MAP.md` (read §7 and §8 for the player and engine APIs).
  - The server never decodes media: a `ServerMediaPlayer` clock per display is the time authority and the clients follow
    its snapshots (`MediaSyncPacket`). Every client originated packet is gated server-side by `WaterFramesConfig.canControl`.
  - Run `gradle compileJava` after code changes (all three modules), `gradle removeSemicolonSpace` before finishing,
    `gradle build` only before a commit or release. Runs: `gradle :neoforge:runClient` (`runs/neoforge`),
    `:neoforge:runServer` (`runs/neoforge-server`), `:fabric:runClient` (`runs/fabric`), `:fabric:runServer`
    (`runs/fabric-server`). The root `run/` still holds the test worlds of the single-loader days and no run opens it.
    Jars land in `neoforge/build/libs` and `fabric/build/libs` (the remapped one), named
    `waterframes-<LOADER>-mc<mc>-v<modversion>.jar` with the loader uppercase like every previous release.
  - Releases: bump on master (`modversion`, `versiontype`, `CHANGELOG.md`), merge it into every branch of
    `releasebranches` (`gradle.properties`), push the branches, then create the tag `<mcversion>-<modversion>` on master's
    bump commit and push it on its own (`git tag -m "<tag>" <tag>`, `git push origin <tag>`). The five workflows are
    identical on every branch and come from the MDK template, Discord announcement included.
    - ⚠ The owner's git signs tags (`tag.gpgsign=true`, ssh), so a tag needs a message: a bare `git tag <name>` stops
      with "no tag message?". The plan step handles annotated tags.
    - `release.yml` (runs on the tag): `plan` checks that the tag equals the version of its commit, that the commit is on
      the default branch of GitHub, that the five secrets exist and that every release branch exists, holds the tagged
      commit, carries the same `modversion` and `versiontype` and has a free tag (`<its mcversion>-<modversion>`). Then
      every branch builds before anything is published, one `publish.yml` call per branch,
      `sync-descriptions.yml` with the README of the tag and last the `discord` job (`:announceDiscord`).
    - `publish.yml` ("Publish a commit", called only): `publishGithub`, then `publishCurseforge` and `publishModrinth`,
      all with `-Pprebuilt`. Its first step stops when the tag already sits on another commit, as a release deleted
      on GitHub leaves its tag behind. The CurseForge job reads the file id of each loader from
      `<loader>/build/publishMods/publishCurseforge.json` and `curseforge-files` attaches them to the GitHub release as
      `curseforge.json` (`{"<loader>": <fileId>}`), the only source of those ids while CurseForge reviews the files.
    - `release-branch.yml` ("Release a branch", by hand only): builds the head of the selected branch and calls
      `publish.yml`, for a branch the tag left out or failed to publish.
    - `sync-descriptions.yml`: `README.md` as the description of each store (`syncCurseforgeDescription`,
      `syncModrinthDescription`), by hand with a `store` choice.
    - `build-test.yml` builds every push and pull request and keeps the jars as `libs-<commit>`.
    - ⚠ GitHub's default branch must be `1.21.1`: the plan refuses a tag outside it and the Actions page lists only the
      hand-run workflows of that branch.
    - ⚠ Never create the release from the GitHub page (`publishGithub` fails on the existing one). After a partial
      publish use "Re-run failed jobs": "Re-run all jobs" stops at the plan because the branch tags exist by then.
    - Secrets: `CURSEFORGE_TOKEN`, `MODRINTH_TOKEN`, `CURSEFORGE_SESSION`, `CURSEFORGE_AUTHORS_USER` and
      `DISCORD_WEBHOOK`. ⚠ The webhook URL is a secret, never write it in a tracked file.
    - Discord: `announceDiscord` posts once every branch is out. Title = the first line of `CHANGELOG.md` plus a
      mention of each role of `discordroles` (`gradle.properties`, comma split, empty mentions nobody), then the
      CurseForge (`mods.cf/f/<fileId>`) and Modrinth (`<LOADER>-mc<mc>-v<modversion>`) links of every Minecraft version
      and the changelog. It lists the GitHub releases ending in `-<modversion>` and fails unless there are
      `releasebranches` + 1 of them, each with its `curseforge.json`. Messages split at 2000 characters, never between
      an entry and its sub-entries, and only the first one pings.
    - The local IntelliJ Gradle config `ReleaseJar` (in `.idea/workspace.xml`, untracked, holds the token env vars) still
      runs `:neoforge:publishMods :fabric:publishMods`. ⚠ Never move the tokens into `.run/` (tracked).
    - Dry run: an init script setting `publishMods.dryRun = true` in `afterEvaluate`.
  - IDE runs are the shared IntelliJ Gradle task configs in `.run/` (`NeoForge Client|Server`, `Fabric Client|Server`,
    each calling the matching task above, debuggable as is). ⚠ ModDevGradle IDE runs stay off (`disableIdeRun()`) and
    Loom writes none for a subproject: generated `Application` runs would duplicate them and go stale on layout changes.

## 1. Repository layout

| Path | Content |
|---|---|
| `common/src/main/java/me/srrapero720/waterframes/` | `WaterFrames` (common entry + registry), `WaterFramesClient` (client entry), `WaterFramesConfig`, `platform/` (`Platform`, `Permission`), `common/` (block, data, entity, network, commands, item, compat, util), `client/` (display, rendering, sound, ui, video) |
| `common/src/main/java/me/srrapero720/waterui/` | The toolkit: `core`, `layout`, `format`, `theme`, `widget`, `screen` |
| `common/src/main/java/dev/ryanhcode/sable`, `org/valkyrienskies` | Compile-only stubs of third party APIs, excluded from every jar |
| `common/src/main/resources/assets/waterframes/` | `ui/**` (`.ui` documents, themes, icon table), `textures/screen_atlas.png`, blockstates, models, lang, sounds |
| `common/src/main/resources/assets/waterui/lang` | Toolkit strings (`waterui.gui.*`) |
| `common/src/main/resources/META-INF/accesstransformer.cfg` | Access transformer of common and NeoForge (left out of the Fabric jar) |
| `common/src/main/resources/data/waterframes/` | Recipes, loot tables, the `tags/item/display_items` item tag (ships empty); `data/minecraft/tags` mineable tags |
| `neoforge/src/main/` | `waterframes/neoforge/` (`NeoForgePlatform`, `WaterFramesNeoForge`, `WaterFramesNeoForgeClient`), `waterui/neoforge/WaterUINeoForge`, `META-INF/neoforge.mods.toml`, `META-INF/services` |
| `fabric/src/main/` | `waterframes/fabric/` (`FabricPlatform`, `WaterFramesFabric`, `WaterFramesFabricClient`), `waterui/fabric/WaterUIFabric`, `fabric.mod.json`, `waterframes.accesswidener`, `META-INF/services` |
| `.run/` | Shared IntelliJ run configs (Gradle tasks) for both loaders |
| `.github/` | `actions/setup-build` (JDKs and Gradle from `gradle.properties`), `workflows/build-test.yml`, `release.yml`, `publish.yml`, `release-branch.yml`, `sync-descriptions.yml` |
| Root files | `build.gradle` (shared module config, publishing, `removeSemicolonSpace`), `settings.gradle`, `gradle.properties`, `CHANGELOG.md`, `CODE-MAP.md`, `README.md` |
| `notas/` | `UI-SPEC.md` (normative `.ui` spec), `UI-OUTSPEC.md` (behaviour pending for the spec), `WATERUI.md` (owner's spec rewrite draft), `REPORTE.md` (owner's report: status, open issues, roadmap #73, possible fixes, in Spanish) |

## 2. Blocks, tiles and geometry (`common/block/**`, `common/util/geo/**`)

### `DisplayCaps` (enum, `common/block/data`)
- The five kinds `FRAME`, `PROJECTOR`, `TV`, `BIG_TV`, `TV_BOX`; one flag table drives the shared block, tile and renderer.
  Constructor order: renderBehind, projects, resizes, hideModel, solid, flipPlacement, growSize, facing.
  - `FRAME`: renderBehind, resizes, hideModel, `FACING` (six directions), growSize 0.001.
  - `PROJECTOR`: projects, resizes, hideModel, `HORIZONTAL_FACING`, growSize 0.999 (historical value, keep it).
  - `TV`, `BIG_TV`: flipPlacement, `HORIZONTAL_FACING`, growSize 0.001. `TV_BOX`: solid, flipPlacement.
- Public API: flag getters, `growSize()`, `facing()`, `permission()` (frame/projector/tv nodes), `projectionDefault()`
  (`FRAME_THICKNESS`, `WaterFramesConfig.maxProjDis(8f)`, 0), `box(tile, direction, attachedFace)` (render box),
  `shape(state)` (hitbox), `invertedFace(tile)` and `growMax(tile, facing, inverted)` (TV hung on its back), static
  `basicBox(tile)` (frame and projector picture from `DisplayData.min/max` and the facing), `CODEC` (lowercase names).
- Every switch over the enum is exhaustive: a new kind fails to compile until every switch is filled.
- ⚠ `TV_BOX.shape` is a full cube while its `box` is a window on the front face. ⚠ `AlignedBox.scale(1.01f)` on the TV
  hitbox scales around the block origin.
- ↪ To add a kind: add the enum row, fill `permission()`, `projectionDefault()`, `box()` and `shape()`, register its
  block, item and tile type in `WaterFrames` (and its renderer in `WaterFramesClient.renderers`).

### `DisplayBlock` (final, `common/block`)
- One `BaseEntityBlock` for every kind; `caps` is the only per-kind data. `of(caps)` is the only factory: it writes the
  static `building` slot, builds, clears it. ⚠ `Block`'s constructor builds the state definition and default state
  before any field exists, so `createBlockStateDefinition` reads `building`, never `this.caps`; the constructor then
  registers the real default state.
- State: `ATTACHED_FACE` (clicked face) on every kind, `VISIBLE` (property name `frame`) only when `hideModel`,
  `POWERED`, `WATERLOGGED`, `LIGHT` (`BlockStateProperties.LEVEL`, the emitted light, `Properties.lightLevel` reads it),
  plus the caps facing. ⚠ Light is block state on purpose: Fabric has no positional light hook.
- Placement: frames take the clicked face; the rest take the horizontal direction (reversed while sneaking) and TV kinds
  reverse it again (`flipPlacement`). ⚠ `rotate`/`mirror` change only the facing, `ATTACHED_FACE` stays as placed.
- Rendering and collision: `getRenderShape` is INVISIBLE when `hideModel && !VISIBLE`; `solid` drives full-block
  collision, shade brightness 0.2 and piston NORMAL (non-solid kinds get `pushReaction(DESTROY)` in their properties).
- Interaction: a `RemoteControl` bound to this block toggles playback on the server after `canControl`, and sparkles on
  the client; anything else opens a `DisplayMenu` after `canInteractBlock` (`Platform.openMenu` with a
  `SimpleMenuProvider` titled with the block name and the position as opening data).
- `sneakUse(player, level, hand, hit)` (static, loader hook: NeoForge `PlayerInteractEvent.RightClickBlock`, Fabric
  `UseBlockCallback`, since vanilla never asks the block when a sneaking player holds an item): with the main hand, a
  sneaking player puts one item of `DISPLAY_ITEMS` into an empty slot or takes the slot out into an empty hand, after
  `canInteractBlock`, with the chiseled bookshelf sounds. Anything else is `PASS` (a sneaking empty hand on an empty slot
  still opens the screen). The client never sees the slot: it answers `SUCCESS` for an insert (arm swing) and leaves a
  take out to vanilla, the server decides both.
- `onRemove` drops the slot of the tile (`Containers.dropContentsOnDestroy`) when the block goes, not on a state change.
- Redstone: `canConnectRedstone` on the facing side (NeoForge loader hook, dust ignores it on Fabric); `neighborChanged`
  stores `POWERED` and, server side, pauses on the rising edge (`data.redstonePaused = true`) and resumes on the falling
  edge only when that flag is set or master mode is on. Comparator output comes from `tile.getAnalogOutput()`.
- `newBlockEntity` uses `WaterFrames.tileType(caps)`; the ticker calls `DisplayTile.tick()` on both sides.

### `DisplayTile` (`common/block/entity`)
- The one block entity. Server: owns the WaterMedia `ServerMediaPlayer` clock and ships its snapshots. Client: owns the
  `Display` follower. Fields `data`, `caps`, `mrl`, `display`.
- `Container` with one slot (`item`, NBT key `item`): `SLOT_LIMIT` 1, `canPlaceItem` only into an empty slot and only
  items of `WaterFrames.DISPLAY_ITEMS`. ⚠ The empty check is what holds the limit against vanilla hoppers, which merge
  up to the stack size of the item. Hoppers of both loaders use the container, NeoForge pipes the `ItemHandler`
  capability (`InvWrapper`, registered per tile type in `WaterFramesNeoForge`), Fabric pipes the Transfer API fallback.
  `getUpdateTag` drops the `item` key: viewers never get the slot, an open menu syncs it to its viewer only, so the
  client tile always holds an empty slot.
- Server clock: `requestClock()` runs every tick, keyed on `url#source`; a changed key releases the old clock, opens a new
  one (`repeat(loop)`, `start()`) and adds the tile to `SESSIONS`; no url releases it. Hold: `paused || !active` pauses
  the clock, else resumes it. `ship()` sends the `MediaSyncPacket` on every `revision()` change and every
  `SYNC_HEARTBEAT_TICKS` (20). A non-looping clock that `ended()` advances the playlist and restarts.
  `report(duration, live)` accepts only the first report of a session and ignores durations under `MIN_REPORT_MS`.
  `restartClock()` keeps the instance (viewers compare revisions). `cleanClock()` releases and forgets.
- `holdSessions(hold)` (static, server thread through `IntegratedServer.execute`): the singleplayer pause menu freezes
  ticks but clocks run on wall time, so every running session is paused and shipped at once and remembered in `HELD`;
  on resume exactly those are resumed and shipped again (a display outside simulation distance never ticks).
  `close(level)` runs when a server level unloads (loader hook in both entries).
- Client: `requestDisplay()` rebuilds `mrl` when the url changes (compared against the public `mrlUrl`, the text it was
  asked with: a plain path resolves into another URI) and drops the player when the url or the source index changes; it
  creates `Display` once `mrl.status().loaded()` and replays `pendingSync` into it. `sync(byte[])` stores the snapshot and
  forwards it to `follower()`; `loadAdditional` clears `pendingSync` when the media key changed (the server sends the
  data before the new clock speaks). `openRemote()` (the remote screen) is client-only with no server caller.
  - Reach gate: without `watched` (set by `DisplayScreen` while it is up) and outside `Display.reaches(tile, open)` the
    tile holds no player and asks no MRL, so far displays decode nothing and call no site; the server clock keeps the
    time, the player opened on the way back follows it. ⚠ A viewer out of reach reports no duration either.
  - Link lifecycle: an `EXPIRED`/`FORGOTTEN` MRL is reloaded before a player opens or once the player `isBroken()`, at
    most once per `RELOAD_COOLDOWN_TICKS` (1200); a link still `EXPIRED` right after that reload plays as it is (a client
    clock ahead of the site's would otherwise refetch forever). `ERROR`/`BLOCKED` wait for a reload by hand, also once
    WaterMedia forgot them (`mrlFailed`). `reload()` keeps the handle `MRL.reload()` returns (a forgotten MRL is
    replaced) and drops the player.
- `renderBounds()`: world AABB of the picture as drawn (render box + `growSize` + the display rotation, with the
  renderer's own quaternion); feeds the frustum culling hook. ↪ Use it instead of `getRenderBox().aabb(pos)`.
- Controls: `setActive`, `setMute`, `setPause`, `setStop`, `volumeUp/Down` (5 steps), `nextUrl`, `prevUrl`, `loop`,
  `seek(ms)`, `skip(delta)` (`SKIP_MS` = 5000), `position(h, v)`. ⚠ The `clientSide` flag is a literal, not a side check:
  true sends to the server, false applies on the server and pushes to the chunk.
- `tick()` (server) also derives the light (`lit && active && hasUrl`, written to `LIGHT` only on change with
  `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE`) and the comparator level (1..15 over the clock, neighbours updated on change).
  A chunk unload reaches `setRemoved` (`LevelChunk.clearAllBlockEntities`), which releases player and clock.
- Persistence: `saveAdditional`/`loadAdditional` delegate to `DisplayData`; `getUpdateTag` is the full tag;
  `handleUpdateTag` is not overridden (a client receiving data must never `setDirty`). `onlyOpCanSetNbt()` is true: data
  copied onto the item never passed `canSave`, so only an operator places a display that brings its own.
- ↪ Server-side change: mutate `data`, call `setDirty()`; the clock reconciles on the next tick.

### `DisplayMenu` (`common/block`)
- Menu of the display screen with one slot (`DISPLAY_SLOT` 0) that mirrors the display slot, so the screen shows what
  it holds. Read only on both sides: `mayPlace` and `mayPickup` false, `isHighlightable` false, `quickMoveStack` moves
  nothing. Items go in and out through `DisplayBlock.sneakUse`. Constructors: server `(id, tile)` over the tile itself,
  client `(id, inventory, pos)` (the `Platform.MenuFactory`) over a `SimpleContainer(1)` and the client tile at that
  position.
- `stillValid`: tile not removed and `WaterFramesConfig.canControl`, so the screen stays open as far as
  the controls reach (32 blocks by default) and closes past that.

### `DisplayData` (`common/block/data`)
- All persisted and synced settings plus the playlist. NBT keys: `url`, `uri_list`, `uri_index`, `player_uuid`, `active`,
  `min_x/min_y/max_x/max_y`, `rotation` (resizes only), `render_distance`, `flip_x/flip_y`, `alpha`, `brightness`,
  `volume`, `volume_min_range`, `volume_max_range`, `paused`, `redstone_paused`, `muted`, `lit`, `loop`, `render_both`
  (renderBehind only), `projection_distance`, `audio_offset` (projects only), `data_v` (`V = 2`; v1 scaled floats, v0 the
  legacy `minx`/`maxx`/`flipX`/`render`/`visibleFrame`/`bothSides` keys). Screen patch keys: `width`, `height`,
  `pos_x`, `pos_y`, `visible`.
- Playlist: `Entry(url, source, owner)` record (`sameMedia` compares urls, `same` adds the source); `playlist`,
  `entryIndex` and the `url` field mirror the entry on air; `entry()`, `getUrl()`, `getSource()`, `setUrl` (clears the
  list), `nextUrl`/`prevUrl` wrap. `composePlaylist`/`decomposePlaylist` write one line per entry
  (`url`, `url<TAB>owner`, `url<TAB>owner<TAB>source`) and dedupe on `url#source`. `listTag(list, index)` feeds
  `DataListSyncPacket`.
- Server writes: `sync(tile, player, nbt)` applies only the keys present, every value through its config clamp (alpha
  and brightness 0..255, finite rotation), caps-gated keys ignored; `syncList` refuses lists over `MAX_PLAYLIST` entries
  or `MAX_PLAYLIST_BYTES`, checks `canSave` on every line, and never trusts owners from the wire (known entries keep
  their owner, new ones get the sender). Both answer a refusal with `reject` (red action-bar line + `setDirty()` so the
  sender snaps back to the authoritative data).
- `Patch` builder: setters write only what differs from the tile (floats within 1e-4), `empty()`, `nbt()`.
- Audio position: `audioOffset` 0 = BLOCK, `projectionDistance` = PROJECTION, half = CENTER; `getAudioPosition()` uses
  exact float equality. ⚠ Send the audio position together with a projection change.
- ⚠ `sync` writes `data.url` directly; with a playlist the entry wins, so the screen always sends the list first.

### Position enums (`common/block/data/types`)
- `AudioPosition {BLOCK, PROJECTION, CENTER}`, `PositionHorizontal {LEFT, RIGHT, CENTER}` (`left()`/`right()` cycle),
  `PositionVertical {TOP, BOTTOM, CENTER}` (`up()`/`down()` cycle). ⚠ Ordinals travel on the wire; `enumOf` clamps them.

### Geometry (`common/util/geo`)
- `Axis {X, Y, Z}` (`one()`/`two()` perpendicular pair, `vanilla`), `Facing` (vanilla order, `axis`, `positive`,
  `normal`, `opposite()`, `rotation(radians)` is a `Quaternionf` around the normal), `AlignedBox` (mutable float box,
  `min/max(axis)`, `edge(facing)`, `size`, `corner`, `scale`, `aabb(pos)`, `shape()` unclamped), `BoxCorner` (eight
  corners, `faces(Facing)`), `BoxFace` (`of(Facing)`, `texU`, `texV`, four `corners` counter-clockwise).
- ↪ Draw one face: `BoxFace.of(facing)`, iterate `corners` through `box.corner(...)`, UVs from `texU`/`texV`.

## 3. Entry, config, registry, network, commands, items

### `WaterFrames` and `WaterFramesClient`
- `WaterFrames` (final): common entry. `init()` (called by both loader entries: version log, `WaterFramesConfig.init`,
  `DisplayNetwork.init`), `ID`, `NAME`, `LOGGER`, `asResource(path)`, `isInstalled(modId)` (`Platform.installed`),
  `DISPLAY_ITEMS` (item tag `waterframes:display_items`, the items a display slot takes), `isLink(url)` (a link to a
  site: `http(s)`, `rtmp(s)`, `rtsp(s)` and `water://remote|global`; paths, `file:`, `water://local` and any other
  scheme are not; never touches the disk), `getDistance(tile | level + pos, position)` (Sable, then Valkyrien Skies,
  then plain), `deltaFrames()`, `tileType(caps)`. ↪ Every reach check goes through `getDistance`.
- Registry entries are `Supplier`s from `Platform.register`, declared in dependency order (data component `remote`,
  blocks `frame|tv_box|big_tv|tv|projector` = `DisplayBlock.of(caps)`, five tile types `TILE_*` kept per kind so saved
  worlds keep their displays, menu type `DISPLAY_MENU` (`waterframes:display`, `Platform.menuType(DisplayMenu::new)`),
  items `remote` + one `BlockItem` each, the creative tab with `displayItems`, the `display` sound). ⚠ Fabric registers
  each one the moment it is declared, so a factory may only `.get()` entries declared above it.
- `WaterFramesClient` (final): client entry. `init()` (`WaterFramesConfig.initClient`, `ScreenWidgets.register`),
  `renderers(registry)` (hands `DisplayRenderer::new` for the five tile types to the loader), `openScreen`,
  `registerTexture`/`unregisterTexture` (client callers only).

### `WaterFramesConfig`
- WaterConfig specs (`@Spec` nested classes `Server` and `Client`, public fields written by WaterConfig, read through the
  getters): `config/waterframes-server.toml` on both sides, `config/waterframes-client.toml` only from `initClient`.
  `register` marks each spec dirty after loading so an older file gets the current keys (WaterConfig only writes files it
  created or saw change; the old file stays as `_backup1`). A file that fails to load leaves the defaults, spec null.
- Server keys (section.key default, getter): `rendering.maxWidth` 40 `maxWidth()`, `maxHeight` 40, `maxRenderDistance`
  64 `maxRenDis()`, `maxProjectionDistance` 64 `maxProjDis()`, `keepRendering` true `keepsRendering()`;
  `multimedia.maxVolumeDistance` 64 `maxVolDis()`, `maxVolume` 100 (10..100, WaterMedia clamps gain at 100) `maxVol()`,
  `masterVolume` false, `vsEurekaCompat` true, `sableCompat` true; `block_behavior.lightOnPlay` true,
  `forceLightOnPlay` false, `redstone.enable` true `useRedstone()`, `redstone.masterMode` false
  `useMasterModeRedstone()`; `remote_control.distance` 32 `maxRcDis()`; `permissions.usePermissionsAPI` false,
  `usableInAdventureMode` false, `usableInSurvivalMode` true, `usableForAnyone` true, `allowSaving` true,
  `usableRemote` true, `usableRemoteBinding` true. The one-argument overloads (`maxVol(int)`, `maxWidth(float)`, ...) clamp a value and
  refuse NaN, infinities and negatives.
- Client keys: `overrideConfig.enable`, `overrideConfig.keepRendering`, `overrideConfig.shaderMode` (`shaderMode()`,
  `shaderMode(boolean)` marks the client spec dirty), `soundEngineIntegration` true (`soundIntegration()`),
  `spatialAudio` true (`spatialAudio()`, `spatialAudio(boolean)` marks the client spec dirty, Media tab switch; 3D audio
  needs the integration, without it the audio is always plain).
- Sync: `sync(ServerPlayer)` on join (loader hook) sends `ConfigSyncPacket` (`values()` flattens the spec to
  `id -> text`, booleans and numbers only). The client `remote(values)` sets
  the local values aside once and `apply`s through `set0` (spec limits re-validated); skipped with an integrated server
  (it shares the very fields). `restore()` on disconnect (loader hook) gives the local values back.
- Permission model: `isOwner` (hard-coded maintainer names, kept on purpose), `isAdmin` (owner, op 4, or the singleplayer
  owner on both sides), `canSave(player, url)` (empty clears; a `WaterFrames.isLink` text needs `allowSaving` or `displays.save`;
  anything else reads the viewer's disk or shares, so only admins or `whitelist.bypass` may set it and ⚠ it is never
  looked up on disk: a share path would make the server call out), `canInteractBlock(player, block)`,
  `canInteractRemote`, `canBindRemote`,
  and `canControl(ServerPlayer, tile)`: same level, within `max(maxRcDis, reach + 3)`, then `canInteractBlock` or a
  bound remote in either hand with `canInteractRemote`. ⚠ With the permissions API on, every `can*` answers
  optimistically on the client (the handler only exists on the server); the answer comes from `Platform.permission`
  (NeoForge `PermissionAPI`, Fabric: granted default or op level 2). Nodes (`Permission` enum): `waterframes.displays.save|interact|
  interact.frame|interact.projector|interact.tv`, `remote.interact`, `remote.bind`, `whitelist.bypass`.
- ⚠ No site list of its own: WaterMedia's `player.whitelist` and `player.blacklist` (`config/watermedia.toml`) judge
  a link where its MRL loads, on each client. A refused media ends `MRL.Status.BLOCKED` and `SourceRow.blocked(mrl)`
  names the reason (`waterframes.status.blocked.whitelist|blacklist|mature`) for the status badge and the URL field.

### `DisplayNetwork` and packets (`common/network`)
- `VERSION = "11"` (public, the NeoForge registrar version): bump on any payload or codec change. Payload ids
  `waterframes:<name>` via `type(name)`. `init()` declares every payload once through `Platform.payload(type, codec, flow,
  handler)`; handlers take `(packet, Player)`: the sender on the server, the local player on a client.
- Server authoritative. `onControl` (bidirectional, direction = `player instanceof ServerPlayer`): clientbound runs
  `apply` then `applyClient`; serverbound runs `allowed` (`WaterFramesConfig.canControl`, one WARN per server life) then
  `apply`, `setChanged` and a chunk broadcast. `onData` (client → server) runs `allowed` then `applyServer`.
  `onMediaSync` (server → client) feeds `tile.sync`. `onMediaReport` (client → server) requires the sender to track the
  chunk. `onOpenRemote` opens the remote screen client side. `onConfigSync` (server → client) feeds
  `WaterFramesConfig.remote`. `onReloadAll` (server → client) runs `DisplayList.reloadAll()`. `onVideo`/`onOverlay`
  (server → client) feed `VideoScreen.play`/`VideoOverlay.play`. ⚠ `tile(pos, player)` never loads a chunk
  (`level.isLoaded` first): a forged position cannot make the server generate terrain.
- Senders (over `Platform.toPlayer|toChunk|toServer`): `openRemote(player, pos)`, `sendChunk(level, pos, payload)`,
  `sendServer(payload)`,
  `sendClient(controlPacket, tile)` (server origin: apply, mark changed, broadcast).
- `ControlPacket` (`pos`, `apply(tile)`, `applyClient(tile)`): `ActivePacket`, `LoopPacket` (also `clock.repeat`),
  `MutePacket` (client `setMuteMode`), `NextPacket`/`PreviousPacket` (playlist step + `restartClock`), `PausePacket`
  (`paused`, `rewind` = stop; master redstone forces paused; a resume clears `redstonePaused`), `PositionPacket`
  (ordinals, -1 keeps the axis), `SeekPacket` (clock `seek`/`skipTime`, client `seekQuick` for instant feedback),
  `VolumePacket`, `VolumeRangePacket` (min clamped to 0..max).
- `DataPacket` (`applyServer(tile, player)`): `DataSyncPacket` → `DisplayData.sync`, `DataListSyncPacket` →
  `DisplayData.syncList`. Others: `MediaSyncPacket(pos, byte[])` (`PlayerState` bytes, never read by the mod),
  `MediaReportPacket(pos, duration, live)`, `OpenRemotePacket(pos)` (the display screen is a menu, it needs no packet),
  `ConfigSyncPacket(values)`, `ReloadAllPacket` (empty, `INSTANCE` + `StreamCodec.unit`), `VideoPacket(url, volume,
  speed, stretch, gameFade, videoFade, controls, exit)` (fades in ticks, `MAX_FADE_TICKS` 100) and `OverlayPacket(url)`:
  an empty url stops (`STOP`, `stop()`).

### `WaterFramesCommand`
- One server tree plus four video roots, no client commands. The root is open to everyone, while `edit`, `audit` and `give` each need
  `hasPermissions` (non-players, op 3 or owner name), `reload_all` needs a player and sends him a `ReloadAllPacket`
  plus a chat line. ⚠ Never register a client command under `/waterframes`: Fabric runs a client root it knows and
  answers "Incorrect argument" instead of forwarding the server branches (NeoForge forwards them).
  `edit <pos> url|position|size|rotation|
  alpha|brightness|renderDistance|projectionDistance|volumeDistance|volume|speed|pause|time` (every value clamped by the
  config like a screen edit; `size <w>` alone keeps the height; `url` replaces the playlist and restarts the clock),
  `audit author|in_range <chunks>`, `give [targets]`. Position axes are plain words
  suggested from the enums and parsed case-insensitively (`getEnum`, `argument.enum.invalid`): no custom argument type to
  register per loader.
- Video roots, the syntax of WaterVision 0.1 so its command blocks keep working, each behind `hasPermissions`:
  `/playvideo "<url>" <target> [volume] [speed] [stretch_video] [game_fade_duration] [video_fade_duration]
  [allow_controls] [allow_exit]` (defaults 100, 1, false, 20, 20, true, true; fades in ticks up to `MAX_FADE_TICKS`),
  `/stopvideo <target>`, `/playoverlay "<url>" <target>`, `/stopoverlay <target>`. Each sends a `VideoPacket` or
  `OverlayPacket` to every target (`sendVideo`), a blank url fails with `INVALID_URL`. The optional chain of `/playvideo`
  is built from its last argument backwards; `getOr(context, name, type, def)` reads an optional argument.
  ⚠ The url is a quoted brigadier string: an unquoted link stops at its first `:`.

### `RemoteControl`, `RemoteData`, `CodecManager` (`common/item`)
- Sneak-use on a display binds (`canBindRemote`), use opens the remote screen within `maxRcDis` in the same dimension
  (`canInteractRemote`; the range is checked before the chunk is touched), sneak-use in the air unbinds, a dead binding
  unbinds itself. Static `bound(stack, level, pos)`. `RemoteData(dimension, x, y, z)` with `RemoteData(level, pos)`,
  `pos()`, `matches(level, pos)`; persistent and stream codecs in `CodecManager`.

### Compat (`common/compat`)
- `SableCompat` / `VSCompat` (distance through sub-levels and ships). The stub sources under `dev/ryanhcode` and `org/valkyrienskies` are compile-only and excluded from the jar.

### Build and metadata
- Root `build.gradle` (the MDK multiloader template plus the WaterFrames blocks): declares ModDevGradle, Loom
  (`net.fabricmc.fabric-loom-remap`) and the publish plugin (one plugin classloader), checks `modversion` against
  `versiontype`, and takes the loader projects from `modloaders` in `gradle.properties`. `subprojects {}` gives every
  module the toolchain and the repositories, each filtered to its groups: Parchment and
  JitPack (WaterMedia, its binaries and WaterConfig), plus `compileOnly` WaterConfig. `configure(loaders)`
  compiles the common sources into each loader jar (`compileOnly project(':common')` is IDE visibility only), copies
  the common resources, expands the keys of `gradle.properties` as `$key` into `META-INF/neoforge.mods.toml`,
  `fabric.mod.json` and `pack.mcmeta`, sets the jar manifest + stub excludes and the store uploads (CurseForge `834607`,
  Modrinth `eBzFuVTM`). The Modrinth version number is the project `version`, `<LOADER>-mc<mc>-v<modversion>`, and the
  display name is `WF-<LOADER>/mc<mc>/v<modversion>`. The root `publishGithub` opens one release holding every loader jar
  on the checked out commit (`git rev-parse HEAD`): a version branch is released by the run of master's tag, where `GITHUB_SHA` names master.
  `-Pprebuilt` points every upload at its jar under `build/libs` with no task behind it, for the CI jobs that upload jars built by an earlier job.
  `announceDiscord` (publishing group, root project) posts the release announcement, see "Releases" in §0.
  `removeSemicolonSpace` walks `*/src/**/*.java`.
  WaterFrames blocks, everything else is the template: the version check, the repositories and shared `compileOnly`,
  the stub excludes in place of the `LICENSE.md` line, the display name and the `requires`/`incompatible` relations (`watervision` is
  `incompatible` on both stores).
  The `.github/FUNDING.yml` of the MDK is not part of the mod.
- `common/build.gradle`: ModDevGradle in vanilla mode (`neoFormVersion`), the AT picked up from its resources, WaterMedia
  `compileOnly`, its `jar` task off because nothing ships from it. `neoforge/build.gradle`: NeoForge `version`, the common AT,
  runs (IDE generation off), WaterMedia `implementation` + binaries `runtimeOnly`, publishes `jar`. ⚠ The runs set
  `terminal.jline=false` + `terminal.ansi=true`: they always run under a Gradle task with no TTY, where a forced JLine
  redraws the server `> ` prompt after every log line. `fabric/build.gradle`: Loom with Mojang +
  Parchment (the `neoForge.parchment.*` keys), Fabric Loader + API, WaterMedia `modImplementation` + binaries
  `modRuntimeOnly`, WaterConfig `runtimeOnly` (Loom leaves the copy nested in WaterMedia packed in dev runs), the access
  widener, run dirs through `runDirectory` (`runDir` is deprecated), the AT excluded from resources, publishes
  `remapJar` and requires `fabric-api`.
- `accesstransformer.cfg` (common) and `waterframes.accesswidener` (fabric) open the same members: `RenderType$CompositeState`,
  `RenderStateShard$TextureStateShard`, `BlockEntityType$BlockEntitySupplier`, `Channel.<init>(int)`,
  `RenderType.create(... CompositeState)`, the `SoundManager`/`SoundEngine`/`ChannelAccess`/`ChannelHandle` internals for
  `DisplaySound`, `Minecraft.gameThread` and the four `RenderStateShard` constants. ⚠ Keep both files in step (NeoForge
  used to open the first group itself; vanilla does not). ⚠ A Minecraft update must re-check these first.
- `neoforge.mods.toml`: `waterframes` BOTH, `waterui` CLIENT (`displayTest=IGNORE_ALL_VERSION`). `waterframes` requires
  `minecraft` (`minecraftrange`) and `watermedia` (BOTH, ordering AFTER), and is `incompatible` with `watervision` (any version, with a `reason`).
  `fabric.mod.json`: `waterframes` with `provides: [waterui]`, `main` entry
  `WaterFramesFabric`, `client` entries `WaterUIFabric` then `WaterFramesFabricClient`, depends on `fabricloader`
  (`fabricloaderrange`, the oldest loader accepted; the build runs on `fabricloaderversion`), `fabric-api` and
  `watermedia` (`fabricwatermediarange`), breaks `watervision` (`*`).

## 4. Client display, render, sound and video (`client/display`, `client/rendering`, `client/sound`, `client/video`)

### `Display`
- `AbstractTexture` registered once per block position (`display_at_x_y_z`); owns the follower player created with
  `PlayerAPI.player(mrl, sourceIndex, () -> PlayerAPI.glEngine(gameThread, mc), () -> PlayerAPI.alEngine(spatial))` (engines built in
  the suppliers, owned by the player). It never calls `start` or `seek`: time, state, loop and speed arrive as session
  snapshots and WaterMedia's follower engine mirrors them (`seekQuick` past the 1 s tolerance).
- The engine is `PlayerAPI.alEngine(spatial)`, the audio mode fixed when the player opens (`spatial()`). The private
  `spatialMode()` asks for 3D only with the integration and `spatialAudio` on and no Sable/VS compat in force (OpenAL
  cannot measure those projected distances). 3D plays positional mono sinks; plain keeps every channel (stereo, or
  surround with `AL_EXT_MCFORMATS`) on one listener-relative source, the WaterFrames 2.1 sound. `stale()` (another source
  index or another audio mode) makes `DisplayTile.requestDisplay` drop the player, so a live toggle reopens every
  display. The player gets `audioLanguage` from the game language (`es_mx` → `es-MX`); WaterMedia still prefers the
  original track when nothing matches.
- `tick()`: reports duration/live once (`MediaReportPacket`), then audio. Sound integration on (default): the player
  stays `mute(true)`. In 3D a stereo pair is registered: the primary sink switched to `Mix.LEFT`, a second sink added
  with `Mix.RIGHT`, one `DisplaySound` each positioned by `soundPos(side)` at that edge of the picture (mirrored for
  projectors, centred for vertical frames; mono media plays the same signal on both). A refused side drops the pair and
  retries every 20 ticks; a refused sink leaves the primary centred. A plain engine has no sinks: one head-locked
  `DisplaySound` plays every channel. Needs MASTER and RECORDS above zero.
  Integration off: plain engine, direct `mute`/`volume` with `rangedVol` (falloff + optional `masterVolume`), muted
  players get no gain updates.
- `reaches(tile, open)` (static): whether the camera (the player before the first frame) stands within
  `max(renderDistance, maxVolumeDistance) + projectionDistance + the larger side of the picture (its speakers sit at the
  edges) + REACH_SLACK (2)`, plus `REACH_MARGIN` (8) while a player is open so pacing along the edge reopens nothing.
  `DisplayTile.requestDisplay` is its only caller.
- Queries: `player()`, `spatial()`, `stale()`, `tile()`, `width()/height()`, `texture()` (0 and negatives → -1),
  `textureId()`, `time()`, `duration()`, `canTick()`, `canRender()`, status predicates, `status()`, `isReleased()`.
  `release()` is idempotent and catches a dying backend. Gain helpers `rangedVol`, `soundVol(ranged)`, `falloffVol`
  (full until min, linear to zero at max + 1, must match `DisplaySound.refresh`).

### `DisplayList`
- Plain client list: `add`, `remove`, `reloadAll()` (every tile `reload()`), `release()` when the client level goes away
  (NeoForge `LevelEvent.Unload`; Fabric `AFTER_CLIENT_WORLD_CHANGE` and `DISCONNECT`), and `paused(paused)` when the
  pause state flips (NeoForge `ClientPauseChangeEvent.Post`; Fabric watches `isPaused()` on `START_CLIENT_TICK`) →
  `IntegratedServer.execute(() -> DisplayTile.holdSessions(paused))` (no-op without an integrated server). Walks iterate a copy because releasing removes.

### `DisplayRenderer`
- `BlockEntityRenderer<DisplayTile>`: culls by distance from the projected anchor (block centre + normal *
  `projectionDistance`), `shouldRenderOffScreen` always (vanilla would cull a picture with its block section; NeoForge
  still frustum-culls by the `getRenderBoundingBox` loader hook, from `tile.renderBounds()`). Draws
  one quad (both faces for `renderBothSides`, back face for projectors) rotated by `-data.rotation` around the facing
  normal, grown by `caps.growSize()` on the `growMax` side, full bright, colour = brightness, alpha = alpha. Render
  type: `entityTranslucentCull` under `shaderMode`, else the memoized `BLOCK_TRANSLUCENT_CULL_CUSTOM_TEXTURE`.
  ⚠ `getLoadingBox` waits for a loading/buffering texture the mod does not ship yet.

### `DisplaySound` and `SourceWrapper`
- `DisplaySound` (`AbstractTickableSoundInstance`, event `waterframes:display`, RECORDS): `create(display, tile, source)`
  plays through the vanilla pipeline, then swaps the pooled channel for a `SourceWrapper` over WaterMedia's AL source,
  removes the handle from `channelAccess.channels` and completes an empty stream handed out by the stream loader hooks
  (`getStream` NeoForge, `getAudioStream` Fabric), so the engine walks its streaming path where audio mods hook it
  (NeoForge fires `PlayStreamingSourceEvent` there). `relative` = `!display.spatial()`, set once. `refresh()` per tick:
  a relative sound stays head-locked at 0,0,0 with `soundVol(true)` (the display's falloff); a 3D one sits at
  `soundPos(side)`, `soundVol(false)` and `linearRange(min, max + 1)`; pitch = player speed. `drop()` stops the sound
  for both sides.
- `SourceWrapper extends Channel`: `linearRange` (absolute position, `AL_LINEAR_DISTANCE_CLAMPED`, mono sinks only),
  `headLocked` (relative, no attenuation, keeps every channel); ⚠ `AL_SOURCE_SPATIALIZE_SOFT` stays at its AUTO default
  on purpose: mono sinks are positioned and a plain stereo source is not; `stop()` means "drop", every ownership call is a no-op so Minecraft never
  starts, feeds or deletes the source. ⚠ Do not "simplify" this shape: `SFXEngine` is sealed and `Library.releaseChannel`
  throws on foreign channels.

### `VideoScreen` and `VideoOverlay` (`client/video`, from WaterVision 0.1)
- Both open their own player (`PlayerAPI.player(mrl, glEngine(gameThread, client), alEngine())`, plain audio, no repeat)
  from `PlayerAPI.mrl(url)` once the MRL loads; a failed or `BLOCKED` MRL, a null player or a player `error()` shows the
  reason in the action bar (`SourceRow.blocked` or `waterframes.status.failed.video`). Volume = command volume (overlay
  100) × MASTER slider, rewritten only on change. Media lists of WaterMedia judge the link like any display.
- `VideoScreen` (vanilla `Screen`, `play(VideoPacket)`): the game fades to black (`gameFade`), the player `startPaused` and
  `resume`s once the veil is full and it landed, the picture fades in (`videoFade`), letterboxed or stretched. On
  `ended`/`stopped`/`error`, `Esc` (when `exit`) or a stop packet (`finish()`, pauses on the last frame) both fades run
  backwards and it closes; a second `Esc` closes at once. Fades run on wall milliseconds (`Util.getMillis`), so they
  advance while singleplayer pauses (it is a pause screen, like the alpha). `controls`: Space toggles, arrows ±5 s.
  Vanilla sounds pause in `added()` and resume in `removed()`, which also releases the player. A "Loading..." or
  "Buffering..." line sits in the bottom right corner until the picture shows.
- `VideoOverlay` (static, client thread): `play(OverlayPacket)` replaces the current one, `tick()` (client tick) opens
  and drops the player, `render(graphics)` draws it in the bottom right corner (at most `SIZE` 37.5% of each GUI axis,
  `MARGIN` 8, aspect kept, hidden with F1), `paused(boolean)` follows the pause hooks, `release()` on disconnect. It
  survives dimension changes.
- `VideoScreen.blit` (package-private) draws a WaterMedia GL texture straight with a `POSITION_TEX` quad, no texture
  manager entry; flush the batched fills before it.

## 5. Client UI (`client/ui/**`, `assets/waterframes/ui/**`)

### Conventions
- Documents load via `WaterFrames.asResource("<path>")` from `assets/waterframes/ui/`; ids use `/` (`display/preview`).
  A screen resolves a widget with `this.get(asResource(id))` plus an `instanceof` cast and tolerates null (a pack dropped
  the id). Vars: `registerVar(name, value | supplier)` in the constructor or `@UIVar` methods for hot or composed
  values. Events: `registerUIEvent(name, Runnable | args -> ...)` (`args[1]` is the first payload after the element id),
  `@UIEvent` methods, or public exact-`String` methods resolved by name (`SearchScreen.pick`, `UploadScreen.browse`).
  Element events: `registerEvent("render/resize_x", el -> ...)`.
- Atlas `textures/screen_atlas.png` is 256 px, addressed in 16 px chunks: `gui(x, y[, w, h])`. `constants/icons.ui`
  declares every icon name; `client/ui/Icons.java` duplicates only the chunks Java picks at runtime (volume ladder,
  status badges, signal bars, `ADD`, `SEARCH`, anchor grid). ⚠ Both tables were rebuilt on 2026-11-01 against the
  redrawn atlas; column 7 is empty art-wise (`icon_saturation`, `icon_overlay_alpha`, `icon_video_quality`,
  `icon_audio_quality` draw nothing until art lands). Unnamed art: (3,7) "18+", (12,15) fox, (13,15) swatch.

### `DisplayScreen` (`display`, 300x227)
- `WaterContainerScreen<DisplayMenu>`, built by `MenuScreens` from `(menu, inventory, title)` (NeoForge
  `RegisterMenuScreensEvent`, Fabric `MenuScreens.register` in the client entries) when the server opens the menu;
  `tile` = `menu.tile`. Loads `display.ui` (imports `tabs/sources|render|media|redstone`, `constants/icons`). It closes
  when the menu does: `Esc`, the inventory key with no field focused, a dead player, or the server once
  `DisplayMenu.stillValid` fails.
- Live vars: `loop`, `paused`, `muted`, `reload_ready`, `media_source`, `transport_ready` (`tile.follower() != null`),
  `now_title`/`now_byline` (the on-air `SourceRow`, see `onAir()`), `status_icon`/ `status_tooltip`
  (`SourceRow.statusIcon/describe`), `submit_enabled`/`submit_icon`, `delete_enabled`,
  `resize_x_tooltip`/`resize_y_tooltip`, `shader_mode`, `spatial_audio`, `pos_x`/`pos_y`, `slot_ready` (the display slot
  holds an item or the tag lists any, else the slot hides), every knob as a supplier over `tile.data`.
  `@UIVar`: `time`, `duration`, `loop_tooltip`, `playback_tooltip`, `mute_tooltip`, `submit_tooltip`, `slot_tooltip`
  (empty slot only: `waterframes.gui.source.slot`, how to fill it, plus the tag items, cut after `SLOT_TOOLTIP_ITEMS` 8),
  `audio_pos_tooltip`. Baked: `resizes`, `projects`, `render_behind`, `hide_model`, `max_*`, `emblem_item`,
  `emblem_name`.
- Events: `toggleLoop`, `togglePlayback`, `toggleMute`, `stop`, `rewind`/`fastForward` (`tile.skip(±SKIP_MS)`), `reload`,
  `mute(args)`, `shaderMode(args)`, `spatialAudio(args)`, `submit`, `upload`, `deleteSource`, `select(args)`,
  `remove(args)`, `moveEntry(args)`, `seek(args)`, `skip(args)`, `commit` (`@UIEvent`, flushes), `openUri(id, key)`
  (`@UIEvent`, http/https behind `ConfirmLinkScreen`), element events `render/resize_x|y`.
- Resolved in `build()`: `display/tabs`, `display/preview` (`UIMediaPlayer`, re-wrapped to `tile.follower()` every tick),
  `render/width|height` (`Stepper`), `render/position` (`AnchorPicker`), the render and media sliders, the render
  switches, `media/audio_offset`, `sources/url` (`UrlField`), `sources/list` (`ParentList`).
- Working playlist: `playlist` (copy of the tile's), `active` (pick that goes on air), `selectedEntry`, `models`
  (`Entry -> SourceRow`, stable per key, pruned by `refresh()`), counter tokens (`"r<n>"`, baked as the row `key`),
  `refresh()` (submit + prune + faces), `expand()` (a media alone on source 0 grows its sub-sources, never mid-drag),
  `play(target)` (writes `tile.data` optimistically, sends the list, flushes), `adopt()` (the tile wins: when the working
  list still differs from the tile a second after the last send, and no drag is running, it is replaced and `active`
  cleared), `flush()` (list packet when changed, then the `Patch`; `active(true)` only when the url actually changed, so
  a knob turn on a switched off display leaves it off), `listSent` (tick stamp of the last list send), `loose` (a
  `SourceRow` for an on-air url without a playlist entry, kept out of `models`).
- ⚠ `closed()` flushes once more and `tick()` closes the screen when the tile is removed (`flush` returns early then).
- ↪ Templated list pattern: `ParentList` + `RowBinder` with baked tokens from `baked(key)` and a stable `model(key)`.

### `SourceRow`, `UrlField`, `AnchorPicker`, `ScreenWidgets`
- `SourceRow(tile, entry)`: one model per playlist entry, resolves its MRL once, memoizes title/byline/duration/
  thumbnail on the `Source`/`Metadata` references (`@UIVar title|byline|duration_text|thumbnail`), `sourceCount()`,
  `missing()`; static `statusIcon`/`describe` feed the transport badge (keep both switches in sync).
- `UrlField extends InputText` (tag `UrlField`): `url()`, `valid()` (a link with an authority, a `file:` link or an
  existing file of this machine whose MRL is FETCHING or loaded), `settle()` (judges at once, used by submit), tooltip
  explains empty, media WaterMedia blocked, a missing permission (`url.tooltip.no_permission`) or media only admins
  may set (`url.tooltip.local_path`); the last two are also the server's refusal.
  ⚠ `PlayerAPI.mrl` is a fetch job per text: `ask()` runs once per text, after it rested `SETTLE_TICKS` (10) or at once
  for a paste (`PASTE_SIZE`, 8 or more characters changed in one tick); links go through `PlayerAPI.mrl(URI)`, a path is looked up on disk once
  and a share path (`\\`, `//`) never (it would freeze the game waiting for its server; write it as `file://server/share`).
- `AnchorPicker`: 3x3 anchor grid painted from `POS_BASE`/`POS_ICON`; props `x`/`y` bake position names, events
  `onValueChange`/`onValueCommit` carry `x().name(), y().name()`.
- `ScreenWidgets.register()` registers both tags in `UIRegistry` at client setup (`UrlField` inherits `InputText`).

### `RemoteScreen` (`remote`, 90x210), `SearchScreen` (`dialogs/search`), `UploadScreen` (`dialogs/upload`)
- Remote: vars `in_range`, `move_ready`, `channel_ready`, `mute_icon`, `@UIVar signal_icon`; events `power`, `mute`,
  `arrowUp|Down|Left|Right|Center`, `reload`, `play`, `pause`, `stop`, `volumeUp|Down`, `channelUp|Down`, `rewind`,
  `fastForward`. Closes when the tile is removed.
- Search: `search/query`, `search/notice`, `search/results` (`ParentList` of `dialogs/search_result`); `search` event,
  `pick(id, key)` by name; `PlatformAPI.search` drained on tick. Upload: `upload/path|progress|browse|confirm|error|notice`,
  browse through `TinyFileDialogs` on a daemon thread, `NetworkAPI.upload`, result handed to `DisplayScreen.append`; a
  failure swaps the entry row (`entry_visible`) for the wrapped `upload/error` text (`error_visible`, whole in its tooltip).
  `NetworkAPI.serverEnabled()` is asked when the dialog opens and on every tick until it answers: meanwhile
  `upload/notice` shows (`notice_visible`) and confirm stays off, and after `PROBE_TICKS` (40) the notice names the
  file server unreachable with the address asked in its tooltip.

### Documents
- `display.ui`: the live screen. `ParentTab display/tabs` over the transport band `display/transport` (loop, playback,
  stop, `SeekBar`, reload, status `Icon`), plus `ItemIcon display/emblem` outside the right edge.
- `display_preview.ui`: the variant with a 120 px player pane on the right (`MediaPlayer display/preview`, now-playing
  `Text`s, `SeekBar`, a 4x2 `Grid` keypad). Loaded by nothing since `ef468aa`.
- `remote.ui`, `tabs/sources.ui` (url row, `ParentList sources/list` of `widgets/source_entry`, footer with copy and
  delete buttons and the read only display slot `sources/slot` (`ItemSlot` 0)),
  `tabs/render.ui` (size steppers with ratio buttons, sliders, anchor picker, switches), `tabs/media.ui` (thumbnail,
  volume sliders, mute, `media/spatial_audio` switch, audio position, disabled placeholders), `tabs/redstone.ui` (static),
  `dialogs/search.ui`, `dialogs/search_result.ui`, `dialogs/upload.ui`, `widgets/source_entry.ui` (`dragThumbId=grip`,
  `onRightClick=openUri(key)`), `constants/icons.ui`, `themes/waterui.ui.json` (default), `themes/minecraft.ui.json`.
- `notas/UI-OUTSPEC.md` records what the player pane added beyond `notas/UI-SPEC.md` (badge overlay, `ToggleButton` iconOn
  semantics, host contract, proposals such as `textAlign` and audio track selection).

## 6. WaterUI toolkit (`me.srrapero720.waterui`)

### Invariants
- No code reference to `waterframes` (comments only). Hosts use `UIRegistry`, `UIHost`, `@UIVar`, `@UIEvent`; host code
  never calls `UIBuilder` directly, the screen inflates on `init()` and every re-init.
- ⚠ Package cycles exist (`core.DebugOverlay` → `widget`/`layout`, `layout.ParentList` → `format`, `format` → `layout`/
  `screen`/`widget`/`theme`).

### `core`
- `Element` (abstract, `draw` is the only abstract hook): sizing `FILL`/`CONTAIN`/px per axis, `weight`, measure hooks
  `prefContent*`/`minContent*`/`maxContent*` with a flag-gated memo, `dirty()` (walks up to `queueReflow`), insets
  `border`/`padding`/`margin` (only CONTAIN adds them), `anchor` (free space) vs `alignMask` (flow cross axis),
  `visible` (leaves layout) vs `hidden` (keeps room), `enabled`, `scale`, `elevation`, `theme()` (own or inherited,
  orphan → `Theme.ERROR`), `face(Drawable)`/`outline(Drawable)` pins, `tooltip(list | supplier)` read on hover, pointer
  listeners (`onClick` … `onFileDrop`), routed entries `press/release/move/wheel/focusChange` (final) over widget hooks
  `mouseDown/mouseUp/mouseMove/scroll/keyDown/charTyped/focusable`, `thumb(DragThumb)`, `tick()`, `dispose()`,
  `ownsResources()`. ⚠ `press()` still reaches `mouseDown` when disabled: widgets self-gate. Disabled overlay paints only
  on a non-NONE face.
- `AbstractParent`: `children`, `add/remove/clear` (no dispose), `reorder`, `get(ResourceLocation)` (direct children
  first), `pick`, `shown()`, static `placeFree`. ⚠ `add()` does not detach from a previous parent.
- `Anchor` bitmask (`START/END/CENTER_H/STRETCH_H/TOP/BOTTOM/CENTER_V/STRETCH_V`; spec LEFT/RIGHT map to START/END),
  `Spacing(top, right, bottom, left)` (`{h, v}` is horizontal first), `Rect`, `PointerEvents` (lazy listener bag,
  double click 250 ms, long press 500 ms), `DragThumb` (grab/slide/drop/tap, 4 px threshold, call `reset()` after a
  rebuild), `Cursors` (ARROW/GRAB/GRABBING, `claim` per frame, `frame()` sweep), `DebugOverlay` (F3+W inspector).

### `layout`
- `ParentLinear` ("Parent"): `orientation`, `spacing` (2), `alignChildren`, `justify`, `scrollX/Y` (children laid out at
  preferred size, scissored viewport, themed scrollbar, wheel 10 px per step), `focus(child)`. Leftover shared by weight
  among FILL children, oversize shrinks the largest. ⚠ An emptied scroll list keeps its stale range until the next layout.
- `FrameLayout` ("Frame"): every child anchored in the same rectangle, preferred size = largest child.
- `Grid`: `columns` (min 1), `rows` (grows), `spacing`, `justify`; cell width = (box - gaps) / columns, row height = the
  tallest cell, children anchored inside cells, `Blank` skips a cell. No spans.
- `Justify {START, CENTER, END, BETWEEN}`: `offset(leftover)`, `gap(budget, step, gaps)`.
- `ParentList` (not a container): `entry(path)` template compiled once on the first `submit` (`UILoader.document` +
  `UIContract.skeleton`; a broken template latches one red row), `binder(RowBinder)` (`baked(key)`, `model(key)`),
  `eventHost`, `groupBy`, `reorder(MOVE | SWAP)`, `dragOut`, `onListMove/onListSwap/onListDelete`. Key diff: new keys
  inflate (`UIBuilder.inflateRow`), dropped keys dispose, survivors move. `rows()`/`rows(RowStore)` hand the host-owned
  store across re-inits. `row(key)`, `row(index)`, `order()`, `selected(key)`, `playing(key)`, `dragging()`, `swap`,
  `delete`. `get(ResourceLocation)` returns null by design; template ids resolve through `ListRow.element(String)`.
  Integrated drag from `dragThumbId` with live gap relocation, edge auto-scroll and block moves. Rows outside the
  viewport plus 32 px are not ticked. `ListRow` paints dragging → accent, playing → selection, else field.
  ⚠ A row that fails to build leaks its inflated disposables until the store is disposed; `submit` is O(n²) on large lists.

### `format`
- Pipeline: `UILoader` (reload listener; clears atlases, themes and `DOCUMENTS`, parses `ui/**/*.ui`, loads
  `ui/themes/*.ui.json`, rebuilds an open `WaterScreen`) → `UILexer.tokenize` → `UIParser.parse` (strict order theme,
  imports, decls, root, tree; values are the sealed `UIValue` tree `Num/Hex/Str/Id/Tuple/Call/Flags`, first-defined
  wins) → `UIContract.build(doc, host)` or `skeleton(doc)` + `of(skeleton, source, host)` (importer wins, same name with
  another type is an error, cycle guard, `validateJava`) → `UIBuilder.inflate(ui, root, host, vars)` (theme via
  `UIThemes.resolve`, `applyRoot`, `outsideAnchor` → `screen.outside`, depth-first `build`, `buildImport`,
  `buildTabs`, `applyProps` pass 1 props and live bindings, pass 2 events, `error()` appends a red `Text` and logs
  file:line).
- `UIContract.resolve(name)`: memo → alias error → undeclared error → LIVE error → host map (`checkType`) → inline
  default (`loadAtlas`, atlas calls). Typed getters `size`, `intValue` … `component`, `icon`, `icons`, `item`, `spacing`,
  `color`, `eventArg`, `docPath`, `interpolate` (`{name}` for baked vars only).
- `UIValues`: pure decoders (`color`, `number`, `spacing`, `anchorMask`, `outsideAnchor`, `alignMask`, `orientation`,
  `justify`, `format`). `DataContext`: one per screen (dialogs own theirs); direct suppliers `boolOr/numberOr/
  stringOr/iconOr`, ticked `enabled/visible/component`, `tooltip(element, name)`, `require(name, types...)`.
  ⚠ A live `component` is a literal, `translatable:` is ignored (lags spec §4).
- `UIEvents.resolve(host, name, baked, file, line)` → `Handler`: registered store handler → `@UIEvent` → exact-arity
  all-`String` → narrowest wider → varargs; missing handler logs ERROR and no-ops. `UIBindings` reads the runtime
  `@UIVar`/`@UIEvent` annotations of a host class the first time it is queried (cached per class, superclasses walked);
  no loader scan.
- `UIAtlases.load("[ns:]path", defaultNs)`: `textures/<path>` as `.png` then `.webp`, side from `NativeImage`
  (non-square or not divisible by 16 → 256 with a WARN), `Atlas.icon(cx, cy, w, h)`; no bounds check on chunk indices.
- `UIThemeLoader`/`UIThemes`: Gson themes, a Drawable is the first recognised key `color`/`icon`/`sprite`; missing
  slots default, a malformed drawable fails the theme to `Theme.ERROR`; undeclared theme → silent `WATERUI`.
- `UIRegistry`: `register(tag, factory, container[, parentTag])`, `property`, `event` (per tag or generic), `binding`;
  lookups walk the parent chain then the generic map; `RESERVED` generic properties (`id`, `width`, … `scrollY`) are
  duplicated by hand from `UIBuilder.applyGeneric`, keep both in sync. Core tags: `Parent`, `Grid`, `Frame`,
  `ParentList`, `ParentTab`, `ComboButton`, `Text`, `Button`, `ToggleButton`, `StateButton`, `TabButton`, `Icon`,
  `ItemIcon`, `ItemSlot`, `PlayerHead`, `Switch`, `Slider`, `Stepper`, `ProgressBar`, `SeekBar`, `InputText`, `Thumbnail`,
  `MediaPlayer`, `Blank`, `Spacer`, `Dropdown` (`options` tuple | live `List`, `enum` class name loaded without
  init, `selected` int | live number, `placeholder`, `textScale`; `onSelect` index). `DataContext.listOr` serves
  live `List<?>` vars (tooltips use `componentsOr`).
- `UIHost`: `uiStore()` plus default sugar `registerVar(key, boolean|long|double|Object|Supplier)`,
  `registerUIEvent(key, Handler|Runnable)`, `registerEvent(id, Consumer<Element>)`. `Store.baked()` snapshots the
  dynamics overlaid by constants on every inflate. ⚠ `baked()` swallows supplier throwables.

### `widget`
- Live cadence: draw-time `Button.source`, `ToggleButton.value`, `IconView.source`, `Switch.source`, `ProgressBar`/
  `SeekBar` suppliers; tick-time `Thumbnail.source(Supplier)` and the `DataContext` evaluators; push-only `Text`,
  `InputText`, `Slider`, `Stepper`, `ItemIcon`, `PlayerHead`, `UIMediaPlayer.source`.
- `Button` (`repeat(delay, interval)` re-fires while physically held; icon buttons are 20 px), `ToggleButton` (`iconOn`
  shows when `value` is true, the click flips nothing: the host flips its own state), `StateButton` (cycles `states`,
  `onChange(index)`), `Tab`/`ParentTab` (18 px strip over a `FrameLayout` body, `active(int)` silent, `indexOf(id)`,
  `onChange` click-only; `onActivate` never fires for the initial tab), `ComboButton` (fused `Button` segments, spacing
  forced to 0), `Text` (`text`, `color`, `textScale`, `ellipsize`, `lines`, wrap cache; equal text returns early),
  `Dropdown implements Popup` (fixed/enum/supplier options pulled once per tick into `shown`, draw-time `selected`
  supplier, list opens through `openPopup(this)`: 8 rows, wheel scroll, flips above when no room below, closes on
  outside press/Esc/tab switch/disable/dialog/dispose; lists are painted in screen space from `bounds`, so no scaled
  ancestors), `Switch` (`value`, `source`, `onToggle`; with a source the knob follows the source only), `Slider` (`range`,
  `value`, `stepped`, `icon`, `onChange` per move, `onCommit` on release; right click opens an `InputNumber` editor),
  `Stepper` (`InputNumber` + 9 px `+`/`-` column; `onChange`/`onCommit` also fire for code-driven writes), `InputText`
  (vanilla `EditBox`; `onChange`, `onSubmit`, `onCommit` on blur or Enter when changed since focus), `InputNumber`,
  `ValueFormat` (`RAW`, `PERCENT`, `RAW_PERCENT`, `ANGLE`, `BLOCKS`, `BLOCKS_DECIMAL`, `DURATION`; statics `decimal`,
  `timestamp`), `ProgressBar`/`SeekBar` (suppliers read every draw; `onSeekStart/onSeek/onSeekEnd/onScroll`; press needs
  `max > 0`), `IconView` (tag `Icon`), `ItemIcon` (`flipX` one-way), `ItemSlot` (`slot` index in `menu.slots`, NESTED face
  with padding 0 = vanilla 18 px cell, painted by its `WaterContainerScreen`, an empty frame in any other screen; its own
  tooltip only over an empty slot; a bad index logs ERROR once), `PlayerHead` (live `PlayerInfo`), `Spacer`, `Blank`.
  ⚠ `ItemIcon.ITEM_SINK` (-134): vanilla lifts GUI items 150 depth units, past the 100 between layers, so `ItemIcon`
  and `ItemSlot` sink them into their own layer (else they pierce a dialog and its veil).
- `Thumbnail`: owns a WaterMedia player and GL engine, no SFX, http/https only, `repeat(true)`, upload capped to the box
  at gui scale, `onLoad` (first texture frame, inside `draw`) and `onError` once. `UIMediaPlayer`: wrap (never capped,
  never released) or own (exclusive GFX + SFX, audible). Both draw letterboxed through `MediaTexture` (package-private
  registration of the player's GL id under `WaterUI.id(prefix + id)`, swap-aware, frees only its own). Class-load probe
  keeps every WaterMedia type inside the nested `Media` so the toolkit loads without it.

### `theme` and `screen`
- `Theme` record: palette drawables (`text`, `textDisabled`, `accent`, `accentBorder`, `disabledOverlay`, `field`,
  `fieldHover`, `selection`, `danger`, `dangerBorder`), roles `panel`/`clickable`/`nested`/`bar` (`ElementTheme`),
  sub-themes `toggle` (`SwitchTheme`), `slider`, `progress`, `scroll`; presets `WATERUI` and `ERROR` (⚠ the spec's
  `MINECRAFT` preset exists only as `themes/minecraft.ui.json`). `Face {NONE, BAR, NESTED, CLICKABLE, PANEL}`.
  Drawables: `Color`, `Icon` (`drawSquared`, `drawExact`), `Sprite` (nine-slice), `ThemeRole` (live resolve).
  ⚠ `Palette.argb` truncates alpha (`0.5f` → 127). ⚠ `panel` must be non-null (selected tab and `EDGE` frame read it).
- `WaterScreen extends Screen implements UIHost`: `(id, width, height)` or `(id, title, width, height)`; `init()` (also on resize) clears, inflates,
  calls `build()`, re-inflates open dialogs, queues a reflow. Dialog stack (`openDialog`, `closeDialog`, `topDialog`),
  dimming under the top dialog, elevation per layer, pointer capture with other buttons swallowed, stale captures
  released on tick against GLFW's physical button state, `onFilesDrop`, `get(ResourceLocation)` (root then outside),
  hooks `closed()`, `afterReflow()`, `afterRender`, `pickExtra`; `removed()` disposes everything and resets cursors.
  Popup layer (`core/Popup`): one at a time via `popup(Popup)`/`closePopup(Popup)`, reached from any element through
  `Element.openPopup/closePopup` bubbling like `floatDragged`; painted after the dialogs at `LAYER_DEPTH * (dialogs + 1)`,
  lower layers get the fake cursor and no tooltips, presses go to it first (unclaimed → close + consume), Esc closes it,
  `init`/`openDialog`/`removed` close it. Protected `hovered(x, y)` (element under the cursor on the layer owning the
  pointer: top dialog, else outside, `pickExtra`, root; null under a popup; the tooltip pass uses it), `focused()`,
  `floatDepth()` (over every layer: the dragged copy, a carried stack).
  ⚠ `clear()` does not dispose code-added media widgets; only builder-registered disposables are freed on re-init.
- `Panel extends ParentLinear` (PANEL face, `edgeFrame()`, `disposable`, `disposeInflated`, `filesDropped`), `Dialog
  extends Panel implements UIHost` (own `DataContext`, `init()`, `closed()`, `closeable()`, `close()`), `ScreenStack`
  (layer host).
- `WaterContainerScreen<M extends AbstractContainerMenu> extends WaterScreen implements MenuAccess<M>`, the container
  screen type (`notas/UI-OUTSPEC.md` §7): `(id, width, height, menu, inventory, title)`, the host registers it per `MenuType`
  in `MenuScreens`. Ports vanilla `AbstractContainerScreen` click logic (pick up, split, shift move, quick craft spread,
  double click collect, hotbar and offhand swap, drop, creative clone, throw outside) minus touchscreen mode. Widgets
  get every press first; a press none took (`super.mouseClicked` false, no dialog or popup) belongs to the slots and
  `slotButton` keeps its drag and release. `slotAt` = the enabled `ItemSlot` from `hovered()`; "outside" = off the root
  panel and every element. `slotClicked` (protected) → `gameMode.handleInventoryMouseClick`; `paintSlot` (public, called
  by `ItemSlot`) paints item, decorations, empty silhouette and spread previews. The carried stack draws at
  `floatDepth()`, the hovered item tooltip after the layers. `onClose` → `player.closeContainer()`, `removed` →
  `menu.removed`. Checked in game on both loaders on 2026-12-15 with an interactive slot (pick up, place, shift move
  both ways, number key swap, refused items, empty slot tooltip). `DisplayScreen` is its one user, now over a read only
  slot.

## 7. Audio: sinks and tracks
- WaterMedia gives every spatial `ALEngine` sinks:
  `player.sinks()` (primary first), `player.addSink(ALEngine.Mix)` (`MONO`, `LEFT`, `RIGHT`), `Sink.source()/mix(Mix)/
  spatialAudio()/release()`. Every sink queues the same buffers and plays in step; the host adopts the source id but never
  plays, queues or deletes it (`SourceWrapper` fits). Surround is folded to stereo by FFmpeg.
- WaterFrames uses two sinks per display in 3D (left and right picture edges), none with plain audio. ↪ A Speaker block is one more
  `addSink(mix)` registered as its own `DisplaySound` at the speaker's position and `sink.release()` when it goes.
- Audio tracks: `player.audioTracks()`, `audioTrack()`, `audioTrack(AudioTrack)` (hot switch, viewer-local) and
  `audioLanguage(bcp47)`; priority is explicit pick > language preference > original/default > first. The Media tab's
  `media/audio_track` button cycles the tracks (`nextAudioTrack`, tooltip `audio_track_tooltip`).
- ⚠ Not yet validated in game by WaterMedia itself (their PENDING H16); WaterFrames only checked that a stereo video
  registers without OpenAL errors.

## 8. Loader layer (`common/.../platform`, `neoforge/**`, `fabric/**`)

### `Platform` and `Permission` (common)
- `Platform` (interface): the only door from common code into a loader. `Platform.INSTANCE` comes from `ServiceLoader`
  over `META-INF/services/me.srrapero720.waterframes.platform.Platform` (one per loader module). Members: `name()`,
  `installed(modId)`, `version(modId)`, `register(registryKey, name, factory)` (`Supplier` holder), `payload(type, codec,
  Flow, handler)`, `toPlayer`, `toChunk`, `toServer` (client only), `permission(ServerPlayer, Permission)`,
  `menuType(MenuFactory)` (a menu type whose client copy is built from a `BlockPos`: NeoForge `IMenuTypeExtension`,
  Fabric `ExtendedScreenHandlerType` over `BlockPos.STREAM_CODEC`), `openMenu(ServerPlayer, MenuProvider, BlockPos)`
  (NeoForge `openMenu(provider, pos)`, Fabric wraps the provider in an `ExtendedScreenHandlerFactory`). `Flow`:
  `CLIENTBOUND`, `SERVERBOUND`, `BIDIRECTIONAL` (`clientbound()`/`serverbound()`). ⚠ No side query on purpose: side
  decisions belong to the loader entry points, never to a runtime check in common code.
- `Permission` (enum): `node`, `granted` (default answer), `title`, `description` for the eight nodes.
- ↪ Something new from a loader: add one `Platform` member and implement it in both platforms. A loader event that
  common code reacts to: a common static method plus one listener line in each loader entry.

### Side safety without `@OnlyIn` / `EnvType`
- Client-only classes: `WaterFramesClient`, `client/**`, `waterui/**` and the loader client entries. Only the loader
  client entries (`WaterFramesNeoForgeClient`, `WaterUINeoForge`, Fabric `client` entrypoints) reach them, so a dedicated
  server never loads them. Every other class is server-loaded and follows these rules, which rely on the JVM resolving a
  class only when an instruction that needs it runs.
- Client types may appear only in method bodies that never run on a server: the client branches of
  `WaterFramesConfig.isAdmin|canInteractBlock|remote`, `DisplayTile.openRemote`, `WaterFrames.deltaFrames`,
  `DisplayNetwork.onReloadAll|onOpenRemote|onVideo|onOverlay`. There they are only called, read or method-referenced on
  the exact type they are declared with.
- ⚠ Never hand a client object over as a different class type, such as `Screen s = new DisplayScreen(..)` or an
  `IntegratedServer` passed as `MinecraftServer`. The verifier loads both classes to prove the assignment when the class
  links, before any line runs. Interfaces and `Object` are exempt.
- ⚠ Never use a client type in a superclass, interface or `catch` of a server-loaded class. Never use one in a field or
  method signature of a class something reflects over: WaterConfig reads every `@Spec` class field by reflection.
- ↪ Bigger client work goes to a client class through a static call whose descriptor names only shared types:
  `WaterFramesClient.openScreen(DisplayTile, Function<DisplayTile, Screen>)` (erased to `Function`), `registerTexture`,
  `renderers(BiConsumer)`.
- Logical side checks (`level.isClientSide()`, `player instanceof ServerPlayer`) are fine: packet handlers use them, and
  they are not physical side checks.
- ⚠ Check: the dev jars carry the client classes on both loaders (the NeoForge artifact holds `Minecraft.class`, Loom
  runs the merged jar), so a server that boots in dev proves nothing alone. Boot both `runServer` tasks with
  `JAVA_TOOL_OPTIONS=-Xlog:class+load=info:file=<log>` (scratch init script) and grep
  `net.minecraft.client|com.mojang.blaze3d|waterframes.client|waterui`. The 2026-11-05, 2026-11-29 and 2026-12-15 runs
  found nothing except vanilla's own `LanServerPinger` on NeoForge.

### NeoForge (`me.srrapero720.waterframes.neoforge`, `me.srrapero720.waterui.neoforge`)
- `NeoForgePlatform`: built by the ServiceLoader inside the mod constructor; takes the mod bus from `ModList`, keeps one
  `DeferredRegister` per registry (registered on the bus when created), queues payloads for
  `RegisterPayloadHandlersEvent` (`registrar(DisplayNetwork.VERSION)`), registers the `PermissionNode`s on
  `PermissionGatherEvent.Nodes` and answers through `PermissionAPI.getPermission`. `installed`/`version` read
  `FMLLoader.getLoadingModList()` (safe from static initializers).
- `WaterFramesNeoForge` (`@Mod`, takes the mod bus): `WaterFrames.init()`, the `ItemHandler` block capability of the
  five tile types (`InvWrapper`), `PlayerInteractEvent.RightClickBlock` → `DisplayBlock.sneakUse` (a non-`PASS` result
  cancels the event with that result), commands, server `LevelEvent.Unload` → `DisplayTile.close`, `PlayerLoggedInEvent` →
  `WaterFramesConfig.sync`.
- `WaterFramesNeoForgeClient` (`@Mod(dist = CLIENT)`): client setup → `enqueueWork(WaterFramesClient::init)` (setup
  listeners run in parallel across mods; the queue keeps it on the main thread after WaterUI), `RegisterRenderers` →
  `WaterFramesClient.renderers`, `RegisterMenuScreensEvent` → `DisplayScreen::new`, client `LevelEvent.Unload` →
  `DisplayList.release`, `ClientPauseChangeEvent.Post` → `DisplayList.paused` + `VideoOverlay.paused`,
  `ClientPlayerNetworkEvent.LoggingOut` → `WaterFramesConfig.restore` + `VideoOverlay.release`, `ClientTickEvent.Post` →
  `VideoOverlay.tick`, `RenderGuiEvent.Post` → `VideoOverlay.render`.
- `WaterUINeoForge` (`@Mod(value = waterui, dist = CLIENT)`): `enqueueWork(WaterUI::bootstrap)` and the `UILoader`.

### Fabric (`me.srrapero720.waterframes.fabric`, `me.srrapero720.waterui.fabric`)
- `FabricPlatform`: registers on the spot (`Registry.register` into `BuiltInRegistries.REGISTRY.get(key)`), payload types
  in `PayloadTypeRegistry.playS2C/playC2S`, serverbound receivers at once, clientbound ones recorded in `RECEIVERS`
  (`Receiver(type, handler)`) for the client entry; `toChunk` walks `PlayerLookup.tracking`; `permission` = `granted` or
  op level 2 (no Fabric permission API).
- `WaterFramesFabric` (`main`): `WaterFrames.init()`, `UseBlockCallback` → `DisplayBlock.sneakUse`, commands, `ServerWorldEvents.UNLOAD`, `ServerPlayConnectionEvents.JOIN`
  → `WaterFramesConfig.sync`.
- `WaterFramesFabricClient` (`client`): hands `RECEIVERS` to `ClientPlayNetworking`, `WaterFramesClient.init`, renderers
  through `BlockEntityRenderers::register`, `MenuScreens.register` (widened by Fabric API) → `DisplayScreen::new`, pause
  watch on `START_CLIENT_TICK` (`DisplayList` and `VideoOverlay`), `END_CLIENT_TICK` → `VideoOverlay.tick`,
  `HudRenderCallback` → `VideoOverlay.render`, `AFTER_CLIENT_WORLD_CHANGE` and `DISCONNECT` → `DisplayList.release` (+
  `WaterFramesConfig.restore` and `VideoOverlay.release` on disconnect).
- `WaterUIFabric` (`client`, listed first): `WaterUI.bootstrap()` and a `UILoader` subclass implementing
  `IdentifiableResourceReloadListener` (`waterui:documents`) for `ResourceManagerHelper`.
- ⚠ Known Fabric gaps (no API there): redstone dust does not bend into a display, a remote does not drop shields, NeoForge's
  render box culling is replaced by global rendering, and the permission API falls back to op levels.

## 9. Mod specification (port reference)

Every feature a player or server owner sees, how it behaves and where it lives. Base: Minecraft 1.21.1 (NeoForge and
Fabric), WaterMedia 3. A port reproduces this list with the same names, keys and behaviour.

| Feature | Behaviour | Implementation |
|---|---|---|
| Display blocks | Frame (any face, resizable, invisible model, both sides), Projector (projects ahead, resizable), TV, Big TV (hung on its back when flipped), TV Box (solid cube, window on the front) | `DisplayCaps` rows, one `DisplayBlock`, one `DisplayTile` (§2) |
| Synced playback | Every viewer sees the same time: the server keeps a clock per display, clients follow its snapshots | `DisplayTile` clock + `MediaSyncPacket` (§2, §3) |
| Playlist | Several media per display, sub-sources of a media, next/previous wrap, owner per entry | `DisplayData` playlist (§2), Sources tab (§5) |
| Display screen | Tabs Sources, Render, Media, Redstone over a transport band (loop, play, stop, seek, reload, status); it closes past the control range | `DisplayScreen` + `display.ui` (§5) |
| Display slot | One item at a time, only items of the `waterframes:display_items` tag (empty by default). Sneak and use the item on the display to put it in, sneak with an empty hand to take it out; hoppers and pipes also fill and empty it; dropped when the block breaks. The Sources tab shows it read only with the item tooltip, hidden while the tag lists nothing and the slot is empty | `DisplayBlock.sneakUse`, `DisplayTile` (`Container`), `DisplayMenu` (§2), `tabs/sources.ui` (§5) |
| Render settings | Size and anchor, rotation, alpha, brightness, render distance, projection distance, flips, both sides | `DisplayData` keys, Render tab |
| Audio | Volume and range, mute, 3D stereo pair at the picture edges or plain head-locked sound, audio position (block, projection, centre), audio track and video quality pickers | `Display`, `DisplaySound`, `SourceWrapper` (§4, §7) |
| Remote control | Sneak-use binds a display, use opens the remote screen within range, sneak-use in the air unbinds; buttons for power, mute, volume, channel, seek, playback | `RemoteControl`, `RemoteScreen` (§3, §5) |
| Redstone | Power pauses (rising edge) and resumes (falling edge), master mode, comparator output over the media time, light while playing | `DisplayBlock`, `DisplayTile.tick` (§2) |
| Upload and search | Upload a local file to the WaterMedia file server, search media of a platform | `UploadScreen`, `SearchScreen` (§5) |
| Singleplayer pause | The pause menu freezes every display clock and resumes exactly those | `DisplayTile.holdSessions`, `DisplayList.paused` (§2, §4) |
| Reach | Far displays decode nothing and call no site | `Display.reaches` (§2, §4) |
| Commands | `/waterframes edit\|audit\|give\|reload_all` | `WaterFramesCommand` (§3) |
| Video commands | `/playvideo` plays a link over the whole screen of the targets with fades, `/playoverlay` in a HUD corner, `/stopvideo` and `/stopoverlay` end them; operators and command blocks only, WaterVision 0.1 syntax | `WaterFramesCommand`, `VideoScreen`, `VideoOverlay` (§3, §4) |
| Config and permissions | Server and client specs, server values synced to clients, permission nodes or op levels | `WaterFramesConfig`, `Permission` (§3, §8) |
| Compat | Sable sub-levels and Valkyrien Skies ships measure distances in world space | `SableCompat`, `VSCompat` (§3) |
| Items and data | Creative tab with every display and the remote, crafting recipes, loot tables, mineable tags | `WaterFrames` registry, `data/waterframes` (§1, §3) |
