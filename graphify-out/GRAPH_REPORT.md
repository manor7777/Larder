# Graph Report - larder  (2026-12-22)

## Corpus Check
- 22 files · ~9,137 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 17 file(s) not represented in the graph (top: .xml 7, .otf 4, .properties 2)

## Summary
- 317 nodes · 532 edges · 18 communities (10 shown, 8 thin omitted)
- Extraction: 96% EXTRACTED · 4% INFERRED · 0% AMBIGUOUS · INFERRED: 21 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `6f707391`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Kit.kt
- Screens.kt
- AppViewModel.kt
- ScreensTest.kt
- build.yml
- Theme.kt
- MainActivity.kt
- env
- Library.kt
- Palette
- Kind
- FilesTest.kt
- Larder
- .claude/CLAUDE.md

## God Nodes (most connected - your core abstractions)
1. `Item` - 20 edges
2. `ScreensTest` - 17 edges
3. `Kind` - 14 edges
4. `ListScreen()` - 14 edges
5. `Category` - 13 edges
6. `HomeScreen()` - 13 edges
7. `AppViewModel` - 11 edges
8. `Listing` - 10 edges
9. `Place` - 9 edges
10. `env` - 8 edges

## Surprising Connections (you probably didn't know these)
- `Larder` --references--> `ScreensTest`  [INFERRED]
  AGENTS.md → app/src/test/kotlin/app/larder/ui/ScreensTest.kt
- `InCategory` --references--> `Category`  [EXTRACTED]
  app/src/main/kotlin/app/larder/AppViewModel.kt → app/src/main/kotlin/app/larder/data/Library.kt
- `HomeScreen()` --calls--> `PageHeader()`  [INFERRED]
  app/src/main/kotlin/app/larder/ui/Screens.kt → app/src/main/kotlin/app/larder/ui/Kit.kt
- `ListScreen()` --calls--> `PageHeader()`  [INFERRED]
  app/src/main/kotlin/app/larder/ui/Screens.kt → app/src/main/kotlin/app/larder/ui/Kit.kt
- `HomeScreen()` --calls--> `Eyebrow()`  [INFERRED]
  app/src/main/kotlin/app/larder/ui/Screens.kt → app/src/main/kotlin/app/larder/ui/Kit.kt

## Import Cycles
- None detected.

## Communities (18 total, 8 thin omitted)

### Community 0 - "Kit.kt"
Cohesion: 0.07
Nodes (15): barSpace(), ChoiceChip(), Eyebrow(), hairline(), Label(), LineButton(), PageHeader(), panel() (+7 more)

### Community 1 - "Screens.kt"
Cohesion: 0.08
Nodes (8): Files, icon(), ListScreen(), Note(), now(), RecentTile(), Thumb(), VolumeCard()

### Community 2 - "AppViewModel.kt"
Cohesion: 0.10
Nodes (8): AppViewModel, Listing, Place, InCategory, InFolder, Recent, Item, Library

### Community 3 - "ScreensTest.kt"
Cohesion: 0.10
Nodes (6): graphify, Larder, HomeState, Volume, HomeScreen(), ScreensTest

### Community 4 - "build.yml"
Cohesion: 0.08
Nodes (23): default, description, type, runs-on, app_id, release, test_key, jobs (+15 more)

### Community 5 - "Theme.kt"
Cohesion: 0.09
Nodes (4): LarderTheme(), parseAccent(), scheme(), type()

### Community 7 - "env"
Cohesion: 0.11
Nodes (18): steps, APP_ID, B64, GH_TOKEN, KEY_AL, KEY_PW, STORE_PW, TEST_KEY (+10 more)

### Community 8 - "Library.kt"
Cohesion: 0.12
Nodes (7): Category, Apks, Audio, Documents, Downloads, Images, Videos

### Community 10 - "Kind"
Cohesion: 0.15
Nodes (9): Kind, Apk, Archive, Audio, Document, Folder, Image, Other (+1 more)

### Community 12 - "Larder"
Cohesion: 0.33
Nodes (5): Building, Larder, Permissions, Planned, What it does now

## Knowledge Gaps
- **16 isolated node(s):** `InFolder`, `Recent`, `Folder`, `Image`, `Video` (+11 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 156 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **8 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Item` connect `AppViewModel.kt` to `Screens.kt`, `ScreensTest.kt`, `MainActivity.kt`, `Kind`, `FilesTest.kt`?**
  _High betweenness centrality (0.112) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `ListScreen()` (e.g. with `PageHeader()` and `SquareButton()`) actually correct?**
  _`ListScreen()` has 4 INFERRED edges - model-reasoned connections that need verification._
- **What connects `InFolder`, `Recent`, `Folder` to the rest of the system?**
  _16 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Kit.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.07030527289546716 - nodes in this community are weakly interconnected._
- **Why does `LarderTheme()` connect `Theme.kt` to `ScreensTest.kt`, `MainActivity.kt`?**
  _High betweenness centrality (0.060) - this node is a cross-community bridge._
- **Should `Screens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.08403361344537816 - nodes in this community are weakly interconnected._
- **Why does `Category` connect `Library.kt` to `Screens.kt`, `AppViewModel.kt`, `ScreensTest.kt`?**
  _High betweenness centrality (0.051) - this node is a cross-community bridge._