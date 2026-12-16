# FTC Robot Configuration

This documents contains all of the hardware and mechanical configuraiton details for the FTC robot.

Primary documentation for FTC is available at https://ftc-docs.firstinspires.org/en/latest/index.html

## StarterBot details

The robot base structure is build using [FTC EveryBot](https://www.chiefdelphi.com/t/the-2026-2027-robonauts-ftc-everybot-low-resource-build/524058).
The robot has been further modified to use the Mecanum wheel described in [this instructions](https://www.gobilda.com/ftc-starterbot-with-mecanum-wheels-resource-guide-2026-2027/).

Mecannum Drive example code is available at https://ftc-tech-toolbox.vercel.app/docs/Commonly%20Programmed%20Modules/Mec

## Robot Controller and Driver devices

The robot uses the official REV Robotics devices as described below

- REV Robotics [Driver Hub](https://docs.revrobotics.com/duo-control/control-system-overview/driver-hub-specifications)
- A REV Robotics [Control Hub](https://docs.revrobotics.com/duo-control/control-system-overview/control-hub-basics)
- A REV Robotics [Expansion Hub](https://docs.revrobotics.com/duo-control/control-system-overview/expansion-hub-basics)
- REV Servo Programmer [Operating Mode](https://docs.revrobotics.com/rev-crossover-products/servo/srs-programmer/switching-operating-modes)

All the devices are configured and connected as per the [official documentation](https://docs.revrobotics.com/duo-control/menu/control-hub-gs/connect-to-the-control-hub-robot-control-console)


## Gamepad Controller

We are using two [PlayStation DualSense](https://www.playstation.com/en-us/accessories/dualsense-wireless-controller/) gamepad in wired mode. These two Gamepads will be connected via USB to the REV Driver Hub.

## PedroPathing

Pedro Pathing [documentation](https://pedropathing.com/docs/pathing)
Pedro Pathing [GitHub](https://github.com/Pedro-Pathing/PedroPathing)
Pedro Pathing [QuickStart](https://github.com/Pedro-Pathing/Quickstart)
Pedro Pathing [Tuning](https://pedropathing.com/docs/pathing/tuning)

[goBuilda 4-Bar Odometry Pod](https://www.gobilda.com/4-bar-odometry-pod-32mm-wheel/)
[Pinpoint V2 Odometry Computer (IMU Sensor Fusion for 2 Wheel Odometry)](https://www.gobilda.com/pinpoint-v2-odometry-computer-imu-sensor-fusion-for-2-wheel-odometry/)


## Controller Hub port mapping

- Motors
  - Port 0: Front Left (GoBuilda 5202/3/4 series)
  - Port 1: Front Right (GoBuilda 5202/3/4 series)
  - Port 2: Back Left (GoBuilda 5202/3/4 series)
  - Port 3: Back Right (GoBuilda 5202/3/4 series)
  - Motor encoder ports are not used (odometry pods are wired to the Pinpoint, see I2C below).

- Servos
  - Port 0: Left Flower Arm (REV Smart Robot Servos V2)[https://www.revrobotics.com/Smart-servo-v2]
  - Port 1: Right Flower Arm (REV Smart Robot Servos V2)[https://www.revrobotics.com/Smart-servo-v2]

- I2C Bus 0
  - Port 0: Pinpoint V2 Odometry Computer. Driver Hub configuration: device type `goBILDA Pinpoint Odometry Computer`, name `pinpoint` (Pedro `localizerConfig.name`)
    - Pinpoint X port: forward pod, wheel parallel to the drive direction (4-Bar Odometry Pod)
    - Pinpoint Y port: strafe pod, wheel perpendicular to the drive direction (4-Bar Odometry Pod)
    - Heading comes from the Pinpoint's own IMU, so the Control Hub internal IMU is not used by Pedro

- USB Ports
  - USB 3.0: [LimeLight 3A Camera](https://docs.limelightvision.io/docs/docs-limelight/getting-started/limelight-3a). Driver Hub configuration: `Ethernet Device`, name `limelight` (`HiveVision.DEVICE_NAME`). Pipeline 0 = AprilTag. Setup in [LIMELIGHT.md](LIMELIGHT.md)
    - Mounted on the front (catapult side), centred left to right, 5.5 in. ahead of the robot centre, 16.5 in. above the tiles, tilted up 46°


## Expansion Hub port mapping

- Motors 
  - Port 1: Catapult Right (GoBuilda 5202/3/4 series)
  - Port 2: Catapult Left (GoBuilda 5202/3/4 series)
  - Port 3: Intake (GoBuilda 5202/3/4 series)

