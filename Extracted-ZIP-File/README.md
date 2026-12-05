# TechMines Cleaner (Fabric, Minecraft 26.2) - NOT YET COMPILED

Client-side helper for the server's /trash GUI. Only sends normal slot clicks (shift-click), one per tick.

## Keys (rebindable under Controls > TechMines Cleaner)
| Key | Where | Action |
| --- | --- | --- |
| K | in world | Whitelist / un-whitelist the item in your hand |
| L | in world | Whitelist every named item currently in your inventory |
| Y | in world | Sends /trash |
| U | trash GUI | Move non-whitelisted items into the trash |
| O | trash GUI | Undo: move everything back |
| I | trash GUI | Confirm: close the GUI (server deletes + reports the count) |

Pressing Esc closes the GUI too, which also deletes whatever is inside.

## Safety defaults
- Whitelist = item id + plain display name (colours stripped). Colour-only differences count as the same item (keeps more).
- Hotbar is never touched (`PROTECT_HOTBAR` in TrashCleaner.java).
- Move/Confirm/Undo only work in the GUI opened by Y (or whose title contains "trash").
- Every stack is re-checked right before it is clicked.
- Whitelist file: config/techmines_cleaner_whitelist.txt (item_id<TAB>name per line).

## Build
JDK 25 + Gradle 9.3+: `gradle build` -> build/libs/techmines-cleaner-1.0.0.jar (+ Fabric API 0.150.1+26.2).

## If it fails to compile, check first
GuiGraphicsExtractor.text/item/itemDecorations/fill (Panel.java), ScreenEvents.afterExtract and
ScreenKeyboardEvents.allowKeyPress signatures, KeyMapping.matches(KeyEvent), KeyMapping.Category.register (CleanerClient.java).
