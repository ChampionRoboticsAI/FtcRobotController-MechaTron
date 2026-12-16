package org.firstinspires.ftc.teamcode.vision;

/** The two BIOBUZZ alliances. Each alliance owns one HIVE (two CELLS) and may only score in its own HIVE. */
public enum Alliance {
    RED, BLUE;

    public Alliance opponent() {
        return this == RED ? BLUE : RED;
    }
}
