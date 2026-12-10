# Naval Fleet Battle (Java Swing, MVC)

A complete, playable "battleship"-style game written to **learn from and then rebuild yourself**.
Pure Java (17+), no external libraries.

## Run it

| How | Command |
|---|---|
| IntelliJ / Eclipse | Open the folder as a Maven project, run `com.navalbattle.Main` |
| Maven | `mvn package` then `java -jar target/naval-fleet-battle-1.0.0.jar` |
| Maven tests | `mvn test` (JUnit 5 tests of the rules, the sailing and the AI) |
| No Maven (Linux/macOS) | `./run.sh` |
| No Maven (Windows) | `run.bat` |

## Gameplay

* **Modes:** Player vs Computer (3 AI levels) or Player vs Friend on the same screen
  (a "pass the controls" screen hides each fleet from the other player).
* **Setup:** each commander picks a name and a country flag. **Two commanders can never share a flag.**
* **Fleet:** 1 Aircraft Carrier (5), 2 Battleships (4), 2 Cruisers (3). Deploy them anywhere, in any order:
  * pick the ship you want from the **harbour list**;
  * turn it with `R`, right-click or the **mouse wheel** through 4 headings (→ ↓ ← ↑):
    horizontal or vertical, and the bow is the way it will sail;
  * click the sea to drop it. A see-through preview shows it, green if it fits, red if not,
    and near an edge it **snaps back inside the board**;
  * **drag** a placed ship to move it, **right-click** it to turn it where it is.
    `Ctrl+Z` undoes, *Random fleet* and *Clear* do what they say;
  * classic rule: one cell of water around every ship. Tick **Ships may touch** in the setup screen to allow side by side.
* **Moving fleets** (on by default, can be switched off in the setup screen):
  * after both commanders have fired, every ship still afloat **sails one cell along its own row
    (horizontal ships) or column (vertical ships)**, in the direction its bow points;
  * at the edge of the sea a ship turns around;
  * ships **never collide**. When two ships want the same water, the **bigger ship has right of way**:
    it passes first and the smaller one waits, or backs off if they meet head-on;
  * two ships of the **same size** that meet **both turn around**;
  * sunk ships become wrecks that stay in place, and other ships steer around them;
  * damage sails with the ship. **Flames can be seen at sea**, so you can follow a wounded enemy
    even though its hull stays hidden. Old splash markers fade, because the sea has changed since.
* **Battle:** fire blind. White ring = miss, flame = hit. When every unit is hit, the ship burns,
  smokes and sinks. Sink the whole fleet first to win.
* **Extras:** synthesized sounds, a coloured battle log, live stats, optional bonus shot after a hit,
  Hall of Fame saved to disk, remembered name/flag, Rematch, **F12 = save a screenshot**.

## Architecture (MVC)

```
              user clicks                         calls methods
   VIEW  ───────────────────►  CONTROLLER  ───────────────────►  MODEL
 (Swing)                      GameController                    (pure Java)
    ▲                               │  ▲                              │
    │        updates widgets        │  │   GameListener events        │
    └───────────────────────────────┘  └──────────────────────────────┘
```

* **Model** (`model`, `model.ai`): the rules, including sailing and collisions. *No Swing import anywhere.*
* **View** (`view`): panels, custom painting, ship pictures and animation.
* **Controller** (`controller`): wires the two together, runs AI turns and the hot-seat flow.
* **Services** (`service`): files, preferences and sound.
* **Tools** (`tools`): `ShipImageGenerator`, a separate program that creates the ship PNGs.

Follow one click: `BoardView.mousePressed` → `GameController.onHumanFire` → `GameModel.fire`
→ `Board.receiveShot` → `GameListener.shotFired` → `BoardView.animateShot` + log + sound.
At the end of a round: `GameModel.sailFleets` → `Board.moveFleet` → `GameListener.fleetsMoved`.

### How the moving ships work (model vs view)

