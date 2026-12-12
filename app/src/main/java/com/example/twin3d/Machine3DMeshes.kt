package com.example.twin3d

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
    fun normalized(): Vec3 {
        val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f)
        return Vec3(x / len, y / len, z / len)
    }
}

data class Triangle3D(
    val a: Vec3,
    val b: Vec3,
    val c: Vec3
)

data class ComponentMesh3D(
    val componentId: String,
    val meshIdentifier: String,
    val label: String,
    val baseColor: Color,
    val triangles: List<Triangle3D>,
    val center: Vec3,
    val explodeVector: Vec3,
    val isOuterShell: Boolean = false
)

object Machine3DMeshes {

    fun buildAssembly(machineCode: String): List<ComponentMesh3D> = when (machineCode) {
        "M001" -> buildElectricMotor()
        "M002" -> buildCentrifugalPump()
        "M003" -> buildConveyorSystem()
        else -> buildElectricMotor()
    }

    private fun buildElectricMotor(): List<ComponentMesh3D> {
        val housingTris = mutableListOf<Triangle3D>()
        housingTris += cylinderAlongX(center = Vec3(0f, 0f, 0f), radius = 0.85f, length = 1.7f, segments = 14)
        // Cooling fins around housing
        for (i in 0 until 8) {
            val ang = (i * 2.0 * PI / 8.0).toFloat()
            val cy = cos(ang) * 0.86f
            val cz = sin(ang) * 0.86f
            housingTris += boxMesh(Vec3(0f, cy, cz), Vec3(1.45f, 0.08f, 0.08f))
        }

        val statorTris = cylinderAlongX(center = Vec3(0f, 0f, 0f), radius = 0.68f, length = 1.35f, segments = 12)
        val rotorTris = cylinderAlongX(center = Vec3(0f, 0f, 0f), radius = 0.44f, length = 1.1f, segments = 12)
        val shaftTris = cylinderAlongX(center = Vec3(0.25f, 0f, 0f), radius = 0.16f, length = 2.85f, segments = 10)
        val bearingDeTris = ringAlongX(center = Vec3(0.95f, 0f, 0f), majorRadius = 0.30f, tubeRadius = 0.11f, segments = 12)
        val bearingNdeTris = ringAlongX(center = Vec3(-0.95f, 0f, 0f), majorRadius = 0.28f, tubeRadius = 0.10f, segments = 12)

        val fanTris = mutableListOf<Triangle3D>()
        fanTris += cylinderAlongX(center = Vec3(-1.18f, 0f, 0f), radius = 0.72f, length = 0.40f, segments = 12)
        for (b in 0 until 6) {
            val a = (b * 2.0 * PI / 6.0).toFloat()
            fanTris += boxMesh(Vec3(-1.16f, cos(a) * 0.4f, sin(a) * 0.4f), Vec3(0.14f, 0.32f, 0.08f))
        }

        val terminalTris = boxMesh(Vec3(0.05f, 1.02f, 0f), Vec3(0.56f, 0.38f, 0.56f))
        val baseTris = mutableListOf<Triangle3D>()
        baseTris += boxMesh(Vec3(0f, -0.96f, 0f), Vec3(1.9f, 0.22f, 1.45f))
        baseTris += cylinderAlongX(center = Vec3(1.52f, 0f, 0f), radius = 0.28f, length = 0.36f, segments = 10)

        return listOf(
            ComponentMesh3D("motor_housing", "mesh_motor_housing", "Stator Housing", Color(0xFF475569), housingTris, Vec3(0f, 0f, 0f), Vec3(0f, 0.85f, 0f), isOuterShell = true),
            ComponentMesh3D("motor_stator", "mesh_motor_stator", "Stator Windings", Color(0xFFD97706), statorTris, Vec3(0f, 0f, 0f), Vec3(0f, 0f, -0.85f)),
            ComponentMesh3D("motor_rotor", "mesh_motor_rotor", "Rotor Core", Color(0xFF64748B), rotorTris, Vec3(0f, 0f, 0f), Vec3(0f, 0f, 0.85f)),
            ComponentMesh3D("motor_shaft", "mesh_motor_shaft", "Drive Shaft", Color(0xFF94A3B8), shaftTris, Vec3(0.25f, 0f, 0f), Vec3(0.45f, 0f, 0f)),
            ComponentMesh3D("bearing_de", "mesh_motor_bearing_de", "DE Bearing 6308", Color(0xFF00C8E8), bearingDeTris, Vec3(0.95f, 0f, 0f), Vec3(1.05f, 0.25f, 0f)),
            ComponentMesh3D("bearing_nde", "mesh_motor_bearing_nde", "NDE Bearing 6208", Color(0xFF38BDF8), bearingNdeTris, Vec3(-0.95f, 0f, 0f), Vec3(-0.85f, 0.25f, 0f)),
            ComponentMesh3D("cooling_fan", "mesh_motor_fan", "Cooling Fan", Color(0xFF334155), fanTris, Vec3(-1.18f, 0f, 0f), Vec3(-1.35f, 0f, 0f), isOuterShell = true),
            ComponentMesh3D("terminal_box", "mesh_motor_terminal", "Terminal Box", Color(0xFF3B82F6), terminalTris, Vec3(0.05f, 1.02f, 0f), Vec3(0.05f, 1.35f, 0f)),
            ComponentMesh3D("base_coupling", "mesh_motor_base", "Base & Coupling", Color(0xFF1E293B), baseTris, Vec3(0.4f, -0.7f, 0f), Vec3(0f, -0.95f, 0f))
        )
    }

