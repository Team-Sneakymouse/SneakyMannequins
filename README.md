# SneakyMannequins

A Paper 26.2 plugin that renders fully interactive mannequin previews built from per-pixel text displays. Players can walk up to a mannequin, browse a holographic HUD, and customise a live 3D skin preview assembled on the server from configurable layers. This plugin uses the [SneakyHolos](../SneakyHolos) library for interaction and UI management.

## Features

### Per-Pixel Skin Rendering
Each mannequin is drawn with individual `TextDisplay` entities — one per visible pixel — positioned and coloured to recreate all faces of the Minecraft player model. Only changed pixels are updated when selections change, keeping network traffic minimal.

### Layered Skin Composition
Skins are composed from stacked PNG layers (body, pants, shirt, hair, etc.) configured in `config.yml`. Each layer can have multiple part options (e.g. several hairstyles) and supports two independent colour channels derived automatically from the source artwork.

### Colour Masking & Tinting
When a layer PNG is loaded, the plugin analyses its pixels and splits them into two colour channels using configurable clustering strategies:
- **HSB** — k-means in hue/saturation/brightness (default, best all-rounder)
- **HUE** — largest hue gap (fast, works well when colours are clearly different hues)
- **RGB** — k-means in Euclidean RGB space

Each channel can be tinted independently from a colour palette (see [Palettes](#palettes)). Tinting preserves the original luminance and colour variance of the artwork, so shading detail is maintained.

### Holographic HUD (via SneakyHolos)
When a player approaches a mannequin, a virtual control panel spawns as packet-only `TextDisplay` entities. This HUD is managed by the **SneakyHolos** library, which provides zero-raycast click detection via virtual per-player `Interaction` entities.

**Buttons:**

| Left column | Right column |
|---|---|
| Model (classic / slim) | Layer |
| Pose | Part |
| Random *(placeholder)* | Channel |
| | Color |

A status line at the top shows the last action taken.

**Left-click** cycles forward; **right-click** cycles backward. The Part and Color buttons have an "active mode" — click once to activate, then click anywhere on the Interaction entity to cycle through options.

### Item-drop protection
All players are prevented from dropping items within `max(controls.interact-radius, 0.5) + 2` blocks of any tracked mannequin (7 blocks by default). The boundary is inclusive and spherical, measured from the player's location to the mannequin origin in the same world, regardless of facing or active controls. Existing remask/ETF Q-key controls still run first. Paper restores cancelled drops; the guard does not move inventory items or remove dropped entities.

### Configurable HUD Appearance
Every button's text (with full [MiniMessage](https://docs.advntr.dev/minimessage/format.html) support), translation, line width, and background colours (default & highlighted) are configurable in `config.yml`. An optional `ItemDisplay` frame can be enabled as a backdrop art asset behind the buttons.

### Outfit maker (`/mannequin item`)
Players can mint a portable **outfit item** from the session UID hidden in their current skin texture (same decode path as `/mannequin debug checkskin`). The GUI is defined under **`outfit-item-gui`** in `config.yml`: slots, corner decoration, icon/name buttons, and the icon picker (title, decoration slot, optional **`icon-picker-nav-prev`** / **`icon-picker-nav-next`** item blocks with full item-model / legacy custom-model-data support, or simple `buttons.icon-picker-*-material` fallbacks).

The finished stack is a SneakyItems magic item (`item-sneakymannequins-outfit`, PDC namespace `magicspells`); per-copy outfit uid, name, lore, and look stay on the stack. Tuned under **`outfit-item-gui.outfit-item`**: configurable **name** prefix (legacy `&` / MiniMessage via TextUtility), **default display name**, **lore-line-prefix** on auto-generated layer summary lines and the preview footer, **`extra-lore-before`** / **`extra-lore-after`** (full lines each), and **`extra-persistent-data`** as a map or list of single-key maps using full **`namespace:key`** strings (values stored as string PDC; SneakyMannequins then writes its own keys so duplicates are overwritten safely).

### PlaceholderAPI (optional)
When [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI) is installed, SneakyMannequins registers **`%sneakymannequins_skin_session_uid%`** (aliases: `skin_session_uid`, `skin-session-uid`). It returns the session UID read from the player’s skin image, using the same pipeline as **`/mannequin debug checkskin`**. The skin download runs **asynchronously**; the expansion returns a **pending** string (see **`placeholders.skin-session-uid-pending`**) until the first decode for that texture **URL** finishes. Results are cached by **texture URL** (Mojang URLs are immutable for that asset) and kept until **plugin unload**.

### Command Triggers
Server admins can attach console commands to mannequin events — hover, click, part-change (per-layer), and color-change. Placeholders like `{player}`, `{part}`, `{color}`, `{color_r}/{color_g}/{color_b}`, and `{x}/{y}/{z}` are substituted automatically. The defaults ship with themed sounds and coloured particle effects.

### Palettes
Colour palettes come from two sources, merged each time the layers load (and on `/mannequin reload`):

- **`layers.palettes` in `config.yml`**: the palettes Mannequins ships with, so it works on its own. Each palette is a map of colour names to hex values (`earth: {mud: "3D2B1F", ...}`); the older unnamed list format (`earth: ["3D2B1F", ...]`) still loads.
- **SneakyColours** (an optional plugin): when it is installed and enabled, all of its palettes are added, along with its own idea of who has which palette unlocked.

**When both define an id, SneakyColours wins.** Mannequins logs one warning per reload naming such ids; the `layers.palettes` copies are ignored and can be removed from `config.yml`. A server that gets all its palettes from SneakyColours can drop the whole `layers.palettes` section.

Mannequins owns **which palettes each skin layer offers and in what order**, through the `palettes-first` / `palettes` / `palettes-last` lists in `layers/definitions.yml` (at default, layer and part level; the most specific level that sets a list wins). The offer is first + middle + last, each palette once, at its first offered place.

- **`default`** is the layer artwork's own colours, not a palette from either source.
- **A plain id** (`- hair`) is free on that layer, even if the palette is locked elsewhere.
- **An id with a permission** (`- {palette: brickton, permission: palette.brickton.region}`) is locked, and what unlocks it depends on where the palette came from:
  - a **SneakyColours** palette is offered to players who have it unlocked in SneakyColours (any one of its unlock permissions; a district palette takes `palette.<id>.region` or `palette.<id>`). The permission written in the definitions file isn't checked; it only marks the ref as locked.
  - a **`config.yml`** palette is offered to players who have the permission written in the definitions file.
- An id that neither source knows is skipped, with one warning per id when the definitions load.
- With no player involved (a bootstrap or randomised look), locked refs are offered.

## Commands

| Command | Description |
|---|---|
| `/mannequin` | Show command help |
| `/mannequin add <world,x,y,z,yaw>` | Spawn a mannequin at a specific location, or at your own location if not specified |
| `/mannequin remove` | Remove the nearest mannequin |
| `/mannequin reload` | Reload config and re-render all mannequins |
| `/mannequin history <player>` | Show the undo history of a player's modifications |
| `/mannequin template <uid> <name> [layer...]` | Create a named template from a player's outfit |
| `/mannequin me upload <layer> <url> [name]` | Upload a custom skin part PNG for your exclusive use |
| `/mannequin me remask <layer> <uuid> <part> [strategy] [channels]` | Re-run colour-channel masking for an uploaded part |
| `/mannequin me delete <layer> <uuid> <part>` | Delete an uploaded part |
| `/mannequin remask <layer> <part> <strategy> [channels]` | Re-run colour-channel masking for a global part |
| `/mannequin item <layer...>` | Open the outfit maker GUI (icon, name, preview) from your skin’s encoded session |
| `/mannequin debug item <layer...>` | Same session resolution as `item`, but add the outfit item to inventory immediately (debug) |
| `/mannequin debug` | Various debug actions. Not intended for everyday use |

Permission nodes: `sneakymannequins.command.mannequin`, plus `sneakymannequins.command.debug.<subcmd>` for debug operations (including `sneakymannequins.command.debug.item` for `/mannequin debug item`, which grants an outfit item without opening the GUI).

## Configuration

The full config lives at `plugins/SneakyMannequins/config.yml` (auto-generated from defaults on first run). Key sections:

- **`plugin`** — debug mode, default skin model, preprocessing/masking settings.
- **`triggers`** — console commands fired on hover, click, part-change, and color-change events.
- **`hud-buttons`** — per-button text (MiniMessage), translation, line-width, background colours.
- **`hud-frame`** — optional `ItemDisplay` backdrop (item, optional `item-model` component id, display context, translation, scale). The old integer `custom-model-data` key is ignored with a warning.
- **`layers.order`** — rendering order (bottom to top).
- **`layers.palettes`** — colour palettes (name → hex), merged with SneakyColours' palettes when it is installed; SneakyColours wins on a shared id. See [Palettes](#palettes).
- **`layers.definitions-file`** — optional path (relative to `plugins/SneakyMannequins/`) to a YAML file containing layer defaults and the `layers:` map (same schema as the old inline `layers.definitions` block: `palettes-first` / `palettes` / `palettes-last`, default `textures`, `brightness-influence`, `saturation-influence`, then `layers` with each part’s `display-name`, `directory`, flags, palette/texture lists, etc.; palette ids come from `layers.palettes` or SneakyColours, see [Palettes](#palettes)). Default installs use `layers/definitions.yml` (shipped in the jar and copied with other `layers/` assets on first run). When this key is set, inline **`layers.definitions`** in `config.yml` is ignored. Remove `definitions-file` and keep a **`layers.definitions`** section only if you prefer everything in one file (upgrades can stay on that layout).
- **`outfit-item-gui`** / **`outfit-item-icons`** — layout and icon list for `/mannequin item`; **`outfit-item`** under the same root controls display name, lore, and extra PDC on minted outfit items.
- **`placeholders`** — PlaceholderAPI skin-session placeholder (`skin-session-uid-pending` while a texture URL is first being fetched).

### Adding Content

Place 64×64 RGBA PNGs in `plugins/SneakyMannequins/layers/<Layer>/`. On load, the plugin will automatically generate `*_mask_1.png` and `*_mask_2.png` colour-channel files alongside each source image. To organize variants (like Slim/Alex and Classic), create a subdirectory for the part and place its image files there.

### Part Metadata

Each skin part directory **must** contain a `metadata.json` file to be loaded as a part (folders without it are ignored). That file stores auto-detected and overridden properties and specialized behaviors (like Entity Texture Features). Dropping a standalone `.png` into a layer folder still works: preprocessing generates the part folder and writes `metadata.json` for you.

| Field | Type | Description |
|---|---|---|
| `displayName` | String | The human-readable name shown in the holographic UI. |
| `internalKey` | String | Unique ID for the part (e.g., used in templates and sessions). |
| `hasArms` | Boolean | `true` if the asset includes 1.8+ skin arm overlays. |
| `isAlex` | Boolean | `true` if the asset is designed for the slim (3-pixel) arm model. |
| `isDress` | Boolean | `true` if this part should trigger the jacket/dress extension. |
| `dressLength` | Int (1-8)| How many pixels to extend the "outer" layer down the legs. |
| `isBlink` | Boolean | `true` if this part contains eye pixels (auto-detected). |
| `blinkStyle` | Int (1-8)| ETF blink animation style (**3**: 1-row, **4**: 2-row, **5**: 4-row). |
| `blinkHeight` | Int (1-8)| Vertical row of the eyes (top to bottom). |
| `blinkEyeColumns` | Array of int | 1-based columns on the **front head face** (width 8) whose pixels are replaced with the eyelid sample when generating the ETF blink strip (e.g. `[3,6]`, `[2,3,6,7]`, `[1,2,3,6,7,8]`). Omitted or empty defaults to `[3, 6]` when `isBlink` is true. |
| `blinkEyelidX` | Int | Absolute skin texture X (0–63) sampled for closed-lid colour. Defaults to column **4** of the face (`11`) when omitted. |
| `blinkEyelidY` | Int | Absolute skin texture Y (0–63) for that sample; defaults to the eye row implied by `blinkHeight` when omitted. |
| `jacketStyle` | Int (1-8)| ETF Choice Box #2 value (1-8) for jacket extension logic. |

The plugin automatically generates this file during the initial scan/upload of a PNG, but you can manually edit it to fine-tune the auto-detection results.

**Interactive ETF (blink mode):** After `/mannequin etf <layer> blink`, use mannequin **left/right click** to change the eye row, **jump / sneak** to cycle blink style (3–5), **swap hand** to cycle eye-width presets (`[3,6]` → `[2,3,6,7]` → `[1,2,3,6,7,8]`), and **drop** (Q) to cycle backwards. Swap and drop are cancelled while in this mode so items are not moved or dropped. Re-run the command with `confirm` to save.

## Development

This module is part of the [HoloUX Workspace](../). In the workspace it uses `implementation(project(":SneakyHolos"))`; standalone builds resolve `io.github.team-sneakymouse:sneakholos` from `https://maven.sneakyrp.com/sneakymouse`. Character Manager integration uses `compileOnly` on `sneakycharactermanager-paper` from the same Maven repo.

Required server plugins: SneakyUtils and SneakyItems. Optional: SneakyColours (extra palettes and unlocks through `SneakyColoursAPI`; only `SneakyColoursProvider` touches its classes, and only while it is enabled), SneakyCharacterManager, PlaceholderAPI.

- **Online Features:** See [README-Docker.md](./README-Docker.md) for webserver setup (required for MineSkin/Online skin previews).
- **Build Library + Plugin:** `./gradlew build` (from workspace root)
- **Run Test Server:** `./gradlew runServer` (from workspace root)
- **Standalone Build:** `./gradlew build` (resolves Holos + CharacterManager from sneakyrp)
- **Entry point:** `com.sneakymannequins.SneakyMannequins`

Versions use `yyyy.MM.dd-<12-character Git hash>` (UTC commit date). The deployable fat JAR is `SneakyMannequins-<version>.jar` (includes shaded runtime deps such as SneakyHolos). The same version is expanded into `paper-plugin.yml`.

## Maven publication

Publishes `io.github.team-sneakymouse:sneakymannequins` (the deployable plugin JAR) to `https://maven.sneakyrp.com/sneakymouse`.

In `~/.gradle/gradle.properties` (or via `ORG_GRADLE_PROJECT_*` env vars):

```properties
sneakyrpUsername=YOUR_UPLOAD_USERNAME
sneakyrpPassword=YOUR_UPLOAD_TOKEN
```

For Reposilite, `sneakyrpUsername` is the token name and `sneakyrpPassword` is its generated secret. Never commit the token.

```bash
./gradlew publishMavenPublicationToSneakyrpRepository
```

GitHub Actions builds and publishes on every push to `main` (Java 25). Credentials come from Infisical (`lords-of-minecraft` / `prod` / `/Maven`) via OIDC. Set `INFISICAL_IDENTITY_ID` and `INFISICAL_DOMAIN` as GitHub Actions secrets for this repository, and allow this repo's `main` branch on the identity's OIDC policy.

## Architecture

```
SneakyMannequins (plugin submodule)
├── commands/         Command registration (Brigadier)
├── integrations/     Optional hooks (e.g. PlaceholderAPI expansion)
├── managers/
│   ├── MannequinManager   Lifecycle, HoloTrigger registration, triggers
│   ├── LayerManager        Layer/option loading, palette offers (config.yml and SneakyColours), colour masking
│   └── MannequinPersistence   Save/load mannequin locations
├── model/            Data classes (Mannequin, SkinSelection, LayerOption, …)
├── render/           PixelProjector (maps 2D skin pixels → 3D world positions)
└── util/             SkinComposer, TextUtility, …
```

Highly visual and interactive logic is delegated to the **SneakyHolos** library.
