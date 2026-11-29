package org.firstinspires.ftc.teamcode.auto;

import static com.pedropathing.api.Paths.line;

import com.pedropathing.follower.Follower;
import com.pedropathing.math.Pose;
import com.pedropathing.paths.Path;
import com.pedropathing.utils.Angle;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.teamcode.Robot;
import org.firstinspires.ftc.teamcode.pedro.Constants;
import org.firstinspires.ftc.teamcode.subsystems.Catapult;
import org.firstinspires.ftc.teamcode.subsystems.FlowerArms;
import org.firstinspires.ftc.teamcode.vision.Alliance;
import org.firstinspires.ftc.teamcode.vision.CellSighting;
import org.firstinspires.ftc.teamcode.vision.HiveCell;
import org.firstinspires.ftc.teamcode.vision.HiveVision;
import org.firstinspires.ftc.teamcode.vision.ShotTarget;

import java.util.function.BooleanSupplier;

/**
 * Base class for every BioBuzz autonomous. A new scenario only has to extend this class, add an
 * {@code @Autonomous} annotation and write its steps in {@link #runRoutine()}, e.g.
 *
 * <pre>
 *   step("Launch preload");
 *   launchCatapult();
 *   forward(24);
 *   strafeLeft(24);
 *   turnRight(90);
 * </pre>
 *
 * Every step BLOCKS until it is finished, but while it waits the base class keeps
 * calling Pedro Pathing's {@code follower.update()} (so the robot drives / holds its position) and
 * {@code robot.update()} (so the catapult launch sequence and hold power keep running).
 *
 * Movement is ROBOT-RELATIVE: forward(24) means "24 inches the way the robot is facing right now".
 * Moves are chained from the PLANNED end of the previous move (not the measured position), so small
 * errors do not add up over the routine. Pedro coordinates: +x forward, +y left, heading CCW-positive.
 *
 * Alliance mirroring: override {@link #mirrored()} to return true and every left/right strafe and
 * turn is swapped, so the same routine can run from the opposite side of the field.
 *
 * Limelight (LIMELIGHT.md): during INIT the camera reads the CELL in front of the robot to find the
 * alliance (D-pad left = RED / right = BLUE overrides it) and checks the robot is placed where this
 * route expects. Routines can then use {@link #lookAt}, {@link #aimAt} and {@link #launchAtCell} to only
 * LAUNCH into an UP CELL, lined up at the calibrated shot distance. Without a Limelight they fall back to
 * the plain behaviour (launch where the robot is).
 *
 * Rules this class enforces (BIOBUZZ Competition Manual):
 *   G304.H - nothing moves during INIT (Robot and Follower are only created, never powered).
 *   G403   - no powered movement after AUTO: all steps are skipped and everything is stopped at
 *            {@link #SAFETY_STOP_SECONDS}, before the 30 s AUTO period ends.
 */
public abstract class BioBuzzAutoBase extends LinearOpMode {

    /** Stop everything this long after START, a little before the 30 s AUTO period ends. */
    public static double SAFETY_STOP_SECONDS = 29.5;

    /** Give up on a single drive move after this long and continue with the next step. */
    public static double MOVE_TIMEOUT_SECONDS = 4.0;

    /** Give up on a followPath() step after this long (curved paths are longer than single moves). */
    public static double PATH_TIMEOUT_SECONDS = 8.0;

    /** An in-place turn is done when heading is within this many degrees and the robot has stopped rotating. */
    public static double TURN_TOLERANCE_DEGREES = 2.0;
    public static double TURN_SETTLED_RAD_PER_SEC = 0.25;
    public static double TURN_TIMEOUT_SECONDS = 2.0;

    /** Use as the speed of a move to run it at the follower's full speed. */
    public static final double FULL_SPEED = Double.POSITIVE_INFINITY;

    // ----- Limelight (see LIMELIGHT.md) -----
    /** How long a vision step waits for the camera to see the CELL before giving up. */
    public static double VISION_WAIT_SECONDS = 0.6;
    /** Vision aim corrections bigger than this are ignored as bad readings (robot launches where it is). */
    public static double MAX_AIM_MOVE_IN = 18.0;
    public static double MAX_AIM_TURN_DEG = 30.0;
    /** Aim corrections smaller than this are skipped (already lined up). */
    public static double AIM_POSITION_TOLERANCE_IN = 1.0;
    public static double AIM_HEADING_TOLERANCE_DEG = 1.5;
    /** Top speed (inches/second) for vision aim moves. */
    public static double AIM_SPEED = 20.0;
    /** Launch anyway when the camera cannot tell whether the CELL is UP (e.g. no Limelight). Keeps the old behaviour. */
    public static boolean LAUNCH_WHEN_UNKNOWN = true;