    private fun buildCentrifugalPump(): List<ComponentMesh3D> {
        val casingTris = cylinderAlongX(center = Vec3(-0.55f, 0.1f, 0f), radius = 0.92f, length = 0.72f, segments = 14)
        val impellerTris = mutableListOf<Triangle3D>()
        impellerTris += cylinderAlongX(center = Vec3(-0.55f, 0.1f, 0f), radius = 0.65f, length = 0.34f, segments = 12)
        for (v in 0 until 6) {
            val a = (v * 2.0 * PI / 6.0).toFloat()
            impellerTris += boxMesh(Vec3(-0.55f, 0.1f + cos(a) * 0.42f, sin(a) * 0.42f), Vec3(0.28f, 0.24f, 0.10f))
        }
        val shaftTris = cylinderAlongX(center = Vec3(0.35f, 0.1f, 0f), radius = 0.16f, length = 2.2f, segments = 10)
        val bearingTris = ringAlongX(center = Vec3(0.75f, 0.1f, 0f), majorRadius = 0.32f, tubeRadius = 0.12f, segments = 12)
        val sealTris = ringAlongX(center = Vec3(0.02f, 0.1f, 0f), majorRadius = 0.28f, tubeRadius = 0.09f, segments = 12)
        val portsTris = mutableListOf<Triangle3D>()
        portsTris += cylinderAlongX(center = Vec3(-1.12f, 0.1f, 0f), radius = 0.36f, length = 0.55f, segments = 10)
        portsTris += cylinderAlongY(center = Vec3(-0.55f, 1.05f, 0f), radius = 0.30f, length = 0.65f, segments = 10)
        val baseTris = mutableListOf<Triangle3D>()
        baseTris += boxMesh(Vec3(0.2f, -0.92f, 0f), Vec3(2.4f, 0.24f, 1.35f))
        baseTris += cylinderAlongX(center = Vec3(1.38f, 0.1f, 0f), radius = 0.28f, length = 0.34f, segments = 10)

        return listOf(
            ComponentMesh3D("pump_casing", "mesh_pump_casing", "Volute Casing", Color(0xFF475569), casingTris, Vec3(-0.55f, 0.1f, 0f), Vec3(-0.75f, 0.65f, 0f), isOuterShell = true),
            ComponentMesh3D("pump_impeller", "mesh_pump_impeller", "Impeller", Color(0xFF00C8E8), impellerTris, Vec3(-0.55f, 0.1f, 0f), Vec3(-0.6f, 0f, 0.85f)),
            ComponentMesh3D("pump_shaft", "mesh_pump_shaft", "Pump Shaft", Color(0xFF94A3B8), shaftTris, Vec3(0.35f, 0.1f, 0f), Vec3(0.45f, 0f, 0f)),
            ComponentMesh3D("pump_bearings", "mesh_pump_bearings", "Thrust Bearings", Color(0xFF38BDF8), bearingTris, Vec3(0.75f, 0.1f, 0f), Vec3(0.85f, 0.45f, 0f)),
            ComponentMesh3D("pump_seal", "mesh_pump_seal", "Mechanical Seal", Color(0xFFF59E0B), sealTris, Vec3(0.02f, 0.1f, 0f), Vec3(0.15f, 0.55f, -0.5f)),
            ComponentMesh3D("pump_ports", "mesh_pump_ports", "Suction/Discharge Ports", Color(0xFF3B82F6), portsTris, Vec3(-0.8f, 0.6f, 0f), Vec3(-0.85f, 0.95f, 0f), isOuterShell = true),
            ComponentMesh3D("pump_base", "mesh_pump_base", "Skid & Coupling", Color(0xFF1E293B), baseTris, Vec3(0.2f, -0.7f, 0f), Vec3(0f, -0.95f, 0f))
        )
    }

