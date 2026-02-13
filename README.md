# MDP Android – Bluetooth Protocol Reference

Communication between the **Android tablet** and the **Raspberry Pi (RPi)** over Bluetooth SPP (Serial Port Profile).

- **UUID**: `00001101-0000-1000-8000-00805F9B34FB`
- **Encoding**: UTF-8 plain text
- **Delimiter**: each message ends with `\n` (newline)
- **Separator**: fields within a message are separated by `,` (comma)

---

## Grid & Coordinate System

| Item | Detail |
|------|--------|
| Grid size | 20 × 20 (columns 0–19, rows 0–19) |
| Origin `(0, 0)` | Bottom-left corner |
| Robot size | 3 × 3 cells; position = bottom-left cell of the 3×3 block |
| Directions | `N` (North / up), `S` (South / down), `E` (East / right), `W` (West / left) |
| Obstacle face | `N`, `E`, `S`, `W` — the side of the obstacle the image is on |

---

## Messages: Android → RPi (Outgoing)

### Movement Commands

| Message | Format | Example | Description |
|---------|--------|---------|-------------|
| Move forward | `MOVE,FWD,{dist}` | `MOVE,FWD,10` | Move robot forward by `dist` units (default 10) |
| Move backward | `MOVE,BWD,{dist}` | `MOVE,BWD,10` | Move robot backward by `dist` units (default 10) |
| Turn left | `TURN,LEFT,{angle}` | `TURN,LEFT,90` | Turn robot left by `angle` degrees (default 90) |
| Turn right | `TURN,RIGHT,{angle}` | `TURN,RIGHT,90` | Turn robot right by `angle` degrees (default 90) |

### Mission Commands

| Message | Format | Example | Description |
|---------|--------|---------|-------------|
| Start mission | `START_MISSION` | `START_MISSION` | Begin the exploration / image-recognition task |
| Stop | `STOP` | `STOP` | Emergency stop |
| Capture | `CAPTURE` | `CAPTURE` | Request image capture from the RPi camera |

### Obstacle Info

| Message | Format | Example | Description |
|---------|--------|---------|-------------|
| Add / update obstacle | `OBSTACLE,{id},{x},{y},{face}` | `OBSTACLE,1,5,10,N` | Send obstacle `id` at grid position `(x, y)` with image face direction |
| Remove obstacle | `OBSTACLE,{id},REMOVE` | `OBSTACLE,1,REMOVE` | Remove obstacle `id` from the map |

### Robot & Status Sync (optional, for debugging)

| Message | Format | Example | Description |
|---------|--------|---------|-------------|
| Robot pose | `ROBOT,{x},{y},{dir}` | `ROBOT,1,1,N` | Manually sync robot position to RPi |
| Target result | `TARGET,{obstacle_id},{target_id}` | `TARGET,1,A` | Forward a target result (rarely sent from Android) |
| Status | `STATUS,{msg}` | `STATUS,ready` | Send a free-text status string |

---

## Messages: RPi → Android (Incoming)

| Message | Format | Example | Description |
|---------|--------|---------|-------------|
| Robot pose update | `ROBOT,{x},{y},{dir}` | `ROBOT,8,12,E` | RPi tells Android the robot's current position and direction |
| Target identified | `TARGET,{obstacle_id},{target_id}` | `TARGET,3,B` | RPi reports that obstacle `obstacle_id` has been identified as target `target_id`. **Android updates the obstacle block on the map to display the target ID.** |
| Status update | `STATUS,{msg}` | `STATUS,navigating to obstacle 2` | Free-text status from RPi (shown in message history) |

---

## Target ID Display on Obstacle Blocks

When the Android receives `TARGET,{obstacle_id},{target_id}` from the RPi:

1. The obstacle block matching `obstacle_id` (1-based insertion order) on the grid is updated.
2. The **index number** on the block is **replaced** with the **Target ID** shown in large white bold text.
3. The **face indicator line** changes from **yellow** (unidentified) to **green** (identified) with a thicker stroke, making it clearly distinguishable.

**Before** receiving target: obstacle shows its index number (e.g. `1`) with a yellow face line.
**After** receiving `TARGET,1,B`: obstacle shows `B` with a green face line.

| State | Label text | Face line color | Face line width |
|-------|-----------|----------------|-----------------|
| No target ID yet | Index number (`1`, `2`, …) | Yellow | 6px |
| Target ID received | Target ID (`A`, `B`, `11`, …) | Green | 8px |

---

## Field Reference

