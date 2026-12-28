# Sightplane optional SellBox workspace (UI2 candidate)

This is the isolated A-workspace direction approved for QShop-family UI. It is a local experimental candidate, not a release. The ui1 branch/artifacts and established release trees are untouched.

## Slot presentation and authority

- Both placed and command-only clients use UI Lib's `UiContainerWorkspace.fit` through the optional QShop `ShopUi.workspace` API. The receipt is checked before mounting the known canonical menu: exactly 27 sale, 27 player inventory, and nine hotbar slots.
- `SellBoxWorkspaceMount` uses QShop's `ShopNativeSlots` transactional lease tied to the original identities and coordinates. It verifies geometry before input/render, restores original coordinates on resize, disabling, removal or fallback, consumes the event discovering a geometry transition, and closes the native menu if integrity/restoration cannot be proven.
- Ordinary bordered container groups are side-by-side in a wide viewport and stacked in a narrow viewport. The command-only menu has a header but no settings tab. No additional status widgets or special card shapes; the player inventory/hotbar retains native slots and ordering.
- The native `AbstractContainerScreen` owns all stack rendering/hit testing, inventory keys and packet operations. There are no duplicated slots, simulated inventory contents, altered payment, changed ownership checks or a second settlement path.
- Only NeoForge 1.21.1 and Forge 1.20.1 register these client sources. The inherited 1.21.1 NeoForge tree remains clean. English/Chinese strings are additive and unused on unsupported loader/version targets.
- No matching UI2 geometry API (including old UI1/core), insufficient space or unexpected original slots means complete original layout and styling. Settings cannot hide a carried stack; the item page remains active until it has been returned/placed. Legacy F8 offsets operate only in the legacy presentation.

## Settings design

The same top header and two equal peer tabs remain stable while switching. Wide view: two bordered form panels. Left is ownership (actual avatar/name/status and Claim), access permission, and notifications; right is sale rules, interval and the actual trigger conditions. Narrow view: one vertically scrollable form ordered ownership → access → sale rules → notifications. Header/tabs stay fixed. Each wide panel owns an independent scroll offset, wheel, clickable rail/dragged thumb, and scissored viewport. Every editable row must be fully visible for it to accept pointer/focus input.

Plain rows do not carry additional backgrounds. Heading/body/description caps, control height, 18px section gaps, 28px pane gutter, 6px peer spacing, description separation and matching internal padding come from shared UI Lib metrics resolved for actual display scale. The scroll lane stays inside the panel margins, with equal horizontal content insets. The native numeric EditBox still renders its real digits, caret and selection rather than simulated text; surrounding field controls use the shared library. Labels are translated and descriptions remain the library's single description style.

| Control | Authority/state retained |
| --- | --- |
| Claim | Uses the existing server `canOpen` policy (not an invented owner-only claim rule). A real owner update is displayed only on server synchronization. |
| Access, mode, notifications | Editable locally only for the matching owner or actual permission-level 2 operator who can open the box; the original server handler remains authoritative. |
| Interval and unit | Editable only when settings permission is present and Interval mode is selected. Disabled in GUI-close mode but value is retained, not reset. |
| Save/close | Existing single settings packet/validated close path; read-only UI2 form does not send unauthorized edits. |

The trigger copy explains configured interval, close scheduling, and redstone-paused scheduled sales; it does not invent price, market or wallet settings.

## Verification

- Both loaders' build and existing `smokeTest`: credit 10, market 80,035, interval 2048×5 projections, NBT/Jade durations passed.
- `common/tools/test_workspace.py <UiContainerWorkspace.java> <ShopNativeSlots.java>` compiles the actual shared library geometry and QShop binder with native-like final-coordinate slot fixtures. 24 viewport/profile/mode cases (1920×1080, 1600×1000, 1280×960; GUI1–4, command/placed) verify disjoint 18-unit native hit rectangles, all 63 slot identities, exact bind and restore. Every one of the 21 form fields can be brought fully into its viewport, resize-independent peer widths remain equal, scrollbar endpoints and tiny/foreign/replaced-slot rejection are checked.
- Previous ABI absence/incompatibility/opt-out fixture and 640 owner-geometry cases still pass. A UI1 bridge with no workspace method is explicitly refused.
- NeoForge source-set isolation assertion passes; neither UI1 nor the unsupported multi-version outputs are rebuilt.
- A fixture is not a real Minecraft sale. Integrated QA must use the frozen candidate hashes to verify actual screenshots, normal and disabled owner interactions, slot/command/wallet receipts, installer/remove/legacy fallback and server sync. These final client checks are tracked separately.
