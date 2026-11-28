package com.bloxenix.player.data.model

data class Vec3(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f)

enum class JointType { WELD, HINGE, BALL }

data class Joint(
    val id: String = "",
    val type: JointType = JointType.WELD,
    val partA: String = "",
    val partB: String = "",
    val offsetA: Vec3 = Vec3(),
    val offsetB: Vec3 = Vec3()
)

data class WorldObject(
    var id: String = "",
    var shape: String = "Cube",
    var material: String = "Plastic",
    var colorHex: String = "#9E9E9E",
    var position: Vec3 = Vec3(),
    var rotation: Vec3 = Vec3(),
    var scale: Vec3 = Vec3(1f, 1f, 1f),
    var anchored: Boolean = true,
    var collidable: Boolean = true,
    var scriptIds: List<String> = emptyList(),
    
    var lightColorHex: String? = null,
    var lightIntensity: Float = 1.0f,
    var lightRange: Float = 10.0f,
    
    var soundUrl: String? = null,
    var soundVolume: Float = 1.0f,
    var soundRollOff: Float = 20.0f,

    var modelUrl: String? = null
)

data class WorldData(
    var worldId: String = "",
    var spawnPoint: Vec3 = Vec3(0f, 5f, 0f),
    var objects: List<WorldObject> = emptyList(),
    var joints: List<Joint> = emptyList(),
    var skyboxType: String = "Day",
    var fogDensity: Float = 0.05f
)