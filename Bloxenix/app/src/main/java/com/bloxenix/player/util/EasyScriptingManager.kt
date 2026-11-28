package com.bloxenix.player.util

import com.bloxenix.player.data.model.NodePort
import com.bloxenix.player.data.model.PortShape
import com.bloxenix.player.data.model.VisualNodePanel

object EasyScriptingManager {

    fun createObjectTransformNode(objectId: String, objectName: String): VisualNodePanel {
        return VisualNodePanel(
            id = "node_$objectId",
            title = objectName,
            category = "Object",
            targetObjectId = objectId,
            inputPorts = listOf(
                NodePort("in_move", "Move Object", PortShape.TRIANGLE, false),
                NodePort("in_rotate", "Rotate Object", PortShape.TRIANGLE, false),
                NodePort("in_scale", "Scale Object", PortShape.TRIANGLE, false),
                NodePort("in_active", "Is Active (0/1)", PortShape.SQUARE, false),
                NodePort("in_color", "Change Color", PortShape.RECTANGLE, false)
            ),
            outputPorts = listOf(
                NodePort("out_pos", "Current Position", PortShape.TRIANGLE, true),
                NodePort("out_rot", "Current Rotation", PortShape.TRIANGLE, true),
                NodePort("out_scale", "Current Scale", PortShape.TRIANGLE, true),
                NodePort("out_collidable", "Is Collidable", PortShape.SQUARE, true),
                NodePort("out_color", "Current Color", PortShape.RECTANGLE, true)
            )
        )
    }

    fun getAvailableUtilityNodeTemplates(): List<VisualNodePanel> {
        return listOf(
            // Math Nodes
            VisualNodePanel("math_add", "Addition (+)", "Math",
                inputPorts = listOf(NodePort("a", "Value A", PortShape.RECTANGLE, false), NodePort("b", "Value B", PortShape.RECTANGLE, false)),
                outputPorts = listOf(NodePort("res", "Result (A + B)", PortShape.RECTANGLE, true))
            ),
            VisualNodePanel("math_sub", "Subtraction (-)", "Math",
                inputPorts = listOf(NodePort("a", "Value A", PortShape.RECTANGLE, false), NodePort("b", "Value B", PortShape.RECTANGLE, false)),
                outputPorts = listOf(NodePort("res", "Result (A - B)", PortShape.RECTANGLE, true))
            ),
            VisualNodePanel("math_mul", "Multiplication (×)", "Math",
                inputPorts = listOf(NodePort("a", "Value A", PortShape.RECTANGLE, false), NodePort("b", "Value B", PortShape.RECTANGLE, false)),
                outputPorts = listOf(NodePort("res", "Result (A × B)", PortShape.RECTANGLE, true))
            ),
            VisualNodePanel("math_div", "Division (÷)", "Math",
                inputPorts = listOf(NodePort("a", "Value A", PortShape.RECTANGLE, false), NodePort("b", "Value B", PortShape.RECTANGLE, false)),
                outputPorts = listOf(NodePort("res", "Result (A ÷ B)", PortShape.RECTANGLE, true))
            ),
            // Logic Nodes
            VisualNodePanel("logic_toggle", "Toggle Switch (0/1)", "Logic",
                inputPorts = listOf(NodePort("trigger", "Toggle Input", PortShape.SQUARE, false)),
                outputPorts = listOf(NodePort("state", "State Output", PortShape.SQUARE, true))
            ),
            VisualNodePanel("logic_compare", "Compare Equal (==)", "Logic",
                inputPorts = listOf(NodePort("a", "Val A", PortShape.RECTANGLE, false), NodePort("b", "Val B", PortShape.RECTANGLE, false)),
                outputPorts = listOf(NodePort("is_equal", "Is Equal", PortShape.SQUARE, true))
            ),
            VisualNodePanel("util_timer", "Timer / Delay", "Logic",
                inputPorts = listOf(NodePort("start", "Start Timer", PortShape.SQUARE, false), NodePort("duration", "Duration (Sec)", PortShape.RECTANGLE, false)),
                outputPorts = listOf(NodePort("finished", "On Finished", PortShape.SQUARE, true))
            ),
            // UI Display & Event Nodes
            VisualNodePanel("ui_display_custom", "In-Game HUD UI Panel", "UI_Display",
                inputPorts = listOf(
                    NodePort("show_ui", "Show UI", PortShape.SQUARE, false),
                    NodePort("hide_ui", "Hide UI", PortShape.SQUARE, false),
                    NodePort("value", "Data / Score Value", PortShape.RECTANGLE, false)
                ),
                outputPorts = listOf(
                    NodePort("visible", "Is Visible", PortShape.SQUARE, true)
                )
            ),
            VisualNodePanel("ui_event_button", "UI Button Click Register", "UI_Event",
                inputPorts = listOf(NodePort("enable", "Enable Listener", PortShape.SQUARE, false)),
                outputPorts = listOf(
                    NodePort("clicked", "On Clicked", PortShape.SQUARE, true),
                    NodePort("click_count", "Click Count", PortShape.RECTANGLE, true)
                )
            )
        )
    }
}
