package org.firstinspires.ftc.teamcode.vision;

import com.qualcomm.robotcore.util.Range;

/**
 * TeleOp auto-align: turns a {@link ShotTarget} into robot-centric mecanum powers for
 * subsystems.MecanumDrive.drive(axial, lateral, yaw, 1.0). It is recalculated from a fresh camera frame
 * every loop, so the robot homes in on the shot spot (visual servoing).
 *
 * Tuning (on the robot, wheels on the tiles): start with the defaults. If it oscillates around the spot,
 * lower the KP. If it stops short, raise the KS (the minimum power that overcomes friction).
 */
public class HiveAligner {

    /** Drive power per inch of position error, and the minimum drive power while outside tolerance. */
    public static double DRIVE_KP = 0.035;
    public static double DRIVE_KS = 0.06;
    public static double MAX_DRIVE_POWER = 0.45;

    /** Turn power per degree of heading error, and the minimum turn power while outside tolerance. */
    public static double TURN_KP = 0.015;
    public static double TURN_KS = 0.05;
    public static double MAX_TURN_POWER = 0.35;

    /** Close enough: stop and report aligned. */
    public static double POSITION_TOLERANCE_IN = 1.5;
    public static double HEADING_TOLERANCE_DEG = 2.0;

    private double axial, lateral, yaw;
    private boolean aligned;

    /** Drive to the shot spot and face the CELL. Returns true when aligned. */
    public boolean update(ShotTarget t) {
        boolean positionOk = t.moveIn() <= POSITION_TOLERANCE_IN;
        boolean headingOk = Math.abs(t.turnDeg) <= HEADING_TOLERANCE_DEG;

        if (positionOk) {
            axial = 0;
            lateral = 0;
        } else {
            // Scale both axes together so the robot drives straight at the spot.
            double move = t.moveIn();
            double power = Range.clip(DRIVE_KP * move + DRIVE_KS, 0, MAX_DRIVE_POWER);
            axial = power * t.forwardIn / move;
            lateral = -power * t.leftIn / move;      // MecanumDrive: + lateral = strafe RIGHT
        }
        yaw = headingOk ? 0 : turnPower(t.turnDeg);
        aligned = positionOk && headingOk;
        return aligned;
    }

    /** Only turn to face the CELL (the driver keeps translating). Returns true when pointed at it. */
    public boolean aimOnly(double bearingDeg) {
        axial = 0;
        lateral = 0;
        boolean headingOk = Math.abs(bearingDeg) <= HEADING_TOLERANCE_DEG;
        yaw = headingOk ? 0 : turnPower(bearingDeg);
        aligned = headingOk;
        return aligned;
    }

    /** MecanumDrive: + yaw = turn RIGHT (clockwise); our angles are + counter-clockwise. */
    private static double turnPower(double turnDeg) {
        double power = Range.clip(TURN_KP * Math.abs(turnDeg) + TURN_KS, 0, MAX_TURN_POWER);
        return -Math.signum(turnDeg) * power;
    }

    public double getAxial() {
        return axial;
    }

    public double getLateral() {
        return lateral;
    }

    public double getYaw() {
        return yaw;
    }

    public boolean isAligned() {
        return aligned;
    }
}
