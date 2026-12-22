# Graph Report - larder  (2026-12-22)

## Corpus Check
- 46 files · ~34,671 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 17 file(s) not represented in the graph (top: .xml 7, .otf 4, .properties 2)

## Summary
- 906 nodes · 2008 edges · 47 communities (32 shown, 15 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 166 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ba64fd84`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Kit.kt
- Screens.kt
- ScreensTest.kt
- release
- Theme.kt
- MainActivity.kt
- OpFailed
- Place
- DriveApi
- Kind
- DriveAuth.kt
- Larder
- .claude/CLAUDE.md
- vis-network.min.js
- ListActions
- MoreScreens.kt
- ListScreen.kt
- vk
- VmActions
- JobService.kt
- _A
- e
- kh
- Bb
- Jobs
- g
- Ops.kt
- Sort
- Files
- Prefs.kt
- AppRoot.kt
- Item
- steps
- env
- build.yml
- with
- app_id
- Ask

## God Nodes (most connected - your core abstractions)
1. `Item` - 57 edges
2. `vk()` - 31 edges
3. `hk()` - 30 edges
4. `OpFailed` - 26 edges
5. `VmActions` - 25 edges
6. `ListActions` - 24 edges
7. `g()` - 23 edges
8. `OpsTest` - 21 edges
9. `DriveApi` - 21 edges
10. `Place` - 20 edges

## Surprising Connections (you probably didn't know these)
- `Larder` --references--> `StartTest`  [INFERRED]
  AGENTS.md → app/src/test/kotlin/app/larder/StartTest.kt
- `Larder` --references--> `Jobs`  [INFERRED]
  AGENTS.md → app/src/main/kotlin/app/larder/Jobs.kt
- `Larder` --references--> `OpsTest`  [INFERRED]
  AGENTS.md → app/src/test/kotlin/app/larder/data/OpsTest.kt
- `Larder` --references--> `JobService`  [INFERRED]
  AGENTS.md → app/src/main/kotlin/app/larder/JobService.kt
- `SettingsScreen()` --calls--> `Image`  [INFERRED]
  app/src/main/kotlin/app/larder/ui/MoreScreens.kt → app/src/main/kotlin/app/larder/data/Files.kt

## Import Cycles
- None detected.

## Communities (47 total, 15 thin omitted)

### Community 0 - "Kit.kt"
Cohesion: 0.08
Nodes (13): Size, barSpace(), ChoiceChip(), Eyebrow(), hairline(), Label(), PageHeader(), panel() (+5 more)

### Community 1 - "Screens.kt"
Cohesion: 0.12
Nodes (9): DriveCard(), HomeScreen(), icon(), LineRow(), Meter(), now(), RecentTile(), Thumb() (+1 more)

### Community 3 - "ScreensTest.kt"
Cohesion: 0.08
Nodes (10): HomeState, Volume, HomeActions, access(), draw(), file(), folder(), ListActions (+2 more)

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
Cohesion: 0.10
Nodes (6): Bin, Dupes, OpFailed, Ops, Tick, OpsTest

### Community 8 - "Place"
Cohesion: 0.10
Nodes (20): Place, DriveSetup, Duplicates, Graph, InBin, InCategory, InDrive, InFolder (+12 more)

### Community 9 - "DriveApi"
Cohesion: 0.10
Nodes (4): DriveApi, RequestBody, DriveRef, DriveApiTest

### Community 10 - "Kind"
Cohesion: 0.20
Nodes (9): Kind, Apk, Archive, Audio, Document, Folder, Image, Other (+1 more)

### Community 11 - "DriveAuth.kt"
Cohesion: 0.05
Nodes (8): DriveAuth, DriveKeys, Vault, Release, Updates, KeyVault, DriveSetupScreen(), DriveAuthTest

### Community 12 - "Larder"
Cohesion: 0.20
Nodes (8): Connecting Google Drive, If something goes wrong, Removing access, What it costs, Building, Features, Larder, Permissions

### Community 18 - "vis-network.min.js"
Cohesion: 0.06
Nodes (37): ak(), Am(), Ay(), Bh(), Cy(), dk(), DP(), ey() (+29 more)

### Community 19 - "ListActions"
Cohesion: 0.11
Nodes (3): ListActions, ListScreen(), Note()

### Community 20 - "MoreScreens.kt"
Cohesion: 0.12
Nodes (11): DriveState, DriveSpace, Look, setLook(), GraphScreen(), Group(), Page(), Rule() (+3 more)

### Community 22 - "vk"
Cohesion: 0.19
Nodes (20): CB(), cz(), Eb(), Em(), fm(), hk(), hz(), iB() (+12 more)

### Community 25 - "JobService.kt"
Cohesion: 0.22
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
Cohesion: 0.33
Nodes (4): Failure, Jobs, JobState, JobsTest

### Community 31 - "g"
Cohesion: 0.17
Nodes (13): cd(), d(), g(), h(), jz(), lm(), Lz(), nv() (+5 more)

### Community 33 - "Sort"
Cohesion: 0.18
Nodes (7): Listing, Binned, Sort, SortBy, Date, Name, Type

### Community 35 - "Prefs.kt"
Cohesion: 0.27
Nodes (4): put(), putStrings(), setFavourites(), setQuiet()

### Community 36 - "AppRoot.kt"
Cohesion: 0.16
Nodes (9): AppRoot(), Bar(), items(), JobPanel(), PasteBar(), LineButton(), SolidButton(), versionName() (+1 more)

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

### Community 45 - "Ask"
Cohesion: 0.29
Nodes (7): Ask, Delete, Details, Empty, NewFolder, Rename, Unzip

## Knowledge Gaps
- **30 isolated node(s):** `InFolder`, `InDrive`, `Recent`, `Search`, `InBin` (+25 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 304 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **15 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Item` connect `Item` to `Screens.kt`, `AppViewModel.kt`, `ScreensTest.kt`, `MainActivity.kt`, `OpFailed`, `DriveApi`, `Kind`, `ListActions`, `ListScreen.kt`, `VmActions`, `JobService.kt`, `Jobs`, `Sort`, `Files`, `AppRoot.kt`, `Ask`?**
  _High betweenness centrality (0.119) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `Item` (e.g. with `.aBrokenDownloadLeavesNothing()` and `.downloadsAndConverts()`) actually correct?**
  _`Item` has 4 INFERRED edges - model-reasoned connections that need verification._
- **What connects `InFolder`, `InDrive`, `Recent` to the rest of the system?**
  _30 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Kit.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.07926829268292683 - nodes in this community are weakly interconnected._
- **Why does `OpFailed` connect `OpFailed` to `DriveApi`, `DriveAuth.kt`, `MoreScreens.kt`, `JobService.kt`, `Jobs`, `Ops.kt`?**
  _High betweenness centrality (0.051) - this node is a cross-community bridge._
- **Are the 13 inferred relationships involving `OpFailed` (e.g. with `.purge()` and `.put()`) actually correct?**
  _`OpFailed` has 13 INFERRED edges - model-reasoned connections that need verification._
- **Should `Screens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.11954022988505747 - nodes in this community are weakly interconnected._