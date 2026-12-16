package org.firstinspires.ftc.teamcode.vision;

import com.qualcomm.hardware.limelightvision.LLResult;
import com.qualcomm.hardware.limelightvision.LLResultTypes;
import com.qualcomm.hardware.limelightvision.LLStatus;
import com.qualcomm.hardware.limelightvision.Limelight3A;
import com.qualcomm.robotcore.hardware.HardwareMap;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;
import org.firstinspires.ftc.robotcore.external.navigation.Position;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Limelight 3A HIVE vision for BIOBUZZ (Control Hub USB 3.0 port, configuration name "limelight").
 * Setup and strategy: LIMELIGHT.md.
 *
 * What it gives you, every loop after {@link #update()}:
 *   - which CELLS it can see, where they are relative to the robot, and whether each is UP or DOWN
 *   - which CELL of each alliance's HIVE is UP (seen, or inferred from seeing the other CELL DOWN)
 *   - HIVE TIPS it has watched happen (the UP CELL switching sides)
 *   - a guess at the robot's alliance and start side (used during INIT)
 *
 * UP vs DOWN: the HIVE is a seesaw. The UP CELL's tags sit roughly 47-53 in. above the tiles, the DOWN
 * CELL's around 31-36 in. (Figure 9-10), so the tag height splits them cleanly at UP_HEIGHT_THRESHOLD_IN.
 *
 * Coordinates: the Limelight reports each tag's 3D position in CAMERA space (x right, y down, z out of
 * the lens, metres). This class converts that to ROBOT space using the CAMERA_* mount constants below, so
 * the camera pose in the Limelight web UI does not affect these numbers.
 *
 * If the Limelight is missing from the configuration, everything here quietly reports "nothing seen",
 * so TeleOp and Autonomous still run (they just fall back to their non-vision behaviour).
 */
public class HiveVision {

    public enum CellState { UP, DOWN, UNKNOWN }

    public static final String DEVICE_NAME = "limelight";

    /** Limelight pipeline slot that holds the AprilTag (Fiducial Markers) pipeline. */
    public static int APRILTAG_PIPELINE = 0;
    public static int POLL_RATE_HZ = 100;

    // ----- Camera mount (robot is a 17.5 in. cube; robot centre = middle of the frame, on the tiles) -----
    /** Lens ahead of the robot centre (inches). TODO measure: ~8 if the lens is at the front face. */
    public static double CAMERA_FORWARD_IN = 3.75;
    /** Lens left of the robot centre (inches): 3 in. from the left side of a 17.5 in. robot = 5.75. */
    public static double CAMERA_LEFT_IN = 6.25;
    /** Lens above the tiles (inches). */
    public static double CAMERA_HEIGHT_IN = 17.0;
    /** Camera tilted UP from level (degrees). */
    public static double CAMERA_PITCH_DEG = 40.0;
    /** Camera turned LEFT (+) / right (-) from straight ahead (degrees). */
    public static double CAMERA_YAW_DEG = 0.0;

    // ----- Classification and filtering -----
    /** Tag cluster height above the tiles that separates an UP CELL (above) from a DOWN CELL (below). */
    public static double UP_HEIGHT_THRESHOLD_IN = 42.0;
    /** Ignore camera frames older than this. */
    public static long MAX_STALENESS_MS = 150;
    /** Ignore tags farther than this (pose gets noisy). */
    public static double MAX_RANGE_IN = 130.0;
    /** A sighting is still used this long after the CELL drops out of view (covers flicker). */
    public static double SIGHTING_HOLD_SECONDS = 0.3;
    /** How long a known UP/DOWN state is trusted after the HIVE was last seen. */
    public static double STATE_MEMORY_SECONDS = 5.0;
    /** Frames in a row that must agree before the UP CELL is believed to have switched (a TIP). */
    public static int TIP_CONFIRM_FRAMES = 3;
    /** A CELL counts as "straight ahead" (start side detection) within this bearing. */
    public static double AHEAD_MAX_BEARING_DEG = 30.0;
    /**
     * Order of the tags along the sticker for single-tag estimates. +1 per the SDK tag library. If the
     * Vision Test OpMode says "TAG_ORDER_SIGN looks reversed", change this to -1.
     */
    public static double TAG_ORDER_SIGN = 1.0;

    /** Alliance chosen in the last OpMode (Autonomous passes it to TeleOp; static fields survive between OpModes). */
    private static Alliance savedAlliance = Alliance.RED;
    private static boolean savedAllianceConfirmed = false;

