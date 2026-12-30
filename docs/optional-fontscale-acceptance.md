# Independent shared font scale (density3-font1, experimental)

The client-only optional presentation consumes ShopUi.fontRoleTokensPx, fontRoleTokens(localScale), densityCandidates, and formalHeaderHeight. Ui Lib alone owns the preference (0.75–1.50, default 1.0) and its semantic role caps. The default physical body/button/description cap is 18, heading 24 and description line 25. There is no addon-local scale, alternate static cap, or forced shrink to make a control fit.

Both physical and effective projected role receipts participate in the layout key, in addition to density. A change in physical typography masked by integer rounding of the density body cap still remeasures geometry. Native EditBox receives the same committed body cap. A quickcraft lease is not moved during a transition; the native menu closes rather than permitting mixed positions.

The shared formalBandForTransform reserves the heading and actual trailing-control ink before subsequent native screen coordinate rounding. This matters for the prior GUI4 / local zoom 1.1266 / font 0.75 issue: independently rounded heading bands could be 24px before the shared correction, insufficient for 18px title + 6px gap + 1px line. Geometry tests now verify the actual transformed screen-space band and trailing gap, not merely the pre-rounded logical dimensions.

Canonical library fixtures (actual frozen JAR SHA-256, not a reimplementation):
- Forge 1.20.1: D5986365EDF7BB061BB453C5F033F455F303B6C8E04BF5FF8871C6A5AF793C19
- NeoForge 1.21.1: DA8587F5BC10322BBEAB636D13A814A53B773D2A3D37D737B8201DFFD6EF03FE

SellBox measures actual localized supporting and action copy using the shared wrapped-text interface for the committed pane width. Description and checkbox rows allocate the actual number of role-sized lines; a longer mode caption causes two equal full-width controls to stack instead of clipping or shrinking a same-tier pair. When the measured form exceeds the viewport, its shared scrollbar reaches the complete controls. Independent native slot pitch18 and the original 63 indices/identities are unchanged. The original interval editor draft, caret, selection and focus are preserved through a density/font remeasure when still visible.

Both Java17 Forge and Java21 NeoForge CPU proofs consumed the exact frozen libraries above: 399 accepted layouts each (360 side, 39 stacked; 37 scroll; 72 stacked same-tier mode controls), 33 safe native fallback cases. Accepted by font factor 0.75/1.0/1.50 = 135/132/132. The fixture repeatedly restored and remounted the exact same 63 immutable-coordinate Slot identities across 0.75 → 1 → 1.50 → 1 → 0.75, rejected alien/tiny/replaced slots, and preserved original coordinate values. The matrix uses representative measured-length copy budgets; production obtains the real wrapped line counts from QShop's shared renderer. Real game screenshots and actual sales transactions are separate acceptance.

An infeasible layout falls back to the original native screen after exhausting shared density profiles; an unsafe lease closes instead. Previously frozen density2 artifacts are not overwritten.
