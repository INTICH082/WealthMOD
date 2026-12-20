# Changelog

## 1.0.12

Initial public release of **Minecraft Wealth** for Minecraft 1.21.1 (**Fabric** and **NeoForge** at full feature parity).

### Features
- Net-worth calculation across inventory, armor, offhand, ender chest (recursively inside shulker boxes up to depth 8), and a persistent per-world bank balance (`<world>/minecraftwealth/economy.json`).
- **All 1,332 Minecraft 1.21.1 items** included in `default_prices.json` (1,235 priced > 0 using curated values and vanilla recipe propagation; 97 creative/technical blocks and spawn eggs set to 0), plus **drop-in mod price overrides** via `config/minecraftwealth/prices.d/*.json`.
- **Configurable chat commands** via `config/minecraftwealth/commands.json` (and a **Commands** tab in Mod Menu / Cloth Config on Fabric): individually toggle `/wealth`, `/wealth graph`, `/wealth compare`, `/wealth pay`, `/wealth economy`, `/wealth discord`, `/wealth reload`, and `/forbes`.
- **Crisp 2× HiDPI dark-slate Bento GUI** on both **Fabric** and **NeoForge** rendered directly with `java.awt.Graphics2D` (zero external charting libraries, zero LGPL dependencies):
  - Wealth & rank history area chart with gradient fill, dashed horizontal gridlines, compact currency labels (`$1.2K`, `$3.5M`, `$1.1B`), timestamps, and inverted amber rank axis.
  - Circular donut composition chart with per-category color palette, centered total, and aligned legend percentages.
  - Top valuable items card with 3D Minecraft item icons, progress bars, value shares, and full-row tooltips.
  - Scrollable clickable leaderboard GUI (`/forbes`) and head-to-head player comparison screen (`/wealth compare`).
- **Wealth HUD** enabled by default (toggleable via Controls → Minecraft Wealth), styled to match the dashboard palette.
- **Item price tooltips** synchronized live from the server on join and `/wealth reload`.
- **7 wealth milestone advancements** (`$1M` to `$1T`).
- Optional **Discord webhook** notifications when a new #1 player takes the lead (HTTPS validation, HTTP status logging, markdown escaping, `allowed_mentions: { parse: [] }`).
- Optional built-in **HTTP web dashboard** (`/`, `/api/leaderboard`, XSS-safe DOM rendering, GET-only).
- **Open-source extensibility API** (`WealthAPI.registerPrice`, `registerItemValueResolver`, `registerExtraWealthSource`, `WealthChangeCallback` / `WealthChangeEvent`) documented in `MODDING.md`.

### Reliability & Polish Fixes
- Fixed Minecraft 1.21.1 `Screen#render()` background blur affecting `/wealth graph` and `/wealth compare` by moving background blur strictly into `renderBackground(...)` before UI rendering.
- Fixed GPU texture leaks on screen close and window resize (`destroyTexture` / `release` + cleanup in `init()`).
- Fixed `NoClassDefFoundError` when Mod Menu is installed without Cloth Config via lazy class loading (`ClothConfigScreenFactory`).
- Fixed singleplayer world-switching crashes (`RejectedExecutionException`) by storing economy/leaderboard/history per world and recreating executors on server start.
- Fixed XSS vulnerability and executor leak in `WebDashboardServer`.
- Added `Double.isFinite` and self-transfer guards in `EconomyService` and commands.
- Added `BANK` category to `HistoryPoint`, immutable snapshots in `WealthHistoryService`, `JsonParseException` handling, and `ATOMIC_MOVE` fallbacks across all config/storage files.
- Raised custom payload string limits (up to `2,000,000` chars for `PriceTablePayload`) and added `canSend` / `hasChannel` checks with chat fallbacks.
- Prevented offline player history spam (`AutoUpdateService.forget` clears `lastResults`) and `/wealth graph` history spam.
- Added disconnect cleanup for `ClientPriceCache`, `WealthHudState`, `WealthCache`, and `RateLimiter`.
- Fixed NeoForge `DeferredHolder#get()` startup crash, `RegisterCommandsEvent` bus mismatch, `Registries.TRIGGER_TYPE` / `CriterionTrigger<?>` registration, full localization, and full client GUI/HUD/tooltip/networking port.
- Removed `xchart` and `VectorGraphics2D` dependencies (Fabric jar reduced to ~570 KB; NeoForge jar ~520 KB).
- Added 512×512 PNG mod icon, Gradle Wrapper, English metadata, `THIRD_PARTY_NOTICES.md`, and `MODDING.md`.