    /** One tag in the latest frame, for the Vision Test OpMode. */
    public static final class TagReading {
        public final int id;
        public final HiveCell cell;
        public final double cameraX, cameraY, cameraZ;     // inches, camera space
        public final double forwardIn, leftIn, upIn;       // inches, robot space

        TagReading(int id, HiveCell cell, double cx, double cy, double cz, double[] robot) {
            this.id = id;
            this.cell = cell;
            this.cameraX = cx;
            this.cameraY = cy;
            this.cameraZ = cz;
            this.forwardIn = robot[0];
            this.leftIn = robot[1];
            this.upIn = robot[2];
        }
    }

    private final Limelight3A limelight;
    private final EnumMap<HiveCell, CellSighting> latest = new EnumMap<>(HiveCell.class);
    private final List<TagReading> latestTags = new ArrayList<>();
    private long lastResultNanos = 0;
    private long lastFrameNanos = 0;

    private final EnumMap<Alliance, HiveCell> knownUp = new EnumMap<>(Alliance.class);
    private final EnumMap<Alliance, Long> knownUpNanos = new EnumMap<>(Alliance.class);
    private final EnumMap<Alliance, HiveCell> pendingUp = new EnumMap<>(Alliance.class);
    private final EnumMap<Alliance, Integer> pendingCount = new EnumMap<>(Alliance.class);
    private final EnumMap<Alliance, Integer> tipsSeen = new EnumMap<>(Alliance.class);
    private boolean ownTipFlag = false;

    private Alliance alliance = savedAlliance;

