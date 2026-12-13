# Publication infrastructure audit — 2026-12-08

## Scope and safety

Infrastructure-only commit and remote `Publish mod` dry run. No gameplay,
textures, models or interfaces are changed. No release/reservation tags,
GitHub Releases or platform uploads are authorized. `RELEASES_ENABLED`
must remain `false`.

The working directory contains substantial uncommitted gameplay/resource
changes. They are deliberately excluded from this infrastructure commit.
The remote preview therefore tests the committed GitHub snapshot, **not**
the newer local filter basin/material content. A release of that newer content
requires a separate authorized content commit and another dry run.

## Configuration and identifiers

- Repository: `ISoulSyntax/Geneva`, public, default branch `main`.
- Confirmed GitHub Variables: Modrinth `n5MiKwwZ`, CurseForge `1860982`,
  `RELEASES_ENABLED=false`.
- Confirmed Secret names: `MODRINTH_TOKEN`, `CURSEFORGE_TOKEN`.
  Their values are neither read back nor printed.
- No GitHub `publishing` environment existed at the initial audit. Configure
  reviewers and release-tag restrictions before enabling real publication.
- Anonymous Modrinth project lookup returned HTTP 404. This alone does not
  distinguish a private/unlisted draft from an incorrect ID. The workflow
  includes a separate authenticated, GET-only diagnostic step.
- CurseForge's documented Upload API has no read-only project ownership or
  upload-permission lookup. Its game-version GET can test token read access,
  **not** rights on project `1860982`. Confirm these in the author dashboard.
  Public website lookup was blocked (403); no upload probe is used.
- All nine Modrinth dependency project IDs resolve to the intended projects.
  CurseForge dependency slugs still require dashboard confirmation.

## Version, dependencies and metadata

- `mod_id=cbc_gc`, name `CBC The Geneva Convention`.
- Minecraft `1.21.1`, NeoForge `21.1+`, Java `21`, Create `6.0+`.
- Create is required; release relations mirror the optional dependencies in
  `neoforge.mods.toml`. Scorched Guns and Sable are optional integrations.
- Flywheel, Ponder, Registrate and Sable Companion are not new required
  dependencies of this mod and must not be embedded in the release JAR.
- The version remains **`1.0.0`**, which selects **Release**, not Alpha.
  Before first publication, the owner must approve an alpha version such as
  `1.0.0-alpha.1`, commit it, and repeat the dry run. No version was changed
  during this audit.
- `displayURL` still points to the original Ruby project. Original-project
  links in credits must stay, but the primary project URL should be updated
  separately once the new project's canonical page is confirmed.

## AFL-3.0 and attribution review

This is a repository/distribution review, not a legal opinion or a complete
provenance audit of every inherited asset.

- `LICENSE` retains Ruby's original authorship, the original project URL,
  White_250's port attribution and the full AFL-3.0 terms.
- The license body was compared against SPDX's AFL-3.0 reference. All 1,646
  words match after normalizing punctuation, case and whitespace.
- The build includes `LICENSE` in the primary JAR.
- Mod metadata credits Ruby and identifies the modified NeoForge port.
  Existing README credits are preserved.
- Generated release notes now retain original attribution, identify the port,
  name AFL-3.0 and link to the exact public source commit.
- The public source repository provides a distribution source location.
  The eventual release must be built from the committed content made public,
  not from an uncommitted local JAR.
- Before publishing, verify that **both platform pages** expose AFL-3.0,
  original attribution and the source link. Do not imply Ruby endorses this
  derivative. Confirm platform license presentation/acceptance arrangements
  against AFL section 9; this audit cannot certify platform legal compliance.
- Later local assets derived from Create/vanilla have separate provenance
  notes but are outside this infrastructure snapshot. Their distribution
  rights and required notices must be reviewed before releasing that content.
- Existing third-party compile libraries in `libs/` are not release payloads.
  Their repository redistribution/notice obligations remain a separate check;
  retaining AFL for this mod does not relicense third-party material.

## Infrastructure changes

- CI runs only release-tool tests from this infrastructure commit, not tests
  for uncommitted local gameplay.
- The payload selects the exact JAR path recorded by Gradle, not a wildcard.
- Upload previews receive no external platform tokens. A separate GET-only
  step checks project access without attempting any upload.
- Publication remains behind explicit enablement, exact version/tag checks,
  protected-environment approval and at-most-once version reservation.

## Results

- Local release-tool unit tests: 30/30 passed.
- All six pinned compile dependency files passed SHA-512 verification.
- Infrastructure commit `73019b6949ad59273bd6256b5e406dbade25a9c2`
  pushed to `main`. No gameplay files included.
