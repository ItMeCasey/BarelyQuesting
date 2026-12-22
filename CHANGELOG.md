# Changelog

## 2026.12.3 (every build)

- Barely Core is now required. The book uses your Barely Core theme by default and Core's icons on its buttons, each with its name on hover. The old look is still there as **Classic**.
- New block: **Delivery Box**. It takes items, fluid and energy for the open quests of the team that placed it, by hand, hopper, pipe or cable, and only as much as is still needed.
- New tasks: `fluid` and `energy`, handed in at a Delivery Box. `item` tasks with **Submit** can be handed in there too.
- Quests can repeat, right away or after a time.
- Reward pools: a reward can let the player choose one entry, or give random ones by weight.
- Dependencies: any number of them can be enough, started can be enough, and a quest can limit how many of its branches are taken.
- Quests can be shown always, when a quest before them opens, when unlocked or when completed, and can hide their lines or details.
- Six quest shapes, any size from 50% to 400%, and a default shape per chapter.
- Dependency lines can be square, straight or curved, show their direction along the line, and can be colored per chapter or quest.
- Editor: mark several quests (Shift+click, drag a box, Ctrl+A), then move, copy, paste or delete them together.
- Chapters can have a background texture and pictures on the graph.
- The HUD tracker can be dragged to another spot.
- The editor shows quest ids; items in tasks and rewards are clickable everywhere.
- Every text of the interface can be translated, and quest text can use lang keys as `{my.pack.key}`.
- The recipe view opened from the book shows only the recipe card with a Barely Enough Items version that supports it.
- The FTB Quests importer reads repeats, dependency rules, visibility, shapes, reward tables, and fluid and energy tasks.

## 2026.12.2

