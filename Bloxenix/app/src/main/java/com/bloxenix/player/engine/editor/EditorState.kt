package com.bloxenix.player.engine.editor

import com.bloxenix.player.data.model.WorldData
import com.bloxenix.player.data.model.WorldObject
import com.google.gson.Gson

enum class EditorTool { SELECT, PLACE, MOVE, ROTATE, SCALE, SCRIPT, ANCHORED, WELD }

class EditorState(initialWorld: WorldData) {

    var worldData: WorldData = initialWorld
        private set

    var activeTool: EditorTool = EditorTool.SELECT
    var activeShape: String = "Cube"
    var activeMaterial: String = "Plastic"
    var activeColorHex: String = "#9E9E9E"

    val selectedObjectIds = mutableSetOf<String>()

    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()
    private val maxHistory = 200
    private val gson = Gson()

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun pushUndoSnapshot() {
        val snapshot = gson.toJson(worldData)
        if (undoStack.isNotEmpty() && undoStack.last() == snapshot) return
        undoStack.addLast(snapshot)
        if (undoStack.size > maxHistory) undoStack.removeFirst()
        redoStack.clear()
    }

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        val currentSnapshot = gson.toJson(worldData)
        redoStack.addLast(currentSnapshot)
        val previous = undoStack.removeLast()
        worldData = gson.fromJson(previous, WorldData::class.java)
        // Keep valid selection if objects still exist
        val existingIds = worldData.objects.map { it.id }.toSet()
        selectedObjectIds.retainAll(existingIds)
        return true
    }

    fun redo(): Boolean {
        if (redoStack.isEmpty()) return false
        val currentSnapshot = gson.toJson(worldData)
        undoStack.addLast(currentSnapshot)
        val next = redoStack.removeLast()
        worldData = gson.fromJson(next, WorldData::class.java)
        val existingIds = worldData.objects.map { it.id }.toSet()
        selectedObjectIds.retainAll(existingIds)
        return true
    }

    fun addObject(obj: WorldObject) {
        pushUndoSnapshot()
        worldData = worldData.copy(objects = worldData.objects + obj)
    }

    fun addObjects(objs: List<WorldObject>) {
        if (objs.isEmpty()) return
        pushUndoSnapshot()
        worldData = worldData.copy(objects = worldData.objects + objs)
    }

    fun removeObjects(ids: Set<String>) {
        pushUndoSnapshot()
        worldData = worldData.copy(
            objects = worldData.objects.filter { it.id !in ids },
            joints = worldData.joints.filter { it.partA !in ids && it.partB !in ids }
        )
        selectedObjectIds.removeAll(ids)
    }

    fun updateObject(id: String, transform: (WorldObject) -> WorldObject) {
        worldData = worldData.copy(objects = worldData.objects.map { if (it.id == id) transform(it) else it })
    }

    fun addJoint(joint: com.bloxenix.player.data.model.Joint) {
        pushUndoSnapshot()
        worldData = worldData.copy(joints = worldData.joints + joint)
    }

    fun toggleAnchored(ids: Set<String>): Boolean {
        val states = worldData.objects.filter { it.id in ids }.map { it.anchored }.toSet()
        return states.size > 1
    }

    fun setAnchoredForAll(ids: Set<String>, anchored: Boolean) {
        pushUndoSnapshot()
        worldData = worldData.copy(
            objects = worldData.objects.map { if (it.id in ids) it.copy(anchored = anchored) else it }
        )
    }

    fun findDuplicateBlocks(): List<Set<String>> {
        val groups = worldData.objects.groupBy {
            "${it.position.x},${it.position.y},${it.position.z}|${it.rotation.x},${it.rotation.y},${it.rotation.z}|${it.scale.x},${it.scale.y},${it.scale.z}"
        }
        return groups.values.filter { it.size > 1 }.map { list -> list.map { it.id }.toSet() }
    }

    fun toJson(): String = gson.toJson(worldData)
}