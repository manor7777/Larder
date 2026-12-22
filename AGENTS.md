# Larder

Android file manager, package `app.larder`, launcher name "Larder File Manager". Modelled on Samsung My Files, in the flat "Maison" look of the owner's Foyer and Firsthand apps. Develop on `main`.

- **Keep `README.md` up to date** in the same commit as any feature change.
- **Installing APKs:** Larder has `REQUEST_INSTALL_PACKAGES` because the owner asked for it, knowing that Google Play Protect blocked every build of Firsthand that did. It only hands an `.apk` you tap to Android's own installer. Never use `PackageInstaller`, download-and-install, or install without a tap; CI checks. If Play Protect starts blocking Larder, this is the first thing to remove. Be careful with any other new permission, and list it in the README.
- The look: every colour comes from `ui/Palette.kt`, and shared parts from `ui/Kit.kt`. Use those, not Material's own buttons and chips, and take corners from `MaterialTheme.shapes`.
- Accessibility: WCAG AA contrast, touch targets of at least 44 dp, labels on icon-only buttons, and layouts that survive large text.
- File changes go through `data/Ops.kt` and `data/Bin.kt`: never overwrite, and never remove an original before its copy is complete. Add a test in `OpsTest` for any change there.
- Anything slow or in bulk runs through `Jobs`: one file at a time, failures noted and skipped. `JobService` keeps it alive in the background.
- Google Drive is `data/DriveApi.kt` (plain REST) and `data/DriveAuth.kt` (browser sign-in with PKCE and a loopback address), both tested against stand-in servers. Each user pastes the keys of their own Desktop app client, kept in `platform/KeyVault.kt`. `data/DriveAccounts.kt` holds any number of accounts on those one set of keys. Every Drive item carries its account, so always go through `accounts.api(account)`. **Never ship a client ID or secret, and don't bring back Play services sign-in:** the owner must not carry anyone else's quota or bill.
- Updates (`data/Updates.kt`) only find the link and open it in the browser. Never download or install an update in the app: Play Protect.
- The hidden graph (Settings > About, seven taps on the logo) is `assets/graph`. `graph.js` is generated: `graphify update . && python3 tools/graph_asset.py`.
- Lists come from MediaStore (`data/Library.kt`), except folders, which are read directly (`data/Files.kt`). Keep both off the main thread.
- `StartTest` opens the whole app, so a crash on launch fails the build. Keep it passing before any release.
- `ScreensTest` draws each screen to `app/build/screens`. Look at the pictures after any visible change, in light and dark.
- Building: `./gradlew testDebugUnitTest assembleRelease` with an Android SDK (platform 35, build-tools 35.0.0) in `ANDROID_HOME`.
- Releases: *Build APK* workflow (`workflow_dispatch`, tick `release`). The build number is the run number. Signing uses the `KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` secrets. Never commit the key.

## graphify

This project has a knowledge graph at graphify-out/ with god nodes, community structure, and cross-file relationships.

Rules:
- When graphify-out/graph.json exists, use the graph before your first grep, search or source-file read for a codebase question, and put this rule in every subagent prompt that explores code. For a precise structural lookup, run a terse `file:line` command — `graphify def NAME`, `graphify callers NAME` / `graphify callees NAME` (add `--depth 3` for callers of callers), `graphify chain FROM TO`, `graphify importers FILE`, `graphify tests NAME`, or `graphify outline FILE`; `callers` already cross-checks with rg, so do not grep again to confirm. Use `graphify query "<question>"` for a broad question about how a feature spans files. Read raw files only for the lines these commands point to. Use `graphify path "<A>" "<B>"` for relationships and `graphify explain "<concept>"` for focused concepts. When the answer is under a Markdown heading, `graphify section "<heading>"` prints that section's text, so the .md need not be opened. These return a scoped subgraph, usually much smaller than GRAPH_REPORT.md or raw grep output.
- If graphify-out/wiki/index.md exists, use it for broad navigation instead of raw source browsing.
- Read graphify-out/GRAPH_REPORT.md only for broad architecture review or when query/path/explain do not surface enough context.
- After modifying code, run `graphify update .` to keep the graph current (AST-only, no API cost).
- A committed graphify-out/graph.json is rewritten whole on every build, so a large diff to it in a pull request is expected. Do not flag it as churn or suggest skipping the graph rebuild or its hooks.
