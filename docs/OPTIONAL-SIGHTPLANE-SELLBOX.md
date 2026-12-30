# SellBox optional Sightplane presentation (experimental)

Targets in this branch: **Forge 1.20.1** and **NeoForge 1.21.1**. The item-page and command-page slot map, owner validation, market quotes, transfer and settlement logic are unchanged. This is not a backport of the UI Library to other versions.

## Activation

Install the matching GUI-capable QShop and optional Sightplane UI Library on the **client**. The full Sightplane mod and its config editor are not required. QShop owns the shared client preference in `config/qshop-client.toml`:

```toml
[presentation]
useSightplaneUi = false  # true (default): use the compatible installed library
```

An older QShop with no presentation API, a missing/unsupported library, or a disabled preference uses the original screens. There are no extra required mod dependencies or UI resource packs and no server-side UI setting. Close and reopen the screen when comparing preferences; stop Minecraft before installing or removing jars.

## What changes

| Entry | Themed presentation | Authoritative behavior retained |
|---|---|---|
| Right-click a placed Sell Box, Items tab | Bordered panel, translated captions, two tab faces and 63 slot frames | Real SellBox menu handles all 27 Sell Box + 27 inventory + 9 hotbar slots, tooltips, mouse pick/shift transfer and native inventory keys. |
| Right-click a placed Sell Box, Settings tab | Heading, owner head/name/status, claim button, equal-width mode buttons, interval field/unit, and three checkboxes | Same block, claim request and once-on-close settings handler. The input is the native numeric EditBox. Keyboard-focusable controls use the same callbacks as clicks; narration includes checked/selected state. No hidden slots receive form clicks or drags. |
| `/sellbox` | Bordered temporary-sale panel, labels, native slot frames | Still a **temporary** menu without owner/settings tabs. The server retains sole control of close-and-settle, rejects stale quotes, and decides what to return. |

### Derived layout rules

- A sale slot frame is anchored at the real slot's GUI position, one unit outside its 16×16 native item area. Do not shift menu slots or duplicate inventories to meet a style target.
- The slot-free owner form takes its padding, separation between groups and gap between peer controls from UI Lib. Plain form rows have no additional tinted rectangle. Peer mode controls use equal widths; a rounding pixel goes to the gap. The numeric field and unit button have different roles: reserve space for the widest localized unit so changing it never moves the field. On short viewports reduce whitespace before shrinking controls. User F8 nudges are relative to the semantic layout.
- The native edit field draws its real selection, cursor and digits; the library draws its frame. Rendering, mouse hit tests, focus outlines and narrated actions all share the same rectangles. The player's head is an actual skin, not a new generic icon. No new theme or parallel font renderer was introduced.

## Verification

Run from the repo root with JDK 17+ and Python 3: `python common/tools/test_optional_surface.py`. It compiles the **production** optional shim against minimal ABI fixtures (absent QShop presentation class, incompatible method set, and live enable/disable). It checks all 63 frame coordinates and skip-inactive behavior; these are not simulated market transactions. A second suite checks 640 owner-layout combinations across localized label widths, GUI scales and constrained heights.

Build each target with the matching QShop artifact as described in its Gradle file; `build smokeTest` also exercises the pre-existing credit, market, interval and item-data tests. For a real release, test both loaders with and without the library, and with the shared preference disabled. Use disposable worlds:

1. Open `/sellbox`; transfer one known-priced item in, close once, measure inventory and actual wallet before/after, reconnect and verify no repeat settlement. Check rejected/unsellable items return under the existing server policy; rendering is not evidence of payment.
2. Place `qshop_sellbox:sell_box`, open both tabs, move a stack into and back out of the true block slot. Switch modes, enter a valid interval with the keyboard, cycle units, and change the three preferences. Reopen and check server-synced settings. Test claim/owner-only behavior with an unauthorized second player.
3. Inspect English/Chinese, keyboard/narrator, multiple GUI scales and a narrow window. Open old/new views independently. Test dedicated server **without any client-only UI mod**.
4. Compare the published hashes of the candidate JARs to those used in actual client testing. No release or upload is part of this branch.

A passed build/fixture alone is not a screen capture or a real transaction receipt.

## Candidate receipts (2026-12-28)

Both production loader builds and smoke tests passed: 10 credit cases, 80,035 market checks, interval projections and NBT/Jade checks per loader. The ABI fixture also passed missing, incompatible and toggled providers; it does not exercise game rendering. The 640-case form geometry suite passed.

Separate, loopback-only dedicated servers were started with exactly two installed mods: the original QShop 2.4.1 JAR (verified to lack the optional bridge class) and the new SellBox addon. No client, UI Library, Requester, probe mod or graphics device was used in these two checks.

| Loader | Candidate SellBox SHA-256 | Actual server result |
|---|---|---|
| Forge 1.20.1 | 1402c3501f8d58a9b151ab72377bd482f75e49f172327a168c72068c35eef49c | Reached Done; placed a real sell_box; data get read 27 slots, 1200 ticks; help resolved the sellbox command. Clean stop, exit 0. |
| NeoForge 1.21.1 | 975cd62ec2cd01aafe1bb8d4e6b229f4d60928333695d0258b9610868be4d30d | Same real block/command checks and clean stop, exit 0. |

These two server checks confirm classloading and registration with the old core. They do not show client appearance or a settled wallet transaction.

## Multi-version isolation

The early NeoForge 1.21.4/1.21.5/1.21.8 port generator reads
`platforms/neoforge-1.21.1/src/main/java`. This inherited tree therefore retains all
three original client classes (SellBoxScreen, SellBoxCommandScreen and SellBoxLayoutDebug).
Only the supported 1.21.1 loader selects their replacements in `src/sightplane/java`.
Its Gradle source filter compares canonical files, so it excludes an original without
excluding the same name in the overlay. The shared bridge/geometry directory is also
registered only by 1.21.1 NeoForge and 1.20.1 Forge. Other loader/version generators
continue to consume exactly the legacy conforming sources; no presentation dependency
is added there.

Verification after the isolation-only migration:

- NeoForge 1.21.1: source-set assertion `verifySightplaneSourceIsolation` and a forced
  `compileJava` passed. All 86 compiled SellBox class entries were compared byte for byte
  with the previously frozen candidate JAR, with zero differences. No package task
  was run; its SHA-256 remains the exact candidate above.
- NeoForge 1.21.4: actual generator and `compileJava` with the pinned 2.4.1 core and
  Jade SHA-512 checked override passed.
- NeoForge 1.21.5 and 1.21.8: actual `generateSellbox121Main` passed. Across 1.21.4,
  1.21.5 and 1.21.8 each generated tree contained 31 Java files, no SellBoxSurface,
  SellBoxOwnerForm, QShop presentation or Sightplane UI imports/references. All nine
  generated screen/debug file SHA-256 hashes matched the matching baseline release
  generated files exactly.
- Forge 1.20.1 was not changed by this isolation-only correction; its original
  candidate remains unchanged. Fabric and newer native shared trees do not inherit
  the modified NeoForge 1.21.1 source overlay.
