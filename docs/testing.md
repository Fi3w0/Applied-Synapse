# Testing

Three layers. Put a check in the lowest one that can see the thing.

| Layer | Where | Runs in | Good for |
|---|---|---|---|
| Core unit tests | `core/src/test` | plain JVM, seconds | maths, rules, parsers |
| Server game tests | `neoforge-26.1.2/src/gametest` | headless dedicated server, about 1 min | blocks, AE2 networks, crafting, menus on the server |
| Client scenarios | `neoforge-26.1.2/src/clienttest` | real client, about 5 min | screens, mouse and keys, packets, how it looks |

Neither test source set goes into the jar. Gradle needs JDK 25 (`JAVA_HOME`).

## Running

The scripts take a Minecraft version first, and 26.1.2 when there is none: `scripts/check 1.21.1`,
`scripts/gametest-shards 26.3 3`, `scripts/clienttest 1.20.1 stock_keeper`. For Fabric add `-fabric`, as in
`1.20.1-fabric`. Logs and screenshots go under the module's `run/` folder.

```sh
scripts/check                                      # archcheck, core tests, build (compiles all test code)
sh gradlew :core:test                              # core only
sh gradlew :neoforge-26.1.2:runGameTestServer      # game tests
sh gradlew :neoforge-26.1.2:runGameTestServer -Pcurios=true   # the same with Curios loaded
sh gradlew :neoforge-26.1.2:runGameTestServer -Ptests='applied_synapse:parity_*'   # only the matching ones
sh gradlew :neoforge-26.1.2:runGameTestServer -PtestWorld="$(mktemp -d)/world"   # world in /tmp: no minute of saving on a slow disk
scripts/clienttest                                 # every client scenario
scripts/clienttest stock_keeper                    # one
scripts/clienttest me_ring,security                # some
scripts/clienttest all es_es                       # in Spanish
scripts/clienttest-shards 3 es_es                  # all of them, split over three clients at once
CLIENTTEST_ARGS=-Punicode=true scripts/clienttest  # with Minecraft's "Force Unicode Font" on
scripts/clienttest-server                          # a client on a real dedicated server
scripts/clienttest-duo                             # two real clients in one world, about 1 min, 16 GB of memory
scripts/clienttest-duo rights                      # only one of its two pairs: rights or numbers, 8 GB
CLIENTTEST_ARGS=-Pcurios=true scripts/clienttest ring_slot,me_ring   # with Curios
scripts/compat                                     # game tests and a server, with and without other mods
scripts/compat gametest-addons server-both         # only these runs of it
```

```sh
# Beside other mods (downloaded from Modrinth and FTB's maven, never in the jar):
CLIENTTEST_ARGS=-Paddons=jade scripts/clienttest jade,cyber_hud
CLIENTTEST_ARGS=-Paddons=jei,mezzconfig scripts/clienttest jei
CLIENTTEST_ARGS=-Paddons=ftbchunks scripts/clienttest map_mod
CLIENTTEST_ARGS=-Paddons=journeymap scripts/clienttest map_mod
```

`jade`, `jei` and `map_mod` only run by name. `-Paddons=true` loads every add-on in
`gradle.properties` except the two map mods. ExtendedAE is one of them, and its current version is
reported to crash the client when a creative inventory opens (`wk/optimize`, not repeated here).

Dev runs start without Curios, since the ring has its own slot. `-Pcurios=true` adds it to
any run; the `ring_curios` game test only tests something then. `-Paddons=true` adds
ExtendedAE, Advanced AE, Jade and JEI the same way, and the `addon_*` game tests with them
(`AddonTestRegistration`). `-Paddons=jade,jei` loads only those named. ExtendedAE 26.1-1.0.3
crashes the game when a creative inventory opens (it adds an item twice to its own tab), so leave
it out for client scenarios: `-Paddons=advancedae,geckolib,jade,jei,mezzconfig`. `scripts/compat` runs every combination side by side and needs about
36 GB of free memory. The server check skips errors about Advanced AE's own `advanced_ae:` data
files: those recipes need a mod that is not part of the run.

`sh gradlew :neoforge-26.1.2:runGameTestServer -Pperf=true -Ptests='applied_synapse:perf_report'`
builds a mid-size base (1,200 item types, three full drives, one of each ticking part) and logs
`PERF` lines: time and bytes allocated per call (`PerfReport`). It never fails on a number, since
those depend on the machine; run nothing else beside it. A test that guards a cost counts bytes with
`PerfMeter.bytes`, never time. `-Pshard=2` uses `run/gametest2/`, so two test servers can run side by
side; give each its own `-PtestWorld`, and start the next once the last one has begun its log.
`scripts/gametest-shards` does that for the whole suite: three servers (about 3 GB each) that share the
suites, with their worlds in the temporary folder. It took 25 seconds where one server with its world on
a slow disk took two and a half minutes. `-Pshare=2/3` runs one share by hand.
`-Pperf='problem scan'` runs only the rows with that text in their name. The client's own report (HUD,
hologram, worn ring) is `scripts/clienttest perf`. `scripts/clienttest gpu` draws real frames at 1080p and logs what the HUD,
holograms and pylons add on the graphics card and the render thread.

