# Sell Box GUI resource pack (Forge 1.20.1)

All Sell Box-specific GUI art lives under **`assets/qshop_sellbox/textures/gui/`** in the JAR. Copy only the PNGs you want to replace into the same path in a resource pack. Keep these logical dimensions and transparent corners. A resource pack can style Sell Box without replacing any `qshop:` textures or rebuilding either mod.

| Sell Box PNGs | Size (px) | Where they appear |
| --- | --- | --- |
| `background.png` | 176 × 166 | Block Items page; slot frames are painted into this panel. Keep slot positions fixed. |
| `command_background.png` | 176 × 166 | Virtual `/sellbox` panel (independently skinnable); keep slot positions fixed. |
| `owner_background.png` | 176 × 166 | Block Settings panel (legacy filename retained). |
| `view_tab.png`, `view_tab_hover.png`, `view_tab_selected.png` | 56 × 14 each | Normal, pointed/focused, and selected tab surfaces. Drawn at QShop's native 56 x 14 size, with 3px fixed edges. |
| `view_tab_disabled.png` | 60 × 16 | Disabled tab surface; 4px fixed edges. Independent from disabled buttons. |
| `view_tab_focus.png` | 1 × 1 | Color/alpha of the two thin keyboard-focus marks. |
| `button.png`, `button_hover.png`, `button_disabled.png` | 60 × 16 each | Claim, interval unit and sell-mode buttons; 4px fixed edges. An underlined sell mode is selected, not disabled. |
| `input.png`, `input_focus.png` | 96 × 12 each | Sell interval field. |
| `checkbox_on.png`, `checkbox_on_hover.png`, `checkbox_off.png`, `checkbox_off_hover.png` | 12 × 12 each | Settings checkboxes. |

The standard tabs match QShop's trade settings editor at commit `544bfa722189e1cc0b9dd53f0d8a66dd1275128a`: `edit_tab.png`, `edit_tab_hover.png`, and `edit_tab_sel.png` are bundled as the three independently editable `view_tab*.png` files above. QShop has no separate disabled settings tab; the optional Sell Box disabled-tab state bundles the same source `button_disabled.png` under its own name. The three standard button surfaces are byte-for-byte copies of QShop's `button*.png` from that same revision. The old `tabs.png`, `small_button.png`, and `dropdown*.png` are retained for compatibility but these two screens no longer draw them. The virtual `/sellbox` screen only has item slots and no settings controls. The tab words are translations; Minecraft still supplies the font, item/skin rendering, standard tooltips, and world dimming.

For a minimal 1.20.1 resource pack, place `{"pack":{"pack_format":15,"description":"My Sell Box theme"}}` in `pack.mcmeta` at the root, add `assets/qshop_sellbox/textures/gui/` with your replacements, enable it, and press **F3+T** to reload after edits.

**资源包说明：** 将需要替换的 PNG 放到资源包内同名路径即可，不必覆盖 QShop 的材质；请保留尺寸、透明边角和物品槽坐标。设置页的旧文件名 `owner_background.png` 有意保留。文字、原版物品图标、玩家皮肤、物品提示框和世界变暗不属于这些界面贴图。
