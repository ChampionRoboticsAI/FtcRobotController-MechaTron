package org.firstinspires.ftc.teamcode.vision;

/**
 * One CELL seen by the Limelight in one camera frame, in ROBOT coordinates:
 *   origin = centre of the robot frame on the tiles, +forward = the way the catapult shoots,
 *   +left = robot's left, +up = up. Units: inches and degrees.
 *
 * The CELL point is the centre of its AprilTag Cluster (the middle of the 4-tag sticker under the CELL).
 */
public final class CellSighting {

    public final HiveCell cell;
    public final int tagCount;

    /** Cluster centre relative to the robot (inches). */
    public final double forwardIn;
    public final double leftIn;
    public final double heightIn;

    /**
     * Horizontal unit vector the CELL faces (from the CELL towards the robot's side of it).
     * Measured from the tag row when 2+ tags are seen; with 1 tag it is just the line of sight.
     */
    public final double normalForward;
    public final double normalLeft;
    public final boolean normalMeasured;

    public final HiveVision.CellState state;
    public final long timeNanos;

    /** Diagnostics for HiveVision.TAG_ORDER_SIGN: average single-tag centre error with sign +1 / -1 (2+ tags only). */
    public final double orderErrorPlusIn;
    public final double orderErrorMinusIn;

    CellSighting(HiveCell cell, int tagCount, double forwardIn, double leftIn, double heightIn,
                 double normalForward, double normalLeft, boolean normalMeasured,
                 HiveVision.CellState state, long timeNanos,
                 double orderErrorPlusIn, double orderErrorMinusIn) {
        this.cell = cell;
        this.tagCount = tagCount;
        this.forwardIn = forwardIn;
        this.leftIn = leftIn;
        this.heightIn = heightIn;
        this.normalForward = normalForward;
        this.normalLeft = normalLeft;
        this.normalMeasured = normalMeasured;
        this.state = state;
        this.timeNanos = timeNanos;
        this.orderErrorPlusIn = orderErrorPlusIn;
        this.orderErrorMinusIn = orderErrorMinusIn;
    }

    public boolean isUp() {
        return state == HiveVision.CellState.UP;
    }

    /** Horizontal distance from the robot centre to the CELL (inches). */
    public double distanceIn() {
        return Math.hypot(forwardIn, leftIn);
    }

    /** Angle to turn to face the CELL (degrees, + = CELL is to the left / counter-clockwise). */
    public double bearingDeg() {
        return Math.toDegrees(Math.atan2(leftIn, forwardIn));
    }

    /**
     * Where the robot stands around the CELL: 0 = straight in front of it, + = on the LEFT side
     * (as seen by the robot facing the CELL), - = on the right side. Degrees.
     * Only meaningful when {@link #normalMeasured} (2+ tags seen).
     */
    public double approachDeg() {
        double d = distanceIn();
        if (d < 1e-6) {
            return 0;
        }
        double rf = -forwardIn / d;   // direction from the CELL to the robot
        double rl = -leftIn / d;
        double cross = normalForward * rl - normalLeft * rf;
        double dot = normalForward * rf + normalLeft * rl;
        return -Math.toDegrees(Math.atan2(cross, dot));
    }

    public double ageSeconds() {
        return (System.nanoTime() - timeNanos) / 1e9;
    }
}
