# Autonomous Game plan

## Scenario 1
Here are the steps for the scenario 1 autonomous game plan:

1. Launch the catapult, then pull the catapult arm down
2. Run the intake motors in reverse for 5 seconds so the flower hood can pop up. Then run the intake continuously in the forward direction
3. Run Path1 from `Scenario1Path.java`
4. Stop the intake

## Scenario 2
Here are the steps for the scenario 2 autonomous game plan:

1. Wait 10 seconds then launch the catapult, then pull the catapult arm down
2. Run the intake motors in reverse for 5 seconds so the flower hood can pop up. Then run the intake continuously in the forward direction
3. Run Path1 from `Scenario2Path.java`
4. Stop the intake

## Scenario 3
Here are the steps for the scenario 3 autonomous game plan:

1. Launch the catapult, then pull the catapult arm down
2. Run the intake motors in reverse for 5 seconds so the flower hood can pop up. Then run the intake continuously in the forward direction
3. Move the flower arms down 90 degrees
4. Run Path1 from `Scenario3Path.java`
5. Run Path2 from `Scenario3Path.java`
6. Move the flower arms up 90 degrees
7. Launch the catapult, then pull the catapult arm down
8. Run Path3 from `Scenario3Path.java`

In every scenario, "launch, then pull down" is one call, `launchCatapult()`. It runs the catapult's timed sequence (launch, pull down, hold) and waits until the arm is back down before the next step starts.

## Limelight (vision) changes

Details, calibration and strategy are in [LIMELIGHT.md](LIMELIGHT.md). With no Limelight connected, every scenario behaves exactly as written above.

- **INIT**: the camera reads the CELL straight ahead and sets the **alliance**. Override with D-pad left = RED / right = BLUE, and D-pad down = back to the camera. It also checks the robot faces the CELL the route expects (`Start check ... OK for this route`). The alliance carries over to TeleOp.
- **Launches** use `launchAtCell(cell, angle)`: look, aim with the Limelight at `ShotTarget.SHOT_DISTANCE_IN`, then launch. If the CELL is **DOWN** the launch is skipped (no wasted POLLEN, no G417.C).
- **Scenario 1**, step 1: `launchAtCell(startCell, 0)`.
- **Scenario 2**, step 1: still waits `START_DELAY_SECONDS`. If the CELL in front was DOWN at START and turns UP (the partner TIPPED the HIVE), it launches right away. It waits up to `MAX_EXTRA_WAIT_SECONDS` more, then keeps the POLLEN if the CELL is still DOWN.
- **Scenario 3**, step 7: if the far CELL is UP (the preload TIPPED the HIVE), it aims and launches there. If the far CELL is DOWN and `autoSeconds() <= REROUTE_DEADLINE_SECONDS`, it follows `Scenario3Path.returnToStart()`, launches at the start CELL, then parks with Scenario 1's Path1 if `autoSeconds() <= PARK_DEADLINE_SECONDS`. Otherwise it keeps the POLLEN and runs Path3. **Test `returnToStart()` at low speed (`RETURN_SPEED = 20`) before using it in a match.**

### Which OpMode for which start (the field is rotated 180° between alliances)

| Start side (agree with your partner) | RED | BLUE |
|---|---|---|
| AUDIENCE side (back on the audience wall) | Scenario 1 or 3 | Scenario 2 |
| SCORING side (back on the far wall) | Scenario 2 | Scenario 1 or 3 |

All paths are drawn for **RED** in the Visualizer (audience wall y = 0, red alliance wall x = 0). BLUE uses the same OpModes with the robot placed at the spot rotated 180° about the field centre (x → 144 − x, y → 144 − y, heading + 180°); no code change is needed.

Scenario 1/3: centre 58.5 in. from your own alliance wall, facing your UP CELL. Scenario 2: centre 59 in. from your own alliance wall, facing your DOWN CELL.

The **Mirrored** OpModes flip the paths across x = 72 (a mirror), but the BIOBUZZ field is rotationally symmetric. Their routes therefore end outside the correct LOADING ZONE (no AUTO PARK), and Mirrored Scenario 1 starts facing a DOWN CELL. They are kept unchanged; prefer the table above.

## Implementation

| Driver Station name | File | Use |
|---|---|---|
| BioBuzz: Scenario 1 | `auto/Scenario1Auto.java` | Scenario 1 exactly as written above |
| BioBuzz: Scenario 1 (Mirrored) | `auto/Scenario1MirroredAuto.java` | Same route from the other alliance side (paths flipped across the field centerline x = 72) |
| BioBuzz: Scenario 2 | `auto/Scenario2Auto.java` | Scenario 2 exactly as written above |
| BioBuzz: Scenario 2 (Mirrored) | `auto/Scenario2MirroredAuto.java` | Same route from the other alliance side (paths flipped across the field centerline x = 72) |
| BioBuzz: Scenario 3 | `auto/Scenario3Auto.java` | Scenario 3 exactly as written above |
| BioBuzz: Scenario 3 (Mirrored) | `auto/Scenario3MirroredAuto.java` | Same route from the other alliance side (paths flipped across the field centerline x = 72) |

All of them pre-select **BioBuzz: TeleOp** for the driver period. Enable the 30 s AUTO timer on the Driver Station.

**Start positions** (RED, Visualizer coordinates; the INIT telemetry shows the pose the robot thinks it is at). For BLUE, place the robot at the rotated spot in the last column:

