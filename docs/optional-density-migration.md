# Optional Sightplane density workspace (experimental density2)

The themed screens require the complete compatible optional client-only QShop/Ui Lib bridge and the existing presentation preference. Without it, the original native screen remains usable. The native 63-slot lease retains the exact original identities, sale semantics and native input; fail-closed restoration prevents any mixed hit coordinates.

| Production surface | Canonical shared geometry |
| --- | --- |
| SellBoxSurface.layout | UiDensity.candidateTokensProjected, actual UiScale roles and UiContainerWorkspace.fit: requested-to-compact whole-profile negotiation, never private control/font compression. |
| SellBoxWorkspace.resolve | UiPanelContent.planRects header/body/footer and actual sale/player content; shared UiAnchor.equalPeers/fillEqualPeers navigation. Each native tab button takes its exact individual committed width. |
| SellBoxSettingsLayout | Shared UiPanelContent content and in-padding scroll lane, UiFormViewport row rectangles/offset/range, UiAnchor.rowRects native avatar/name/claim, interval+unit, checkbox icon+label; fillEqualPeers the same-tier sell modes; shared UiScrollModel thumb and inverse hit. Width constraints come from actual shared ShopUi.textWidth and native minima. |
| SellBoxScreen / SellBoxCommandScreen | Actual shared frame/title/bar/slot/control/text/scroll primitives and EditBox; density changes transactionally restore and remount native slots outside quickcraft. Command screen has no settings. |

The old unused SellBoxOwnerForm.layout experimental planner has been removed; its rectangle carrier remains. That code was not the original texture/native fallback. The live original fallback and all non-client sources are unchanged.

**Native constraints and remaining adapter geometry.** The real slot indices are 0–26 sale, 27–53 player, 54–62 hotbar, fixed pitch18. The adapter binds these to the shared workspace receipt. SellBox-specific group sequence and measured labels/native avatar are domain layout inputs. SellBoxWorkspace.resolve still computes the multi-tab root height/centering budget from native inventory plus the measured settings viewport before applying shared panel plans. SellBoxSettingsLayout.Metrics.naturalHeight sums the actual domain row specs before the shared viewport commits and validates them. A future shared multi-page workspace negotiation primitive could centralize those page budget/centering calculations; there is no private row/control/scroll planner.

A real scroll hit lane stays entirely within the one semantic inset. The requested 16/24/32 physical px may quantize to nearby realized physical pixels, or expand all four sides to preserve the scroll hit width. Same-tier fill buttons can differ by only one integer logical unit to exactly occupy the row. Shared fixed-cap text is retained.

**Verification:** both Forge 1.20.1 and NeoForge 1.21.1 built with the actual QShop density1. Both independently passed the CPU SellBoxWorkspaceProof with the matching built Sightplane UI Lib workspace2-density1 JAR: 132 layouts (120 horizontal, 12 stacked, seven scroll, 12 safe native fallback) plus exact 63-slot identity/final-field binding-restoration, alien/tiny/replaced slot rejection. The fixture uses final-coordinate mock slots and real QShop binding code; game client QA is separate. All 69 non-client class entries per target are byte-identical to panel1.
