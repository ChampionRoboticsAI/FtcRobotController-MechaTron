package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.teamcode.subsystems.FlowerArms;
import org.firstinspires.ftc.teamcode.subsystems.MecanumDrive;
import org.firstinspires.ftc.teamcode.vision.Alliance;
import org.firstinspires.ftc.teamcode.vision.CellSighting;
import org.firstinspires.ftc.teamcode.vision.HiveAligner;
import org.firstinspires.ftc.teamcode.vision.HiveCell;
import org.firstinspires.ftc.teamcode.vision.HiveVision;
import org.firstinspires.ftc.teamcode.vision.ShotTarget;

/*
 * BioBuzz (2026-27) robot-centric TeleOp for the Everybot build on a Mecanum drive.
 * Mechanism controls follow the Robonauts Everybot reference code:
 *   https://github.com/Robonauts-Everybot/FTC-Everybot-Code-2025-DECODE
 * Hardware is described in ROBOT_CONFIGURATION.md. Configuration names used here:
 *
 *   Control Hub   motor port 0: "Front Left"      motor port 1: "Front Right"
 *   Control Hub   motor port 2: "Back Left"       motor port 3: "Back Right"
 *   Control Hub   servo port 0: "Left Flower Arm" servo port 1: "Right Flower Arm"
 *   Expansion Hub motor port 1: "Catapult Right"  motor port 2: "Catapult Left"
 *   Expansion Hub motor port 3: "Intake"
 *
 * Hardware setup and tuning values live in shared classes so Autonomous uses exactly the same settings:
 *   Robot.java                   intake, catapult and flower arms (classes in subsystems/)
 *   subsystems/MecanumDrive.java drive motors
 *
 * Driven with gamepad1 (PlayStation DualSense: Cross = A, Circle = B, Square = X,
 * Triangle = Y, Share/Create = BACK, L3 = left stick button). Full map: GAMEPAD_MAPPING.md.
 *
 *  Left stick            drive forward/back and strafe
 *  Right stick X         turn
 *  L3 (click)            toggle slow mode
 *  LT (hold)             intake in
 *  LB (hold)             intake out (wins over LT)
 *  RB (hold)             catapult UP (launch)
 *  RT (hold)             catapult DOWN (wins over RB, as in the Everybot code)
 *  neither RB nor RT     catapult HOLD: small power keeps the arm down against the rubber band
 *                        (IDLE, no power, at start until RB or RT is first pressed)
 *  RB released           catapult pulls itself DOWN automatically after Catapult.AUTO_DOWN_DELAY_SECONDS
 *                        (a tap still gets a full launch; held past Catapult.MAX_UP_SECONDS it comes down anyway)
 *  A / Cross (press)     flower arms one stage OUT: UP -> BLOCK (60 deg) -> FLAT (90 deg)
 *  B / Circle (press)    flower arms one stage IN:  FLAT -> BLOCK -> UP
 *                        (arms go to UP when TeleOp starts; positions are in subsystems/FlowerArms.java)
 *  BACK + X/A/Y/B        motor test: FL / BL / FR / BR wheel
 *
 * Limelight auto-align (LIMELIGHT.md). Targets OUR alliance's UP CELL; sticks drive normally if it is not in view.
 *  D-pad up (hold)       drive to the shot spot straight in front of the UP CELL and face it
 *  D-pad left / right    drive to the shot spot 40 deg to the LEFT / RIGHT of the UP CELL (needs 2+ tags in view)
 *  Triangle (hold)       aim only: turn to face the UP CELL, sticks still translate
 *  INIT: D-pad left = RED, D-pad right = BLUE (Autonomous sets this automatically)
 *  Lightbar: GREEN = in the shot window, shoot now | alliance colour = UP CELL in view
 *            PURPLE = only a DOWN CELL in view (do NOT shoot, go to the other side) | WHITE = no HIVE in view
 *  Rumble: short = just reached the shot window, double = our HIVE TIPPED (UP CELL switched sides)
 *
 * FIRST TEST: lift the robot. The two catapult motors are geared together, so if one
 * is reversed wrongly they will fight each other. Tap RB briefly and confirm both
 * catapult motors turn the arm the same way before holding any button down.
 */

@TeleOp(name="🎮 BioBuzz: TeleOp", group="BioBuzz")
public class BioBuzzTeleOp extends LinearOpMode {

    // Fraction of full power used while slow mode is on.
    static final double SLOW_MODE_SCALE = 0.4;

    // Trigger travel (0..1) needed to count as "pressed".
    static final double TRIGGER_THRESHOLD = 0.2;

