# Gamepad Mapping

Controls for the **BioBuzz: TeleOp** OpMode (`BioBuzzTeleOp.java`), BioBuzz 2026-27 season.
Hardware and port details are in [ROBOT_CONFIGURATION.md](ROBOT_CONFIGURATION.md).
Mechanism controls are based on the [Everybot reference code](https://github.com/Robonauts-Everybot/FTC-Everybot-Code-2025-DECODE).

All controls are on **gamepad1**, a PlayStation DualSense (wired). Gamepad2 is not used yet.

## Quick Reference

| DualSense | SDK name | Action |
|---|---|---|
| Left stick | `left_stick_x/y` | Drive forward/back and strafe |
| Right stick (left/right) | `right_stick_x` | Turn |
| L3 (click left stick) | `left_stick_button` | Toggle slow mode |
| L2 (hold) | `left_trigger` | Intake **in** |
| L1 (hold) | `left_bumper` | Intake **out** |
| R1 (hold) | `right_bumper` | Catapult **launch** |
| R2 (hold) | `right_trigger` | Catapult **down** |
| Cross (press) | `a` | Flower arms one stage **out** (UP → BLOCK (60°) → FLAT) |
| Circle (press) | `b` | Flower arms one stage **in** (FLAT → BLOCK → UP) |
| Create (hold) + Square / Cross / Triangle / Circle | `back` + `x/a/y/b` | Motor test |
| D-pad up (hold) | `dpad_up` | Limelight: drive to the FRONT shot spot of our UP CELL |
| D-pad left / right (hold) | `dpad_left/right` | Limelight: drive to the 40° LEFT / RIGHT shot spot |
| Triangle (hold) | `y` | Limelight: aim only (turn to face the UP CELL) |
| D-pad left / right (INIT only) | `dpad_left/right` | Set alliance RED / BLUE |

## Driving

| Input | Action |
|---|---|
| Left stick up / down | Drive forward / backward |
| Left stick left / right | Strafe left / right |
| Right stick left / right | Turn left / right |
| L3 (click left stick) | Toggle slow mode on/off (40% drive power) |

- Driving is robot-centric: "forward" is whichever way the robot is facing.
- All three stick motions can be combined (for example, drive diagonally while turning).
- Slow mode only affects driving; mechanism speeds are unchanged.

## Intake

| Input | Action |
|---|---|
| L2 (hold) | Intake **in** at 100% |
| L1 (hold) | Intake **out** at 90% |
| Neither | Intake stops (brakes) |

- If both are pressed, **L1 (out) wins**.

## Catapult

| Input | Action |
|---|---|
| R1 (hold) | **LAUNCH**: full power up while held |
| R2 (hold) | **DOWN** at full power |
| Neither | **HOLD**: 20% power keeps the arm down against the rubber bands |

- **Start of TeleOp:** the catapult is **IDLE** (no power, braked) so it stays in its initial position.
  Holding power only begins after R1 or R2 is pressed for the first time.
- **A tap of R1 is a full launch.** The arm always gets at least 0.6 s of launch power
  (`Catapult.LAUNCH_SECONDS`), so releasing early no longer pulls it down mid-swing.
- **R2 wins** if both R1 and R2 are pressed.
- **Automatic return:** 0.3 s after R1 is released (`Catapult.AUTO_DOWN_DELAY_SECONDS`), the arm is pulled
  down at full power for 0.8 s (`Catapult.PULL_DOWN_SECONDS`), then hold power keeps it down. No need to press R2.
- **Holding R1 does not keep the arm up.** After 0.8 s (`Catapult.MAX_UP_SECONDS`) the arm comes down even if
  R1 is still held. Release R1 and press it again to launch again.
- Pressing R1 or R2 during the automatic return cancels it; R2 still works any time.

## Flower Arms

The arms have three stages, measured outward from vertical:

| Stage | Angle | Use |
|---|---|---|
| **UP** | 0° | Arm points straight up. Position when TeleOp starts. |
| **BLOCK** | 60° | Blocks Nectar balls from the intake; Pollen passes through. |
| **FLAT** | 90° | Arm lies flat on the field, for pulling Pollen out of the Flower section. |

| Input | Action |
|---|---|
| Cross (press) | One stage **out**: UP → BLOCK (60°) → FLAT |
| Circle (press) | One stage **in**: FLAT → BLOCK → UP |

- Each press moves one stage; holding the button does not keep moving. Cross at FLAT or Circle at UP does nothing.
- Both arms move to **UP** when TeleOp starts.
- Servo positions are set in `subsystems/FlowerArms.java`. Use the **BioBuzz: Flower Arm Calibration** OpMode to find each arm's UP position.

## Limelight Auto-Align

Setup, calibration and strategy are in [LIMELIGHT.md](LIMELIGHT.md). Auto-align always targets **our alliance's UP CELL**.

| Input | Action |
|---|---|
| INIT: D-pad left / right | Alliance **RED** / **BLUE**. Autonomous sets it automatically; check the `Alliance` line before START. |
| D-pad up (hold) | Drive to the shot spot straight in front of the UP CELL, at `ShotTarget.SHOT_DISTANCE_IN`, facing it |
| D-pad left (hold) | Same, from 40° to the CELL's **left** (needs 2+ tags in view) |
| D-pad right (hold) | Same, from 40° to the CELL's **right** |
| Triangle (hold) | **Aim only**: turns to face the UP CELL; the left stick still drives and strafes |

- Release the button to get normal stick driving back. If the UP CELL is not in view, the sticks drive normally while you hold it.
- Auto-align ignores slow mode (it limits its own speed, `HiveAligner.MAX_DRIVE_POWER`).
- Ignored in motor test mode.
- Outer (safer) side: RED AUDIENCE and BLUE SCORING = D-pad **left**; RED SCORING and BLUE AUDIENCE = D-pad **right**.

### Lightbar and rumble (gamepad1)

| Feedback | Meaning |
|---|---|
| **Green** | In the shot window (right distance, pointed at the UP CELL): launch with R1 |
| **Red / Blue** (our colour) | Our UP CELL is in view |
| **Purple** | Only our DOWN CELL is in view: **do not shoot**, go round to the other side |
| **White** | No HIVE tags in view |
| Short rumble | Just entered the shot window |
| Double rumble | Our HIVE just TIPPED: the UP CELL switched sides |

## Motor Test Mode

Hold **Create** and lift the robot so the wheels are off the ground.

| Combination | Runs |
|---|---|
| Create + Square | Front Left wheel |
| Create + Cross | Back Left wheel |
| Create + Triangle | Front Right wheel |
| Create + Circle | Back Right wheel |

- Each wheel runs at 40% and should spin in the direction that drives the robot forward.
- While Create is held, the sticks do not drive, and Cross/Circle do not move the flower arms.
- Intake and catapult controls still work in motor test mode.

## Telemetry

- **Status**: run time
- **Speed**: `FULL`, `SLOW`, or `MOTOR TEST`
- **Front/Back left/Right**: power sent to each wheel
- **Intake**: intake power (negative = out)
- **Catapult**: `IDLE`, `UP` (launching), `DOWN`, or `HOLD`, with power
- **Flower Arms**: `UP`, `BLOCK` or `FLAT`, with angle and both servo positions
- **Align**: auto-align mode and how far it still has to move/turn
- **Target**: our UP CELL in view, its distance (and the shot distance wanted), aim and side angle; `SHOOT` when in the window
- **Vision**: alliance, which side our UP CELL is on and when it was last seen, TIPS seen, CELLS in view (`RA^49` = RED AUDIENCE, UP, 49 in.)

## Tuning Values

These constants are at the top of `BioBuzzTeleOp.java` (`SLOW_MODE_SCALE`), `subsystems/Intake.java` and `subsystems/Catapult.java`:

| Constant | Value | What it does |
|---|---|---|
| `SLOW_MODE_SCALE` | 0.4 | Drive power in slow mode |
| `Intake.IN_POWER` / `Intake.OUT_POWER` | 1.0 / -0.9 | Intake speeds |
| `Catapult.UP_POWER` | -1.0 | Launch power (already maximum) |
| `Catapult.DOWN_POWER` | 1.0 | R2 return power |
| `Catapult.HOLD_POWER` | 0.2 | Power that keeps the arm down against the rubber bands |
| `Catapult.AUTO_DOWN_DELAY_SECONDS` | 0.3 | Wait after releasing R1 before the arm is pulled down automatically (keep ≥ 0.15) |
| `Catapult.MAX_UP_SECONDS` | 0.8 | Longest the arm stays up while R1 is held before it is pulled down anyway |

Flower arm positions are in `subsystems/FlowerArms.java`:

| Constant | Value | What it does |
|---|---|---|
| `LEFT_UP_POSITION` / `RIGHT_UP_POSITION` | 0.20 / 0.20 (calibrate) | Servo position where each arm points straight up |
| `Stage` angles | 0° / 60° / 90° | UP / BLOCK / FLAT, measured out from vertical |

## Free Buttons

Not yet mapped on gamepad1: **Square**, **D-pad down**, **Options**, **R3**, and the touchpad.
