package org.firstinspires.ftc.teamcode.vision;

/**
 * Where the robot should be to LAUNCH into a CELL, relative to where it is now (robot coordinates).
 *
 * The shot position is SHOT_DISTANCE_IN from the CELL, either straight in front of it (approach 0) or
 * swung round to one side by the approach angle (LIMELIGHT.md objective: 35-45 deg left/right), with
 * the front of the robot (the catapult) pointing at the CELL.
 */
public final class ShotTarget {

    /**
     * Horizontal distance from the robot centre to the CELL's tag cluster at which the catapult scores.
     * CALIBRATE: put the robot where your preload shot goes in (e.g. the Scenario 1 start pose), run
     * "BioBuzz: Limelight Vision Test" and copy the "dist" value here. Applies to TeleOp AND Autonomous.
     */
    public static double SHOT_DISTANCE_IN = 50.0;

    /** How far the robot may be from SHOT_DISTANCE_IN and still count as "ready to shoot" (lightbar green). */
    public static double SHOT_DISTANCE_TOLERANCE_IN = 3.0;

    /** How far off the CELL's centre the robot may point and still count as "ready to shoot". */
    public static double AIM_TOLERANCE_DEG = 3.0;

    /** Side shot angle used by D-pad left/right (TeleOp) and side shots in Autonomous. 35-45 deg. */
    public static double SIDE_APPROACH_DEG = 40.0;

    /** Widest side angle that still counts as a clean shot (the CELL opening narrows past this). */
    public static double MAX_APPROACH_DEG = 47.0;

    /**
     * Shooter trim (degrees, + = point the robot further LEFT). Leave at 0 until the camera is calibrated
     * (HiveVision.CAMERA_YAW_DEG / CAMERA_LEFT_IN, LIMELIGHT.md section 6 step 8). Then, only if the
     * catapult itself throws POLLEN to one side of the CELL, set this to correct the shot.
     * Used by TeleOp align, aim-only and the green "ready" light, and by Autonomous aimAt().
     */
    public static double AIM_TRIM_DEG = 0.0;

    /** Drive this far forward (+) / left (+) in inches, and turn this much (deg, + = counter-clockwise). */
    public final double forwardIn;
    public final double leftIn;
    public final double turnDeg;

    public ShotTarget(double forwardIn, double leftIn, double turnDeg) {
        this.forwardIn = forwardIn;
        this.leftIn = leftIn;
        this.turnDeg = turnDeg;
    }

    public double moveIn() {
        return Math.hypot(forwardIn, leftIn);
    }

    public boolean isWithin(double positionToleranceIn, double headingToleranceDeg) {
        return moveIn() <= positionToleranceIn && Math.abs(turnDeg) <= headingToleranceDeg;
    }

    /**
     * Shot position for the given CELL sighting.
     * @param approachDeg 0 = straight in front, + = on the CELL's left (as seen facing it), - = right
     * @return null if a side shot is asked for but the CELL's facing direction is unknown (only 1 tag seen)
     */
    public static ShotTarget forCell(CellSighting s, double approachDeg, double distanceIn) {
        if (approachDeg != 0 && !s.normalMeasured) {
            return null;
        }
        // Rotate the CELL's facing direction clockwise by approachDeg: that puts the shot spot on the left.
        double a = Math.toRadians(-approachDeg);
        double nf = s.normalForward * Math.cos(a) - s.normalLeft * Math.sin(a);
        double nl = s.normalForward * Math.sin(a) + s.normalLeft * Math.cos(a);

        double targetForward = s.forwardIn + distanceIn * nf;
        double targetLeft = s.leftIn + distanceIn * nl;
        // At the shot spot the robot faces back along -n, towards the CELL (plus the shooter trim).
        double turn = Math.toDegrees(Math.atan2(-nl, -nf)) + AIM_TRIM_DEG;
        return new ShotTarget(targetForward, targetLeft, turn);
    }

    /**
     * How far the robot must still turn (degrees, + = left) to point at the CELL, including AIM_TRIM_DEG.
     * 0 = aimed.
     */
    public static double aimErrorDeg(CellSighting s) {
        // Aimed = the CELL sits AIM_TRIM_DEG to the robot's right; turning left x deg lowers the bearing by x.
        return s.bearingDeg() + AIM_TRIM_DEG;
    }

    /**
     * True when the robot can LAUNCH right now: at the shot distance, pointed at the CELL, and at most
     * MAX_APPROACH_DEG off the CELL's front. Does NOT check that the CELL is UP - callers do that.
     */
    public static boolean readyToShoot(CellSighting s) {
        boolean distanceOk = Math.abs(s.distanceIn() - SHOT_DISTANCE_IN) <= SHOT_DISTANCE_TOLERANCE_IN;
        boolean aimOk = Math.abs(aimErrorDeg(s)) <= AIM_TOLERANCE_DEG;
        boolean angleOk = !s.normalMeasured || Math.abs(s.approachDeg()) <= MAX_APPROACH_DEG;
        return distanceOk && aimOk && angleOk;
    }
}
