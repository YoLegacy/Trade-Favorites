# Trade Favorites (Fabric, client-side, Minecraft 1.21.11)

**Global** villager trade favorites plus "trade all favorites", inspired by (and limited to) Item Scroller's
villager features. Client-only: nothing is installed on the server, nothing is added to Options -> Controls,
and nothing is written over the trade screen except a favorite border + star on favorite trades.

## Build

```bash
# one-time: the Gradle wrapper jar/scripts can't be shipped in a text bundle.
# Either copy gradlew, gradlew.bat and gradle/wrapper/gradle-wrapper.jar from the official
# fabric-example-mod, or (with any local Gradle 9.x):  gradle wrapper --gradle-version 9.2.1
./gradlew build        # -> build/libs/tradefavorites-1.0.0.jar
./gradlew runClient    # dev client (Mod Menu is added to the dev runtime)
```
Java 21 required. Players need Fabric Loader >= 0.18.1 and Fabric API; Mod Menu is optional.

**Mappings:** Yarn `1.21.11+build.4` (1.21.11 is still obfuscated, so Yarn + the remapping `fabric-loom`
plugin, `loom_version=1.14-SNAPSHOT`). Other pinned versions are in `gradle.properties`
(Loader 0.18.4, Fabric API 0.141.3+1.21.11, Mod Menu 17.0.0).

## Controls (all rebindable; raw GLFW, no vanilla KeyBindings)

| Action | Default | Notes |
|---|---|---|
| `modifierToggleVillagerGlobalFavorite` ("Toggle Global Favorite") | Left Ctrl | hover a trade and press it: adds / removes the trade from the global favorites |
| `tradeAllFavorites` | R | trades every in-stock favorite until it runs out of stock or ingredients |
| `openConfigScreen` | K | fallback for players without Mod Menu (outside screens, or inside the trade screen) |

Any key or mouse button works (extra mouse buttons included), also with Ctrl/Shift/Alt combos. In the config screen:
click a binding, then press the input; ESC unbinds; **Reset** restores the default. If Left Ctrl toggles too easily
for you, rebind it to e.g. Middle Click.

A favorite trade gets an aqua border and star, and (optionally) is pinned to the top of the list.

## Files written to `config/tradefavorites/`

* `config.json` - bindings + options, including `packetsPerTick` (0 = instant) and `burstDelayTicks`; both are also in the config screen
* `global_favorites.json` - entries holding both an `outputKey` and a `strictKey`, so changing the match mode never loses favorites
* (an old `villager_favorites.json` from earlier builds is no longer read; you can delete it)

## Architecture

```
TradeFavoritesMod (client entrypoint)
 |- ConfigManager / ModConfig / InputBinding   config.json, raw key+mouse bindings
 |- FavoriteManager + TradeKey                 global favorites: JSON persistence, matching
 |- TradeExecutor                              tick-driven trade-all, vanilla packets only
 |- gui/ConfigScreen + ModMenuIntegration      self-contained settings screen
 '- mixin/
     HandledScreenMixin   render HEAD/TAIL, keyPressed, mouseClicked  (all declared on HandledScreen itself)
                          -> forwards to TradeScreenAccess when the screen is a MerchantScreen
     MerchantScreenMixin  implements TradeScreenAccess: toggle favorite / trade all / open config,
                          pin order + favorite badges
                          @Inject syncRecipeIndex -> display index -> real server index
```
* **Input**: mixins hook `HandledScreen.keyPressed` and `mouseClicked`, so any key / any mouse button (including
  Mouse 4/5) works and a consumed event never reaches vanilla. OS key auto-repeat is swallowed, so holding the
  toggle key doesn't flicker the favorite.
* **Trade identity (`TradeKey`)**: SHA-1 of the canonical JSON that the game's own `ItemStack` codec produces
  (so *every* data component counts - a Mending book never matches Bane of Arthropods). `OUTPUT_AND_ENCHANTMENTS`
  hashes the output only (count ignored); `EXACT_TRADE` hashes base first input + second input + output. The
  *undiscounted* first input is used, so reputation/demand price changes don't break matching.
* **Pinning**: the client's own `TradeOfferList` is stably re-sorted in place (favorites first) so vanilla
  hit-boxes, tooltips and auto-fill all agree. `displayToReal[]` is applied in exactly one place - the
  `SelectMerchantTradeC2SPacket` - so the server only ever sees its own indices. The list is re-snapshotted
  when the server sends a new one (e.g. level-up).
* **Trade all**: select (vanilla `syncRecipeIndex`, which auto-fills inputs on both sides) -> shift-click the result with
  `ClientPlayerInteractionManager.clickSlot` (`QUICK_MOVE`, which repeats the trade), then leftover ingredients are
  shift-clicked back. The client simulates each click exactly like the server, so the next step can run in the same
  tick; the server processes the packets in order. Skips out-of-stock trades, stops when ingredients run out or the
  screen closes. Silent: no chat / action-bar messages.