`scripts/check` does not start the game. Run both game layers before a commit that
touches behaviour.

`scripts/clienttest` exits 0 only when the game wrote `PASS`; a crash, a hang (timeout,
`CLIENTTEST_TIMEOUT` seconds, default 900) or a failed scenario exits 1. Everything is in
`neoforge-26.1.2/run/clienttest/`: `clienttest-result.txt`, `screenshots/` (one named
`<scenario>-failure.png` when one fails), `logs/latest.log`. The folder's worlds,
screenshots and `options.txt` are deleted at the start of each run.

On Linux with `kwin_wayland` and `dbus-run-session` the client runs in a private virtual
compositor, so no window appears. `CLIENTTEST_WINDOW=1` uses a normal window, which is
also the fallback elsewhere; leave the mouse alone while it runs. The window path had not
been run when this was written.

`-Pae2_run=26.1.16-beta` runs what was built against `ae2_version` on another AE2, which is what a
player has after updating it. AE2's wireless terminals and the Import/Export Card need a newer AE2
than ours, so they load only by name and only with that:
`-Paddons=applied-energistics-2-wireless-terminals,ae2-import-export-card`. `gametest-newer` and
`server-newer` of `scripts/compat` have everything at its newest.

`gametest-more` and `server-more` run beside smaller add-ons that only load by name
(`more_addon_mods` in `gradle.properties`): AE Infinity Booster, ME Requester, Applied Flux, Omni
Cells, Bigger AE2 and Crystal Science.

## Adding a core test

A JUnit class under `core/src/test/java`. No Minecraft classes there.

## Adding a game test

1. Write a `static void name(GameTestHelper helper)` in a test class.
2. Add one line to `TESTS` in `GameTestRegistration`, or in the registration of its part
   (farming, ring, security). `TestSuite` turns each list into tests with one time limit.

`StockKeeperTests.buildNetwork` gives a powered network with a drive, a crafting CPU and
a Stock Keeper. Wait `BOOT_TICKS` before using the grid. Tests run side by side, so keep
blocks inside the test's own few blocks. Make a new test fail once (wrong expected value)
before trusting it. `TestCommands` runs chat commands and keeps their answers, `FarmingTestRig`
grows trees.

## Adding a client scenario

1. Implement `ClientScenario` (a `name()` and `run(TestClient)`), see `StockKeeperScenario`.
2. Add it to `Scenarios.all()`.

`LookCamera` holds the view still for pictures of blocks.

Each scenario gets a fresh superflat survival world. `run` is on its own thread:

- `test.client(...)` and `test.server(...)` / `test.onServer(...)` run code on the game
  threads and wait for it. Never touch game objects outside them.
- `test.waitClient`, `test.waitServer`, `test.waitTicks`: wait for a state, not for a
  fixed time, wherever a state exists. Both time out after 60 s with the given name.
- `test.input.click`, `clickAt`, `key`, `type`: real mouse and key input in GUI pixels.
- `test.screenshot("name")`, `test.check(condition, message)`.

- `test.rebuildScreen()`: changes the GUI scale and back, which makes the game build every
  widget again. Anything typed must survive it.
- `ScreenChecks`: press a button by its lang key, click a spot of the panel.

Every `test.screenshot` also reads the drawn screen (`LayoutChecks`) and the scenario fails
at its end when text lies on other text, crosses the edge of a widget or leaves the window,
when two widgets overlap, when a label of ours is cut with an ellipsis or shows as a raw lang
key (`OwnLabels`), or when a field is too narrow for a number of up to 7 digits. It also fails
when a slot lies under a widget, a text or another slot, when a text of our screens runs out of
the panel, or when one of AE2's text fields cuts its value and its tooltip does not have all of it.

With no screen open it reads what lies over the world instead (`HudChecks`): no two texts may run into each
other, Minecraft's or ours, none may leave the window, and none may lie on an icon of the HUD, a potion effect or a
boss bar. The HUD's panes lean, so it compares leaning shapes. It cannot see panes that overlap without their texts.

`HoverChecks` then moves an imagined mouse over the whole screen. A tooltip must stay in the
window, show no raw key or cut label and not repeat its heading. An icon button needs a tooltip,
and must look off when it is off. Minecraft starts every tooltip 12 pixels above the mouse, so one
near the window's top edge is cut there; that is allowed. `test.input.type` first presses the
inventory key, which must not close the screen.

`LayoutChecks.uncut` tells whether a text can be read in full, on the screen or in the tooltip under
the mouse, and `LayoutChecks.color` gives the colour of a line.

The checks cannot tell whether a cut label still makes sense: look at
the pictures, in Spanish too, since its labels are longer.