The **model** moves ships in whole cells: B3 → B4, an instant jump (`Board.moveFleet`). Ships are
processed biggest first, which is what gives big ships priority. The **view** keeps its own
*displayed* position for each ship (`BoardView.shownBow`) and glides it towards the real cell a
little every frame (`BoardView.glide`). This split between logical and displayed position is how
almost every game animates. The rules stay simple and testable, and the picture still looks smooth.

## Ship pictures (working with images)

The ships are **PNG images**, loaded, recoloured and rotated at runtime by `view/ShipSprites`:

1. **Load**: `ImageIO.read(...)` from `~/.naval-fleet-battle/ships/<file>.png` if present,
   otherwise from the classpath `src/main/resources/images/ships/<file>.png`.
2. **Normalise**: copy to `TYPE_INT_ARGB`, so JPGs and PNGs all have the same pixel format.
3. **Recolour**: each pixel's brightness × the team's camouflage texture (green or brown/gray).
4. **Derive**: `RescaleOp` makes a darkened "burnt" copy for wrecks and a black copy for the shadow.
5. **Cache**: every processed image is kept in an `EnumMap` and computed once.
6. **Draw**: an `AffineTransform` scales the picture to the cells and rotates it so the bow
   faces the direction the ship is sailing (0°, 90°, 180° or 270°).

If no picture is found, the game falls back to the vector-drawn hull, so it never crashes over a missing file.

### Use real photos

The bundled pictures were drawn by `tools/ShipImageGenerator.java`. It's a good example of
*creating* images: `BufferedImage` + `Graphics2D`, pixel edits, then `ImageIO.write`.
To use **real top-view photos** of warships instead:

1. Find top-down (aerial) photos. Public-domain sources include the U.S. Navy and Wikimedia Commons;
   check each photo's licence.
2. In any image editor: rotate the ship so it lies **horizontal with the bow pointing RIGHT**, crop tight
   around the hull, **delete the sea** so the background is transparent, and export as **PNG**.
3. Name the files `aircraft_carrier.png`, `battleship.png`, `cruiser.png` and put them in
   `~/.naval-fleet-battle/ships/` (no rebuild needed). You can also replace the files in
   `src/main/resources/images/ships/` to ship them with the game.

Any size works. Around 500–700 px long is plenty. Colour photos are fine: only their brightness is
used, then the team camouflage is applied on top. To regenerate the drawn pictures:
`java -cp out com.navalbattle.tools.ShipImageGenerator`.

## Data structures: what and why

| Where | Structure | Why |
|---|---|---|
| `Board.fleet` | `ArrayList<Ship>` | Small, iterated often. `LinkedList` would only add memory overhead. |
| `Board.shipGrid` | `Ship[][]` | O(1) "which ship is on this cell?" Rebuilt after every sailing step. |
| `Board.shotLog` | `ArrayList<ShotRecord>` | Append-only history, used to draw (and fade) markers. |
| `Ship.damage` | `boolean[]` per **unit** | Damage must sail with the ship, so it can't be stored per board cell. |
| `FleetBuilder.remaining` | `LinkedList<ShipType>` | A reorderable **queue**: `peek` = ship in hand, `remove(type)` + `addFirst` = choose any ship, `addFirst` on undo/pick-up. A good use of `LinkedList`. |
| `FleetBuilder.history` | `ArrayDeque<Ship>` (stack) | Undo = last in, first out; `remove(ship)` when a ship is picked up. |
| `Board.moveFleet` | `HashMap<Coordinate, Ship>` + identity `Set<Ship>` | Who occupies which cell during the step, and which ships have already moved. |
| `BoardView.shownBow` | `IdentityHashMap<Ship, Point2D>` | Displayed (animated) position per ship object. |
| `HuntTargetStrategy.candidates` | `ArrayDeque` | The AI's stack of cells to try next. |
| `ShipSprites`, `Theme`, `SoundEngine` caches | `EnumMap` | Fastest map when keys are enum constants. |
| `BoardView.paintShotMarkers` | `LinkedHashMap` | Keeps only the latest shot per cell, in order. |

## Library and concept map