    public HiveVision(HardwareMap hardwareMap) {
        limelight = hardwareMap.tryGet(Limelight3A.class, DEVICE_NAME);
        if (limelight != null) {
            limelight.setPollRateHz(POLL_RATE_HZ);
            limelight.pipelineSwitch(APRILTAG_PIPELINE);
            limelight.start();   // starts polling; the 3A has no lights or motors, so this is safe in INIT
        }
        for (Alliance a : Alliance.values()) {
            tipsSeen.put(a, 0);
            pendingCount.put(a, 0);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Alliance
    // ---------------------------------------------------------------------------------------------

    public Alliance getAlliance() {
        return alliance;
    }

    /** Sets our alliance (and remembers it for the next OpMode, e.g. Autonomous -> TeleOp). */
    public void setAlliance(Alliance newAlliance) {
        alliance = newAlliance;
        savedAlliance = newAlliance;
        savedAllianceConfirmed = true;
    }

    /** True once an OpMode (or the drivers) has set the alliance since the app started. */
    public static boolean isAllianceConfirmed() {
        return savedAllianceConfirmed;
    }

    // ---------------------------------------------------------------------------------------------
    // Per-loop update
    // ---------------------------------------------------------------------------------------------

    public boolean isConnected() {
        return limelight != null && limelight.isConnected();
    }

    public boolean isPresent() {
        return limelight != null;
    }

    /** Reads the newest camera frame. Call once per loop. */
    public void update() {
        if (limelight == null) {
            return;
        }
        LLResult result = limelight.getLatestResult();
        if (result == null || !result.isValid() || result.getStaleness() > MAX_STALENESS_MS) {
            return;
        }
        long resultStamp = result.getControlHubTimeStampNanos();
        if (resultStamp == lastResultNanos) {
            return;   // same frame as last loop
        }
        lastResultNanos = resultStamp;
        long now = System.nanoTime();
        lastFrameNanos = now;

        latestTags.clear();
        EnumMap<HiveCell, List<TagReading>> byCell = new EnumMap<>(HiveCell.class);
        for (LLResultTypes.FiducialResult fiducial : result.getFiducialResults()) {
            HiveCell cell = HiveCell.fromTagId(fiducial.getFiducialId());
            if (cell == null) {
                continue;
            }
            Position p = fiducial.getTargetPoseCameraSpace().getPosition().toUnit(DistanceUnit.INCH);
            if (p.z <= 0.0) {
                continue;   // no 3D solution (check marker size / Full 3D in the Limelight pipeline)
            }
            double[] robot = cameraToRobot(p.x, p.y, p.z);
            if (Math.hypot(robot[0], robot[1]) > MAX_RANGE_IN) {
                continue;
            }
            TagReading tag = new TagReading(fiducial.getFiducialId(), cell, p.x, p.y, p.z, robot);
            latestTags.add(tag);
            List<TagReading> list = byCell.get(cell);
            if (list == null) {
                list = new ArrayList<>();
                byCell.put(cell, list);
            }
            list.add(tag);
        }

        for (Map.Entry<HiveCell, List<TagReading>> entry : byCell.entrySet()) {
            latest.put(entry.getKey(), buildSighting(entry.getKey(), entry.getValue(), now));
        }
        for (Alliance a : Alliance.values()) {
            trackHive(a, now);
        }
    }

    /** Stops the Limelight polling thread. */
    public void stop() {
        if (limelight != null) {
            limelight.stop();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Queries
    // ---------------------------------------------------------------------------------------------

    /** The latest sighting of a CELL, or null if it has not been seen in the last SIGHTING_HOLD_SECONDS. */
    public CellSighting sighting(HiveCell cell) {
        CellSighting s = latest.get(cell);
        if (s == null || s.ageSeconds() > SIGHTING_HOLD_SECONDS) {
            return null;
        }
        return s;
    }

    /** All CELLS seen recently. */
    public List<CellSighting> sightings() {
        List<CellSighting> list = new ArrayList<>();
        for (HiveCell cell : HiveCell.values()) {
            CellSighting s = sighting(cell);
            if (s != null) {
                list.add(s);
            }
        }
        return list;
    }

    /**
     * UP / DOWN for a CELL: from what the camera sees now, or what it saw in the last STATE_MEMORY_SECONDS
     * (seeing either CELL of a HIVE tells you both: exactly one is UP). UNKNOWN if the HIVE was not seen.
     */
    public CellState cellState(HiveCell cell) {
        HiveCell up = upCell(cell.alliance);
        if (up == null) {
            return CellState.UNKNOWN;
        }
        return up == cell ? CellState.UP : CellState.DOWN;
    }

    /** The UP CELL of an alliance's HIVE if known within STATE_MEMORY_SECONDS, else null. */
    public HiveCell upCell(Alliance a) {
        HiveCell up = knownUp.get(a);
        Long t = knownUpNanos.get(a);
        if (up == null || t == null || (System.nanoTime() - t) / 1e9 > STATE_MEMORY_SECONDS) {
            return null;
        }
        return up;
    }

    /** Last known UP CELL of an alliance, however old (for driver hints). Null if never seen. */
    public HiveCell lastKnownUpCell(Alliance a) {
        return knownUp.get(a);
    }

    /** Seconds since the alliance's HIVE state was last confirmed by the camera (infinite if never). */
    public double upCellAgeSeconds(Alliance a) {
        Long t = knownUpNanos.get(a);
        return t == null ? Double.POSITIVE_INFINITY : (System.nanoTime() - t) / 1e9;
    }

    /** Our alliance's UP CELL, if the camera can see it right now; null otherwise. This is what we aim at. */
    public CellSighting targetSighting() {
        HiveCell up = upCell(alliance);
        if (up != null) {
            CellSighting s = sighting(up);
            if (s != null && s.isUp()) {
                return s;
            }
        }
        // State not confirmed yet: accept any of our CELLS the camera classifies as UP right now.
        for (CellSighting s : sightings()) {
            if (s.cell.alliance == alliance && s.isUp()) {
                return s;
            }
        }
        return null;
    }

    /** HIVE TIPS the camera has watched for an alliance since this OpMode started. */
    public int tipsSeen(Alliance a) {
        return tipsSeen.get(a);
    }

    /** True once after the camera sees OUR HIVE tip (use it to rumble the gamepad). */
    public boolean consumeOwnTip() {
        boolean flag = ownTipFlag;
        ownTipFlag = false;
        return flag;
    }

    /** The visible CELL closest to straight ahead (within AHEAD_MAX_BEARING_DEG), or null. */
    public CellSighting cellAhead() {
        CellSighting best = null;
        for (CellSighting s : sightings()) {
            if (Math.abs(s.bearingDeg()) <= AHEAD_MAX_BEARING_DEG
                    && (best == null || Math.abs(s.bearingDeg()) < Math.abs(best.bearingDeg()))) {
                best = s;
            }
        }
        return best;
    }

    /**
     * Which half of the field the robot is on, from where the red and blue HIVES appear: the red HIVE
     * is on the red half (FIELD columns A-C), the blue HIVE on the blue half. Needs at least one red and
     * one blue CELL in view; returns null otherwise. Robots start on their own half (G304.A), so during
     * INIT this is the robot's alliance.
     */
    public Alliance allianceFromHivePositions() {
        double rf = 0, rl = 0, bf = 0, bl = 0;
        int rn = 0, bn = 0;
        for (CellSighting s : sightings()) {
            if (s.cell.alliance == Alliance.RED) {
                rf += s.forwardIn;
                rl += s.leftIn;
                rn++;
            } else {
                bf += s.forwardIn;
                bl += s.leftIn;
                bn++;
            }
        }
        if (rn == 0 || bn == 0) {
            return null;
        }
        rf /= rn;
        rl /= rn;
        bf /= bn;
        bl /= bn;
        // Project the robot (origin) onto the red->blue axis, measured from the midpoint between the HIVES.
        double axisF = bf - rf, axisL = bl - rl;
        double midF = (rf + bf) / 2, midL = (rl + bl) / 2;
        double s = -midF * axisF - midL * axisL;
        return s < 0 ? Alliance.RED : Alliance.BLUE;
    }

    /**
     * Best guess at our alliance during INIT: the CELL straight ahead (robots start facing their own
     * HIVE) or, failing that, which side of the HIVE Structure we are on. Null if nothing useful is seen.
     */
    public Alliance detectAlliance() {
        CellSighting ahead = cellAhead();
        if (ahead != null) {
            return ahead.cell.alliance;
        }
        return allianceFromHivePositions();
    }

    public List<TagReading> latestTags() {
        return Collections.unmodifiableList(latestTags);
    }

    /** Seconds since the last new camera frame with HIVE data. */
    public double frameAgeSeconds() {
        return lastFrameNanos == 0 ? Double.POSITIVE_INFINITY : (System.nanoTime() - lastFrameNanos) / 1e9;
    }

    public LLStatus status() {
        return limelight == null ? null : limelight.getStatus();
    }

    // ---------------------------------------------------------------------------------------------
    // Telemetry
    // ---------------------------------------------------------------------------------------------

    /** One compact line for the match telemetry. */
    public void addTelemetry(Telemetry telemetry) {
        if (limelight == null) {
            telemetry.addData("Vision", "NO LIMELIGHT (config name \"%s\")", DEVICE_NAME);
            return;
        }
        HiveCell up = lastKnownUpCell(alliance);
        String upText = up == null ? "UP cell ?" : String.format("UP: %s (%.0fs ago)", up.sideName(),
                Math.min(upCellAgeSeconds(alliance), 99));
        StringBuilder seen = new StringBuilder();
        for (CellSighting s : sightings()) {
            seen.append(' ').append(s.cell.shortName()).append(s.isUp() ? "^" : "v")
                    .append(String.format("%.0f", s.distanceIn()));
        }
        telemetry.addData("Vision", "%s | %s | tips %d |%s", alliance, upText, tipsSeen(alliance),
                seen.length() == 0 ? " no tags" : seen.toString());
    }

    // ---------------------------------------------------------------------------------------------
    // Internals
    // ---------------------------------------------------------------------------------------------

    /** Camera-space point (inches; x right, y down, z out of lens) -> robot space {forward, left, up} inches. */
    static double[] cameraToRobot(double x, double y, double z) {
        double pitch = Math.toRadians(CAMERA_PITCH_DEG);
        double camForward = z * Math.cos(pitch) + y * Math.sin(pitch);
        double camLeft = -x;
        double camUp = z * Math.sin(pitch) - y * Math.cos(pitch);

        double yaw = Math.toRadians(CAMERA_YAW_DEG);
        double forward = camForward * Math.cos(yaw) - camLeft * Math.sin(yaw);
        double left = camForward * Math.sin(yaw) + camLeft * Math.cos(yaw);
        return new double[] {forward + CAMERA_FORWARD_IN, left + CAMERA_LEFT_IN, camUp + CAMERA_HEIGHT_IN};
    }

    private static CellSighting buildSighting(HiveCell cell, List<TagReading> tags, long now) {
        int n = tags.size();
        TagReading first = tags.get(0), last = tags.get(0);
        for (TagReading t : tags) {
            if (cell.tagOffsetIn(t.id) < cell.tagOffsetIn(first.id)) first = t;
            if (cell.tagOffsetIn(t.id) > cell.tagOffsetIn(last.id)) last = t;
        }

        double cf = 0, cl = 0, cu = 0;
        double nf, nl;
        boolean normalMeasured;
        double errPlus = Double.NaN, errMinus = Double.NaN;

        if (n >= 2 && first != last) {
            // Direction along the tag row, from the leftmost tag to the rightmost (works for either ID order).
            double uf = last.forwardIn - first.forwardIn;
            double ul = last.leftIn - first.leftIn;
            double uu = last.upIn - first.upIn;
            double len = Math.sqrt(uf * uf + ul * ul + uu * uu);
            uf /= len;
            ul /= len;
            uu /= len;
            for (TagReading t : tags) {
                double m = cell.tagOffsetIn(t.id);
                cf += t.forwardIn - m * uf;
                cl += t.leftIn - m * ul;
                cu += t.upIn - m * uu;
            }
            cf /= n;
            cl /= n;
            cu /= n;
            // The CELL faces perpendicular to the tag row, towards the robot's side.
            double h = Math.hypot(uf, ul);
            nf = -ul / h;
            nl = uf / h;
            if (nf * -cf + nl * -cl < 0) {
                nf = -nf;
                nl = -nl;
            }
            normalMeasured = true;

            // Diagnostics: how well single-tag estimates (with each TAG_ORDER_SIGN) match this centre.
            errPlus = 0;
            errMinus = 0;
            for (TagReading t : tags) {
                errPlus += singleTagCentreError(cell, t, 1.0, cf, cl);
                errMinus += singleTagCentreError(cell, t, -1.0, cf, cl);
            }
            errPlus /= n;
            errMinus /= n;
        } else {
            TagReading t = tags.get(0);
            double[] c = singleTagCentre(cell, t, TAG_ORDER_SIGN);
            cf = c[0];
            cl = c[1];
            cu = t.upIn;
            double d = Math.hypot(cf, cl);
            nf = -cf / d;
            nl = -cl / d;
            normalMeasured = false;
        }

        CellState state = cu >= UP_HEIGHT_THRESHOLD_IN ? CellState.UP : CellState.DOWN;
        return new CellSighting(cell, n, cf, cl, cu, nf, nl, normalMeasured, state, now, errPlus, errMinus);
    }

    /** Cluster centre from one tag, assuming the tag row is square to the line of sight. */
    private static double[] singleTagCentre(HiveCell cell, TagReading t, double orderSign) {
        double d = Math.hypot(t.forwardIn, t.leftIn);
        double rightF = t.leftIn / d;    // robot's "right" of the line of sight, horizontal
        double rightL = -t.forwardIn / d;
        double m = cell.tagOffsetIn(t.id) * orderSign;
        return new double[] {t.forwardIn - m * rightF, t.leftIn - m * rightL};
    }

    private static double singleTagCentreError(HiveCell cell, TagReading t, double orderSign, double cf, double cl) {
        double[] c = singleTagCentre(cell, t, orderSign);
        return Math.hypot(c[0] - cf, c[1] - cl);
    }

    /** Updates the known UP CELL of one alliance's HIVE from this frame, counting TIPS. */
    private void trackHive(Alliance a, long now) {
        CellSighting audience = sighting(HiveCell.of(a, true));
        CellSighting scoring = sighting(HiveCell.of(a, false));
        if (audience != null && audience.timeNanos != now) audience = null;   // only this frame
        if (scoring != null && scoring.timeNanos != now) scoring = null;

        HiveCell observedUp;
        if (audience != null && scoring != null) {
            observedUp = audience.heightIn >= scoring.heightIn ? audience.cell : scoring.cell;
        } else if (audience != null) {
            observedUp = audience.isUp() ? audience.cell : audience.cell.partner();
        } else if (scoring != null) {
            observedUp = scoring.isUp() ? scoring.cell : scoring.cell.partner();
        } else {
            return;
        }

        HiveCell current = knownUp.get(a);
        if (current == null) {
            knownUp.put(a, observedUp);   // first sighting: accept straight away
            knownUpNanos.put(a, now);
            return;
        }
        if (observedUp == current) {
            knownUpNanos.put(a, now);
            pendingCount.put(a, 0);
            return;
        }
        // Different from what we believed: require a few frames in a row before calling it a TIP.
        if (pendingUp.get(a) == observedUp) {
            pendingCount.put(a, pendingCount.get(a) + 1);
        } else {
            pendingUp.put(a, observedUp);
            pendingCount.put(a, 1);
        }
        if (pendingCount.get(a) >= TIP_CONFIRM_FRAMES) {
            knownUp.put(a, observedUp);
            knownUpNanos.put(a, now);
            pendingCount.put(a, 0);
            tipsSeen.put(a, tipsSeen.get(a) + 1);
            if (a == alliance) {
                ownTipFlag = true;
            }
        }
    }
}
