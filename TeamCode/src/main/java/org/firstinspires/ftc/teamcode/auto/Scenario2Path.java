package org.firstinspires.ftc.teamcode.auto;

import com.pedropathing.api.Paths;
import com.pedropathing.api.PoseFactory;
import com.pedropathing.math.Pose;
import com.pedropathing.paths.Path;

/**
 * Scenario 2 drive path in field coordinates (inches, degrees, from the Pedro Visualizer: Scenario2.pp.json).
 * Drawn for RED (Pedro: audience wall y = 0, red alliance wall x = 0): start on the far wall facing the
 * RED SCORING CELL, park in the red LOADING ZONE. BLUE runs the same OpMode with the robot placed at the
 * 180-degree-rotated spot (near wall, 59 in. from the blue wall), because the field is rotationally symmetric.
 * When mirrored, every pose is flipped across the field centerline: x -> 144 - x, heading -> 180 - heading.
 *
 * To update from a new Visualizer export: copy only the numbers into the pose(...) lines below.
 * Do NOT paste over the whole file, or the package line and mirroring are lost and the build breaks.
 */
public class Scenario2Path {

    private static final double FIELD_SIZE = 144.0;

    private final PoseFactory poseFactory = PoseFactory.degrees();
    private final boolean mirrored;

    private final Pose start;
    private final Pose point1;
    private final Pose point1Control1;

    public Scenario2Path(boolean mirrored) {
        this.mirrored = mirrored;
        // Facing -90 deg (towards the HIVE): the preload is launched from here, and Path1 leaves heading south.
        // (The Visualizer's start heading was 90 = facing the far wall; tangential paths ignore it there.)
        start = pose(59.1072, 134.8, -90);   // y 134.8: back against the far wall (mirror of Scenario 1's y 9.2)
        point1 = pose(11.1356, 114.158, 179.76);
        point1Control1 = pose(59.5464, 113.9552, 0);
    }

    /** Builds a pose from Visualizer values (degrees), mirrored if this is the mirrored side. */
    private Pose pose(double x, double y, double headingDegrees) {
        if (mirrored) {
            x = FIELD_SIZE - x;
            headingDegrees = 180 - headingDegrees;
        }
        return poseFactory.of(x, y, headingDegrees);
    }

    public Pose start() {
        return start;
    }

    /** Front of the robot leads along the curve. */
    public Path path1() {
        return Paths.curve(start, point1Control1, point1).tangent();
    }
}
