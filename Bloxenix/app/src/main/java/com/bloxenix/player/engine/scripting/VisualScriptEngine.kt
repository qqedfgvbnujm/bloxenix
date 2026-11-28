package com.bloxenix.player.engine.scripting

data class VisualBlock(
    var id: String = "",
    var blockType: String = "EventOnTouch", // EventOnTouch, ActionMove, ActionGiveBloxys, ConditionCheck
    var parameters: Map<String, String> = emptyMap(),
    var nextBlockId: String? = null
)

class VisualScriptGraph(
    var blocks: MutableList<VisualBlock> = mutableListOf()
) {
    fun executeGraph(contextObject: String) {
        val entry = blocks.firstOrNull { it.blockType.startsWith("Event") } ?: return
        var current: VisualBlock? = entry
        while (current != null) {
            executeBlock(current, contextObject)
            current = blocks.firstOrNull { it.id == current?.nextBlockId }
        }
    }

    private fun executeBlock(block: VisualBlock, contextObject: String) {
        when (block.blockType) {
            "ActionMove" -> {
                android.util.Log.d("VisualScript", "Moving object $contextObject by params ${block.parameters}")
            }
            "ActionGiveBloxys" -> {
                val amount = block.parameters["amount"]?.toLongOrNull() ?: 10
                android.util.Log.d("VisualScript", "Giving $amount Bloxys in graph")
            }
            else -> {
                android.util.Log.d("VisualScript", "Executed block type ${block.blockType}")
            }
        }
    }
}
