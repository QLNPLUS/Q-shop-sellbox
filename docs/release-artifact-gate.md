# Sell Box release artifact gate

This is a verify-first workflow for **QLNPLUS/Q-shop-sellbox**, CurseForge project **1664977**. It accepts only **Forge 1.20.1 (Java 17)** or **NeoForge 1.21.1 (Java 21)**, one target per invocation. It never runs on pushes or GitHub Release events and does not build packages. The gate keeps the published Sell Box dependency `[2.0.0,3.0)` unchanged, but a candidate must carry the exact same-loader QShop **2.3.0** JAR used for its acceptance checks.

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

## Future Actions staging (not a configured producer)

Use a separate, allowlisted **prepare-only** workflow with read-only permissions and no publish step or publish credentials. It must validate the binary pair and build provenance at the exact new run SHA, not relabel a pre-existing build from another commit. In that real successful run, after local checks:

```sh
python3 -B .github/scripts/qshop-release-origin.py stage \
  --manifest "$LOCK" --artifact-dir "$PAIR_DIR" --manifest-sha256 "$LOCK_SHA256" \
  --project sellbox --target "$TARGET" --repository "$GITHUB_REPOSITORY" \
  --workflow-id "$PREPARE_WORKFLOW_ID" --workflow-path "$PREPARE_WORKFLOW_PATH" \
  --branch "$GITHUB_REF_NAME" --head-sha "$GITHUB_SHA" --run-id "$GITHUB_RUN_ID" \
  --run-attempt "$GITHUB_RUN_ATTEMPT" --out "$RUNNER_TEMP/qshop-release-bundle"
```

Archive that flat directory using official `actions/upload-artifact` pinned by commit, `if-no-files-found: error`, `overwrite: false`, and the name `qshop-release-sellbox-TARGET-HEAD_SHA-RUN_ATTEMPT` (substitute the exact values). Record the original GitHub ZIP SHA-256 and artifact ID, along with the run/attempt, allowed workflow file and ID, branch, commit and exact inner lock/JAR checksums. Keep the approved digests independently of the archive; never repack the ZIP. Local staging or test IDs are not provenance for a real upload.

## Verify first; publish only after separate approval

A future, separately authorized migration must replace the legacy publisher on the protected **default branch**; a local release branch alone does not change the live workflow. On that default branch, configure `QSHOP_PREPARE_WORKFLOW_PATH`, `QSHOP_PREPARE_WORKFLOW_ID`, `QSHOP_PREPARE_BRANCH_FORGE120` and `QSHOP_PREPARE_BRANCH_NEO121` to the exact trusted prepare workflow and per-target refs. Leave upload disabled unless a real protected `curseforge-publish` environment with required reviewers and default-branch restrictions is in place. Set `QSHOP_CURSEFORGE_PUBLISH_ENABLED=yes` and its unique `QSHOP_CURSEFORGE_ENV_TOKEN` **only** on that environment, not at repository or organization scope.

Dispatch **verify** first with the exact source SHA, run ID/attempt, artifact ID and both pinned digests. It checks the original ZIP, successful attempt and immutable JAR pair with read-only access. After separate authorization and review, an upload request additionally needs the exact `APPROVE CF ...` line from verify and the protected environment approval. The job re-verifies the original bytes and sends only the selected Sell Box JAR; it does not rebuild it, publish the paired QShop JAR or create a GitHub release. Check the provider receipt before retrying an ambiguous upload. No environment settings, token or prepare run are supplied by this local change.
