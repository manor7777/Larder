# Graph Report - larder  (2026-12-23)

## Corpus Check
- 49 files · ~37,787 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 17 file(s) not represented in the graph (top: .xml 7, .otf 4, .properties 2)

## Summary
- 998 nodes · 2250 edges · 48 communities (32 shown, 16 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 185 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `9fdbdce2`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Kit.kt
- Screens.kt
- AppViewModel.kt
- StartTest.kt
- release
- Theme.kt
- MainActivity.kt
- OpFailed
- Place
- DriveApi
- DriveAccountsTest.kt
- DriveAuth.kt
- Larder
- .claude/CLAUDE.md
- vis-network.min.js
- ListActions
- SettingsScreen
- ListScreen.kt
- vk
- VmActions
- Jobs.kt
- DriveAccounts
- _A
- e
- kh
- Bb
- ScreensTest.kt
- g
- Kind
- Release
- Prefs.kt
- AppRoot.kt
- DriveApi.kt
- steps
- env
- build.yml
- with
- app_id
- SortBy

## God Nodes (most connected - your core abstractions)
1. `Item` - 61 edges
2. `vk()` - 31 edges
3. `hk()` - 30 edges
4. `DriveApi` - 28 edges
5. `VmActions` - 26 edges
6. `OpFailed` - 26 edges
7. `ListActions` - 25 edges
8. `ListScreen()` - 25 edges
9. `HomeScreen()` - 23 edges
10. `g()` - 23 edges

## Surprising Connections (you probably didn't know these)
- `Larder` --references--> `OpsTest`  [INFERRED]
  AGENTS.md → app/src/test/kotlin/app/larder/data/OpsTest.kt
- `Larder` --references--> `StartTest`  [INFERRED]
  AGENTS.md → app/src/test/kotlin/app/larder/StartTest.kt
- `Larder` --references--> `Jobs`  [INFERRED]
  AGENTS.md → app/src/main/kotlin/app/larder/Jobs.kt
- `Larder` --references--> `JobService`  [INFERRED]
  AGENTS.md → app/src/main/kotlin/app/larder/JobService.kt
- `SettingsScreen()` --calls--> `Image`  [INFERRED]
  app/src/main/kotlin/app/larder/ui/MoreScreens.kt → app/src/main/kotlin/app/larder/data/Files.kt

## Import Cycles
- None detected.

## Communities (48 total, 16 thin omitted)

### Community 0 - "Kit.kt"
Cohesion: 0.08
Nodes (12): barSpace(), ChoiceChip(), Eyebrow(), hairline(), Label(), PageHeader(), panel(), SquareButton() (+4 more)

### Community 1 - "Screens.kt"
Cohesion: 0.11
Nodes (10): sevenTaps(), DriveCard(), HomeScreen(), icon(), LineRow(), Meter(), now(), RecentTile() (+2 more)

### Community 2 - "AppViewModel.kt"
Cohesion: 0.12
Nodes (12): checkDrives(), checkForUpdate(), checkNow(), disconnect(), DriveState, forgetKeys(), quickDrive(), saveKeys() (+4 more)

### Community 3 - "StartTest.kt"
Cohesion: 0.08
Nodes (5): Files, Rule(), FilesTest, OpenTest, StartTest

### Community 4 - "release"
Cohesion: 0.20
Nodes (10): release, test_key, workflow_dispatch, default, description, type, default, description (+2 more)

### Community 5 - "Theme.kt"
Cohesion: 0.07
Nodes (7): Palette, LarderTheme(), parseAccent(), scheme(), type(), PaletteTest, plainTextIsReadableInEveryMode()

### Community 6 - "MainActivity.kt"
Cohesion: 0.06
Nodes (8): LarderApp, MainActivity, mime(), openFile(), openWeb(), say(), shareFiles(), uri()

### Community 7 - "OpFailed"
Cohesion: 0.07
Nodes (6): Bin, Dupes, OpFailed, Ops, Tick, OpsTest

### Community 8 - "Place"
Cohesion: 0.10
Nodes (20): Place, DriveSetup, Duplicates, Graph, InBin, InCategory, InDrive, InFolder (+12 more)

### Community 9 - "DriveApi"
Cohesion: 0.10
Nodes (13): DriveApi, Binned, DriveRef, Item, Library, Ask, Delete, Details (+5 more)

### Community 11 - "DriveAuth.kt"
Cohesion: 0.10
Nodes (4): DriveAuth, DriveKeys, DriveSetupScreen(), DriveAuthTest

### Community 12 - "Larder"
Cohesion: 0.13
Nodes (12): Connecting Google Drive, If something goes wrong, More than one account, Removing access, Shared files and shared drives, What it costs, Privacy, Terms (+4 more)

### Community 18 - "vis-network.min.js"
Cohesion: 0.06
Nodes (37): ak(), Am(), Ay(), Bh(), Cy(), dk(), DP(), ey() (+29 more)

### Community 19 - "ListActions"
Cohesion: 0.08
Nodes (6): Listing, Sort, Items(), ListActions, ListScreen(), Tick()

### Community 20 - "SettingsScreen"
Cohesion: 0.26
Nodes (9): Look, setLook(), Group(), Page(), SettingsScreen(), StorageScreen(), versionName(), Heading() (+1 more)

### Community 22 - "vk"
Cohesion: 0.19
Nodes (20): CB(), cz(), Eb(), Em(), fm(), hk(), hz(), iB() (+12 more)

### Community 24 - "Jobs.kt"
Cohesion: 0.08
Nodes (7): graphify, Larder, Failure, Jobs, JobState, JobService, JobsTest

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

### Community 30 - "ScreensTest.kt"
Cohesion: 0.06
Nodes (20): HomeState, Volume, HomeActions, access(), arrive(), choosingAndDeleting(), ListActions, closedFolder() (+12 more)

### Community 31 - "g"
Cohesion: 0.17
Nodes (13): cd(), d(), g(), h(), jz(), lm(), Lz(), nv() (+5 more)

### Community 33 - "Kind"
Cohesion: 0.20
Nodes (9): Kind, Apk, Archive, Audio, Document, Folder, Image, Other (+1 more)

### Community 35 - "Prefs.kt"
Cohesion: 0.10
Nodes (6): Vault, put(), putStrings(), setFavourites(), setQuiet(), KeyVault

### Community 36 - "AppRoot.kt"
Cohesion: 0.17
Nodes (8): AppRoot(), Bar(), items(), JobPanel(), PasteBar(), LineButton(), SolidButton(), AccessScreen()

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

### Community 47 - "SortBy"
Cohesion: 0.40
Nodes (5): SortBy, Date, Name, Size, Type

## Knowledge Gaps
- **30 isolated node(s):** `Delete`, `Empty`, `NewFolder`, `InDrive`, `InFolder` (+25 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 323 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **16 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Item` connect `DriveApi` to `Screens.kt`, `StartTest.kt`, `MainActivity.kt`, `OpFailed`, `DriveAccountsTest.kt`, `ListActions`, `ListScreen.kt`, `VmActions`, `Jobs.kt`, `ScreensTest.kt`, `Kind`, `AppRoot.kt`?**
  _High betweenness centrality (0.118) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `Item` (e.g. with `.aBrokenDownloadLeavesNothing()` and `.downloadsAndConverts()`) actually correct?**
  _`Item` has 4 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Delete`, `Empty`, `NewFolder` to the rest of the system?**
  _30 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Kit.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.07665505226480836 - nodes in this community are weakly interconnected._
- **Why does `DriveApi` connect `DriveApi` to `StartTest.kt`, `ListScreen.kt`, `DriveAccounts`, `ScreensTest.kt`, `DriveApi.kt`?**
  _High betweenness centrality (0.043) - this node is a cross-community bridge._
- **Should `Screens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.10887096774193548 - nodes in this community are weakly interconnected._
- **Why does `AppRoot()` connect `AppRoot.kt` to `Screens.kt`, `MainActivity.kt`, `DriveAuth.kt`, `ListActions`, `SettingsScreen`, `ListScreen.kt`, `VmActions`, `ScreensTest.kt`?**
  _High betweenness centrality (0.043) - this node is a cross-community bridge._