# Build and source guide

## Compatibility and verification

Build and run the modern line with Java 25. The Maven 3.9.11 wrapper builds one plain, unclassified JAR for exactly Minecraft 26.3 on Spigot and Paper. It emits Java 25 bytecode, builds against provided `spigot-api` `26.3-R0.1-20261123.204233-11`, and uses a normal `plugin.yml` with `api-version: '26.3'`. Keep the artifact free of bundled server APIs, NMS, reflection and Paper-only APIs.

```powershell
$env:JAVA_HOME = 'C:\path\to\jdk-25'
& "$env:JAVA_HOME\bin\java.exe" -version
.\mvnw.cmd -version
.\mvnw.cmd -B -ntp "-Dmaven.compiler.showDeprecation=true" clean verify
python scripts\test_verify_artifact.py
python scripts\verify_artifact.py
```

Preserve retained artifacts outside `target` before cleaning. Build and server JVMs are separate. Test the packaged JAR on both exact platforms; a mocked test or Paper pass does not prove Spigot behavior or real-client presentation. No new runtime dependencies are required.

GitHub Actions reads `.java-version` (25) and runs wrapper verification and the two artifact-check scripts on Linux and Windows. After inspection, it retains only the exact plain deployment JAR for seven days. Action releases are pinned to upstream commit SHAs; update pins only after checking their upstream release tags. Hosted CI covers unit tests and packaging; native server QA runs separately.

## Source map

Under `io.github.stealingdapenta.enchantxp`, only `EnchantXpPlugin` lives in the root and wires lifecycle, listeners and commands.

- `administration`: editor drafts, page definitions, serialized reload/save and file ownership. Drafts and save tickets stay together, package-private.
- `menu`: events, session identity, quotes and transactions. `MenuRenderer` builds unpublished views using immutable route/pagination values; `TableMenus` owns publication and lifecycle fences.
- `configuration`: immutable validated settings; `configuration.values` provides strict optional/required YAML readers and fresh packaged defaults.
- `presentation`: immutable text/sound settings, shared explicit lore roles and menu stages. Lore-style settings live outside `ui` to preserve its existing omitted-lore contract.
- `enchanting`: enchantment rules, cumulative prices, shelves, permissions and raw XP. Menu admission stays package-private with its purchase workflow.

Dependencies flow from administration to menu/configuration, from menu to configuration/presentation/enchanting, and from configuration to presentation/enchanting. Presentation uses enchanting names; both depend on shared YAML readers below them. Rules and presentation never depend on controllers. Tests mirror these boundaries; reusable YAML and metadata fixtures live in `testsupport`.

Keep the existing `/** ... */` Javadoc style. Describe nontrivial contracts and use `@param`, `@return` and `@throws` when useful.

Shared numeric settings use immutable `NumericRule` contracts for runtime YAML bounds, chat parsing, prompts and units. YAML numeric strings and decimal values for integer settings remain invalid. Cumulative inherited-price display and runtime pricing use `Prices.cumulative`; purchase limits and increasing override validation remain separate.

Prepare cloned item results before mutation, then repeat identity/context, output-space, permission and quote checks. Claim the session before charging. Compensation must prove the result is gone before returning source items or XP; keep those phases and reentrant lifecycle fences ordered.

Each display update reuses one metadata copy for lore, name, flags and glow, then applies it once with a checked result. Independent transaction metadata readbacks remain validation boundaries.

Exclusive file creation must succeed before entering owned-file cleanup. Publish only complete backup generations and retain the newest recoverable bytes. A disk save and Bukkit publication are not one durable transaction.

New backup filenames use canonical version-one UUIDs with monotonically increasing timestamps to preserve generation order across filesystem timestamp collisions and reopened stores. They sort ahead of legacy random-UUID backups; legacy generations retain their filesystem-time ordering.

## Version policy

- Modern development targets Spigot and Paper 26.3, starting with `2.0.0-rc.1`. Tag stable `2.0.0` only after verification and explicit owner approval.
- Legacy maintenance targets Spigot and Paper 1.12.2 on `release/1.12.2`. Keep its existing build and Java 8 bytecode target. Published `1.0.0` remains available under tag `v1.0.0`.
- Both the default branch and `release/1.12.2` should be protected. The repository owner manages branch protection.
- Backport applicable fixes selectively in dedicated PRs against the other line. Adapt each change to that line and run its own build, artifact checks and applicable runtime checks. Support only exact Minecraft versions verified on both platforms.
- Use tag-specific GitHub download URLs for both tracks. Keep the existing default Latest release during the RC period; make the modern line Latest only after the stable release gate.

Maven owns the release version and filters only `plugin.yml` to synchronize packaged metadata; `config.yml` stays byte-for-byte unfiltered. Increment the RC number for each new release candidate of the same planned version. Use SemVer: patches for fixes, minors for backward-compatible features, and majors for breaking contracts.

Configuration schema numbers are independent build-defined integers. Increment them only for incompatible schema changes and document the required operator adaptation.

## Native QA

`scripts\native-qa` owns the reproducible native assertion fixture and its exact-byte configuration ownership regressions. Supply a legally obtained exact Spigot or Paper 26.3 server JAR yourself. There are no downloads or automatic EULA acceptance. Build the production JAR first, then compile the helper with JDK 25 against the pinned Spigot API JAR:

```powershell
.\scripts\native-qa\build.ps1 -JavaHome 'C:\path\to\jdk-25' -ApiJar 'C:\path\to\spigot-api.jar' -BuildName qa-build-new
.\scripts\native-qa\test-controls.ps1 -JavaHome 'C:\path\to\jdk-25'
.\scripts\native-qa\run.ps1 -ServerJar 'C:\path\to\spigot-26.3.jar' -JavaHome 'C:\path\to\jdk-25' -FixtureJar '.playtest\qa-build-new\EnchantQA.jar' -Platform Spigot -ServerName qa-spigot-new -Port 25595 -Plan
```

The build runs standalone ownership scenarios and prints its helper JAR path and hash. The helper metadata derives from the current POM. Supply a Java 25 JDK containing `bin\java.exe` and `release` to the runner on Windows. Review the no-write plan; replace `-Plan` with `-AcceptEula` only when explicitly authorizing acceptance of the Minecraft EULA for this local run. Repeat with `-Platform Paper`, its exact server JAR and a fresh server name and free port.

Each run creates a fresh ignored direct child of `.playtest` and binds to localhost with online authentication and RCON/query disabled. The runner requires 148 passing assertions and one zero-failure summary on each server build. It sends and flushes stdin `stop`, waits at most 90 seconds, then checks the final log and exit code. Startup and assertion timeouts fail; a shutdown timeout reports the owned PID for inspection. The runner retains its own logs and world for diagnosis and never reuses, seeds or deletes existing server directories. Configuration restoration relinquishes ownership before the summary so later edits survive teardown.

Live log reads share the server's open writer and permit rotation. The reader enforces a 16 MiB byte limit during reading; read failures propagate to graceful shutdown and a failed run.

Bukkit enable/disable exceptions for EnchantQA or EnchantXP fail the run even after a passing summary. Expected invalid-candidate reload diagnostics remain allowed.

This checks native API, metadata, permissions, reload, shelves, configuration ownership, and expected enchantment options and conflicts for tridents, crossbows, maces and spears. Authenticated-player purchases, client layout and audible sound still require a separate playtest. Native QA is separate from hosted CI because the exact server binaries and local EULA authorization are caller prerequisites.

Maven wrapper Apache-2.0 notices are retained; the wrapper is tooling, not bundled plugin code.
