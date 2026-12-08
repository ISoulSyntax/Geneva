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

- Local release-tool unit tests: 30/30 passed before the final notes update.
- All six pinned compile dependency files passed SHA-512 verification.
- Remote build, changelog, payload, project access and final readiness:
  pending the infrastructure push and remote dry run.
