---
title: Quests, tasks, rewards and locks
summary: How a quest is built and what each task, reward and lock type does.
---
A **quest** has a title, a description, an icon, a position on the chapter's grid, dependencies, tasks, rewards and locks. A quest is complete when all its tasks are done (or any one, with **Any task**), and it opens when its dependencies are complete and no lock is closed. **Optional** quests never block others.

## Tasks

| Type | What counts |
|---|---|
| `item` | Hold the items (counted from the inventory), or with `consume` hand them in with the Submit button. Matches ids, tags (`#minecraft:logs`) and, if asked, item data. |
| `craft` | Crafting or smelting the item. |
| `obtain` | Picking up or crafting the item, even if you give it away later. |
| `kill` | Kill an entity type or tag, `count` times. |
| `advancement` | Earn an advancement. |
| `statistic` | A game statistic (`custom`, `mined`, `crafted`, `used`, `broken`, `picked_up`, `dropped`, `killed`, `killed_by`) reaches a value. |
| `location` | Be within `radius` blocks of x y z, optionally in one dimension. |
| `dimension`, `biome`, `structure` | Be in a dimension, a biome (or biome tag), or inside a structure. |
| `fluid` | Deliver `amount` mB of a `fluid` to a Delivery Box. |
| `energy` | Deliver `amount` FE to a Delivery Box. |
| `checkmark` | The player ticks it off. |
| `scripted` | Decided by a script, see [[scripting]]. |

Progress never goes down, so a quest stays done unless it repeats.

## Delivery Box

Craft it from planks, a hopper, copper ingots and a book. It works for the team of the player who placed it. Right-click it with an item or a bucket, or connect hoppers, pipes and cables to any side. It accepts only what an open quest still needs: `fluid` and `energy` tasks, and `item` tasks with **Submit**. Right-clicking with nothing to deliver opens the book.

## Repeating quests

`repeat: true` starts the quest over once its rewards are claimed; `repeat_after` is the wait in seconds, counted from completion. In the editor a time is written like `1d 2h 30m`.

## Dependencies and visibility

| Field | Meaning |
|---|---|
| `min_dependencies` | How many of the dependencies are enough (0 means all). |
| `dependencies_started` | A started dependency counts, not only a completed one. |
| `max_branches` | How many of the quests that depend on this one may be taken. |
| `visibility` | `always`, `near` (a quest before it opens), `ready` (unlocked) or `done` (completed). |
| `hide_lines`, `hide_details` | Hide the dependency lines, or the tasks and rewards until it opens. |

## Rewards

| Type | Gives |
|---|---|
| `item` | Items (what does not fit drops at the player's feet). |
| `xp` | Experience `points` or `levels`. |
| `choice` | The player picks one entry of a reward `pool`. |
| `random` | `draws` random entries of a reward `pool`, by weight. |
| `command` | Runs a command as the server with the player as `@s`; `{player}` is the name. |
| `scripted` | Whatever the script does. |

Each reward has a **scope**: `player` (every team member can claim it) or `team` (claimed once for the whole team). `auto: true` claims it the moment the quest completes.

### Reward pools

`reward_pools` in `book.json` holds lists of rewards that `choice` and `random` rewards use. Edit them with the **Reward pools** button.

```json
"reward_pools": [{
  "id": "supplies", "title": "Supplies",
  "entries": [
    { "type": "item", "item": "16x minecraft:torch", "weight": 5 },
    { "type": "xp", "amount": 30, "weight": 2 }
  ]
}]
```

## Locks

`quest` (another quest must be done), `time` (open from and/or until a date) and `script` (a script condition).

## Files

```json
{
  "id": "wood",
  "title": "Gather Wood",
  "description": "Punch a tree and **collect 4 logs**.",
  "icon": "minecraft:oak_log",
  "x": 0, "y": 0,
  "dependencies": [],
  "tasks": [{ "id": "t0", "type": "obtain", "item": { "tag": "minecraft:logs", "count": 4 } }],
  "rewards": [{ "id": "r0", "type": "item", "item": { "item": "minecraft:apple", "count": 8 } }]
}
```

A quest can also have a `shape` (`tile`, `plaque`, `ticket`, `crest`, `banner`, `burst`), a `size` from 0.5 to 4 and a `line_color`. A chapter can have a `shape` for its quests, `lines` (`square`, `straight`, `curved`), a `line_color`, a `background` texture and `images`.

Titles and descriptions can use translations: `{my.pack.quest.title}` is replaced by that key from a resource pack's lang file.

Descriptions use a small markup: `**bold**`, `*italic*`, `__underline__`, `~~strike~~`, `&c` color codes (`&r` resets) and `[label](https://link)`.
