package com.example.mdp_android.controllers

/**
 * Protocol.kt
 * Mirrors the RPi protocol (protocol.py).
 * Defines message formats and parsing for Bluetooth communication.
 *
 * ============================
 * Outgoing (Android → RPi):
 * ============================
 * MOVE,FWD,{dist}
 * MOVE,BWD,{dist}
 * TURN,LEFT,{angle}
 * TURN,RIGHT,{angle}
 * START_MISSION
 * STOP
 * CAPTURE
 * OBSTACLE,{id},{x},{y}
 *
 * ============================
 * Incoming (RPi → Android):
 * ============================
 * TARGET,{obstacle_id},{target_id}
 * ROBOT,{x},{y},{direction}
 * STATUS,{msg}
 */

// ──────────────────────────────────────────────
// Incoming message types (RPi → Android)
// ──────────────────────────────────────────────

sealed class ProtocolMessage {
    data class RobotPose(val x: Int, val y: Int, val direction: String) : ProtocolMessage()
    data class Target(val obstacleId: Int, val targetId: String) : ProtocolMessage()
    data class Status(val message: String) : ProtocolMessage()
    data class Unknown(val raw: String) : ProtocolMessage()
}

/**
 * Parse a raw incoming Bluetooth message string.
 */
fun parseMessage(raw: String): ProtocolMessage {
    val trimmed = raw.trim()
    val parts = trimmed.split(",")
    val cmd = parts[0].uppercase()

    return when (cmd) {
        "ROBOT" -> {
            if (parts.size >= 4) {
                ProtocolMessage.RobotPose(
                    x = parts[1].trim().toIntOrNull() ?: 0,
                    y = parts[2].trim().toIntOrNull() ?: 0,
                    direction = parts[3].trim().uppercase()
                )
            } else ProtocolMessage.Unknown(trimmed)
        }

        "TARGET" -> {
            if (parts.size >= 3) {
                ProtocolMessage.Target(
                    obstacleId = parts[1].trim().toIntOrNull() ?: 0,
                    targetId = parts[2].trim()
                )
            } else ProtocolMessage.Unknown(trimmed)
        }

        "STATUS" -> {
            ProtocolMessage.Status(
                message = parts.drop(1).joinToString(",").trim()
            )
        }

        else -> ProtocolMessage.Unknown(trimmed)
    }
}

// ──────────────────────────────────────────────
// Outgoing message builders (Android → RPi)
// ──────────────────────────────────────────────

fun buildMoveForward(distance: Int = 10): String = "MOVE,FWD,$distance\n"

fun buildMoveBackward(distance: Int = 10): String = "MOVE,BWD,$distance\n"

fun buildTurnLeft(angle: Int = 90): String = "TURN,LEFT,$angle\n"

fun buildTurnRight(angle: Int = 90): String = "TURN,RIGHT,$angle\n"

fun buildStartMission(): String = "START_MISSION\n"

fun buildStop(): String = "STOP\n"

fun buildCapture(): String = "CAPTURE\n"

fun buildObstacle(id: Int, x: Int, y: Int, face: String): String = "OBSTACLE,$id,$x,$y,$face\n"

fun buildRemoveObstacle(id: Int, x: Int, y: Int): String = "OBSTACLE,$id,REMOVE\n"

fun buildRobotPose(x: Int, y: Int, direction: String): String = "ROBOT,$x,$y,$direction\n"

fun buildTarget(obstacleId: Int, targetId: String): String = "TARGET,$obstacleId,$targetId\n"

fun buildStatus(msg: String): String = "STATUS,$msg\n"

// ──────────────────────────────────────────────
// Direction mapping helper
// ──────────────────────────────────────────────

fun faceToProtocol(face: com.example.mdp_android.ui.tactical.Face): String {
    return when (face) {
        com.example.mdp_android.ui.tactical.Face.TOP -> "N"
        com.example.mdp_android.ui.tactical.Face.RIGHT -> "E"
        com.example.mdp_android.ui.tactical.Face.BOTTOM -> "S"
        com.example.mdp_android.ui.tactical.Face.LEFT -> "W"
    }
}

fun directionFromProtocol(dir: String): com.example.mdp_android.ui.tactical.Direction {
    return when (dir.uppercase()) {
        "N" -> com.example.mdp_android.ui.tactical.Direction.NORTH
        "S" -> com.example.mdp_android.ui.tactical.Direction.SOUTH
        "E" -> com.example.mdp_android.ui.tactical.Direction.EAST
        "W" -> com.example.mdp_android.ui.tactical.Direction.WEST
        else -> com.example.mdp_android.ui.tactical.Direction.NORTH
    }
}

fun directionToProtocol(dir: com.example.mdp_android.ui.tactical.Direction): String {
    return when (dir) {
        com.example.mdp_android.ui.tactical.Direction.NORTH -> "N"
        com.example.mdp_android.ui.tactical.Direction.SOUTH -> "S"
        com.example.mdp_android.ui.tactical.Direction.EAST -> "E"
        com.example.mdp_android.ui.tactical.Direction.WEST -> "W"
    }
}