| Scenario | Start (RED) | Mirrored start | BLUE (same OpMode, rotated 180°) |
|---|---|---|---|
| Scenario 1 | x 58.5, y 9.2, facing 90° | x 85.5, y 9.2, facing 90° | x 85.5, y 134.8, facing 270° |
| Scenario 2 | x 59.1, y 134.8, facing −90° | x 84.9, y 134.8, facing 270° | x 84.9, y 9.2, facing 90° |
| Scenario 3 | x 58.5, y 9.2, facing 90° | x 85.5, y 9.2, facing 90° | x 85.5, y 134.8, facing 270° |

**Flower arms:** the arms stay limp during INIT. At START they are powered to UP (straight up), the same as TeleOp, so every later stage change moves from a known position.

### Paths

The paths are in Pedro Visualizer field coordinates (inches on the 144 x 144 field, degrees). The Visualizer exports are kept next to the code.

| Path | File | Visualizer export | Robot heading along the path |
|---|---|---|---|
| Scenario 1 Path1 | `auto/Scenario1Path.java` | `auto/Scenario1.pp.json` | Front of the robot leads (tangent) |
| Scenario 2 Path1 | `auto/Scenario2Path.java` | `auto/Scenario2.pp.json` | Front of the robot leads (tangent) |
| Scenario 3 Path1 | `auto/Scenario3Path.java` | `auto/Scenario3.pp.json` | Turns gradually so it ends facing the way Path2 starts, so there is no turn when switching to Path2 |
| Scenario 3 Path2 | `auto/Scenario3Path.java` | `auto/Scenario3.pp.json` | Back of the robot leads (reverse tangent) |
| Scenario 3 Path3 | `auto/Scenario3Path.java` | `auto/Scenario3.pp.json` | Holds point3's heading (about -178°) the whole way |

**Changing a route:** redraw it in the Visualizer, then copy only the new numbers into the `pose(...)` lines of the matching `ScenarioNPath.java`. Do not paste the exported Java over the whole file: that removes the package line and the mirroring, and the build breaks. In `Scenario3Path`, the heading of point1 is calculated by the code, so the heading you set for it in the Visualizer is ignored.

### Before the first run (tuning)

1. **Pedro tuning must be finished.** The Foresight values in `pedro/Constants.java` are marked STALE; re-run the Foresight Tuner first, then the Line/Curve/Hold tests.
2. **Catapult launch timing** (`subsystems/Catapult.java`): `LAUNCH_SECONDS` (arm reaches the top) and `PULL_DOWN_SECONDS` (arm back down). The same timing is used for every launch step.
3. **Scenario knobs** (top of each `auto/ScenarioNAuto.java`): `HOOD_POP_SECONDS` (5 s), `FLOWER_ARM_SETTLE_SECONDS` (Scenario 3 only), and `PATH1_SPEED` / `PATH2_SPEED` / `PATH3_SPEED` (top speed in inches/second; lower one if the robot overshoots or pushes Pollen away).
4. Test the route with the catapult and intake running at slow speed first, then full speed. Telemetry shows the current step, time, measured pose and target pose.

### Time budget (30 s AUTO)

With the current timing, one launch takes about 1.4 s (`LAUNCH_SECONDS` 0.6 + `PULL_DOWN_SECONDS` 0.8) and the hood pop takes 5 s.

- **Scenario 1:** launch and hood pop take about 6.5 s, leaving about 23 s for Path1 (about 105 in). Plenty of time.
- **Scenario 2:** the 10 s start delay (`START_DELAY_SECONDS`), launch and hood pop take about 16.5 s, leaving about 13 s for Path1 (about 70 in, far wall to the red LOADING ZONE). Enough time, but shorten the delay if Path1 starts running out of time.
- **Scenario 3:** the mechanism steps take about 9 s (launch, hood pop, two arm moves of 0.5 s, second launch), leaving about 21 s for the three paths (about 230 in of curved driving). This is tight.

If the robot runs out of time, the routine stops itself at 29.5 s (no powered movement into the TeleOp transition, rule G403). The quickest saving is the 5 s hood pop: overlap it with the first launch, or shorten it.

### Adding a new scenario

1. Create `auto/ScenarioNAuto.java` extending `BioBuzzAutoBase`, with `@Autonomous(name = "🤖 BioBuzz: Scenario N", group = "BioBuzz", preselectTeleOp = "🎮 BioBuzz: TeleOp")`.
2. Put its paths in `auto/ScenarioNPath.java`, copying the structure of `Scenario1Path.java` (constructor takes `mirrored`, poses built with `pose(...)`, a `start()` method).
3. Write the steps in `runRoutine()` using: `step("name")`, `forward(in)`, `back(in)`, `strafeLeft(in)`, `strafeRight(in)`, `move(forwardIn, leftIn, maxSpeed)`, `turnLeft(deg)`, `turnRight(deg)`, `driveTo(pose, maxSpeed)`, `followPath(path)` / `followPath(path, maxSpeed)` for Visualizer paths, `launchCatapult()`, `waitSeconds(s)`, `waitUntil(condition, timeout)`, and the mechanisms on `robot` (`robot.intake`, `robot.catapult`, `robot.flowerArms`).
4. For the other side of the field, add a subclass that overrides `mirrored()` to return `true`. Relative moves (strafes and turns) are mirrored automatically. Field paths are mirrored by the `pose(x, y, heading)` helper in the path file, which flips x -> 144 - x and heading -> 180 - heading.

Every step waits until it finishes while the robot keeps holding its position and the catapult keeps its hold power. Relative moves are robot-relative: "forward" is the way the robot faces at that moment.