    protected Robot robot;
    protected Follower follower;

    /** Our alliance, locked at START (from the camera during INIT, or the drivers' D-pad choice). */
    protected Alliance alliance = Alliance.RED;
    /** Our CELL that the robot faces at the start (seen during INIT, or expected from the route). */
    protected HiveCell startCell = HiveCell.RED_AUDIENCE;

    private final ElapsedTime autoTimer = new ElapsedTime();
    private Pose target;
    private String stepName = "INIT";
    private boolean timeUp = false;
    private Alliance allianceOverride = null;

    // ---------------------------------------------------------------------------------------------
    // Override these in each scenario
    // ---------------------------------------------------------------------------------------------

    /** The steps of the autonomous. Runs once after START. */
    protected abstract void runRoutine();

    /**
     * Where the robot starts. Relative scenarios can leave this at (0, 0, 0). Override with a field
     * coordinate (inches, radians) when a scenario uses {@link #driveTo(Pose, double)}.
     */
    protected Pose startPose() {
        return new Pose(0, 0, 0);
    }

    /** Return true to swap every left/right strafe and turn (run the routine from the other side). */
    protected boolean mirrored() {
        return false;
    }

    /**
     * True if this route starts facing our alliance's UP CELL (RED at the audience wall, BLUE at the far
     * wall - the field is rotationally symmetric). False if it starts facing our DOWN CELL. Used to
     * check the placement during INIT, and as the start CELL when the camera sees nothing.
     */
    protected boolean startFacesUpCell() {
        return true;
    }

    /** The CELL this route expects to face at the start, for an alliance. */
    protected HiveCell expectedStartCell(Alliance a) {
        HiveCell up = HiveCell.upAtMatchStart(a);
        return startFacesUpCell() ? up : up.partner();
    }

    // ---------------------------------------------------------------------------------------------
    // OpMode lifecycle
    // ---------------------------------------------------------------------------------------------

