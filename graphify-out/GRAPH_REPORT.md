# Graph Report - larder  (2026-12-22)

## Corpus Check
- 41 files · ~31,688 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 17 file(s) not represented in the graph (top: .xml 7, .otf 4, .properties 2)

## Summary
- 847 nodes · 1850 edges · 47 communities (30 shown, 17 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 159 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ef03cd67`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Kit.kt
- Screens.kt
- AppViewModel.kt
- ScreensTest.kt
- release
- Theme.kt
- MainActivity.kt
- OpFailed
- Category
- DriveApi
- Kind
- SettingsScreen
- Larder
- .claude/CLAUDE.md
- vis-network.min.js
- ListActions
- ListScreen.kt
- vk
- VmActions
- DriveAuth.kt
- JobService.kt
- _A
- e
- kh
- Bb
- Jobs
- g
- Item
- draw
- Library.kt
- Prefs.kt
- HomeScreen
- LarderApp.kt
- steps
- env
- build.yml
- with
- app_id
- choosingAndDeleting

## God Nodes (most connected - your core abstractions)
1. `Item` - 55 edges
2. `vk()` - 31 edges
3. `hk()` - 30 edges
4. `VmActions` - 25 edges
5. `ListActions` - 24 edges
6. `ListScreen()` - 23 edges
7. `g()` - 23 edges
8. `OpFailed` - 22 edges
9. `OpsTest` - 21 edges
10. `DriveApi` - 21 edges

## Surprising Connections (you probably didn't know these)
- `Larder` --references--> `Jobs`  [INFERRED]
  AGENTS.md → app/src/main/kotlin/app/larder/Jobs.kt
- `Larder` --references--> `OpsTest`  [INFERRED]
  AGENTS.md → app/src/test/kotlin/app/larder/data/OpsTest.kt
- `Larder` --references--> `JobService`  [INFERRED]
  AGENTS.md → app/src/main/kotlin/app/larder/JobService.kt
- `AppRoot()` --calls--> `ListScreen()`  [INFERRED]
  app/src/main/kotlin/app/larder/ui/AppRoot.kt → app/src/main/kotlin/app/larder/ui/ListScreen.kt
- `AppRoot()` --calls--> `SettingsScreen()`  [INFERRED]
  app/src/main/kotlin/app/larder/ui/AppRoot.kt → app/src/main/kotlin/app/larder/ui/MoreScreens.kt

## Import Cycles
- None detected.

## Communities (47 total, 17 thin omitted)

### Community 0 - "Kit.kt"
Cohesion: 0.06
Nodes (17): Size, Bar(), items(), JobPanel(), PasteBar(), barSpace(), ChoiceChip(), Eyebrow() (+9 more)

### Community 1 - "Screens.kt"
Cohesion: 0.12
Nodes (10): DriveCard(), Heading(), icon(), LineRow(), Meter(), Note(), now(), RecentTile() (+2 more)

### Community 2 - "AppViewModel.kt"
Cohesion: 0.13
Nodes (8): Duplicates, InBin, InDrive, InFolder, Large, Recent, Search, Storage

### Community 4 - "release"
Cohesion: 0.20
Nodes (10): release, test_key, workflow_dispatch, default, description, type, default, description (+2 more)

### Community 5 - "Theme.kt"
Cohesion: 0.07
Nodes (7): Palette, LarderTheme(), parseAccent(), scheme(), type(), PaletteTest, plainTextIsReadableInEveryMode()

### Community 6 - "MainActivity.kt"
Cohesion: 0.10
Nodes (7): MainActivity, mime(), openFile(), openWeb(), say(), shareFiles(), uri()

### Community 7 - "OpFailed"
Cohesion: 0.07
Nodes (5): Dupes, OpFailed, Ops, Tick, OpsTest

### Community 8 - "Category"
Cohesion: 0.25
Nodes (8): InCategory, Category, Apks, Audio, Documents, Downloads, Images, Videos

### Community 9 - "DriveApi"
Cohesion: 0.07
Nodes (5): DriveApi, RequestBody, DriveSpace, DriveRef, DriveApiTest

### Community 10 - "Kind"
Cohesion: 0.22
Nodes (8): Kind, Apk, Archive, Audio, Document, Folder, Other, Video

### Community 11 - "SettingsScreen"
Cohesion: 0.20
Nodes (9): Image, Look, setLook(), Group(), Page(), Rule(), SettingsScreen(), StorageScreen() (+1 more)

### Community 12 - "Larder"
Cohesion: 0.29
Nodes (5): Connecting Google Drive, Building, Features, Larder, Permissions

### Community 18 - "vis-network.min.js"
Cohesion: 0.06
Nodes (37): ak(), Am(), Ay(), Bh(), Cy(), dk(), DP(), ey() (+29 more)

### Community 22 - "vk"
Cohesion: 0.19
Nodes (20): CB(), cz(), Eb(), Em(), fm(), hk(), hz(), iB() (+12 more)

### Community 25 - "JobService.kt"
Cohesion: 0.12
Nodes (3): graphify, Larder, JobService

### Community 26 - "_A"
Cohesion: 0.23
Nodes (14): _A(), b(), E(), F(), m(), N(), P(), R() (+6 more)

### Community 27 - "e"
Cohesion: 0.21
Nodes (17): A(), I(), Az(), e(), gb(), hm(), Hx(), Km() (+9 more)

### Community 28 - "kh"
Cohesion: 0.21
Nodes (14): Ab(), bl(), bm(), Dz(), Gm(), kh(), LP(), ml() (+6 more)

### Community 29 - "Bb"
Cohesion: 0.29
Nodes (14): Bb(), Db(), Fb(), jb(), Lb(), Mb(), Ob(), Pb() (+6 more)

### Community 30 - "Jobs"
Cohesion: 0.15
Nodes (5): Failure, Jobs, JobState, JobsTest, failures()

### Community 31 - "g"
Cohesion: 0.17
Nodes (13): cd(), d(), g(), h(), jz(), lm(), Lz(), nv() (+5 more)

### Community 32 - "Item"
Cohesion: 0.07
Nodes (18): Bin, Binned, Files, Item, Sort, SortBy, Date, Name (+10 more)

### Community 33 - "draw"
Cohesion: 0.19
Nodes (11): closedFolder(), ListActions, draw(), folder(), ListActions, grid(), ListActions, search() (+3 more)

### Community 35 - "Prefs.kt"
Cohesion: 0.27
Nodes (4): put(), putStrings(), setFavourites(), setQuiet()

### Community 36 - "HomeScreen"
Cohesion: 0.32
Nodes (11): AppRoot(), PageHeader(), SquareButton(), GraphScreen(), AccessScreen(), HomeActions, HomeScreen(), access() (+3 more)

### Community 38 - "steps"
Cohesion: 0.22
Nodes (9): runs-on, steps, jobs, build, continue-on-error, if, name, run (+1 more)

### Community 40 - "env"
Cohesion: 0.25
Nodes (8): APP_ID, B64, GH_TOKEN, KEY_AL, KEY_PW, STORE_PW, TEST_KEY, env

### Community 41 - "build.yml"
Cohesion: 0.29
Nodes (6): name, on, push, permissions, contents, branches

### Community 42 - "with"
Cohesion: 0.40
Nodes (5): with, distribution, java-version, name, path

### Community 43 - "app_id"
Cohesion: 0.50
Nodes (4): default, description, type, app_id

## Knowledge Gaps
- **19 isolated node(s):** `Delete`, `Empty`, `NewFolder`, `Apk`, `Archive` (+14 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 294 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **17 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Item` connect `Item` to `Kit.kt`, `Screens.kt`, `ScreensTest.kt`, `MainActivity.kt`, `OpFailed`, `DriveApi`, `Kind`, `ListActions`, `ListScreen.kt`, `VmActions`, `Jobs`, `draw`?**
  _High betweenness centrality (0.140) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `Item` (e.g. with `.aBrokenDownloadLeavesNothing()` and `.downloadsAndConverts()`) actually correct?**
  _`Item` has 4 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Delete`, `Empty`, `NewFolder` to the rest of the system?**
  _19 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Kit.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.05669199298655757 - nodes in this community are weakly interconnected._
- **Why does `jobs` connect `steps` to `build.yml`?**
  _High betweenness centrality (0.039) - this node is a cross-community bridge._
- **Should `Screens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.11576354679802955 - nodes in this community are weakly interconnected._
- **Should `AppViewModel.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.12857142857142856 - nodes in this community are weakly interconnected._