    private fun buildConveyorSystem(): List<ComponentMesh3D> {
        val beltTris = boxMesh(Vec3(0f, 0.34f, 0f), Vec3(2.9f, 0.10f, 1.1f))
        val pulleyTris = mutableListOf<Triangle3D>()
        pulleyTris += cylinderAlongZ(center = Vec3(1.35f, 0.14f, 0f), radius = 0.24f, length = 1.15f, segments = 12)
        pulleyTris += cylinderAlongZ(center = Vec3(-1.35f, 0.14f, 0f), radius = 0.24f, length = 1.15f, segments = 12)

        val idlerTris = mutableListOf<Triangle3D>()
        for (ix in listOf(-0.8f, -0.25f, 0.3f, 0.85f)) {
            idlerTris += cylinderAlongZ(center = Vec3(ix, 0.18f, 0f), radius = 0.12f, length = 1.05f, segments = 10)
        }
        val bearingTris = mutableListOf<Triangle3D>()
        bearingTris += boxMesh(Vec3(1.35f, 0.14f, 0.66f), Vec3(0.24f, 0.24f, 0.16f))
        bearingTris += boxMesh(Vec3(1.35f, 0.14f, -0.66f), Vec3(0.24f, 0.24f, 0.16f))

        val gearboxTris = boxMesh(Vec3(1.35f, -0.22f, 0.88f), Vec3(0.46f, 0.48f, 0.42f))
        val motorTris = cylinderAlongX(center = Vec3(0.76f, -0.26f, 0.88f), radius = 0.26f, length = 0.72f, segments = 12)

        val frameTris = mutableListOf<Triangle3D>()
        frameTris += boxMesh(Vec3(0f, 0.08f, 0.62f), Vec3(3.0f, 0.22f, 0.10f))
        frameTris += boxMesh(Vec3(0f, 0.08f, -0.62f), Vec3(3.0f, 0.22f, 0.10f))
        for (lx in listOf(-1.15f, 1.15f)) {
            for (lz in listOf(-0.58f, 0.58f)) {
                frameTris += boxMesh(Vec3(lx, -0.46f, lz), Vec3(0.14f, 0.92f, 0.14f))
            }
        }

        return listOf(
            ComponentMesh3D("conv_belt", "mesh_conv_belt", "Conveyor Belt", Color(0xFF334155), beltTris, Vec3(0f, 0.34f, 0f), Vec3(0f, 0.95f, 0f), isOuterShell = true),
            ComponentMesh3D("conv_pulley", "mesh_conv_pulley", "Drive Pulleys", Color(0xFF00C8E8), pulleyTris, Vec3(1.35f, 0.14f, 0f), Vec3(0.55f, 0.35f, 0f)),
            ComponentMesh3D("conv_idlers", "mesh_conv_idlers", "Idler Rollers", Color(0xFF94A3B8), idlerTris, Vec3(0f, 0.18f, 0f), Vec3(0f, 0.42f, 0f)),
            ComponentMesh3D("conv_bearings", "mesh_conv_bearings", "Pillow Bearings", Color(0xFF38BDF8), bearingTris, Vec3(1.35f, 0.14f, 0.66f), Vec3(0.75f, 0.25f, 0.55f)),
            ComponentMesh3D("conv_gearbox", "mesh_conv_gearbox", "Bevel Gearbox", Color(0xFF3B82F6), gearboxTris, Vec3(1.35f, -0.22f, 0.88f), Vec3(0.5f, -0.35f, 0.75f)),
            ComponentMesh3D("conv_motor", "mesh_conv_motor", "Drive Motor", Color(0xFF475569), motorTris, Vec3(0.76f, -0.26f, 0.88f), Vec3(-0.35f, -0.35f, 0.85f)),
            ComponentMesh3D("conv_frame", "mesh_conv_frame", "Channel Frame", Color(0xFF1E293B), frameTris, Vec3(0f, -0.25f, 0f), Vec3(0f, -0.75f, 0f), isOuterShell = true)
        )
    }

