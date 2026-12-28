# Sightplane optional SellBox workspace — WIP, design not approved

This is a separate reversible experiment. The ui1 branch/artifacts and established release trees are untouched. The visual draft is deliberately **not a release**: the shared QShop-family design review must precede approval and real-client screenshot/transaction verification.

## Reusable implementation

- Both client paths use UI Lib's `UiContainerWorkspace.fit` through the optional QShop `ShopUi.workspace` API; the SellBox consumer validates the receipt and mounts only the known canonical menu with 27 sale, 27 player inventory and nine hotbar slots.
- `SellBoxWorkspaceMount` uses the QShop `ShopNativeSlots` transactional lease, one token tied to original slot identities and coordinates. It verifies coordinates before use, restores originals on resize, disabling, closing or fallback, consumes the event discovering any layout transition, and closes the real menu when integrity/restoration cannot be proven.
- Only 1.21.1 NeoForge and 1.20.1 Forge register these client sources. The original inherited 1.21.1 NeoForge tree remains clean. New English/Chinese strings are additive and unused on unsupported versions.
- The native `AbstractContainerScreen` still owns real slot rendering/hit testing, native inventory keys and packet operations. No duplicated slots, no simulated contents, no payment/ownership changes. Existing settings send/commit, command settlement, and server validation are untouched.
- No matching UI2 geometry API (including previous UI1 or older core), insufficient space, or unrecognized original slot map means original geometry **and** original styling, not a partial UI reskin. While a workspace holds a carried item, clicking the Settings tab does not hide the carried stack. Old F8 tweaks remain only in the original UI, avoiding overlap with deterministic workspace bounds.

## Temporary draft layout for review

The current placeholder places the 9×3 sell group next to the player inventory/hotbar when width permits, stacking on narrower GUI scales. Header, title and tabs share a common rectangle; owner settings use grouped, unboxed controls within bordered panels. This is a provisional scaffold to support safe geometry and layout iteration, not a final visual decision. Shared UI Library primitives own colors/edges/typography.

## Verification so far

- Both loader builds and existing `smokeTest` passed (10 credit, 80,035 market cases, 2048×5 interval projections, NBT and Jade durations per loader).
- `common/tools/test_workspace.py <UiContainerWorkspace.java> <ShopNativeSlots.java>` compiles the actual shared library and QShop binder, using final coordinate-field slot fixtures. 24 layout variants (1920×1080, 1600×1000, 1280×960; GUI 1–4, command/placed block) passed disjoint native 18-unit hover bounds, exact identity retention, coordinate mount/restore and proper tiny/foreign/replaced-slot refusal.
- The earlier optional ABI/absence fixture and 640 owner geometry cases still pass.
- No visual or transaction pass is claimed by these CPU checks. Actual integrated-client QA and design approval are outstanding.
