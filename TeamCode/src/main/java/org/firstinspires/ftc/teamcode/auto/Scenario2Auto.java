package org.firstinspires.ftc.teamcode.auto;

import com.pedropathing.math.Pose;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;

import org.firstinspires.ftc.teamcode.vision.HiveVision;

/**
 * Scenario 2 from AUTONOMOUS.md. Each block below matches one numbered step in that file.
 * The drive path (Path1) is a field-coordinate curve in Scenario2Path.java.
 *
 * Start: place the robot at Scenario2Path's start pose (x 59.1, y 134.8, facing -90 deg = towards the HIVE) holding the
 * preloaded Pollen. The INIT telemetry shows the pose the robot thinks it is at.
 * Use "BioBuzz: Scenario 2 (Mirrored)" from the other alliance side: the path is flipped across the field centerline.
 *
 * Alliances: the path is drawn for RED (back on the far wall, facing RED SCORING). The field is
 * rotationally symmetric, so this SAME OpMode is correct for BLUE with the robot on the audience wall
 * facing BLUE AUDIENCE: in both cases it starts 59 in. from its own alliance wall, facing its DOWN CELL. The Limelight picks the alliance from the tags during INIT.
 *
 * Tuning values are at the top of this class and in subsystems/Catapult.java (launch timing).
 */
@Autonomous(name = "🤖 BioBuzz: Scenario 2", group = "BioBuzz", preselectTeleOp = "🎮 BioBuzz: TeleOp")
public class Scenario2Auto extends BioBuzzAutoBase {

    /**
     * Step 1: this route starts facing our DOWN CELL, which only becomes UP once the alliance partner
     * TIPS the HIVE. Read the AprilTags until the CELL is UP, or this many seconds after START.
     */
    public static double MAX_WAIT_FOR_UP_SECONDS = 15.0;

    /**
     * Top speed (inches/second) for Path1. FULL_SPEED by default; lower it (e.g. 25) if the
     * robot overshoots, or if Pollen is pushed away instead of picked up.
     */
    public static double PATH1_SPEED = FULL_SPEED;

    private Scenario2Path paths;

    /** Built on first use so the mirrored subclass gets mirrored paths. */
    private Scenario2Path paths() {
        if (paths == null) {
            paths = new Scenario2Path(mirrored());
        }
        return paths;
    }

    @Override
    protected Pose startPose() {
        return paths().start();
    }

    /** Scenario 2 starts facing our DOWN CELL (RED at the far wall, BLUE at the audience wall). */
    @Override
    protected boolean startFacesUpCell() {
        return false;
    }

    @Override
    protected void runRoutine() {
        // 1. Read the AprilTags until the CELL in front is UP (partner TIPPED the HIVE), or
        //    MAX_WAIT_FOR_UP_SECONDS have passed since START. Without a Limelight the state stays UNKNOWN,
        //    so this waits the full time.
        step("1. Waiting for " + startCell.label + " to turn UP");
        waitUntil(() -> cellState(startCell) == HiveVision.CellState.UP,
                MAX_WAIT_FOR_UP_SECONDS - autoSeconds());

        // 2. Launch the catapult; launchCatapult() waits until the arm is back down. launchAtCell skips
        //    the launch if the CELL is still DOWN (LAUNCHING into a DOWN CELL scores nothing and risks G417.C).
        step("2. Launch preload");
        launchAtCell(startCell, 0);

        // 3. Run Path1.
        step("3. Path1");
        followPath(paths().path1(), PATH1_SPEED);
    }
}