    @Override
    public final void runOpMode() {
        robot = new Robot(hardwareMap);
        follower = Constants.create(hardwareMap);
        target = startPose();
        follower.setPose(target);

        // INIT: show odometry and what the camera sees, so the drive team can check the robot before
        // the match. Nothing moves.
        while (opModeInInit()) {
            follower.update();
            robot.vision.update();
            if (gamepad1.dpad_left) {
                allianceOverride = Alliance.RED;
            } else if (gamepad1.dpad_right) {
                allianceOverride = Alliance.BLUE;
            } else if (gamepad1.dpad_down) {
                allianceOverride = null;   // back to camera detection
            }
            CellSighting ahead = chooseAllianceAndStartCell();

            telemetry.addData("Ready", "%s%s", getClass().getSimpleName(), mirrored() ? " (MIRRORED)" : "");
            telemetry.addLine("Place the robot at the start position, then press START.");
            telemetry.addData("Alliance", "%s (%s)   D-pad left=RED right=BLUE down=camera", alliance,
                    allianceOverride != null ? "set by driver"
                            : robot.vision.detectAlliance() != null ? "from AprilTags" : "NOT DETECTED - set it!");
            addStartCheckTelemetry(ahead);
            telemetry.addData("Pose", formatPose(follower.pose()));
            robot.vision.addTelemetry(telemetry);
            telemetry.update();
        }
        if (isStopRequested()) {
            return;
        }

        // Lock in the alliance and start CELL; TeleOp picks the alliance up from here.
        chooseAllianceAndStartCell();
        robot.vision.setAlliance(alliance);

        autoTimer.reset();
        follower.setPose(target);       // Zero out any drift from the robot being placed during INIT.
        follower.hold(target);          // Hold position while the first mechanism steps run.

        // Power the flower arms to UP right away (same as TeleOp), so later stages move from a known position.
        robot.flowerArms.setStage(FlowerArms.Stage.UP);

        runRoutine();

        // Done (or out of time): stop everything so nothing is powered into the TeleOp transition.
        stepName = timeUp ? "TIME UP - stopped" : "DONE";
        robot.stop();
        // follower.stop() only switches the follower to IDLE; the motors are not touched until the next
        // follower.update(). Cut drive power right now, and keep calling update() below so the IDLE
        // follower keeps the wheels stopped (and the pose telemetry stays live).
        follower.stop();
        follower.drivetrain.stop();
        while (opModeIsActive()) {
            follower.update();
            telemetry.addData("Step", stepName);
            telemetry.addData("Finished at", "%.1f s", autoTimer.seconds());
            telemetry.addData("Pose", formatPose(follower.pose()));
            telemetry.update();
            idle();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Building blocks for routines
    // ---------------------------------------------------------------------------------------------

    /** Names the current step (shown on the Driver Station). */
    protected void step(String name) {
        stepName = name;
    }

    /** True while the routine should keep going (OpMode running and still inside the AUTO period). */
    protected boolean running() {
        return opModeIsActive() && !timeUp;
    }

    /** Drives forward the given inches at full speed. */
    protected void forward(double inches) {
        move(inches, 0, FULL_SPEED);
    }

    /** Drives backward the given inches at full speed. */
    protected void back(double inches) {
        move(-inches, 0, FULL_SPEED);
    }

    /** Strafes left the given inches at full speed (right when mirrored). */
    protected void strafeLeft(double inches) {
        move(0, inches, FULL_SPEED);
    }

    /** Strafes right the given inches at full speed (left when mirrored). */
    protected void strafeRight(double inches) {
        move(0, -inches, FULL_SPEED);
    }

    /**
     * Robot-relative move without turning.
     * @param forwardInches + forward / - back
     * @param leftInches    + left / - right (swapped when mirrored)
     * @param maxSpeed      top speed in inches/second, or {@link #FULL_SPEED}
     */
    protected void move(double forwardInches, double leftInches, double maxSpeed) {
        if (mirrored()) {
            leftInches = -leftInches;
        }
        double h = target.heading();
        double x = target.x() + forwardInches * Math.cos(h) - leftInches * Math.sin(h);
        double y = target.y() + forwardInches * Math.sin(h) + leftInches * Math.cos(h);
        driveTo(new Pose(x, y, h), maxSpeed);
    }

    /**
     * Drives in a straight line to a pose in field coordinates (inches, radians), turning to the
     * pose's heading along the way. NOT mirrored - mirror the pose yourself if needed.
     */
    protected void driveTo(Pose end, double maxSpeed) {
        if (!running()) {
            return;
        }
        Path path = line(target, end).linear(target.heading(), end.heading());
        if (!Double.isInfinite(maxSpeed)) {
            path = path.with(Constants.foresightConfig.maxPathSpeed.at(maxSpeed));
        }
        follower.follow(path);

        ElapsedTime timer = new ElapsedTime();
        while (running() && follower.isBusy() && timer.seconds() < MOVE_TIMEOUT_SECONDS) {
            tick();
        }
        // On a timeout keep pushing toward the planned end while the next step runs.
        if (follower.following()) {
            follower.hold(end);
        }
        target = end;
    }

    /** Follows a Pedro path (e.g. from the Visualizer) at full speed. Paths are used as-is: NOT mirrored. */
    protected void followPath(Path path) {
        followPath(path, FULL_SPEED);
    }

    /**
     * Follows a Pedro path, capped at maxSpeed inches/second ({@link #FULL_SPEED} for no cap).
     * The path should start where the previous step ended; the next relative move starts from its end pose.
     */
    protected void followPath(Path path, double maxSpeed) {
        if (!running()) {
            return;
        }
        if (!Double.isInfinite(maxSpeed)) {
            path = path.with(Constants.foresightConfig.maxPathSpeed.at(maxSpeed));
        }
        Pose end = path.endPose();
        follower.follow(path);

        ElapsedTime timer = new ElapsedTime();
        while (running() && follower.isBusy() && timer.seconds() < PATH_TIMEOUT_SECONDS) {
            tick();
        }
        // On a timeout keep pushing toward the end of the path while the next step runs.
        if (follower.following()) {
            follower.hold(end);
        }
        target = end;
    }

    /** Turns in place counter-clockwise (clockwise when mirrored). */
    protected void turnLeft(double degrees) {
        turn(degrees);
    }

    /** Turns in place clockwise (counter-clockwise when mirrored). */
    protected void turnRight(double degrees) {
        turn(-degrees);
    }

    private void turn(double degreesCcw) {
        if (!running()) {
            return;
        }
        if (mirrored()) {
            degreesCcw = -degreesCcw;
        }
        holdUntilSettled(target.withHeading(Angle.normalize(target.heading() + Math.toRadians(degreesCcw))));
    }

    /** Holds a pose (used for in-place turns and tiny moves) until on heading and stopped, or TURN_TIMEOUT_SECONDS. */
    private void holdUntilSettled(Pose end) {
        follower.hold(end);

        ElapsedTime timer = new ElapsedTime();
        while (running() && timer.seconds() < TURN_TIMEOUT_SECONDS) {
            tick();
            double error = Angle.normalizeSigned(end.heading() - follower.pose().heading());
            boolean onHeading = Math.abs(Math.toDegrees(error)) < TURN_TOLERANCE_DEGREES;
            boolean stopped = Math.abs(follower.velocity().omega) < TURN_SETTLED_RAD_PER_SEC;
            if (onHeading && stopped) {
                break;
            }
        }
        target = end;
    }

    /** Launches the catapult and waits until the arm has been pulled back down. */
    protected void launchCatapult() {
        if (!running()) {
            return;
        }
        robot.catapult.launch();
        waitUntil(() -> !robot.catapult.isBusy(),
                Catapult.LAUNCH_SECONDS + Catapult.PULL_DOWN_SECONDS + 1.0);
    }

    // ---------------------------------------------------------------------------------------------
    // Limelight building blocks
    // ---------------------------------------------------------------------------------------------

    /** The other CELL of our HIVE (the one the robot does NOT face at the start). */
    protected HiveCell farCell() {
        return startCell.partner();
    }

    /** UP / DOWN / UNKNOWN for a CELL, from what the camera sees (or saw in the last few seconds). */
    protected HiveVision.CellState cellState(HiveCell cell) {
        return robot.vision.cellState(cell);
    }

    /** Waits up to timeoutSeconds for the camera to report the CELL's state (holding position meanwhile). */
    protected HiveVision.CellState lookAt(HiveCell cell, double timeoutSeconds) {
        waitUntil(() -> robot.vision.cellState(cell) != HiveVision.CellState.UNKNOWN, timeoutSeconds);
        return robot.vision.cellState(cell);
    }

    /**
     * Uses the camera to line the robot up for a shot at the CELL: SHOT_DISTANCE_IN away, front pointing at
     * the CELL, from the given side angle (0 = straight in front, + = CELL's left, - = right; mirrored
     * routes swap left and right). Returns false (and does not move) if the CELL is not in view, or the
     * correction looks wrong (bigger than MAX_AIM_MOVE_IN / MAX_AIM_TURN_DEG).
     */
    protected boolean aimAt(HiveCell cell, double approachDeg) {
        if (!running()) {
            return false;
        }
        if (mirrored()) {
            approachDeg = -approachDeg;
        }
        waitUntil(() -> robot.vision.sighting(cell) != null, VISION_WAIT_SECONDS);
        CellSighting s = robot.vision.sighting(cell);
        if (s == null) {
            return false;
        }
        ShotTarget shot = ShotTarget.forCell(s, approachDeg, ShotTarget.SHOT_DISTANCE_IN);
        if (shot == null || shot.moveIn() > MAX_AIM_MOVE_IN || Math.abs(shot.turnDeg) > MAX_AIM_TURN_DEG) {
            return false;
        }
        if (shot.isWithin(AIM_POSITION_TOLERANCE_IN, AIM_HEADING_TOLERANCE_DEG)) {
            return true;
        }
        // Robot-relative correction -> field pose, from where the robot really is now.
        Pose now = follower.pose();
        double h = now.heading();
        Pose goal = new Pose(
                now.x() + shot.forwardIn * Math.cos(h) - shot.leftIn * Math.sin(h),
                now.y() + shot.forwardIn * Math.sin(h) + shot.leftIn * Math.cos(h),
                Angle.normalize(h + Math.toRadians(shot.turnDeg)));
        target = now;
        if (shot.moveIn() < 2.0) {
            holdUntilSettled(goal);   // too short for a path: just hold the corrected pose
            target = goal;
        } else {
            driveTo(goal, AIM_SPEED);
        }
        return true;
    }

    /**
     * LAUNCHES at a CELL only if it is UP: checks with the camera, lines up with {@link #aimAt}, then
     * launches. Skips the launch (keeps the POLLEN) if the CELL is DOWN - LAUNCHING into a DOWN CELL
     * scores nothing and deliberately hitting a CELL's outside is G417.C. If the camera cannot tell,
     * launches anyway when LAUNCH_WHEN_UNKNOWN (the pre-vision behaviour).
     * @return true if it launched
     */
    protected boolean launchAtCell(HiveCell cell, double approachDeg) {
        if (!running()) {
            return false;
        }
        HiveVision.CellState state = lookAt(cell, VISION_WAIT_SECONDS);
        if (state == HiveVision.CellState.DOWN) {
            step(stepName + " - SKIPPED (" + cell.label + " is DOWN)");
            return false;
        }
        if (state == HiveVision.CellState.UNKNOWN && !LAUNCH_WHEN_UNKNOWN) {
            step(stepName + " - SKIPPED (cannot see " + cell.label + ")");
            return false;
        }
        if (state == HiveVision.CellState.UP) {
            aimAt(cell, approachDeg);
        }
        launchCatapult();
        return true;
    }

    /** Alliance (driver override > camera > last saved) and start CELL from the current camera view. */
    private CellSighting chooseAllianceAndStartCell() {
        Alliance detected = robot.vision.detectAlliance();
        if (allianceOverride != null) {
            alliance = allianceOverride;
        } else if (detected != null) {
            alliance = detected;
        } else {
            alliance = robot.vision.getAlliance();
        }
        CellSighting ahead = robot.vision.cellAhead();
        startCell = (ahead != null && ahead.cell.alliance == alliance) ? ahead.cell : expectedStartCell(alliance);
        return ahead;
    }

    /** INIT check: is the robot facing the CELL (and CELL state) this route expects? */
    private void addStartCheckTelemetry(CellSighting ahead) {
        if (!robot.vision.isPresent()) {
            telemetry.addData("Start check", "no Limelight - place the robot by hand");
            return;
        }
        if (ahead == null) {
            telemetry.addData("Start check", "no CELL straight ahead - expected %s (%s)",
                    expectedStartCell(alliance).label, startFacesUpCell() ? "UP" : "DOWN");
            return;
        }
        boolean upExpected = startFacesUpCell();
        boolean ok = ahead.cell.alliance == alliance && ahead.isUp() == upExpected;
        telemetry.addData("Start check", "%s %s, %.0f in %s", ahead.cell.label, ahead.isUp() ? "UP" : "DOWN",
                ahead.distanceIn(), ok ? "- OK for this route" : "");
        if (!ok) {
            telemetry.addLine(ahead.cell.alliance != alliance
                    ? "!! Facing the OTHER alliance's HIVE - check alliance / placement"
                    : upExpected
                        ? "!! This route expects to face your UP CELL. Facing a DOWN CELL: use Scenario 2, or move the robot."
                        : "!! This route expects to face your DOWN CELL. Facing your UP CELL: use Scenario 1 or 3.");
        }
    }

    /** Waits (while holding position and running mechanisms). */
    protected void waitSeconds(double seconds) {
        ElapsedTime timer = new ElapsedTime();
        while (running() && timer.seconds() < seconds) {
            tick();
        }
    }

    /** Waits until the condition is true or the timeout passes. Returns true if the condition was met. */
    protected boolean waitUntil(BooleanSupplier condition, double timeoutSeconds) {
        ElapsedTime timer = new ElapsedTime();
        while (running() && timer.seconds() < timeoutSeconds) {
            if (condition.getAsBoolean()) {
                return true;
            }
            tick();
        }
        return condition.getAsBoolean();
    }

    /** Seconds since START. */
    protected double autoSeconds() {
        return autoTimer.seconds();
    }

    /** One control loop: drive, mechanisms, safety timer, telemetry. Every waiting loop calls this. */
    protected void tick() {
        follower.update();
        robot.update();

        if (autoTimer.seconds() > SAFETY_STOP_SECONDS) {
            timeUp = true;
        }

        telemetry.addData("Step", stepName);
        telemetry.addData("Time", "%.1f s%s", autoTimer.seconds(), mirrored() ? "  (MIRRORED)" : "");
        telemetry.addData("Pose", formatPose(follower.pose()));
        telemetry.addData("Target", formatPose(target));
        robot.addTelemetry(telemetry);
        telemetry.update();
    }

    private static String formatPose(Pose pose) {
        return String.format("x=%.1f y=%.1f h=%.0f deg", pose.x(), pose.y(), Math.toDegrees(pose.heading()));
    }
}
