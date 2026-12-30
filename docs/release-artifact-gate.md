# Sell Box release artifact gate

The publisher is a verify-first workflow for **QLNPLUS/Q-shop-sellbox**, CurseForge project **1664977**. It accepts only **Forge 1.20.1 (Java 17)** or **NeoForge 1.21.1 (Java 21)**, one target per invocation. It never runs on pushes or GitHub Release events and does not build packages. The gate keeps the published Sell Box dependency `[2.0.0,3.0)` unchanged, but a candidate must carry the exact same-loader QShop **2.3.0** JAR used for its acceptance checks.

## Local preparation and verification

Use Python 3.11 or newer. Start from the verified production JARs, not dev/sources JARs. Create a private directory containing only the two exact, regularly named JARs for one loader. Obtain the full Sell Box and QShop Git SHAs and each JAR's SHA-256 from the build receipts; the gate cannot infer source commits from arbitrary JAR bytes.

Example from this repository root (POSIX shell):

```sh
TARGET=forge-1.20.1
SELL_JAR="$PAIR_DIR/qshop-sellbox-forge-1.20.1-2.1.0.jar"
CORE_JAR="$PAIR_DIR/qshop-forge-1.20.1-2.3.0.jar"
python3 -B .github/scripts/qshop-release-gate.py describe \
  --project sellbox --target "$TARGET" \
  --source-sha "$SELL_SOURCE_SHA" --jar "$SELL_JAR" \
  --core-source-sha "$CORE_SOURCE_SHA" --core-jar "$CORE_JAR" \
  > "$PAIR_DIR/qshop-release.proposed.json"

# Review exact SHA-256, provenance and size of each row, then independently pin
# the raw UTF-8 manifest digest. Do not derive the expected digest from a download.
python3 -B .github/scripts/qshop-release-gate.py verify \
  --manifest "$PAIR_DIR/qshop-release.proposed.json" \
  --expected-manifest-sha256 "$REVIEWED_MANIFEST_SHA256" \
  --artifact-dir "$PAIR_DIR" --project sellbox --target "$TARGET"
```

For NeoForge use `TARGET=neoforge-1.21.1`, `qshop_sellbox-neoforge-1.21.1-2.1.0.jar` and `qshop-neoforge-1.21.1-2.3.0.jar`. Preserve exact UTF-8 bytes when writing JSON on Windows. An offline PASS or a proposed digest is not publication approval or proof of a GitHub Actions origin.

## GitHub Actions preparation (opt-in, no publication)

`.github/workflows/prepare-release-artifact.yml` can prepare only one target per push to one of these protected branches in the canonical Sell Box repository:

| Target | Allowed branch | Java | Variable suffix |
| --- | --- | --- | --- |
| Forge 1.20.1 | `release/sellbox-2.1.0-forge120` | 17 | `FORGE120` |
| NeoForge 1.21.1 | `release/sellbox-2.1.0-neo121` | 21 | `NEO121` |

Once separately authorized, let GitHub register that exact workflow path, set `QSHOP_PREPARE_WORKFLOW_PATH` to `.github/workflows/prepare-release-artifact.yml` and set `QSHOP_PREPARE_WORKFLOW_ID` to its actual numeric GitHub workflow ID. For each intended target set `QSHOP_PREPARE_BRANCH_<suffix>` to the corresponding branch above and `QSHOP_PREPARE_SOURCE_SHA_<suffix>` to the full reviewed branch commit. To run, explicitly set `QSHOP_PREPARE_ENABLED=yes`; leave it unset otherwise. These are repository variables, not build inputs from the push. If workflow registration required an earlier unarmed first push, review and authorize a subsequent exact commit and pin that SHA before its push. The producer never accepts dispatch, tags, forks or other branches.

Supply `QSHOP_APPROVED_CORE_<suffix>` as a strict JSON object describing the **real, successful** upstream QShop producer at `.github/workflows/check-shared-multiversion.yml` on `integration/qshop-multiversion-p1`. It has these exact keys:

- `repository` (`QLNPLUS/Q-shop`), `target` (same loader/Minecraft), `workflow_path`, `head_branch`, `head_sha`;
- numeric `workflow_id`, `run_id`, `run_attempt`, and `artifact_id`;
- exact lowercase `outer_sha256` for the original REST ZIP and `manifest_sha256` for its inner lock;
- numeric `jar_size` and independently pinned `jar_sha256` for the actual published-in-Actions QShop dependency bytes (exactly QShop 2.3.0 for this lane).

The import validates the immutable original ZIP, registered workflow/run/attempt, provenance receipt, inner lock and dependency bytes before allowing the wrapper to run. Never use fabricated local IDs, an artifact from another lane, a repacked ZIP, an expired artifact, or a mutable QShop checkout. If the normal GitHub Actions token cannot read the upstream artifact ZIP, the fetch step can use a separately authorized, narrowly scoped `QSHOP_CORE_ACTIONS_READ_TOKEN` with Actions:read for the QShop repository only; no upload credential is needed or read by this workflow. Missing access fails the run without a fallback dependency.

The producer runs the matching Java wrapper with `-Pqshop_jar` pointing at that exact verified same-loader binary; it runs `check build smokeTest reobfJar` for Forge and `check build smokeTest` for NeoForge. It then archives only the exact Sell Box JAR, paired QShop JAR, binary lock, and CI provenance receipt. The Actions archive name is `qshop-release-sellbox-TARGET-HEAD_SHA-RUN_ATTEMPT`. Record the original archive SHA-256 and its artifact ID, run ID and attempt, original workflow identity, branch and head SHA, plus the independent lock and individual JAR digests. Retention is 14 days. This job never uploads to CurseForge.

## Verify first; publish only after separate approval

A future, separately authorized migration must replace the legacy publisher on the protected **default branch**; a local release branch alone does not change the live workflow. On that default branch, configure `QSHOP_PREPARE_WORKFLOW_PATH`, `QSHOP_PREPARE_WORKFLOW_ID`, `QSHOP_PREPARE_BRANCH_FORGE120` and `QSHOP_PREPARE_BRANCH_NEO121` to the exact trusted prepare workflow and per-target refs. Leave upload disabled unless a real protected `curseforge-publish` environment with required reviewers and default-branch restrictions is in place. Set `QSHOP_CURSEFORGE_PUBLISH_ENABLED=yes` and its unique `QSHOP_CURSEFORGE_ENV_TOKEN` **only** on that environment, not at repository or organization scope.

Dispatch **verify** first with the exact source SHA, run ID/attempt, artifact ID and both pinned digests. It checks the original ZIP, successful attempt and immutable JAR pair with read-only access. After separate authorization and review, an upload request additionally needs the exact `APPROVE CF ...` line from verify and the protected environment approval. The job re-verifies the original bytes and sends only the selected Sell Box JAR; it does not rebuild it, publish the paired QShop JAR or create a GitHub release. Check the provider receipt before retrying an ambiguous upload. No environment settings, token or prepare run are supplied by this local change.