| Field | Type | Values / Range |
|-------|------|---------------|
| `dist` | int | Distance in grid units (e.g. `10`) |
| `angle` | int | Degrees (e.g. `90`) |
| `id` / `obstacle_id` | int | Obstacle identifier (1, 2, 3, …) |
| `target_id` | string | Recognised image ID (e.g. `"A"`, `"1"`, `"Bullseye"`) |
| `x` | int | Column on the 20×20 grid (0–19) |
| `y` | int | Row on the 20×20 grid (0–19) |
| `dir` / `face` | string | `N`, `E`, `S`, `W` |
| `msg` | string | Free-form text (use values from the table below) |

---

## Standardised STATUS Messages (RPi → Android)

Both RPi and Android must use **exactly** these strings for `{msg}` in `STATUS,{msg}` so both sides can parse/display them consistently.

### General

| `{msg}` value | When to send | Example |
|---------------|-------------|---------|
| `ready` | RPi has booted, connected, and is waiting for commands | `STATUS,ready` |
| `starting` | Mission has been acknowledged and is beginning | `STATUS,starting` |
| `mission complete` | All obstacles visited / mission finished | `STATUS,mission complete` |
| `error,{detail}` | Something went wrong (free-text detail after comma) | `STATUS,error,path blocked` |

### Navigation

| `{msg}` value | When to send | Example |
|---------------|-------------|---------|
| `navigating to obstacle {id}` | Robot begins path-planning toward obstacle `id` | `STATUS,navigating to obstacle 2` |
| `reached obstacle {id}` | Robot has arrived in front of obstacle `id` | `STATUS,reached obstacle 3` |
| `returning to start` | Robot is heading back to the starting position | `STATUS,returning to start` |

### Image Recognition

| `{msg}` value | When to send | Example |
|---------------|-------------|---------|
| `looking for target {id}` | Camera is capturing / processing obstacle `id` | `STATUS,looking for target 2` |
| `target {id} found,{target_id}` | Image recognised (also send a `TARGET` message) | `STATUS,target 1 found,B` |
| `target {id} not found` | Image could not be recognised for obstacle `id` | `STATUS,target 4 not found` |

### Movement

| `{msg}` value | When to send | Example |
|---------------|-------------|---------|
| `moving forward` | Robot is executing a forward move | `STATUS,moving forward` |
| `moving backward` | Robot is executing a backward move | `STATUS,moving backward` |
| `turning left` | Robot is executing a left turn | `STATUS,turning left` |
| `turning right` | Robot is executing a right turn | `STATUS,turning right` |
| `stopped` | Robot has stopped (emergency stop or completed move) | `STATUS,stopped` |

> **Note:** `{id}` in the table above refers to the obstacle number (1-based). These are human-readable — Android displays them directly in the message history.

---

## Quick Example Flow

```
Android → RPi :  OBSTACLE,1,5,10,N                  # place obstacle 1 at (5,10) facing North
Android → RPi :  OBSTACLE,2,15,8,E                  # place obstacle 2 at (15,8) facing East
Android → RPi :  ROBOT,1,1,N                        # robot starts at (1,1) facing North
Android → RPi :  START_MISSION                       # begin task

RPi → Android  :  STATUS,starting                    # mission acknowledged
RPi → Android  :  STATUS,navigating to obstacle 1    # heading to obstacle 1
RPi → Android  :  STATUS,moving forward              # executing move
RPi → Android  :  ROBOT,5,8,E                        # robot at (5,8) facing East
RPi → Android  :  STATUS,reached obstacle 1          # arrived at obstacle 1
RPi → Android  :  STATUS,looking for target 1        # capturing image
RPi → Android  :  STATUS,target 1 found,B            # recognised as B
RPi → Android  :  TARGET,1,B                         # obstacle 1 → target B (updates map)
RPi → Android  :  STATUS,navigating to obstacle 2    # heading to obstacle 2
RPi → Android  :  ROBOT,14,8,N                       # robot at (14,8) facing North
RPi → Android  :  STATUS,reached obstacle 2          # arrived at obstacle 2
RPi → Android  :  STATUS,looking for target 2        # capturing image
RPi → Android  :  STATUS,target 2 found,C            # recognised as C
RPi → Android  :  TARGET,2,C                         # obstacle 2 → target C (updates map)
RPi → Android  :  STATUS,returning to start           # heading back
RPi → Android  :  ROBOT,1,1,N                        # robot back at start
RPi → Android  :  STATUS,mission complete             # done
```

---

## App Pages

- **Scan for device page** – discover & connect to RPi via Bluetooth
- **Main page**
    - Disconnect button
    - 20×20 grid map (obstacles + robot)
    - Send message input
    - Message history (sent, received, status)
    - Robot pose dialogue (coordinates + direction)
    - Obstacle position dialogue (coordinates + face direction)