    private fun boxMesh(center: Vec3, size: Vec3): List<Triangle3D> {
        val hx = size.x / 2f
        val hy = size.y / 2f
        val hz = size.z / 2f
        val v = listOf(
            Vec3(center.x - hx, center.y - hy, center.z - hz),
            Vec3(center.x + hx, center.y - hy, center.z - hz),
            Vec3(center.x + hx, center.y + hy, center.z - hz),
            Vec3(center.x - hx, center.y + hy, center.z - hz),
            Vec3(center.x - hx, center.y - hy, center.z + hz),
            Vec3(center.x + hx, center.y - hy, center.z + hz),
            Vec3(center.x + hx, center.y + hy, center.z + hz),
            Vec3(center.x - hx, center.y + hy, center.z + hz)
        )
        return listOf(
            Triangle3D(v[0], v[2], v[1]), Triangle3D(v[0], v[3], v[2]),
            Triangle3D(v[4], v[5], v[6]), Triangle3D(v[4], v[6], v[7]),
            Triangle3D(v[0], v[1], v[5]), Triangle3D(v[0], v[5], v[4]),
            Triangle3D(v[2], v[3], v[7]), Triangle3D(v[2], v[7], v[6]),
            Triangle3D(v[1], v[2], v[6]), Triangle3D(v[1], v[6], v[5]),
            Triangle3D(v[3], v[0], v[4]), Triangle3D(v[3], v[4], v[7])
        )
    }

