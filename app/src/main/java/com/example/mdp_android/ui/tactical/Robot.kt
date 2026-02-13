package com.example.mdp_android.ui.tactical

data class Robot(
    val x: Int, // Bottom-left x coordinate of the robot (0-17, since robot is 3 wide)
    val y: Int, // Bottom-left y coordinate of the robot (0-17, since robot is 3 tall)
    val direction: Direction = Direction.NORTH
) {
    // Get all 9 cells occupied by the robot
    fun getOccupiedCells(): List<Pair<Int, Int>> {
        return buildList {
            for (dy in 0..2) {
                for (dx in 0..2) {
                    add((x + dx) to (y + dy))
                }
            }
        }
    }

    // Move the robot (returns new Robot instance)
    fun moveForward(): Robot {
        return when (direction) {
            Direction.NORTH -> copy(y = (y + 1).coerceIn(0, 17))
            Direction.SOUTH -> copy(y = (y - 1).coerceIn(0, 17))
            Direction.EAST -> copy(x = (x + 1).coerceIn(0, 17))
            Direction.WEST -> copy(x = (x - 1).coerceIn(0, 17))
        }
    }

    fun moveBackward(): Robot {
        return when (direction) {
            Direction.NORTH -> copy(y = (y - 1).coerceIn(0, 17))
            Direction.SOUTH -> copy(y = (y + 1).coerceIn(0, 17))
            Direction.EAST -> copy(x = (x - 1).coerceIn(0, 17))
            Direction.WEST -> copy(x = (x + 1).coerceIn(0, 17))
        }
    }

    fun turnLeft(): Robot = copy(direction = direction.turnLeft())
    fun turnRight(): Robot = copy(direction = direction.turnRight())
}

enum class Direction {
    NORTH, EAST, SOUTH, WEST;

    fun turnRight(): Direction = when (this) {
        NORTH -> WEST
        WEST -> SOUTH
        SOUTH -> EAST
        EAST -> NORTH
    }

    fun turnLeft(): Direction = when (this) {
        NORTH -> EAST
        EAST -> SOUTH
        SOUTH -> WEST
        WEST -> NORTH
    }
}