| Concept / library | Where to look |
|---|---|
| Records, enums with behaviour, varargs, `switch` expressions, pattern matching | `Coordinate`, `ShotRecord`, `ShipType`, `Flag`, `FlagIcon` |
| Observer, Strategy, Template-method patterns | `GameListener`, `AiStrategy`/`Difficulty`, `AbstractAiStrategy` |
| Collision rules and priority by sorting | `Board.moveFleet`, `Board.resolve` |
| Lambdas, method references, `Function`, `Supplier`, Stream API | `Difficulty`, `FlagListRenderer`, `ScoreRepository.top` |
| **Images: `ImageIO.read/write`, classpath resources, `BufferedImage` pixel access, `RescaleOp`, `AffineTransform`, interpolation hints, `ImageIcon`** | `ShipSprites`, `ShipImageGenerator`, `PlacementPanel`, `GameController.saveScreenshot` |
| Swing layouts: Border, GridBag, Box, Grid, Flow, Card | `SetupPanel`, `PlacementPanel`, `BattlePanel`, `MainFrame` |
| Java2D: `Path2D`, Bézier curves, gradients, `TexturePaint`, `AlphaComposite`, transforms | `BoardView`, `Theme`, `ShipImageGenerator` |
| Frame-rate independent animation with `javax.swing.Timer` + `System.nanoTime()` | `BoardView.glide` |
| `JTable` + table models, `JTextPane` rich text, `JFileChooser` | `GameOverPanel`, `BattlePanel`, `GameController` |
| Menus, accelerators, Key Bindings | `MainFrame`, `PlacementPanel` |
| Mouse input: press / drag / release (drag & drop), mouse wheel, list selection events | `BoardView` mouse adapter, `GameController.wirePlacement`, `PlacementPanel.onShipChosen` |
| Cycling an enum (`Heading.next()`) | `Heading`, `FleetBuilder.rotate` |
| Audio synthesis (`javax.sound.sampled`), threads (`ExecutorService`) | `SoundEngine` |
| Files (`java.nio.file`), Preferences API, `java.time`, logging | `ScoreRepository`, `SettingsStore`, `GameModel` |
| Unit tests (JUnit 5) | `src/test/.../BoardTest` |

## AI levels

| Level | Static fleets | Moving fleets |
|---|---|---|
| Recruit | random shots | random shots |
| Captain | hunts around a hit | looks all around every visible fire |
| Admiral | hunt + diagonal grid pattern | reads each wounded ship's direction from its fires and aims at the ends |

With moving fleets, the AI "forgets" carefully: a ship moves at most one cell per round, so a cell
known to be empty stays known unless a neighbour could have held a ship
(`AbstractAiStrategy.enemyFleetMoved`). It only ever sees what a human sees: its own shots and the fires.

## Suggested order to rebuild it yourself

1. `Coordinate`, `Orientation`, `ShipType`, `Ship`, `Board` (static). Write the tests as you go.
2. `Player`, `GameModel`, `GameListener`. Play a game in a console `main`.
3. `AiStrategy` + `RandomStrategy`, then `HuntTargetStrategy`.
4. `BoardView` with plain squares, then water, flames and animation.
5. `FleetBuilder`, `PlacementPanel`, `BattlePanel`, `GameController`.
6. `SetupPanel`, `HandoverPanel`, `GameOverPanel`, `MainFrame`.
7. Images: `ShipImageGenerator`, then `ShipSprites` (load → recolour → rotate).
8. Sailing: `Board.moveFleet` with its tests, then the gliding in `BoardView`.
9. Extras: `SoundEngine`, `ScoreRepository`, `SettingsStore`.

## Ideas to extend it

* **Network play** with `java.net.Socket`: the model is UI-independent, only the controller changes.
* **Save/Load** a battle (Serializable or JSON).
* **Sprite sheets**: animate the ships with several frames cut from one image (`getSubimage`).
* **Explosion animation** from a PNG sequence instead of drawn flames.
* **Salvo mode** or **special weapons** (radar sweep, airstrike).
* **Port the view to JavaFX** and keep the model unchanged.

Data files: the Hall of Fame is saved in `~/.naval-fleet-battle/hall-of-fame.csv`; custom ship
pictures go in `~/.naval-fleet-battle/ships/`.
