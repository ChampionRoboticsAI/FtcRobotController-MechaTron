package org.firstinspires.ftc.teamcode.auto;

import com.pedropathing.math.Pose;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;

import org.firstinspires.ftc.teamcode.subsystems.FlowerArms;
import org.firstinspires.ftc.teamcode.vision.HiveVision;

/**
 * Scenario 3 from AUTONOMOUS.md. Each block below matches one numbered step in that file.
 * The drive paths (Path1, Path2, Path3) are field-coordinate curves in Scenario3Path.java.
 *
 * Start: place the robot at Scenario3Path's start pose (x 58.5, y 9.2, facing 90 deg) holding the
 * preloaded Pollen. The INIT telemetry shows the pose the robot thinks it is at.
 * Use "BioBuzz: Scenario 3 (Mirrored)" from the other alliance side: the paths are flipped across the field centerline.
 *
 * Alliances: the field is rotationally symmetric, so this SAME OpMode is correct for RED (back on the
 * audience wall) and BLUE (back on the far wall), facing the UP CELL. The Limelight picks the alliance.
 *
 * Limelight decision at step 7 (LIMELIGHT.md): Path2 ends facing our FAR CELL, which starts DOWN.
 *   far CELL UP (the preload TIPPED the HIVE)   -> aim and launch there, then Path3 (park)
 *   far CELL DOWN, time left (REROUTE_DEADLINE)  -> drive back to the start CELL (still UP), aim, launch,
 *                                                   then park with Scenario 1's path if PARK_DEADLINE allows
 *   far CELL DOWN, no time                       -> keep the POLLEN, Path3 (park)
 *   camera cannot tell                           -> launch where it is, Path3 (the pre-vision behaviour)
 *
 * Tuning values are at the top of this class and in subsystems/Catapult.java (launch timing).
 */
@Autonomous(name = "🤖 BioBuzz: Scenario 3", group = "BioBuzz", preselectTeleOp = "🎮 BioBuzz: TeleOp")
public class Scenario3Auto extends BioBuzzAutoBase {

    /** Step 2: how long the intake runs in reverse so the flower hood pops up. */
    public static double HOOD_POP_SECONDS = 5.0;

    /** Steps 3 and 6: time for the flower arm servos to reach their new stage. */
    public static double FLOWER_ARM_SETTLE_SECONDS = 0.5;

    /**
     * Top speed (inches/second) for each path. FULL_SPEED by default; lower one (e.g. 25) if the
     * robot overshoots, or if Pollen is pushed away instead of picked up.
     */
    public static double PATH1_SPEED = FULL_SPEED;
    public static double PATH2_SPEED = FULL_SPEED;
    public static double PATH3_SPEED = FULL_SPEED;

    /** Step 7 fallback: only drive back to the start CELL if this many seconds or fewer have passed since START. */
    public static boolean REROUTE_TO_START_CELL = true;
    public static double REROUTE_DEADLINE_SECONDS = 20.0;
    /** Top speed (inches/second) for the return path. Test at 20 first. */
    public static double RETURN_SPEED = FULL_SPEED;
    /** After the fallback launch, only start the park path if this many seconds or fewer have passed. */
    public static double PARK_DEADLINE_SECONDS = 25.0;

    private Scenario3Path paths;

    /** Built on first use so the mirrored subclass gets mirrored paths. */
    private Scenario3Path paths() {
        if (paths == null) {
            paths = new Scenario3Path(mirrored());
        }
        return paths;
    }

    @Override
    protected Pose startPose() {
        return paths().start();
    }

    @Override
    protected void runRoutine() {
        // 1. Launch catapult, then pull it back down (launchCatapult() does both and waits until it is down).
        step("1. Launch preload");
        launchAtCell(startCell, 0);

        // 2. Run intake in reverse so the flower hood can pop up, then run it forward continuously.
        step("2. Pop flower hood");
        robot.intake.out();
        waitSeconds(HOOD_POP_SECONDS);
        robot.intake.in();

        // 3. Move the flower arm down 90 degrees.
        step("3. Flower arms down");
        robot.flowerArms.setStage(FlowerArms.Stage.FLAT);
        waitSeconds(FLOWER_ARM_SETTLE_SECONDS);

        // 4. Run Path1.
        step("4. Path1");
        followPath(paths().path1(), PATH1_SPEED);

        // 5. Run Path2.
        step("5. Path2");
        followPath(paths().path2(), PATH2_SPEED);

        // 6. Move the flower arm up 90 degrees.
        step("6. Flower arms up");
        robot.flowerArms.setStage(FlowerArms.Stage.UP);
        waitSeconds(FLOWER_ARM_SETTLE_SECONDS);

        // 7. Launch catapult and pull it back down - at whichever of our CELLS is UP (see the class comment).
        step("7. Check far cell");
        HiveVision.CellState farState = lookAt(farCell(), VISION_WAIT_SECONDS);

        if (farState == HiveVision.CellState.DOWN) {
            if (REROUTE_TO_START_CELL && autoSeconds() <= REROUTE_DEADLINE_SECONDS) {
                step("7b. Far cell DOWN - back to start cell");
                followPath(paths().returnToStart(), RETURN_SPEED);
                step("7b. Launch at start cell");
                launchAtCell(startCell, 0);
                if (autoSeconds() <= PARK_DEADLINE_SECONDS) {
                    step("8b. Park");
                    followPath(new Scenario1Path(mirrored()).path1(), PATH3_SPEED);
                }
                return;
            }
            step("7. Far cell DOWN - keeping pollen");
        } else {
            step("7. Launch collected pollen");
            launchAtCell(farCell(), 0);   // UP: aims first; UNKNOWN: launches where it is
        }

        // 8. Run Path3.
        step("8. Path3");
        followPath(paths().path3(), PATH3_SPEED);
    }
}