- Remote dry run [48063831527](https://github.com/ISoulSyntax/Geneva/actions/runs/48063831527)
  succeeded. Build/tests, notes, all three previews and artifact uploads passed;
  the real `publish` job was skipped.
- Downloaded payload: `cbc_gc-1.0.0.jar`, 5,074,460 bytes, SHA-256
  `8c505b248c2d4c0848c034b4472b424b18f7151fa2fba8624e61ed47a1b1ba3a`.
  JAR and changelog hashes match the manifest; 952 compiled classes,
  correct embedded version, full matching LICENSE and Ruby credits.
  No embedded dependency JARs.
- Changelog correctly includes the initial import and infrastructure commit,
  no previous release, attribution and exact-source link. It cannot describe
  local uncommitted gameplay changes.
- Preview receipts are **simulated**. Their dummy file/version/release IDs
  do not prove an upload happened or that a project accepts uploads.
- Authenticated Modrinth GET returned 200: matching ID `n5MiKwwZ`, title
  `CBC The Geneva Convention`, slug `cbc-the-geneva-convention`, status `draft`,
  license `AFL-3.0`, Ruby attribution present. **`source_url` is missing**:
  add `https://github.com/ISoulSyntax/Geneva` in project settings before release.
  Empty game-version/loader lists on a project without releases do not validate
  eventual file metadata; the preview sets Minecraft/NeoForge on the version.
- CurseForge read-only game-version lookup returned 200 with the configured
  token. This **does not verify** ownership/upload rights on `1860982`.
- The first run warned about deprecated Node 20 actions and setup-java v4.
  Actions were updated to current exact release versions in `2a7b0f2`;
  JUnit reports are archived as `release-checks`.
- Second dry run [48065182543](https://github.com/ISoulSyntax/Geneva/actions/runs/48065182543)
  succeeded at commit `2a7b0f208bc2b5686d4ce5e2e11ebf63987474ca`.
  Downloaded XML reports: **246 tests, 0 failures, 0 errors, 0 skipped**,
  across 55 suites. Release-tool tests: **30/30**. The workflow does not
  run Minecraft GameTests; earlier local GameTests are not remote-CI results.
- The second payload has the same JAR SHA-256 as the first (infrastructure-only
  changes); version, compiled classes, license, attribution, absence of nested
  JARs, manifest/changelog hashes and exact-source link were rechecked.
  All three artifact sets (`release-payload`, `release-preview`, `release-checks`)
  were downloaded successfully. The publish job was skipped.
- Node/setup-java warnings are gone. A remaining advisory says Gradle 9.2.1
  is out of date. Wrapper/plugin upgrades are deferred pending separate
  NeoGradle compatibility testing; the current tested build succeeds.
- Final safety check after the first preview confirmed `RELEASES_ENABLED=false`,
  zero GitHub Releases and no remote tags. No publishing toggles, project-page
  settings or real uploads were changed by this audit.

## Readiness

The pipeline preview works; **first publication is not approved/ready yet**.
Resolve alpha version/channel, the missing Modrinth source link, publishing
environment protection, CurseForge project/slug/ownership/license checks,
and which committed gameplay snapshot is to be released. Then repeat preview
for that exact version/content and obtain the owner's release authorization.

## First publication (13.12.2026)

Owner authorized the first release. `RELEASES_ENABLED=true`; environment
`publishing` exists without required reviewers because the owner is the only
maintainer and approved publishing in the same session.

- `v1.0.0-alpha.1` (run `49115705000`): gate reserved the version, Modrinth
  accepted the file, CurseForge rejected dependency slug `create-tfmg`.
  GitHub Release was never created. The reservation stays permanent.
- `v1.0.0-alpha.2` (run `49116245414`, commit `0054fb8`): all three uploads
  accepted and `tools/release.py verify` passed in CI.
  - GitHub Release `v1.0.0-alpha.2` (prerelease) with the tested JAR,
    SHA-256 `141c1efadf96573b70729df0fe0137e0bb5deff4abf6784103af5cd09abb5761`.
  - Modrinth version `1.0.0-alpha.2`, project submitted for review.
  - CurseForge accepted `fileId 10276583`; project and file await moderation.
- The extra Modrinth version `1.0.0-alpha.1` from the failed run was deleted;
  the project lists one version only.
- TFMG CurseForge slug corrected to `create-industry` in
  `gradle/release-dependencies.json`; the other slugs were accepted unchanged.
