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

    /** Step 1: how long to wait after START before the first launch. */
    public static double START_DELAY_SECONDS = 10.0;

    /**
     * Step 1 (Limelight): this route starts facing our DOWN CELL, which only becomes UP once the
     * alliance partner TIPS the HIVE. If the CELL is DOWN at START and the camera sees it turn UP during
     * the delay, launch straight away (true) instead of waiting out the full delay.
     */
    public static boolean LAUNCH_EARLY_WHEN_UP = true;

    /** Step 1 (Limelight): after the delay, keep waiting up to this long for the CELL to turn UP, then give up and keep the POLLEN. */
    public static double MAX_EXTRA_WAIT_SECONDS = 3.0;

    /** Step 2: how long the intake runs in reverse so the flower hood pops up. */
    public static double HOOD_POP_SECONDS = 5.0;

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
        // 1. Wait, then launch catapult and pull it back down. With the Limelight, the wait ends early if the
        //    CELL in front turns UP (partner TIPPED the HIVE), and the launch is skipped if it never does
        //    (LAUNCHING into a DOWN CELL scores nothing and risks G417.C).
        step("1. Start delay");
        // Only end the delay early if the CELL was DOWN at START and then TIPPED to UP.
        if (LAUNCH_EARLY_WHEN_UP && cellState(startCell) == HiveVision.CellState.DOWN) {
            waitUntil(() -> cellState(startCell) == HiveVision.CellState.UP,
                    START_DELAY_SECONDS);
        } else {
            waitSeconds(START_DELAY_SECONDS);
        }
        if (cellState(startCell) == HiveVision.CellState.DOWN) {
            step("1. Waiting for " + startCell.label + " to turn UP");
            waitUntil(() -> cellState(startCell) != HiveVision.CellState.DOWN,
                    MAX_EXTRA_WAIT_SECONDS);
        }
        step("1. Launch preload");
        launchAtCell(startCell, 0);

        // 2. Run intake in reverse so the flower hood can pop up, then run it forward continuously.
        step("2. Pop flower hood");
        robot.intake.out();
        waitSeconds(HOOD_POP_SECONDS);
        robot.intake.in();

        // 3. Run Path1.
        step("3. Path1");
        followPath(paths().path1(), PATH1_SPEED);

        // 4. Stop the intake.
        step("4. Stop intake");
        robot.intake.stop();
    }
}
