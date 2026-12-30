# Optional Sightplane SMALL-container integration (client experiment)

This client-only experiment targets Minecraft 1.20.1 Forge and 1.21.1 NeoForge.
It calls the real Sightplane host `dev.coverstep.ExternalContainerUi` v1 API via
cached MethodHandles; neither UI Lib nor host is a required mod dependency.
The common dependencies for the candidate are QShop font1 (fae3dfb) and
Sightplane SMALL host r2 / UI Lib (ee6c00c), using the manifest from
`smallhost1r2-freeze-ee6c00c`. Public release binaries and
other MultiVersion source paths are untouched.

- Valid matching host + enabled theme + native, proven slots: the ordinary
  host SMALL storage and player inventory profile is the actual presentation.
  Layout, edit presets, scroll and slot projection are owned by the host.
- Host absent, unsupported, disabled, rejected profile or non-native topology:
  the already implemented standalone UI Lib container remains available.
  If UI Lib/QShop theme is absent or off, native stock GUI behavior remains.
- Settings are a second-level fixed responsive overlay delegated to the same
  original screen, not another free-layout window. It uses the approved
  shared-geometry form, density/font-scale choices, one centered panel glass,
  full-width formal titles, and actual native EditBox. It has no item panes,
  no slot-remapping lease, no persisted free-layout position. Closing it
  reveals the same live host canvas and native menu. Host rejects input
  through the overlay and verifies all live slot identities/coordinates at
  modal boundaries; it may safely refuse an unsuitable modal.
- Settings forms keep the existing ownership and server validation semantics.
  A genuine container close keeps the original settlement/close path; neither
  opening nor returning from a modal issues a native container close.
- Unclaimed/offline avatar fallback uses Minecraft's actual loader-specific
  DefaultPlayerSkin asset API instead of a guessed Steve path. A known online
  owner's actual PlayerInfo remains preferred.

Current freeze: production source changes are limited to client screens,
presentation-only adapters, optional client routing, tests and isolated
platform source selection; no server menu, block entity, packet format,
permission, persistence or transaction implementation changed. Actual loaded
game tests and screenshots are independently coordinated with integrated QA;
the CPU receipts are not substitutes for that game acceptance.
## SellBox topology and settlement

The block and /sellbox temporary containers both register a true 9x3
27-slot sale area with the original real player backpack 27 and hotbar 9
(total 63 slots, all IDs exactly once). Admission compares original class,
handler identity, menu/slot IDs, player inventory identity/local indexes,
native coordinates and no carried stack/gesture. Only the actual block has a
settings modal. The command container does not invent settings controls.
Closing a delegated block settings modal retains the original interval draft
and does not trigger a close/settlement. Only the actual genuine-close
callback commits the original owner's settings once, and only an eligible
owner can do so. Normal native server removal and command settlement remain
untouched. State packet routing retains the original block screen reference.

Both endpoint builds passed (including Forge reobfuscation). Actual shared
geometry/production binder CPU proof per endpoint: 399 independent layouts,
360 wide, 39 stacked, 37 scrolling, 72 stacked mode controls, 33 safe no-fit;
216 centered settings modals with no slot geometry. All 63 real Slot
coordinate fields bind/restore exactly; replaced/alien/tiny layouts reject.
All 69 non-client production class bytes per endpoint exactly match the
density3-font1 frozen artifact, including both native settlement paths.