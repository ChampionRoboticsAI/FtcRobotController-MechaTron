package org.firstinspires.ftc.teamcode;

import com.qualcomm.hardware.limelightvision.LLStatus;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import org.firstinspires.ftc.teamcode.vision.Alliance;
import org.firstinspires.ftc.teamcode.vision.CellSighting;
import org.firstinspires.ftc.teamcode.vision.HiveCell;
import org.firstinspires.ftc.teamcode.vision.HiveVision;
import org.firstinspires.ftc.teamcode.vision.ShotTarget;

/*
 * Limelight 3A check and calibration (LIMELIGHT.md, "Calibrate on the field"). NOTHING MOVES in this
 * OpMode: it only reads the camera, so it is safe on the bench, in the pit and on the practice field.
 *
 * gamepad1:
 *   D-pad left / right   alliance RED / BLUE (decides which CELLS are "ours" and the shot targets)
 *   Cross (A)            toggle the per-tag raw data page
 *
 * What to check:
 *   1. "Limelight" line: connected, fps 30-50, temperature. If "NOT FOUND", fix the robot configuration.
 *   2. Hold the robot (or a printed tag) in view: "tags" should list IDs 30-45 with a distance.
 *   3. Height of each CELL: UP CELLS ~45-55 in., DOWN CELLS ~30-38 in. UP_HEIGHT_THRESHOLD_IN splits them.
 *   4. Put the robot where the preload shot scores; copy "dist" into ShotTarget.SHOT_DISTANCE_IN.
 *   5. With 2+ tags of one CELL in view, "order check" must say OK; otherwise flip HiveVision.TAG_ORDER_SIGN.
 */
@TeleOp(name = "BioBuzz: Limelight Vision Test", group = "BioBuzz Test")
public class LimelightVisionTest extends LinearOpMode {

    @Override
    public void runOpMode() {
        HiveVision vision = new HiveVision(hardwareMap);
        telemetry.setMsTransmissionInterval(100);
        boolean showTags = false;
        boolean lastA = false;

        while (opModeInInit() || opModeIsActive()) {
            if (gamepad1.dpad_left) {
                vision.setAlliance(Alliance.RED);
            } else if (gamepad1.dpad_right) {
                vision.setAlliance(Alliance.BLUE);
            }
            if (gamepad1.a && !lastA) {
                showTags = !showTags;
            }
            lastA = gamepad1.a;

            vision.update();

            if (!vision.isPresent()) {
                telemetry.addData("Limelight", "NOT FOUND - add an Ethernet Device named \"%s\" to the configuration",
                        HiveVision.DEVICE_NAME);
                telemetry.update();
                continue;
            }
            LLStatus status = vision.status();
            telemetry.addData("Limelight", "%s  fps %.0f  temp %.0fC  cpu %.0f%%  pipeline %d (%s)",
                    vision.isConnected() ? "connected" : "NOT CONNECTED",
                    status.getFps(), status.getTemp(), status.getCpu(),
                    status.getPipelineIndex(), status.getPipelineType());
            telemetry.addData("Alliance", "%s  (D-pad left = RED, right = BLUE)", vision.getAlliance());

            Alliance fromHive = vision.allianceFromHivePositions();
            CellSighting ahead = vision.cellAhead();
            telemetry.addData("Detected", "alliance %s | ahead: %s",
                    fromHive == null ? (ahead == null ? "?" : ahead.cell.alliance + " (cell ahead)") : fromHive + " (hive sides)",
                    ahead == null ? "none" : ahead.cell.label + (ahead.isUp() ? " UP" : " DOWN"));
            for (Alliance a : Alliance.values()) {
                HiveCell up = vision.lastKnownUpCell(a);
                telemetry.addData(a + " hive", up == null ? "not seen" : String.format("UP = %s  (%.1fs ago, tips seen %d)",
                        up.label, Math.min(vision.upCellAgeSeconds(a), 99), vision.tipsSeen(a)));
            }

            if (vision.sightings().isEmpty()) {
                telemetry.addLine("No HIVE tags in view (frame age " + String.format("%.1f", Math.min(vision.frameAgeSeconds(), 99)) + "s)");
            }
            for (CellSighting s : vision.sightings()) {
                telemetry.addLine(String.format("%s: %s  tags %d", s.cell.label, s.isUp() ? "UP" : "DOWN", s.tagCount));
                telemetry.addLine(String.format("   dist %.1f in  bearing %.1f deg  height %.1f in  side %s",
                        s.distanceIn(), s.bearingDeg(), s.heightIn,
                        s.normalMeasured ? String.format("%.0f deg", s.approachDeg()) : "? (need 2 tags)"));
                // Square-up calibration (LIMELIGHT.md section 6 step 8): with the robot placed by hand exactly
                // facing the middle of the sticker, bearing and left should both read 0.
                telemetry.addLine(String.format("   square check: left %.1f in, bearing %.1f -> if squared by hand, set CAMERA_YAW_DEG = %.1f",
                        s.leftIn, s.bearingDeg(), HiveVision.CAMERA_YAW_DEG - s.bearingDeg()));
                if (!Double.isNaN(s.orderErrorPlusIn)) {
                    boolean ok = s.orderErrorPlusIn <= s.orderErrorMinusIn;
                    boolean signPlus = HiveVision.TAG_ORDER_SIGN > 0;
                    telemetry.addLine(String.format("   order check: %s (err +1: %.1f in, -1: %.1f in)",
                            ok == signPlus ? "OK" : "TAG_ORDER_SIGN looks reversed", s.orderErrorPlusIn, s.orderErrorMinusIn));
                }
                if (s.cell.alliance == vision.getAlliance() && s.isUp()) {
                    ShotTarget front = ShotTarget.forCell(s, 0, ShotTarget.SHOT_DISTANCE_IN);
                    telemetry.addLine(String.format("   FRONT shot: fwd %.1f  left %.1f  turn %.0f%s",
                            front.forwardIn, front.leftIn, front.turnDeg,
                            ShotTarget.readyToShoot(s) ? "  READY" : ""));
                    ShotTarget left = ShotTarget.forCell(s, ShotTarget.SIDE_APPROACH_DEG, ShotTarget.SHOT_DISTANCE_IN);
                    ShotTarget right = ShotTarget.forCell(s, -ShotTarget.SIDE_APPROACH_DEG, ShotTarget.SHOT_DISTANCE_IN);
                    if (left != null && right != null) {
                        telemetry.addLine(String.format("   LEFT  shot: fwd %.1f  left %.1f  turn %.0f", left.forwardIn, left.leftIn, left.turnDeg));
                        telemetry.addLine(String.format("   RIGHT shot: fwd %.1f  left %.1f  turn %.0f", right.forwardIn, right.leftIn, right.turnDeg));
                    }
                }
            }

            if (showTags) {
                telemetry.addLine("--- tags (camera x right / y down / z out | robot fwd / left / up), inches ---");
                for (HiveVision.TagReading t : vision.latestTags()) {
                    telemetry.addLine(String.format("%d %s  cam %.1f %.1f %.1f | robot %.1f %.1f %.1f",
                            t.id, t.cell.shortName(), t.cameraX, t.cameraY, t.cameraZ, t.forwardIn, t.leftIn, t.upIn));
                }
            } else {
                telemetry.addLine("(Cross: show raw tag data)");
            }
            telemetry.update();
        }
        vision.stop();
    }
}
