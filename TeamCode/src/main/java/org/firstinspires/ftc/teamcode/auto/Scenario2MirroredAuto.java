package org.firstinspires.ftc.teamcode.auto;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;

/**
 * Scenario 2 run from the opposite alliance side: Scenario2Path is flipped across the field
 * centerline (x -> 144 - x, heading -> 180 - heading). All mechanism steps are unchanged.
 * Place the robot at the mirrored start pose (x 84.9, y 134.8, facing 270 deg).
 * Note: the field is rotationally symmetric, so this mirrored route does not end in a LOADING ZONE (see LIMELIGHT.md).
 */
@Autonomous(name = "🤖 BioBuzz: Scenario 2 (Mirrored)", group = "BioBuzz", preselectTeleOp = "🎮 BioBuzz: TeleOp")
public class Scenario2MirroredAuto extends Scenario2Auto {

    @Override
    protected boolean mirrored() {
        return true;
    }
}