- Fixed: off-chapter dependency lines are no longer drawn to empty grid positions ([#17](https://github.com/ItMeCasey/BarelyQuesting/issues/17)). Added optional theme `grid` color and `grid_cells` spacing.
- Added: clickable cross-chapter link markers (`node_link` sprite with hexagonal fallback) showing the linked chapter's icon next to quests with off-chapter dependencies; clicking jumps to that chapter, centers the quest, and flashes it ([#19](https://github.com/ItMeCasey/BarelyQuesting/issues/19)).
- Added: pulsing star indicator on chapter/category buttons when any completed quest in that chapter has unclaimed rewards ([#52](https://github.com/ItMeCasey/BarelyQuesting/issues/52)).
- Added: fullscreen toggle button (`[]`) next to `X` in the book header, saved via the `fullscreen` client setting ([#18](https://github.com/ItMeCasey/BarelyQuesting/issues/18)).
- Fixed: `obtain` tasks now poll the player's inventory so items inserted directly into inventory (e.g. from casting trays) complete quests automatically ([#72](https://github.com/ItMeCasey/BarelyQuesting/issues/72)).
- Added: book-level `"Claim all"` button in the header with a single `C_CLAIM_ALL` packet that claims all unclaimed rewards across completed quests and reports the count; renamed the per-quest button to `"Claim rewards"` ([#34](https://github.com/ItMeCasey/BarelyQuesting/issues/34)).
- Added: chapter HUD tracking via the `"Track"` header toggle and `tracked_chapter` client setting; shows next available quests ordered by depth and position with wrapped descriptions, clearing automatically when the chapter is finished ([#22](https://github.com/ItMeCasey/BarelyQuesting/issues/22)).

## 2026.12.1 (NeoForge builds and Forge 1.20.1)

- Fixed: the game crashed during startup with a `NullPointerException` in "Config loading" when `config/barelyquesting-client.toml` did not exist yet (a fresh NeoForge install) or had no `view` value. This affected every NeoForge build of 2026.11.9, and Forge 1.20.1 on older Forge 47 releases.
- The other four Forge builds (1.21.1, 26.1.2, 26.2, 26.3) are unchanged and stay at 2026.11.9.

## 2026.11.9

- Settings are now standard config files: `config/barelyquesting-common.toml` (server and singleplayer: `editing`, `creative_edits`, `editors`, `give_book_on_join`, `open_book_on_join`) and `config/barelyquesting-client.toml` (`hud_tracker`, `theme`, `view`, `last_chapter`, `pinned_quests`), with a comment on every value. NeoForge shows them in the in-game config screen. On NeoForge 26.3 the common file is `barelyquesting-startup.toml`. The quest book itself (`book.json`, `chapters/*.json`) is unchanged data.
- Migrating: the first start with a new toml missing copies every setting you had in `book.json` and `client.json` into it, then keeps the old file as `client.json.back` and `book.json.back` (first line says where and why it migrated, the rest is the original). `book.json` stays in place without the setting keys because it also holds the book's title and chapter order. Corrupt or partly readable files are left exactly as they are and unreadable values use their defaults. A backup is never overwritten.
- `/barelyquesting editor add` and `remove` now change the `editors` list in the toml.

## 2026.11.8

- Removed the hint text from the book: the empty-state captions, the Themes and Team dialog helper lines (the Team header now just says Solo), the editor's prompts and extra tooltip lines, the Import button that only printed a command, and the first-quest "Press J" line in the starter book. Names, values and short factual messages stay.
- ModJS: client scripts no longer get the `BarelyQuesting` global (the quest engine runs on the server); startup and server scripts are unchanged.

## 2026.11.7

- Fixed: the **x** in the corner of every dialog (Themes, Team, item picker and the rest) did nothing, because the dialog's click catcher sat on top of it. It now closes the dialog on every build. ([#1](https://github.com/ItMeCasey/BarelyQuesting/issues/1))
- Fixed (Minecraft 26.3): **Esc** did not close a dialog and Enter, Backspace, the arrow keys and Ctrl+A, C, V, X, Y, Z did nothing in the book, because 26.3 reports keys as SDL scancodes instead of GLFW codes. The 26.3 builds now translate them. ([#1](https://github.com/ItMeCasey/BarelyQuesting/issues/1))
- Fixed: text ran past the edge of the Themes and Team dialogs. Long lines now wrap inside the box (new `Ui.wrap` and `Ui.paragraph`). ([#4](https://github.com/ItMeCasey/BarelyQuesting/issues/4))
- New: `"editing": "off"` in `book.json` hides the Edit button and refuses every edit for everyone, operators included. Default `"on"`. Scripts, import and `/barelyquesting reload` still work. See the Book settings wiki page. ([#2](https://github.com/ItMeCasey/BarelyQuesting/issues/2))
- New: `give_book_on_join` gives each player a Quest Book the first time they join a world, and `open_book_on_join` opens the book then. Both default to `false`, so nothing changes unless a pack turns them on. ([#3](https://github.com/ItMeCasey/BarelyQuesting/issues/3))

## 2026.11.6 (Forge and NeoForge 26.3 only)

- Fixed: clicks in the quest book on Minecraft 26.3 used the wrong buttons (left acted as right, right did nothing). Minecraft 26.3 renumbered the mouse buttons (left is now 1, middle 2, right 3), and the mod still compared clicks against 0 and 1. The other eight builds are unchanged and stay at 2026.11.5.

## 2026.11.5

- Recipe viewers: BEI now opens from the quest panel on the 1.20.1 and 1.21.1 builds too (it was only wired on 26.x). Recipe and usage clicks and the Ctrl+J hover read were checked on real clients with JEI, REI, EMI and BEI on every 1.20.1 and 1.21.1 loader where that viewer exists.

## 2026.11.4

- Importers: Better Questing exports that keep one JSON file per quest and quest line (`DefaultQuests/Quests/...`, `QuestLines/...`) now import; FTB Quests colour codes such as `&a` no longer show in chapter and quest titles. Both found by importing real exported books.
- Scripts: `BarelyQuesting.clearListeners()` so a KubeJS or ModJS script reload replaces listeners instead of adding copies.
- Checked on real clients on all ten builds: theme switch with a resource reload, editor undo/redo and item picker, commands, HUD and toast, the Quest Book item held in hand, Ctrl+J over an inventory slot, and team create, invite, join, shared progress and disband. Location, dimension, biome, structure and checkmark tasks were exercised in a live world on one build per Minecraft version.
- The item picker takes Enter to choose the first match.

## 2026.11.3

- Ctrl+J over an item in a recipe viewer (JEI, REI, EMI, BEI) or an inventory slot opens the quest that asks for, rewards or shows that item.
- Client tours now exist for 1.20.1 and 1.21.1 and every build has been run once on a real client.

## 2026.11.2

- Added the craftable Quest Book item (a book and a gold nugget, shapeless). Right-click opens the book; it has its own creative tab.
- Fixed the Forge 1.20.1 jar: it now ships with the names the real game uses (it was unmapped and would have crashed outside a development run).
- Fixed the development client tour so it leaves edit mode before pressing Claim all (the button is not shown in edit mode, which was the earlier "claim failure").

## 2026.11.1

First release.

- Quest book with a node-graph view and a list view, chapters, quests, dependencies and locks.
- Tasks: item, craft, obtain, kill, advancement, statistic, location, dimension, biome, structure, checkmark, scripted.
- Rewards: items, XP and commands, claimed in the book (player or team scope).
- Per-player progress with shared teams; the server owns the data and syncs it.
- Resource-pack themes (Default and Parchment), F3+T reload.
- In-game editor with undo and redo; live save to JSON files in `config/barelyquesting/`.
- Commands, HUD tracker, toasts.
- ModJS and KubeJS scripting, recipe viewer clicks (JEI, REI, EMI, BEI), FTB Quests and Better Questing importers.
- Ten builds: Forge and NeoForge for Minecraft 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.