    private fun cylinderAlongX(center: Vec3, radius: Float, length: Float, segments: Int): List<Triangle3D> {
        val tris = mutableListOf<Triangle3D>()
        val hx = length / 2f
        val leftCenter = Vec3(center.x - hx, center.y, center.z)
        val rightCenter = Vec3(center.x + hx, center.y, center.z)
        for (i in 0 until segments) {
            val a0 = (i * 2.0 * PI / segments).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segments).toFloat()
            val l0 = Vec3(center.x - hx, center.y + cos(a0) * radius, center.z + sin(a0) * radius)
            val l1 = Vec3(center.x - hx, center.y + cos(a1) * radius, center.z + sin(a1) * radius)
            val r0 = Vec3(center.x + hx, center.y + cos(a0) * radius, center.z + sin(a0) * radius)
            val r1 = Vec3(center.x + hx, center.y + cos(a1) * radius, center.z + sin(a1) * radius)
            tris += Triangle3D(l0, r0, r1)
            tris += Triangle3D(l0, r1, l1)
            tris += Triangle3D(leftCenter, l1, l0)
            tris += Triangle3D(rightCenter, r0, r1)
        }
        return tris
    }

    private fun cylinderAlongY(center: Vec3, radius: Float, length: Float, segments: Int): List<Triangle3D> {
        val tris = mutableListOf<Triangle3D>()
        val hy = length / 2f
        val botCenter = Vec3(center.x, center.y - hy, center.z)
        val topCenter = Vec3(center.x, center.y + hy, center.z)
        for (i in 0 until segments) {
            val a0 = (i * 2.0 * PI / segments).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segments).toFloat()
            val b0 = Vec3(center.x + cos(a0) * radius, center.y - hy, center.z + sin(a0) * radius)
            val b1 = Vec3(center.x + cos(a1) * radius, center.y - hy, center.z + sin(a1) * radius)
            val t0 = Vec3(center.x + cos(a0) * radius, center.y + hy, center.z + sin(a0) * radius)
            val t1 = Vec3(center.x + cos(a1) * radius, center.y + hy, center.z + sin(a1) * radius)
            tris += Triangle3D(b0, t0, t1)
            tris += Triangle3D(b0, t1, b1)
            tris += Triangle3D(botCenter, b0, b1)
            tris += Triangle3D(topCenter, t1, t0)
        }
        return tris
    }

    private fun cylinderAlongZ(center: Vec3, radius: Float, length: Float, segments: Int): List<Triangle3D> {
        val tris = mutableListOf<Triangle3D>()
        val hz = length / 2f
        val backCenter = Vec3(center.x, center.y, center.z - hz)
        val frontCenter = Vec3(center.x, center.y, center.z + hz)
        for (i in 0 until segments) {
            val a0 = (i * 2.0 * PI / segments).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segments).toFloat()
            val b0 = Vec3(center.x + cos(a0) * radius, center.y + sin(a0) * radius, center.z - hz)
            val b1 = Vec3(center.x + cos(a1) * radius, center.y + sin(a1) * radius, center.z - hz)
            val f0 = Vec3(center.x + cos(a0) * radius, center.y + sin(a0) * radius, center.z + hz)
            val f1 = Vec3(center.x + cos(a1) * radius, center.y + sin(a1) * radius, center.z + hz)
            tris += Triangle3D(b0, f0, f1)
            tris += Triangle3D(b0, f1, b1)
            tris += Triangle3D(backCenter, b1, b0)
            tris += Triangle3D(frontCenter, f0, f1)
        }
        return tris
    }

    private fun ringAlongX(center: Vec3, majorRadius: Float, tubeRadius: Float, segments: Int): List<Triangle3D> {
        val tris = mutableListOf<Triangle3D>()
        val tubeSegs = 6
        for (i in 0 until segments) {
            val u0 = (i * 2.0 * PI / segments).toFloat()
            val u1 = ((i + 1) * 2.0 * PI / segments).toFloat()
            for (j in 0 until tubeSegs) {
                val v0 = (j * 2.0 * PI / tubeSegs).toFloat()
                val v1 = ((j + 1) * 2.0 * PI / tubeSegs).toFloat()
                val p00 = ringPointX(center, majorRadius, tubeRadius, u0, v0)
                val p10 = ringPointX(center, majorRadius, tubeRadius, u1, v0)
                val p11 = ringPointX(center, majorRadius, tubeRadius, u1, v1)
                val p01 = ringPointX(center, majorRadius, tubeRadius, u0, v1)
                tris += Triangle3D(p00, p10, p11)
                tris += Triangle3D(p00, p11, p01)
            }
        }
        return tris
    }

    private fun ringPointX(c: Vec3, rMaj: Float, rMin: Float, u: Float, v: Float): Vec3 {
        val ringR = rMaj + rMin * cos(v)
        return Vec3(
            c.x + rMin * sin(v),
            c.y + ringR * cos(u),
            c.z + ringR * sin(u)
        )
    }
}
