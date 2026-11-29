package org.firstinspires.ftc.teamcode.vision;

/**
 * The four CELLS of the HIVE Structure and the AprilTag Cluster on the bottom of each one
 * (Competition Manual section 9.9, and the SDK's AprilTagGameDatabase.getBioBuzzTagLibrary()).
 *
 * Each alliance has ONE HIVE made of TWO CELLS on a seesaw pivot. At any moment exactly one CELL of each
 * HIVE faces UP (scorable); LAUNCHING enough POLLEN/NECTAR into it TIPS the HIVE (20 points) and the
 * other CELL becomes the UP one.
 *
 *   AUDIENCE side = the CELL nearer the audience; SCORING side = the CELL on the far side of the field.
 *
 * Each cluster has 4 tags (36h11 family, 3.25 in. / 82.55 mm) in a row, IDs firstTagId .. firstTagId+3,
 * at -6.5, -2.75, +2.75, +6.5 in. from the cluster centre (left to right as seen looking at the tags).
 */
public enum HiveCell {
    RED_SCORING("RED SCORING", 30, Alliance.RED, false),
    RED_AUDIENCE("RED AUDIENCE", 34, Alliance.RED, true),
    BLUE_AUDIENCE("BLUE AUDIENCE", 38, Alliance.BLUE, true),
    BLUE_SCORING("BLUE SCORING", 42, Alliance.BLUE, false);

    /** Tag centre offsets along the sticker, inches, + = right as seen looking at the tags (SDK cluster layout). */
    private static final double[] TAG_OFFSETS_IN = {-6.50, -2.75, 2.75, 6.50};

    public final String label;
    public final int firstTagId;
    public final Alliance alliance;
    public final boolean audienceSide;

    HiveCell(String label, int firstTagId, Alliance alliance, boolean audienceSide) {
        this.label = label;
        this.firstTagId = firstTagId;
        this.alliance = alliance;
        this.audienceSide = audienceSide;
    }

    /** The CELL that carries this AprilTag ID, or null if the ID is not a BIOBUZZ HIVE tag (30-45). */
    public static HiveCell fromTagId(int id) {
        for (HiveCell cell : values()) {
            if (id >= cell.firstTagId && id < cell.firstTagId + TAG_OFFSETS_IN.length) {
                return cell;
            }
        }
        return null;
    }

    /** Offset of the given tag from the cluster centre along the sticker (inches). */
    public double tagOffsetIn(int id) {
        return TAG_OFFSETS_IN[id - firstTagId];
    }

    /** The other CELL of the same HIVE. When this CELL is UP the partner is DOWN, and vice versa. */
    public HiveCell partner() {
        return of(alliance, !audienceSide);
    }

    public static HiveCell of(Alliance alliance, boolean audienceSide) {
        if (alliance == Alliance.RED) {
            return audienceSide ? RED_AUDIENCE : RED_SCORING;
        }
        return audienceSide ? BLUE_AUDIENCE : BLUE_SCORING;
    }

    /**
     * The CELL of this alliance that is UP when the match starts (Figure 10-2: the CELL that "points at"
     * a FLOWER starts DOWN). RED AUDIENCE and BLUE SCORING start UP; the field is rotationally symmetric.
     */
    public static HiveCell upAtMatchStart(Alliance alliance) {
        return alliance == Alliance.RED ? RED_AUDIENCE : BLUE_SCORING;
    }

    public String sideName() {
        return audienceSide ? "AUDIENCE" : "SCORING";
    }

    /** Short name for telemetry, e.g. "RA" for RED AUDIENCE. */
    public String shortName() {
        return (alliance == Alliance.RED ? "R" : "B") + (audienceSide ? "A" : "S");
    }
}