A scenario also fails when the game logs an exception with our code in its trace (`LogWatch`).
Minecraft swallows what a packet handler throws, so a screen can open while its menu is broken on
the server. For the same reason, check a value the server sent, not only that the screen is there.

The `*_full` scenarios (`stock_keeper_full`, `ring_full`, `harvesting_plane_full`,
`community_full`, `crafting_queue_full`, `emitter_terminal_full`, `p2p_manager_full`,
`rule_filter_full`, `parts_full`) open a screen with long names, huge numbers and full lists.
`screens_offline` cuts the power while a screen is open, `item_tooltips` hovers every item, and
`world_marks` shows the beacons and the Anchor Checker's answer. `small_window` and
`small_window_full` open the screens in a 640x480 window. `bus_priority` goes to AE2's priority
screen and back, `help_buttons` presses every question mark, `odd_numbers` types what a device does
not take, `controls` reads our keys in Minecraft's Key Binds screen, and `part_sides` puts every
cable part on all six sides (look at its pictures after a change to a part model). The states a
screen is rarely in have their own scenarios: `machine_states` (no channel, station on standby or
offline, a visitor at the Community Terminal, a craft stuck for days, tunnels without an input),
`rule_states` (filters and Rule buses) and `crafting_queue_status` (every line of the queue's
status). `action_bar` measures every message above the hotbar, which Minecraft never wraps, in a
window 320 GUI pixels wide: add a new message to its list. `item_tooltips_used` hovers items that
are linked, owned or full. `config_screen` opens the mod list's
Config screen: a new server or client setting fails it until it has a name and a `.tooltip` in both languages under
`applied_synapse.configuration.<section>.<setting>`. A new screen needs both a normal
and a full look. A scenario whose `inAll()` is false only runs by name: `showcase`.

`hud_neighbours` puts what Minecraft writes itself beside a worn ring's HUD: a full scoreboard, a title, the
item name and message over the hotbar, and subtitles. The game under test may have no sound device, so it hands
the subtitles over itself. `hud_crowd` does the same with thirteen potion effects, four boss bars and health in the
hundreds.

`scripts/clienttest <scenarios> de_de` (or any language Minecraft has) shows our labels in English beside AE2's own
translated ones, which is what those players see.

`style_look` photographs the blocks, buses, icons and held items next to AE2's and vanilla's
own, with and without power. Look at it after any change to a texture or model.

Set up the scene on the server (blocks, items, player position), act with input, assert on
the server, and only then read the screen.

The runner starts only when the system property `applied_synapse.clienttest` is set, which
the `clientTest` run does. The classes are loaded in other dev runs and stay idle.

## Reading the guidebook and translations

`scripts/clienttest guide,guide_es` opens every guidebook page in English, then in Spanish
(switching as the language screen does, with a resource reload).
Each page is screenshotted top to bottom as
`guide-<lang>-<page>-<n>.png`, one screen at a time with a small overlap. It fails when a
page does not open, when a Spanish page is not the one from `ae2guide/_es_es/`, or when the
lang file did not load. It takes about two minutes and saves around 140 screenshots.

Nothing checks the pictures: look at them after changing a page. Things to look for:
tables that grow an extra column (a `|` inside a cell needs `\|`, even in code), code spans
split over two source lines (they render with a gap), a wrapped line that starts with
`4)` or `4.` (it becomes a list item), images stacked one under another
(wrap them in `<Row>`), item names in italics where a link was meant, and numbers that no
longer match the config defaults in `core`.

GuideME takes a translated page from `ae2guide/_<lang>/<same path>.md` and falls back to the
English page; links and item ids stay the same in every language. `scripts/langcheck.py`
(part of `scripts/check`) fails when a translation's lang keys or format arguments differ
from `en_us.json`, or when a translated guide folder is missing a page or has an extra one.

## What NeoForge gives, and why the runner is ours

NeoForge 26.1.2 has the vanilla game test framework with `RegisterGameTestsEvent`, which
runs on a server. It has no client test API like Fabric's client game tests: the only
client piece is an internal self test that checks the game starts and then quits. So the
runner uses plain client APIs, and feeds input into the private GLFW callbacks of
`MouseHandler` and `KeyboardHandler` by reflection. Those method names are the first
thing to check when porting to another Minecraft version.

## Not covered by automation

- Whether it looks right. Screenshots are saved, a person has to look; nothing compares
  pixels.
- Feel: clicking comfort, sounds, tooltips under the cursor, GUI scales other than 2.
- Lag, and two players on a dedicated server. `scripts/clienttest-duo` has a second real player,
  who joins the world of the first over the network; a dedicated server (`scripts/clienttest-server`)
  gets one player, who wears the ring (`remote`) and uses every device screen (`remote_devices`).
- A real restart of the world during a crafting job. The game test saves and reloads the
  keeper in place; the crafting CPU stays loaded.
- Other mods and modpacks, and survival progression.
- That the OS delivers input: it is injected above GLFW.
