package com.group12.vela.imu

import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Orientation quaternion in the order the Yost 3-Space sensor reports it: (X, Y, Z, W).
 * The maths below is a direct port of the team's imu_3d.py so the app and the Python viewer
 * always agree.
 */
data class Quat(val x: Double, val y: Double, val z: Double, val w: Double) {

    companion object {
        val IDENTITY = Quat(0.0, 0.0, 0.0, 1.0)

        /** Rotation of [degrees] about the axis ([ax], [ay], [az]). */
        fun fromAxisAngle(ax: Double, ay: Double, az: Double, degrees: Double): Quat {
            val n = sqrt(ax * ax + ay * ay + az * az)
            if (n == 0.0) return IDENTITY
            val half = Math.toRadians(degrees) / 2.0
            val s = sin(half) / n
            return Quat(ax * s, ay * s, az * s, cos(half))
        }
    }

    fun normalized(): Quat {
        val n = sqrt(x * x + y * y + z * z + w * w)
        return if (n == 0.0) IDENTITY else Quat(x / n, y / n, z / n, w / n)
    }

    /** For a unit quaternion this is the inverse rotation. */
    fun conjugate(): Quat = Quat(-x, -y, -z, w)

    /** Hamilton product: (this * o) applies [o] first, then this. */
    operator fun times(o: Quat): Quat = Quat(
        w * o.x + x * o.w + y * o.z - z * o.y,
        w * o.y - x * o.z + y * o.w + z * o.x,
        w * o.z + x * o.y - y * o.x + z * o.w,
        w * o.w - x * o.x - y * o.y - z * o.z,
    )

    /** 3x3 rotation matrix, row-major (same layout as quat_to_matrix in imu_3d.py). */
    fun toMatrix(): DoubleArray {
        val q = normalized()
        val qx = q.x
        val qy = q.y
        val qz = q.z
        val qw = q.w
        return doubleArrayOf(
            1 - 2 * (qy * qy + qz * qz), 2 * (qx * qy - qz * qw), 2 * (qx * qz + qy * qw),
            2 * (qx * qy + qz * qw), 1 - 2 * (qx * qx + qz * qz), 2 * (qy * qz - qx * qw),
            2 * (qx * qz - qy * qw), 2 * (qy * qz + qx * qw), 1 - 2 * (qx * qx + qy * qy),
        )
    }

    /** Roll, pitch, yaw in degrees (rotations about X, Y, Z), as in imu_3d.py. */
    fun toEulerDeg(): Triple<Double, Double, Double> {
        val roll = atan2(2 * (w * x + y * z), 1 - 2 * (x * x + y * y))
        val pitch = asin((2 * (w * y - z * x)).coerceIn(-1.0, 1.0))
        val yaw = atan2(2 * (w * z + x * y), 1 - 2 * (y * y + z * z))
        return Triple(Math.toDegrees(roll), Math.toDegrees(pitch), Math.toDegrees(yaw))
    }

    /**
     * Angle in degrees between the sensor's Z axis and the reference Z axis: 0 when the probe is
     * held exactly as it was at the last tare, 90 when it is tipped on its side.
     */
    fun tiltDeg(): Double {
        val m = toMatrix()
        return Math.toDegrees(acos(m[8].coerceIn(-1.0, 1.0)))
    }
}
