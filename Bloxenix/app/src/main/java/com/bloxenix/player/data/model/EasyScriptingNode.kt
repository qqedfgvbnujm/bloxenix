package com.bloxenix.player.data.model

enum class PortShape(val symbol: String, val description: String) {
    TRIANGLE("▲", "Position / Rotation / Scale (Vector)"),
    SQUARE("■", "Boolean / Logic (0/1)"),
    RECTANGLE("▭", "Numeric / Value")
}

data class NodePort(
    val id: String,
    val name: String,
    val shape: PortShape,
    val isOutput: Boolean,
    var connectedSourceCount: Int = 0,
    var logicGate: String = "AND" // AND, OR, NAND, NOR, XOR
)

data class VisualNodePanel(
    val id: String,
    val title: String,
    val category: String, // "Object", "Math", "Logic", "UI_Display", "UI_Event"
    val inputPorts: List<NodePort>,
    val outputPorts: List<NodePort>,
    var targetObjectId: String? = null,
    var customXmlCode: String = "<LinearLayout>\n  <TextView text=\"HUD Score: 100\" />\n</LinearLayout>"
)
