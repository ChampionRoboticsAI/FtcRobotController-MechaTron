# LimeLight 3A Vision Camera

We have connected a LimeLight 3A vision camera to USB 3.0 port on the REV Control Hub.

Mounting (measured): the robot is a 17.5 in. cube. The camera is on the front (the side the catapult shoots from), **centred left to right**, 5.5 in. ahead of the robot centre, 16.5 in. above the tiles, tilted **up 46°**. (It was moved here from 3 in. from the left side, tilted up 40°, when the flower hood was removed.)

## Objective

The FTC BioBuzz season theme has AprilTags attached to four hives on the field. The AprilTags details on available in FTC Competition Manual Page 74. Below is a list of objectives we need to accomplish using the LimeLight and AprilTags integration.

- The robot need to read the AprilTags and identify and set its aliance (Red or Blue).
- The robot need to identify it's location based on the placing of AprilTags (RED SCORING, RED AUDIENCE, BLUE SCORING, BLUE AUDIENCE). Details are on page 77 of completion manual and AprilTag section of Playing Field resource page.
- The robot need to be able to identify if the hive with AprilTag attached is UP or DOWN.
- The robot need to be able to identify it's aliance color (RED/BLUE), then identify if the hive is UP. This means the Hive is ready to shoot pollen into and score. 
- If the Hive is DOWN then it's not available to score.
- The robot need to be able to automatically align itself directly in front of the AprilTags or at a 35 to 45 degree angle left or right side of the April tags so it has a clear angle to shoot pollen into the hive. This is intended to increase accuracy and more scoring angles.

## Documentation