    // Lightbar colours (r, g, b).
    private static final double[] LED_READY = {0, 1, 0};
    private static final double[] LED_RED   = {1, 0, 0};
    private static final double[] LED_BLUE  = {0, 0, 1};
    private static final double[] LED_DOWN  = {0.6, 0, 1};
    private static final double[] LED_NONE  = {0.3, 0.3, 0.3};

    private final ElapsedTime runtime = new ElapsedTime();

    @Override
    public void runOpMode() {
        MecanumDrive drive = new MecanumDrive(hardwareMap);
        Robot robot = new Robot(hardwareMap);

        HiveAligner aligner = new HiveAligner();

        // INIT: pick the alliance (Autonomous already set it if it ran). Nothing moves here (G304.H).
        while (opModeInInit()) {
            if (gamepad1.dpad_left) {
                robot.vision.setAlliance(Alliance.RED);
            } else if (gamepad1.dpad_right) {
                robot.vision.setAlliance(Alliance.BLUE);
            }
            robot.vision.update();
            Alliance seen = robot.vision.allianceFromHivePositions();
            telemetry.addData("Status", "Initialized");
            telemetry.addData("Alliance", "%s%s   (D-pad left = RED, right = BLUE)", robot.vision.getAlliance(),
                    HiveVision.isAllianceConfirmed() ? "" : "  NOT SET - check!");
            if (seen != null && seen != robot.vision.getAlliance()) {
                telemetry.addLine("!! Camera says the robot is on the " + seen + " half of the field");
            }
            robot.vision.addTelemetry(telemetry);
            telemetry.update();
        }

        waitForStart();
        runtime.reset();

        // Arms point straight up as soon as TeleOp starts.
        robot.flowerArms.setStage(FlowerArms.Stage.UP);

        boolean slowMode = false;
        boolean lastSlowButton = false;
        boolean lastFlowerOutButton = false;
        boolean lastFlowerInButton = false;
        boolean lastReady = false;
        double[] ledColor = null;

        while (opModeIsActive()) {
            boolean motorTest = gamepad1.back;
            // Vision is read once per loop by robot.update() at the bottom; this sighting is from the last loop.
            CellSighting target = robot.vision.targetSighting();

            // ---------------- DRIVE ----------------
            // Click the left stick (L3) to toggle slow mode.
            boolean slowButton = gamepad1.left_stick_button;
            if (slowButton && !lastSlowButton) {
                slowMode = !slowMode;
            }
            lastSlowButton = slowButton;

            double speedScale = (slowMode || motorTest) ? SLOW_MODE_SCALE : 1.0;

            // ---------------- LIMELIGHT AUTO-ALIGN ----------------
            boolean alignFront = gamepad1.dpad_up;
            boolean alignLeft = gamepad1.dpad_left;
            boolean alignRight = gamepad1.dpad_right;
            boolean aimOnly = gamepad1.y;
            String alignStatus = "off";
            boolean autoDriving = false;

            if (!motorTest && (alignFront || alignLeft || alignRight)) {
                double approach = alignLeft ? ShotTarget.SIDE_APPROACH_DEG
                                : alignRight ? -ShotTarget.SIDE_APPROACH_DEG : 0.0;
                ShotTarget shot = target == null ? null
                        : ShotTarget.forCell(target, approach, ShotTarget.SHOT_DISTANCE_IN);
                if (shot != null) {
                    aligner.update(shot);
                    drive.drive(aligner.getAxial(), aligner.getLateral(), aligner.getYaw(), 1.0);
                    autoDriving = true;
                    alignStatus = String.format("%s %s  move %.1f in, turn %.0f deg",
                            approach == 0 ? "FRONT" : approach > 0 ? "LEFT" : "RIGHT",
                            aligner.isAligned() ? "ALIGNED" : "driving", shot.moveIn(), shot.turnDeg);
                } else {
                    alignStatus = target == null ? "no UP cell in view - drive manually"
                                                 : "side shot needs 2+ tags in view";
                }
            } else if (!motorTest && aimOnly && target != null) {
                aligner.aimOnly(ShotTarget.aimErrorDeg(target));
                drive.drive(-gamepad1.left_stick_y, gamepad1.left_stick_x, aligner.getYaw(), speedScale);
                autoDriving = true;
                alignStatus = String.format("AIM %s  %.1f deg", aligner.isAligned() ? "ON TARGET" : "turning",
                        ShotTarget.aimErrorDeg(target));
            } else if (!motorTest && aimOnly) {
                alignStatus = "no UP cell in view";
            }

            if (autoDriving) {
                // Wheels already set by auto-align above.
            } else if (motorTest) {
                // Motor test mode: hold BACK and press X/A/Y/B to run a single wheel forward.
                drive.setWheelPowers(
                        gamepad1.x ? speedScale : 0.0,    // front left
                        gamepad1.y ? speedScale : 0.0,    // front right
                        gamepad1.a ? speedScale : 0.0,    // back left
                        gamepad1.b ? speedScale : 0.0);   // back right
            } else {
                drive.drive(
                        -gamepad1.left_stick_y,   // Note: pushing stick forward gives negative value
                        gamepad1.left_stick_x,
                        gamepad1.right_stick_x,
                        speedScale);
            }

            // ---------------- INTAKE ----------------
            // LB (out) wins if both are pressed, as in the Everybot code.
            if (gamepad1.left_bumper) {
                robot.intake.out();
            } else if (gamepad1.left_trigger > TRIGGER_THRESHOLD) {
                robot.intake.in();
            } else {
                robot.intake.stop();
            }

            // ---------------- CATAPULT ----------------
            // RT (down) wins over RB (launch). Neither: HOLD once used, IDLE (no power) before first use.
            robot.catapult.manual(gamepad1.right_bumper, gamepad1.right_trigger > TRIGGER_THRESHOLD);

            // ---------------- FLOWER ARMS ----------------
            // Each press of A moves one stage out, each press of B one stage in (UP <-> BLOCK <-> FLAT).
            // Ignored during motor test, where A/B run wheels.
            boolean flowerOutButton = gamepad1.a;
            boolean flowerInButton = gamepad1.b;
            if (!motorTest) {
                if (flowerOutButton && !lastFlowerOutButton) {
                    robot.flowerArms.stepOut();
                } else if (flowerInButton && !lastFlowerInButton) {
                    robot.flowerArms.stepIn();
                }
            }
            lastFlowerOutButton = flowerOutButton;
            lastFlowerInButton = flowerInButton;

            robot.update();

            // ---------------- DRIVER FEEDBACK (lightbar + rumble) ----------------
            boolean ready = target != null && ShotTarget.readyToShoot(target);
            double[] wantColor;
            if (ready) {
                wantColor = LED_READY;
            } else if (target != null) {
                wantColor = robot.vision.getAlliance() == Alliance.RED ? LED_RED : LED_BLUE;
            } else if (seesOwnDownCellOnly(robot)) {
                wantColor = LED_DOWN;
            } else {
                wantColor = LED_NONE;
            }
            if (wantColor != ledColor) {   // only send on change
                gamepad1.setLedColor(wantColor[0], wantColor[1], wantColor[2], Gamepad.LED_DURATION_CONTINUOUS);
                ledColor = wantColor;
            }
            if (ready && !lastReady) {
                gamepad1.rumble(150);
            }
            lastReady = ready;
            if (robot.vision.consumeOwnTip()) {
                gamepad1.rumbleBlips(2);
            }

            // ---------------- TELEMETRY ----------------
            telemetry.addData("Status", "Run Time: " + runtime.toString());
            telemetry.addData("Speed", motorTest ? "MOTOR TEST (X=FL A=BL Y=FR B=BR)"
                                                 : slowMode ? "SLOW" : "FULL");
            telemetry.addData("Front left/Right", "%4.2f, %4.2f", drive.getFrontLeftPower(), drive.getFrontRightPower());
            telemetry.addData("Back  left/Right", "%4.2f, %4.2f", drive.getBackLeftPower(), drive.getBackRightPower());
            telemetry.addData("Align", alignStatus);
            if (target != null) {
                telemetry.addData("Target", "%s UP  %.0f in (want %.0f)  aim %.0f deg  side %.0f deg%s",
                        target.cell.label, target.distanceIn(), ShotTarget.SHOT_DISTANCE_IN, target.bearingDeg(),
                        target.normalMeasured ? target.approachDeg() : 0.0, ready ? "  SHOOT" : "");
            } else {
                HiveCell up = robot.vision.lastKnownUpCell(robot.vision.getAlliance());
                telemetry.addData("Target", up == null ? "none in view" : "UP cell is on the " + up.sideName() + " side");
            }
            robot.addTelemetry(telemetry);
            telemetry.update();
        }
    }

    /** True if the camera sees one of OUR CELLS but it is DOWN (and our UP CELL is not in view). */
    private static boolean seesOwnDownCellOnly(Robot robot) {
        for (CellSighting s : robot.vision.sightings()) {
            if (s.cell.alliance == robot.vision.getAlliance() && !s.isUp()) {
                return true;
            }
        }
        return false;
    }
}
