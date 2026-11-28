package com.bloxenix.player.ui.studio.editor

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import com.bloxenix.player.R

class NodeScriptEditorDialog(
    context: Context,
    private val onCodeGenerated: (String) -> Unit
) : Dialog(context) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_node_script_editor)

        val spinnerType = findViewById<Spinner>(R.id.spinnerNodeType)
        val spinnerAction = findViewById<Spinner>(R.id.spinnerNodeAction)
        val tvCodePreview = findViewById<TextView>(R.id.tvNodeCodePreview)

        val events = listOf(
            "OnTouch (Player Touches)",
            "OnTimer (Periodic Loop)",
            "OnSpawn (When Created)",
            "OnClick (Player Clicks)"
        )

        val actions = listOf(
            "Spin Continuously (Rotate Y)",
            "Change Color Randomly",
            "Disappear & Reappear (Toggle Visible)",
            "Give Bloxys Coins (+10)"
        )

        val eventsAdapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, events)
        eventsAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerType.adapter = eventsAdapter

        val actionsAdapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, actions)
        actionsAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerAction.adapter = actionsAdapter

        fun updatePreview() {
            val eventIdx = spinnerType.selectedItemPosition
            val actionIdx = spinnerAction.selectedItemPosition

            val luaCode = when (eventIdx) {
                0 -> """
                    -- Visual Node: OnTouch
                    function onTouch(other)
                        if other:isPlayer() then
                            ${getActionCode(actionIdx)}
                        end
                    end
                """.trimIndent()
                1 -> """
                    -- Visual Node: OnTimer
                    while true do
                        wait(1.0)
                        ${getActionCode(actionIdx)}
                    end
                """.trimIndent()
                2 -> """
                    -- Visual Node: OnSpawn
                    print("Object Spawned!")
                    ${getActionCode(actionIdx)}
                """.trimIndent()
                else -> """
                    -- Visual Node: OnClick
                    function onClick()
                        ${getActionCode(actionIdx)}
                    end
                """.trimIndent()
            }

            tvCodePreview.text = luaCode
        }

        val listener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updatePreview()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        spinnerType.onItemSelectedListener = listener
        spinnerAction.onItemSelectedListener = listener
        updatePreview()

        findViewById<Button>(R.id.btnCancelNodeEditor).setOnClickListener { dismiss() }
        findViewById<Button>(R.id.btnApplyNodeCode).setOnClickListener {
            onCodeGenerated(tvCodePreview.text.toString())
            dismiss()
        }
    }

    private fun getActionCode(actionIdx: Int): String {
        return when (actionIdx) {
            0 -> "object:rotate(0, 5, 0)"
            1 -> "object:setColor(math.random(), math.random(), math.random())"
            2 -> "object.visible = not object.visible"
            else -> "player:addBloxys(10)"
        }
    }
}