- [Competition Manual](https://ftc-resources.firstinspires.org/ftc/game/manual)
- [Playing Field](https://ftc-resources.firstinspires.org/ftc/field)
- [LimeLight 3A](https://limelightvision.io/products/limelight-3a)
- [Quick Setup](https://docs.limelightvision.io/docs/docs-limelight/getting-started/limelight-3a)
- [AprilTags](https://docs.limelightvision.io/docs/docs-limelight/pipeline-apriltag/apriltags)
- [FTC Java programming guide](https://docs.limelightvision.io/docs/docs-limelight/apis/ftc-programming)
- [3D coordinate systems](https://docs.limelightvision.io/docs/docs-limelight/pipeline-apriltag/apriltag-coordinate-systems)
- SDK sample: `FtcRobotController/.../external/samples/SensorLimelight3A.java`
- SDK tag library: `AprilTagGameDatabase.getBioBuzzTagLibrary()` (FTC SDK 12.0 `Vision` artifact)

---

## 1. What the manual actually says (Competition Manual TU11)

| Fact | Where |
|---|---|
| There is **1 HIVE Structure** in the centre of the field holding **2 HIVES** (one red, one blue). Each HIVE has **2 CELLS**. So the "four hives" are really **four CELLS**. | 9.2, 9.6 |
| Each HIVE is a seesaw (bi-stable). Exactly **one CELL of each HIVE faces UP** at any time. LAUNCHING enough POLLEN/NECTAR into the UP CELL **TIPS** the HIVE, and then the other CELL is UP. | 9.6, 10.5.1 |
| UP CELL opening: 53.5 in. (bottom) to 65.6 in. (top) above the tiles. A DOWN CELL hangs as low as 30.6 in. The HIVES are 25.5 in. apart, centre to centre. | Fig. 9-10 |
| Each CELL has an **AprilTag Cluster** on its **bottom face, facing down towards the tiles**. A cluster is 4 tags (36h11, **3.25 in. = 82.55 mm**) in a row, with tag centres at ±2.75 in. and ±6.5 in. | 9.9, Fig. 9-15 |
| Tag IDs: **30-33 RED SCORING** (far side), **34-37 RED AUDIENCE**, **38-41 BLUE AUDIENCE**, **42-45 BLUE SCORING** (far side). | 9.9 |
| Match start: **RED AUDIENCE and BLUE SCORING are UP**; RED SCORING and BLUE AUDIENCE are DOWN ("the CELL that points at a FLOWER is tilted down"). | 10.3.1, Fig. 10-2 |
| Red alliance is on the left of the audience; red uses field columns A-C, blue uses D-F. The field is **rotationally symmetric (180°)**, not mirror-symmetric. | 9.5, G304 |
| HIVE TIP = **20 pts** in AUTO and TELEOP. TIPS completed before TELEOP count as AUTO. POLLINATOR RPs at **4** and **7 TIPS**. SWARM RP: LEAVE + PARK points ≥ 16. | 10.5.5 |
| **Only** launching into an UP CELL may cause a TIP. Deliberately launching into a CELL's outside (bottom, sides, top) is G417.C (MAJOR FOUL, YELLOW CARD if strategic). | 10.5.1, G417 |
| The Limelight 3A is a **legal** programmable vision coprocessor, allowed on Control Hub USB. | R702, Table 12-9, R707, R708 |
| SDK note: "since BIOBUZZ AprilTags move, they are not suitable for absolute field localization." | README v12.0 |

## 2. Objectives: validation and what we built

| # | Your objective | Verdict | What the code does |
|---|---|---|---|
| 1 | Read the tags and set our alliance | **Valid, with a limit.** Both HIVES sit together in the centre, so seeing a red tag does not mean we are red. What does work: at the start the robot **faces its own HIVE** (robots start on their own half, G304.A), so the CELL straight ahead gives the alliance. | During INIT, the alliance comes from the CELL straight ahead, or from which side of the HIVE Structure we are on. The drivers can override it with the D-pad. Autonomous passes it to TeleOp. |
| 2 | Know our location (RED SCORING / RED AUDIENCE / ...) | **Reframed.** These names belong to CELLS, not robot locations. We use the tags to measure **where the robot is relative to the CELL** (distance, bearing, side angle), which is what aiming needs. Pinpoint odometry keeps doing field position. | `CellSighting`: distance, bearing and side angle to each CELL in view. INIT also says which CELL the robot faces and whether this autonomous route expects it. |
| 3 | Is the CELL UP or DOWN? | **Valid, and reliable.** The UP CELL's tags are ~47-53 in. high and the DOWN CELL's ~31-36 in., so **tag height** separates them. | `HiveVision.UP_HEIGHT_THRESHOLD_IN` (42 in.). Seeing either CELL of a HIVE tells you both. |
| 4 | Our alliance + our CELL UP = ready to score | **Valid.** | `targetSighting()` = our alliance's UP CELL in view. The TeleOp lightbar turns green when you are in the shot window. |
| 5 | DOWN = not available | **Valid, and it matters for fouls.** Launching at a DOWN CELL is wasted and can be G417.C. | Autonomous skips the launch if the CELL is DOWN. TeleOp shows a PURPLE lightbar when only a DOWN CELL is in view. |
| 6 | Auto-align in front, or 35-45° left/right | **Valid.** Side angles cost a little opening width (20 in. × cos 40° ≈ 15 in.), which is still plenty, and they give more places to shoot from when traffic blocks the front. | TeleOp: hold D-pad up / left / right. Autonomous: `aimAt(cell, angle)`. The side angle is `ShotTarget.SIDE_APPROACH_DEG` (40°). |

### Extra findings from reviewing the code against the manual

1. **The "Mirrored" autonomous routes are wrong for this field.** They flip x only (mirror), but the field is rotated 180° between alliances. Example: Scenario 1 (Mirrored) ends at x 132, y 94, but the other alliance's LOADING ZONE is on the opposite wall half, so it misses AUTO PARK (5 pts) and the SWARM RP. Mirrored Scenario 1 also launches its preload at a DOWN CELL.
2. **The originals already work for both alliances.** Because of the 180° symmetry, the same route is correct for RED from the audience wall and for BLUE from the far wall. So no "Rotated" copies are needed; see the placement table in section 5.
3. **Scenario 2** waited 10 s and then launched at a CELL that starts DOWN. That only scores if the partner tipped the HIVE first. It now waits for the CELL to turn UP (and launches as soon as it does), or keeps the POLLEN.
4. **Scenario 3** launched its collected POLLEN at the far CELL, which starts DOWN. It now checks first and picks the CELL that is UP.

## 3. Strategy for Meet 3

The game is decided by **TIPS** (20 pts each, plus RPs at 4 and 7). Vision raises our TIP rate in four ways:

1. **Never waste a shot on a DOWN CELL.** Autonomous skips it. TeleOp: lightbar PURPLE means stop and go round.
2. **Same shot every time.** The catapult is a fixed-power launcher, so accuracy depends almost entirely on distance and heading. Auto-align puts the robot at the calibrated distance (`SHOT_DISTANCE_IN`) and points it at the CELL every time. When the lightbar is GREEN, press R1.
3. **Know when the HIVE TIPS.** A double rumble means our UP CELL just switched sides. Drive round the HIVE to the other side right away, without waiting to see it.
4. **More shooting spots.** Front plus 40° left and right give three spots per CELL.
   - Prefer the **outer** side, towards your alliance wall, away from the other HIVE (25.5 in. away) and from opponents:

     | Shooting at | Outer side |
     |---|---|
     | RED AUDIENCE | D-pad **left** |
     | RED SCORING | D-pad **right** |
     | BLUE AUDIENCE | D-pad **right** |
     | BLUE SCORING | D-pad **left** |

**Alliance plan to discuss with partners ("one robot per side"):** one robot works the AUDIENCE CELL and the other the SCORING CELL of our HIVE. Whoever's CELL is UP shoots while the other collects POLLEN on its side. After a TIP, the other robot is already in position, so nobody has to drive round the HIVE Structure. Both robots' lightbars show whose turn it is. This is the fastest route to the 4-TIP and 7-TIP RPs.

**Autonomous, now vision-aware:**
- Scenario 1 / 3: squares up at the shot distance before the preload launch. This fixes small placement errors.
- Scenario 2: launches as soon as the partner's TIP makes our CELL UP, and never at a DOWN CELL.
- Scenario 3: after Path2, shoots the far CELL if the preload tipped the HIVE. Otherwise it drives back and shoots the start CELL (with time guards).
- INIT tells the drive team the alliance and whether the robot is facing the CELL this route expects. This catches a wrong OpMode or wrong placement before the match.

**Other ideas (not coded yet; test before using):**
- In Scenario 2, run the 5 s flower-hood pop **during** the 10 s start delay instead of after the launch, to get about 5 s back for Path1. Only do this if popping the hood does not get in the way of the catapult.
- Find out on the practice field **how many POLLEN it takes to TIP** a CELL. That number decides whether 4 preload POLLEN can tip the HIVE in AUTO.
- Field lighting differs at every venue. Re-check exposure on the practice field (section 6, step 6).

## 4. Hardware setup

1. **Mounting**: front middle of the robot, on the catapult side. Use 2+ M3/M4 screws into the 3A's threaded holes, or #10 bolts with nylock nuts through the body. It must not move: a 1° change in tilt moves the computed height by about 1 in. at 50 in.
2. **Tilt**: 46° up (current). The 3A's vertical field of view is 42°, so it sees from 25° to 67° above level. At the shot distance (~50 in.) the UP CELL is in the lower half of the image.
   - The DOWN CELL is **below the bottom of the image** at the shot distance. It only comes into view when the robot centre is closer than about 37-47 in. That is fine for scoring, because seeing the UP CELL tells you both CELLs of that HIVE.
   - Far away, the UP CELL's lowest tags leave the bottom of the image beyond about 70 in. from the robot centre (it was about 94 in. at 40°). If sightings drop out from far away, lower the tilt and update `CAMERA_PITCH_DEG`.
3. **Cable**: USB-C (camera) to USB-A in the Control Hub's **blue USB 3.0** port. Strain-relieve it with a zip tie so the plug cannot work loose; a loose plug drops the camera in the middle of a match. Nothing else is needed: the 3A is powered over USB (4 W max).
4. **Heat**: the 3A's case is its heatsink and gets hot by design. Keep airflow around it and don't wrap it.

## 5. Step-by-step: configure the Limelight

### A. Update the firmware and set it up from a laptop (once, then after every LimelightOS update)

1. On a Windows laptop, install **Limelight Hardware Manager** and download the latest **LimelightOS** image for the 3A from the Limelight downloads page. Firmware updates are allowed (R702).
2. Flashing erases all pipelines. If you have pipelines you want to keep, back them up first: in the web UI, open each pipeline and use **Download/Upload pipeline**.
3. Flash: unplug everything. **Hold the small config button** on the 3A while plugging its USB-C into the laptop. In Hardware Manager, open the **Flash OS** tab, select the image, click **Refresh Device List**, pick the device and click **Flash Device**. Wait until it finishes, then unplug.
4. Plug the 3A into the laptop normally (without holding the button). Wait 15-20 s for the **green LED**.
5. Open **http://limelight.local:5801** (or double-click the device in Hardware Manager).
6. **Settings tab**: set the **Team Number**, then click **Restart Vision Client**.

### B. Build the AprilTag pipeline (slot 0)

In the web UI, select **pipeline 0** (the code uses `HiveVision.APRILTAG_PIPELINE = 0`).

| Tab | Setting | Value | Why |
|---|---|---|---|
| Pipeline | Pipeline Type | **Fiducial Markers** (AprilTag) | |
| Input | Resolution | **640 x 480** (about 50 fps) | Fast frames for auto-align. Switch to 1280 x 960 (about 20 fps) only if tags are lost beyond about 90 in. |
| Input | Exposure (units of 0.01 ms) | Start at **800** (8 ms). Tune it with the steps below the table. Usual range **300-1000** (3-10 ms). | Short exposure means less motion blur while driving. A value of 10 is only 0.1 ms, which gives a black image. |
| Input | Black Level | **0** | |
| Input | Gain | Start in the **upper middle** of the slider and raise it if the image is dark at short exposure | Makes up for the short exposure; too much gain adds noise and the tags flicker |
| Standard | Marker Family | **AprilTag Classic 36h11** | Manual 9.9 |
| Standard | Marker Size | **82.55 mm** | 3.25 in. tags. **If this is wrong, every distance and height is wrong.** |
| Standard | ID Filters | `30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45` | Ignores any non-HIVE tags |
| Standard | Detector Downscale | **1** (or 1.5) | Downscale reduces range; the 3.25 in. tags are small |
| Advanced | Full 3D | **On** | The code needs each tag's 3D pose |
| 3D / Robot | Camera pose in robot space | Optional | Our code does its own conversion using the `HiveVision.CAMERA_*` constants, so this does not change our numbers. Filling it in only helps the web UI's 3D view. |

**Tuning exposure and gain** (do it at the venue; lighting differs). Run **BioBuzz: Limelight Vision Test** with a CELL in view at the shot spot.
1. Set Exposure **800** and Gain in the upper middle of its slider. The tags should look crisp black and white, and the room behind them can look dark; that is fine.
2. Lower Exposure in steps of about 100 until a tag starts to flicker (`tags` count drops) or the Limelight stops seeing it.
3. Set it back about **200 higher** than that point.
4. Drive and turn past the CELL at match speed. If the tags drop out, there is motion blur: lower Exposure by 100 and raise Gain to compensate.
5. Write the final values in the Lessons Learned log.

As a rough guide: bright competition lighting usually ends around 300-600, and a dim gym or classroom around 800-1200. If even 1500 (15 ms) is still too dark, raise Gain rather than Exposure.

Click **Save** (upload the pipeline) when done. Leave pipelines 1-9 alone.

> FTC tag size check: with the marker size right, a tag held 40 in. in front of the lens should show about 1.0 m of z (t6t_cs) in the web UI's 3D view.

### C. Connect it to the robot

1. Plug the 3A into the Control Hub's **USB 3.0** port and power the robot. Wait about 20 s.
2. Driver Hub: **⋮ → Configure Robot → Edit** the active configuration → **Scan**.
3. A new **Ethernet Device** appears in the top-level list, like a webcam would. The small text under it is the IP address the Control Hub was given; that is not the Limelight's own address.
4. Tap it and rename it to **`limelight`** (lower case, exactly). The code uses `HiveVision.DEVICE_NAME = "limelight"`.
5. **Save** the configuration and make sure it is the **active** one. Restart the Robot when asked.

To reach the web UI while it is on the robot: connect the laptop to the Control Hub's Wi-Fi and try `http://172.29.0.1:5801`. If that address does not load, unplug the 3A and use the laptop method in A.4. The pipeline lives on the camera itself, so it works the same either way.

### D. Code settings to check before the first run

In `vision/HiveVision.java` (top of the class):

| Constant | Value | Measure |
|---|---|---|
| `CAMERA_FORWARD_IN` | 5.5 (measured) | Centre of the lens ahead of the robot centre (the robot centre is 8.75 in. behind the front face) |
| `CAMERA_LEFT_IN` | 0.0 (measured, front middle) | Centre of the **lens** left of the robot's centreline (not the edge of the case) |
| `CAMERA_HEIGHT_IN` | 16.5 (measured) | Centre of the lens above the tiles |
| `CAMERA_PITCH_DEG` | 46.0 | Up from level; check with a phone inclinometer on the camera face |
| `CAMERA_YAW_DEG` | 0.0 | Camera turned left (+) or right (-). Calibrate it with section 6.1 if the robot lines up beside the CELL |

## 6. Calibrate on the field (about 15 minutes, nothing moves)

Run **BioBuzz: Limelight Vision Test** (TeleOp list, group *BioBuzz Test*).

1. **Status**: "Limelight connected", fps 30-50. If it shows "NOT FOUND", the configuration name is wrong (section 5C).
2. **Height check**: put the robot in front of an **UP** CELL. Its `height` should read about **45-55 in.**, and a DOWN CELL about **30-38 in.**
   - If both read too high or too low, re-measure `CAMERA_HEIGHT_IN` and `CAMERA_PITCH_DEG`.
   - Set `UP_HEIGHT_THRESHOLD_IN` halfway between the two readings (default 42).
3. **Distance check**: tape-measure from the robot centre to the point on the floor under the middle of the tag sticker. Compare with `dist`; it should be within 1-2 in. If it is off by a fixed percentage, the marker size (82.55 mm) is wrong in the pipeline.
4. **Shot distance**: place the robot where the preload shot scores, for example the Scenario 1 start. Copy `dist` into `ShotTarget.SHOT_DISTANCE_IN`. Do 5 test shots from a FRONT and a 40° spot to confirm.
5. **Order check**: with 2+ tags of one CELL in view, the "order check" line must say **OK**. If it says "looks reversed", set `HiveVision.TAG_ORDER_SIGN = -1`. This only affects single-tag estimates.
6. **Venue lighting**: on the practice field, watch the fps and whether the tags drop out while driving. Re-tune exposure and gain (section 5B) if needed.
7. **TeleOp align test**: wheels on the tiles, hold **D-pad up** in front of an UP CELL.
   - If it overshoots or wobbles, lower `HiveAligner.DRIVE_KP` / `TURN_KP`.
   - If it stops short, raise `DRIVE_KS` / `TURN_KS`.
   - Then test D-pad left and right.
8. **Left/right alignment**: if the robot lines up a little left or right of the CELL, follow section 6.1.

### 6.1 Fix left/right alignment (robot lines up beside the CELL)

**What "aligned" means.** The robot aims at the **middle of the 4-tag sticker**: the gap between the 2nd and 3rd tag (for example between tags 31 and 32). That is the CELL's centreline. It does **not** aim at one tag, so judge the result against the middle of the sticker.

**What causes an offset**, from most to least likely:

| Cause | Setting | How it shows up |
|---|---|---|
| Camera turned a little left or right on its mount | `HiveVision.CAMERA_YAW_DEG` | Same angle of error at every distance; the 40° side positions are skewed too |
| Lens position measured to the case, not the lens | `HiveVision.CAMERA_LEFT_IN` | Error gets bigger as the robot gets closer |
| Camera tilted sideways (roll) | Fix the mount | Error changes when the CELL is high vs low in the image |
| Catapult throws to one side | `ShotTarget.AIM_TRIM_DEG` | `square check` reads 0 but POLLEN still lands to one side |
| Robot stops at the edge of the heading tolerance | `HiveAligner.HEADING_TOLERANCE_DEG` | Always about 2° short on the side it turned from |

**You need:** the robot, a tape measure, painter's tape, a string with a small weight (plumb line), and the **BioBuzz: Limelight Vision Test** OpMode (nothing moves in it).

#### Step 1: Check the camera mount

1. Make sure the Limelight is screwed tight and cannot wobble.
2. Look at it from the front: it must not be tilted sideways (roll). The code assumes it is level side to side.
3. Check the up tilt with a phone inclinometer on the camera face. It should match `CAMERA_PITCH_DEG` (46).

#### Step 2: Measure the lens position

1. Find the robot's centreline: the line from front to back through the middle of the 17.5 in. frame.
2. Measure from that line to the **centre of the lens** (the lens is not in the middle of the Limelight case).
3. Put that number in `CAMERA_LEFT_IN` (inches, + = lens is left of the centreline).
4. Measure the lens height above the tiles (`CAMERA_HEIGHT_IN`) and how far the lens is ahead of the robot centre (`CAMERA_FORWARD_IN`).

#### Step 3: Mark a "straight in front" line on the field

1. Hang the plumb line from the **middle of the tag sticker** (between the 2nd and 3rd tag) of an UP CELL.
2. Mark the point on the tiles under it with painter's tape.
3. Run a straight tape line out from that point, square to the CELL (perpendicular to the row of tags), for about 80 in.
4. Mark 30 in., 50 in. and 70 in. along it.

#### Step 4: Calibrate `CAMERA_YAW_DEG`

1. Deploy the code and run **BioBuzz: Limelight Vision Test**.
2. Place the robot so its centre is on the line at the **50 in.** mark and it points **exactly along the line** at the CELL. Line the robot's front edge up square to the tape.
3. Read the CELL's `square check` line, for example: `square check: left 0.4 in, bearing -2.6 -> if squared by hand, set CAMERA_YAW_DEG = 2.6`.
4. `left` and `bearing` should both be about 0 (within 0.5 in. and 0.5°).
5. If `bearing` is off by more than 0.5°, copy the suggested value into `CAMERA_YAW_DEG` in `vision/HiveVision.java`, redeploy, and check again. It should now read about 0.

#### Step 5: Check at other distances

1. Move the robot to the **30 in.** and **70 in.** marks (still centred and pointing along the line) and read `square check` each time.
2. If `bearing` is about 0 at all three distances, you are done.
3. If the error is **bigger up close** than far away, `CAMERA_LEFT_IN` is off:
   - `bearing` negative (CELL seen to the right): **raise** `CAMERA_LEFT_IN` by 0.25 in. at a time.
   - `bearing` positive (CELL seen to the left): **lower** it by 0.25 in. at a time.
   - Re-check at 30 in. and 70 in. after each change, then repeat Step 4 at 50 in.

#### Step 6: Test the auto-align

1. Run **BioBuzz: TeleOp**, start the robot off to one side of the line, and hold **D-pad up**. It should stop centred on the tape line at the shot distance, pointing at the middle of the sticker.
2. Hold **D-pad left** and **D-pad right**. The robot should stop about 40° either side of the line, pointing at the middle of the sticker. The `side` value in Vision Test should read about +40 and -40.
3. If it always stops about 2° short on one side, lower `HiveAligner.HEADING_TOLERANCE_DEG` from 2.0 to 1.0. If it then wobbles back and forth, lower `TURN_KP` a little.

#### Step 7: Test-shoot and trim (only after Steps 4-6)

1. From the FRONT spot, launch 5 shots and note where the POLLEN lands relative to the middle of the CELL.
2. If they land consistently to one side, set `ShotTarget.AIM_TRIM_DEG`:
   - Landing **right** of centre: use a **positive** trim (aims further left).
   - Landing **left** of centre: use a **negative** trim (aims further right).
   - About **1° per 1 in.** of miss at 50 in.
3. Repeat 5 shots from the FRONT and both 40° spots. The trim applies to TeleOp align, Triangle aim-only, the green "ready" light and Autonomous aiming.

Do **not** use `AIM_TRIM_DEG` to fix a camera problem: if `square check` does not read about 0, go back to Steps 1-5.

#### Record the results

Write the final `CAMERA_*`, `AIM_TRIM_DEG` and `HEADING_TOLERANCE_DEG` values in the Lessons Learned log. Re-check Step 4 whenever the camera is bumped, removed or re-mounted.

## 7. Using it

### TeleOp (full map in GAMEPAD_MAPPING.md)

| Input | Action |
|---|---|
| INIT: D-pad left / right | Alliance RED / BLUE (Autonomous sets this automatically) |
| Hold D-pad up | Drive to the FRONT shot spot of our UP CELL and face it |
| Hold D-pad left / right | Drive to the 40° LEFT / RIGHT shot spot (needs 2+ tags in view) |
| Hold Triangle | Aim only: turn to face the UP CELL, left stick still drives |
| Lightbar GREEN | In the shot window: launch (R1) |
| Lightbar red / blue | Our UP CELL is in view |
| Lightbar PURPLE | Only a DOWN CELL in view: don't shoot, go to the other side |
| Lightbar WHITE | No HIVE in view |
| Short rumble | Just entered the shot window |
| Double rumble | Our HIVE TIPPED: the UP CELL is now on the other side |

If the UP CELL is not in view while holding an align button, the sticks drive normally, so you can drive it into view.

### Autonomous: which OpMode for which start (after coordinating with your partner)

All routes are drawn for **RED** in the Pedro Visualizer (audience wall y = 0, red wall x = 0); the same OpMode works for BLUE. Place the robot with its back on the wall named below and its **centre the given distance from your own ALLIANCE wall** (the wall your drive team stands behind), facing the HIVE.

| Our start side | RED | BLUE | Robot faces |
|---|---|---|---|
| **AUDIENCE** side of the HIVE (back on the audience wall) | Scenario 1 or 3 (centre 58.5 in. from the red wall) | Scenario 2 (centre 59 in. from the blue wall) | RED: UP CELL / BLUE: DOWN CELL |
| **SCORING** side of the HIVE (back on the far wall) | Scenario 2 (centre 59 in. from the red wall) | Scenario 1 or 3 (centre 58.5 in. from the blue wall) | RED: DOWN CELL / BLUE: UP CELL |

During INIT, check that the telemetry shows:
- `Alliance: RED (from AprilTags)` or `BLUE`. If it says *NOT DETECTED*, set it with the D-pad.
- `Start check: ... OK for this route`. A `!!` line means a wrong OpMode or placement.

The Mirrored OpModes are unchanged but do not end in the correct LOADING ZONE (section 2). Avoid them unless you only need LEAVE.

## 8. Tuning reference

| File | Constant | Default | What it does |
|---|---|---|---|
| `vision/HiveVision.java` | `CAMERA_*` | see 5D | Camera mount, used to turn camera data into robot coordinates |
| | `UP_HEIGHT_THRESHOLD_IN` | 42 | Tag height splitting UP from DOWN |
| | `MAX_STALENESS_MS` / `SIGHTING_HOLD_SECONDS` | 150 / 0.3 | Drop old frames; ride through brief dropouts |
| | `STATE_MEMORY_SECONDS` | 5 | How long a seen UP/DOWN state is trusted |
| | `TIP_CONFIRM_FRAMES` | 3 | Frames that must agree before a TIP is counted |
| `vision/ShotTarget.java` | `SHOT_DISTANCE_IN` | 50 (**calibrate**) | Robot centre to CELL distance for a scoring shot |
| | `SIDE_APPROACH_DEG` | 40 | Side shot angle (35-45 per our objective) |
| | `SHOT_DISTANCE_TOLERANCE_IN` / `AIM_TOLERANCE_DEG` | 3 / 3 | Green lightbar window |
| | `AIM_TRIM_DEG` | 0 | Shooter trim (+ = aim left). Set only after the camera is calibrated (section 6.1) |
| `vision/HiveAligner.java` | `DRIVE_KP/KS`, `TURN_KP/KS`, `MAX_*` | 0.035/0.06, 0.015/0.05 | TeleOp auto-align response |
| `auto/BioBuzzAutoBase.java` | `VISION_WAIT_SECONDS` | 0.6 | How long Autonomous looks for a CELL |
| | `MAX_AIM_MOVE_IN` / `MAX_AIM_TURN_DEG` | 18 / 30 | Ignore corrections larger than this (bad readings) |
| | `AIM_SPEED` | 20 in/s | Speed of Autonomous aim moves |
| | `LAUNCH_WHEN_UNKNOWN` | true | Without vision, launch anyway (the pre-vision behaviour) |
| `auto/Scenario2Auto.java` | `LAUNCH_EARLY_WHEN_UP` / `MAX_EXTRA_WAIT_SECONDS` | true / 3 | Launch as soon as the partner's TIP makes our CELL UP |
| `auto/Scenario3Auto.java` | `REROUTE_TO_START_CELL` / `REROUTE_DEADLINE_SECONDS` / `PARK_DEADLINE_SECONDS` | true / 20 / 25 | Fallback when the far CELL is DOWN |

## 9. Troubleshooting

| Symptom | Fix |
|---|---|
| Telemetry `Vision: NO LIMELIGHT` | The configuration is missing an Ethernet Device named `limelight`, or the wrong configuration is active |
| Connected but `no tags` | Pipeline 0 is not Fiducial; ID filter typo; lens dirty; exposure too low for the venue |
| Distances off by a constant ratio | Marker size is not 82.55 mm |
| UP shows as DOWN (or the reverse) | Re-measure the camera height and tilt; adjust `UP_HEIGHT_THRESHOLD_IN` |
| Side align says "needs 2+ tags" | Too close or too far off-angle; back up so more of the sticker is in view |
| Robot lines up a little left or right of the CELL | Section 6.1: calibrate `CAMERA_YAW_DEG` / `CAMERA_LEFT_IN` first, then `AIM_TRIM_DEG` |
| Align oscillates | Lower `DRIVE_KP` / `TURN_KP`; check that the fps is above 30 |
| Camera drops out mid-match | USB cable strain relief; use a short, good cable; the robot keeps working without it |

## 10. Code map

| File | Purpose |
|---|---|
| `vision/Alliance.java`, `vision/HiveCell.java` | Field model: 4 CELLS, tag IDs, which CELL is UP at the start |
| `vision/HiveVision.java` | Limelight subsystem: tag → robot coordinates, UP/DOWN, TIP tracking, alliance and start detection |
| `vision/CellSighting.java` | One CELL seen: distance, bearing, height, side angle |
| `vision/ShotTarget.java` | Shot spot maths (front / 40° left / right) and the "ready to shoot" check |
| `vision/HiveAligner.java` | TeleOp auto-align controller |
| `LimelightVisionTest.java` | Calibration OpMode (no movement) |
| `Robot.java` | Creates `vision`; `update()` reads the camera |
| `BioBuzzTeleOp.java` | Alliance select, D-pad align, Triangle aim, lightbar and rumble |
| `auto/BioBuzzAutoBase.java` | INIT detection, `lookAt`, `aimAt`, `launchAtCell` |

Not done on purpose: field localization from the tags (the CELLS move, per the SDK note), and MegaTag field maps. Pinpoint odometry stays the source of field position.