* **Speed / packet limit**: "Trade Packet Limit" (`packetsPerTick`) is the most packets sent in one tick. The default
  `0` = unlimited = the whole batch in a single tick (instant). If a server kicks you for packet spam, lower it
  (32 / 16 / 8 / 4 / 2 / 1) and/or set "Pause Between Bursts" (`burstDelayTicks`, 20 ticks = 1 second). Each trade
  cycle costs about 2 packets (select + shift-click), however many items the shift-click trades.

## Mixin refmap (fixes "could not find any targets matching 'render' ... No refMap loaded")

Yarn names like `render` only exist at build time; at runtime the game uses Intermediary names
(`method_25394`), and the **refmap** is what translates them. The build now:
* sets `loom.mixin.defaultRefmapName = tradefavorites.refmap.json` and lists it in `tradefavorites.mixins.json`;
* injects only into methods that `HandledScreen` itself declares (`render`, `keyPressed`, `mouseClicked`), because a
  Mixin `@Inject` never matches inherited methods; the one `MerchantScreen` injection left is its private `syncRecipeIndex`;
* runs `verifyRemappedJar` as part of `gradlew build`: it opens the remapped jar and FAILS the build unless the refmap
  is bundled, referenced, and maps every mixin target to `method_XXXX` / `class_XXXX` names.

Manual check (Windows 10+): `tar -tf build\libs\tradefavorites-1.0.0.jar` must list `tradefavorites.refmap.json`, and
`tar -xOf build\libs\tradefavorites-1.0.0.jar tradefavorites.refmap.json` should show `method_...` names.
Make sure you copy the jar from `build/libs` WITHOUT `-dev` / `-sources` in its name.

## Verification status - please read

This bundle was written without a Minecraft toolchain (the sandbox has no network and no Gradle), so
**it has not been compiled against Minecraft or run in a game.** What *was* checked:
the whole source tree parses cleanly with javac, and `InputBinding` / `ModConfig` / `TradeMode` were compiled
and exercised against a GLFW stub. The Minecraft API names were checked against the Yarn javadocs:
`Click` / `AbstractInput` (`button()`, `modifiers()`, `getKeycode()`), `TradeOffer` accessors and `Window.getHandle()`
on **1.21.11**; `MerchantScreen.selectedIndex / indexStartOffset / syncRecipeIndex()` and the
`MerchantScreenHandler` methods only on **older** Yarn javadocs (names unchanged for years, but not re-read for 1.21.11).

If `./gradlew build` fails, look here first (the lines most likely to need a one-word fix):
1. `TradeKey.describe`: `RegistryOps.of(JsonOps.INSTANCE, lookup)`, `ItemStack.CODEC`, `getComponentChanges()`
2. `ConfigScreen`: overrides of `keyReleased(KeyInput)` and `mouseScrolled(double,double,double,double)`; `DrawContext.enableScissor/disableScissor`
3. `RenderCompat`: `DrawContext.fill` / `drawText(TextRenderer, Text, int, int, int, boolean)`
4. `FavoriteManager.scopeKey`: `ServerInfo.address`, `getServer().getSavePath(WorldSavePath.ROOT)`
5. `MerchantScreenMixin`: the `@Shadow` names and the vanilla row geometry constants (5, 17, 88x20, 7 rows)

At runtime, if trade hovering looks off by a few pixels, adjust the `TF_ROW_*` constants.

## Other 1.21.x versions

`fabric.mod.json` pins `minecraft: 1.21.11` on purpose. 1.21.9 changed GUI input to the `Click` / `KeyInput`
records and 1.21.6 reworked `DrawContext`, so one jar cannot span 1.21.0-1.21.11. Version-sensitive code is
isolated in `compat/InputCompat`, `compat/RenderCompat`, and these signatures: `HandledScreenMixin.keyPressed`,
`MerchantScreenMixin.mouseClicked`, `ConfigScreen.mouseClicked / keyPressed / keyReleased`. To support
1.21.0-1.21.8, use Stonecutter with one version-specific branch of those methods (pre-1.21.9:
`keyPressed(int,int,int)`, `mouseClicked(double,double,int)`, `keyReleased(int,int,int)`), plus per-version
`gradle.properties` (Yarn / Fabric API / Mod Menu). Everything else (trade logic, favorites, config) is version-neutral.

## Caveats

* Pinning rewrites the client's trade list order; other mods that reorder or index trades (Item Scroller itself,
  trade-cycling mods) may disagree with it. Turn "Pin Favorites To Top" off if so.
* Trade-all is instant by default. Servers with a strict packet limiter (Paper's limiter is commonly around 500 packets
  per 7 seconds by default - check your server) may kick for bursts: lower the Trade Packet Limit.
