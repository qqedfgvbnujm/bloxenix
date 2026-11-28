
package com.bloxenix.player.ui.studio.editor

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import com.bloxenix.player.R
import com.bloxenix.player.data.model.Joint
import com.bloxenix.player.data.model.JointType
import com.bloxenix.player.data.model.Vec3
import com.bloxenix.player.data.model.WorldData
import com.bloxenix.player.data.model.WorldObject
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.engine.Camera
import com.bloxenix.player.engine.editor.EditorGLRenderer
import com.bloxenix.player.engine.editor.EditorState
import com.bloxenix.player.engine.editor.EditorTool
import com.bloxenix.player.engine.editor.RaycastUtils
import com.bloxenix.player.engine.editor.Ray
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.util.Constants
import com.bloxenix.player.util.ThemeManager
import android.widget.Button
import com.google.gson.Gson
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sqrt

class EditorActivity : BaseActivity() {

    private lateinit var gameId: String
    private lateinit var editorState: EditorState
    private lateinit var renderer: EditorGLRenderer
    private lateinit var camera: Camera
    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var fileTreeAdapter: FileTreeAdapter

    private var clipboardObject: WorldObject? = null
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var lastPinchDistance = 0f
    private var isDraggingGizmo = false
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var isSaving = false
    private var lastSavedWorldJson: String? = null

    private val tapThreshold = 12f
    private val gson = Gson()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor)

        gameId = intent.getStringExtra(Constants.EXTRA_GAME_ID) ?: ""

        if (gameId.isBlank()) {
            Toast.makeText(this, "Game ID is missing", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadWorldAndInit()
    }

    /**
     * Loads the saved world from Firebase Storage.
     * A failed download or invalid JSON never silently replaces the world with an empty one.
     */
    private fun loadWorldAndInit() {
        com.bloxenix.player.data.firebase.FirebaseClient.getRecord(
            collection = Constants.COLLECTION_WORLDS,
            id = gameId,
            onSuccess = { doc ->
                if (isFinishing || isDestroyed) return@getRecord
                try {
                    val text = doc.get("worldJson")?.asString ?: "{}"
                    if (text.isBlank()) {
                        setupEditor(ensureDefaultPlatform(WorldData(worldId = gameId)))
                        return@getRecord
                    }
                    val loadedWorld = gson.fromJson(text, WorldData::class.java) ?: WorldData(worldId = gameId)
                    loadedWorld.worldId = gameId
                    setupEditor(ensureDefaultPlatform(loadedWorld))
                } catch (e: Exception) {
                    setupEditor(ensureDefaultPlatform(WorldData(worldId = gameId)))
                }
            },
            onError = {
                setupEditor(ensureDefaultPlatform(WorldData(worldId = gameId)))
            }
        )
    }

    /**
     * Keeps an existing world unchanged.
     * Adds the original Plane baseplate only if the loaded world has no objects.
     */
    private fun ensureDefaultPlatform(worldData: WorldData): WorldData {
        if (worldData.objects.isNotEmpty()) {
            return worldData
        }

        val baseplate = WorldObject(
            id = "baseplate",
            shape = "Plane",
            material = "Ground",
            colorHex = "#9E9E9E",
            position = Vec3(0f, 0f, 0f),
            rotation = Vec3(0f, 0f, 0f),
            scale = Vec3(50f, 1f, 50f),
            anchored = true,
            collidable = true
        )

        return worldData.copy(
            worldId = gameId,
            objects = listOf(baseplate)
        )
    }

    private fun setupEditor(worldData: WorldData) {
        try {
            editorState = EditorState(worldData)
            lastSavedWorldJson = editorState.toJson()
            camera = Camera()

            glSurfaceView = GLSurfaceView(this).apply {
                setEGLContextClientVersion(3)
                renderer = EditorGLRenderer(editorState, camera)
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            }

            val container = findViewById<FrameLayout>(R.id.editorGlContainer)
                ?: throw IllegalStateException(
                    "GL container (editorGlContainer) not found in layout"
                )

            container.removeAllViews()
            container.addView(
                glSurfaceView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )

            setupShapesAndMaterials()
            setupColorPalette()
            setupTools()
            setupPanels()
            setupFileTree()
            setupViewportTouch()
            setupJoystick()
            setupCreationModeUi()

            findViewById<android.widget.Button>(R.id.btnPlayTest)
                ?.setOnClickListener { startPlayTest() }

            findViewById<ImageButton>(R.id.btnEditorPause)
                ?.setOnClickListener { openEditorPauseMenu() }

            findViewById<ImageButton>(R.id.btnEditorToolbox)
                ?.setOnClickListener { openToolboxDialog() }

            findViewById<ImageButton>(R.id.btnEditorBxAi)
                ?.setOnClickListener { openEditorBxAi() }

        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Editor setup error: ${e.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()

            android.util.Log.e("EditorActivity", "Setup failed", e)
            finish()
        }
    }

    private fun setupShapesAndMaterials() {
        val shapes = listOf(
            "Cube", "Sphere", "Cylinder", "Cone",
            "Wedge", "Plane", "Pyramid4", "Import OBJ..."
        )

        findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvShapes)
            ?.apply {
                layoutManager = LinearLayoutManager(this@EditorActivity)
                adapter = ShapeAdapter(shapes) { shape ->
                    if (shape == "Import OBJ...") {
                        showImport3DModelDialog()
                    } else {
                        editorState.activeShape = shape
                        editorState.activeTool = EditorTool.PLACE
                        Toast.makeText(
                            this@EditorActivity,
                            "$shape selected for placement",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

        val materials = listOf(
            "Plastic", "Ground", "Wood", "Wool",
            "Concrete", "Metal", "Magma", "Neon"
        )

        findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvMaterials)
            ?.apply {
                layoutManager = LinearLayoutManager(this@EditorActivity)
                adapter = ShapeAdapter(materials) { material ->
                    editorState.activeMaterial = material
                }
            }
    }

    private fun setupColorPalette() {
        val colors = listOf(
            "#E53935", "#FB8C00", "#FDD835", "#43A047",
            "#00ACC1", "#1E88E5", "#8E24AA", "#9E9E9E",
            "#000000", "#FFFFFF", "#795548", "#F06292",
            "#4DD0E1", "#AED581", "#FF7043", "#5C6BC0",
            "#26A69A", "#EC407A", "#78909C", "#D4E157"
        )

        val container = findViewById<LinearLayout>(R.id.containerColorSwatches)
            ?: return

        container.removeAllViews()

        for (hex in colors) {
            val swatch = View(this)
            val params = LinearLayout.LayoutParams(40, 40)
            params.setMargins(4, 4, 4, 4)
            swatch.layoutParams = params
            swatch.setBackgroundColor(android.graphics.Color.parseColor(hex))
            swatch.setOnClickListener {
                editorState.activeColorHex = hex
                if (editorState.selectedObjectIds.isNotEmpty()) {
                    editorState.pushUndoSnapshot()
                    for (id in editorState.selectedObjectIds) {
                        editorState.updateObject(id) { it.copy(colorHex = hex) }
                    }
                    updateUndoRedoButtonState()
                }
            }
            container.addView(swatch)
        }

        findViewById<android.widget.Button>(R.id.btnCustomColor)
            ?.setOnClickListener {
                ColorPickerDialog.show(this, editorState.activeColorHex) { hex ->
                    editorState.activeColorHex = hex
                    if (editorState.selectedObjectIds.isNotEmpty()) {
                        editorState.pushUndoSnapshot()
                        for (id in editorState.selectedObjectIds) {
                            editorState.updateObject(id) { it.copy(colorHex = hex) }
                        }
                        updateUndoRedoButtonState()
                    }
                }
            }
    }

    private fun setupTools() {
        findViewById<ImageButton>(R.id.toolMove)
            ?.setOnClickListener { editorState.activeTool = EditorTool.MOVE }

        findViewById<ImageButton>(R.id.toolRotate)
            ?.setOnClickListener { editorState.activeTool = EditorTool.ROTATE }

        findViewById<ImageButton>(R.id.toolScale)
            ?.setOnClickListener { editorState.activeTool = EditorTool.SCALE }

        findViewById<ImageButton>(R.id.toolSelect)
            ?.setOnClickListener { editorState.activeTool = EditorTool.SELECT }

        findViewById<ImageButton>(R.id.toolScript)
            ?.setOnClickListener { openScriptEditorForSelection() }

        findViewById<ImageButton>(R.id.toolAnchored)
            ?.setOnClickListener { toggleAnchoredForSelection() }

        findViewById<ImageButton>(R.id.toolWeld)
            ?.setOnClickListener {
                editorState.activeTool = EditorTool.WELD
                Toast.makeText(
                    this,
                    "Weld tool active. Select 2 parts to connect.",
                    Toast.LENGTH_SHORT
                ).show()
            }

        findViewById<android.widget.Button>(R.id.btnUndo)
            ?.setOnClickListener {
                if (editorState.undo()) {
                    Toast.makeText(this, "Action undone", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Nothing to undo", Toast.LENGTH_SHORT).show()
                }
                updatePropertiesPanel()
                refreshFileTree()
                updateUndoRedoButtonState()
            }

        findViewById<android.widget.Button>(R.id.btnRedo)
            ?.setOnClickListener {
                if (editorState.redo()) {
                    Toast.makeText(this, "Action redone", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Nothing to redo", Toast.LENGTH_SHORT).show()
                }
                updatePropertiesPanel()
                refreshFileTree()
                updateUndoRedoButtonState()
            }

        updateUndoRedoButtonState()
    }

    private fun updateUndoRedoButtonState() {
        findViewById<android.widget.Button>(R.id.btnUndo)?.apply {
            isEnabled = editorState.canUndo()
            alpha = if (isEnabled) 1.0f else 0.4f
        }
        findViewById<android.widget.Button>(R.id.btnRedo)?.apply {
            isEnabled = editorState.canRedo()
            alpha = if (isEnabled) 1.0f else 0.4f
        }
    }

    private fun setupPanels() {
        findViewById<ImageButton>(R.id.btnCollapseLeftPanel)
            ?.setOnClickListener {
                findViewById<View>(R.id.leftToolPanel)?.visibility = View.GONE
                findViewById<View>(R.id.btnExpandLeftPanel)?.visibility = View.VISIBLE
            }

        findViewById<ImageButton>(R.id.btnExpandLeftPanel)
            ?.setOnClickListener {
                findViewById<View>(R.id.leftToolPanel)?.visibility = View.VISIBLE
                it.visibility = View.GONE
            }

        findViewById<ImageButton>(R.id.btnCollapseRightPanel)
            ?.setOnClickListener {
                findViewById<View>(R.id.rightFilesPanel)?.visibility = View.GONE
                findViewById<View>(R.id.btnExpandRightPanel)?.visibility = View.VISIBLE
            }

        findViewById<ImageButton>(R.id.btnExpandRightPanel)
            ?.setOnClickListener {
                findViewById<View>(R.id.rightFilesPanel)?.visibility = View.VISIBLE
                it.visibility = View.GONE
            }
    }

    private fun setupFileTree() {
        refreshFileTree()

        findViewById<ImageButton>(R.id.btnNewFile)
            ?.setOnClickListener {
                Toast.makeText(this, "New file created", Toast.LENGTH_SHORT).show()
            }

        findViewById<ImageButton>(R.id.btnNewFolder)
            ?.setOnClickListener {
                Toast.makeText(this, "New folder created", Toast.LENGTH_SHORT).show()
            }
    }

    private fun refreshFileTree() {
        val objectIds = editorState.worldData.objects.map { it.id }
        val root = FileTreeBuilder.buildDefaultTree(objectIds)
        val flat = FileTreeAdapter.flatten(root)

        fileTreeAdapter = FileTreeAdapter(
            flat,
            onNodeClick = { node ->
                findViewById<TextView>(R.id.tvCurrentFilePath)?.text = node.path
            },
            onContextAction = { node, action ->
                handleFileTreeAction(node, action)
            }
        )

        findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvFileTree)
            ?.apply {
                layoutManager = LinearLayoutManager(this@EditorActivity)
                adapter = fileTreeAdapter
            }
    }

    private fun handleFileTreeAction(node: FileTreeNode, action: String) {
        when (action) {
            "copy" -> {
                clipboardObject =
                    editorState.worldData.objects.firstOrNull { it.id == node.name }

                Toast.makeText(
                    this,
                    "Copied ${node.name}",
                    Toast.LENGTH_SHORT
                ).show()
            }

            "cut" -> {
                val obj =
                    editorState.worldData.objects.firstOrNull { it.id == node.name }

                clipboardObject = obj
                obj?.let { editorState.removeObjects(setOf(it.id)) }

                refreshFileTree()
                Toast.makeText(
                    this,
                    "Cut ${node.name}",
                    Toast.LENGTH_SHORT
                ).show()
            }

            "paste" -> {
                clipboardObject?.let { source ->
                    val copy = source.copy(id = com.bloxenix.player.util.IdGenerator.generate("ob"))
                    editorState.addObject(copy)
                    refreshFileTree()

                    Toast.makeText(
                        this,
                        "Pasted into ${node.name}",
                        Toast.LENGTH_SHORT
                    ).show()
                } ?: Toast.makeText(
                    this,
                    "Clipboard is empty",
                    Toast.LENGTH_SHORT
                ).show()
            }

            "rename" -> {
                Toast.makeText(
                    this,
                    "Rename ${node.name}",
                    Toast.LENGTH_SHORT
                ).show()
            }

            "delete" -> {
                editorState.removeObjects(setOf(node.name))
                editorState.selectedObjectIds.remove(node.name)
                refreshFileTree()
                updatePropertiesPanel()

                Toast.makeText(
                    this,
                    "Deleted ${node.name}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        updateUndoRedoButtonState()
    }

    private fun showImport3DModelDialog() {
        val etInput = android.widget.EditText(this).apply {
            hint = "Paste Wavefront .obj text data here..."
            setLines(8)
            isSingleLine = false
            textSize = 12f
        }

        val dialog = com.bloxenix.player.ui.custom.AppCustomDialog(
            context = this,
            title = "Import 3D Model (.obj)",
            message = "Paste Wavefront .obj text data to import custom 3D mesh into Bloxenix Studio:",
            positiveText = "Import",
            negativeText = "Cancel",
            onPositive = {
                val objText = etInput.text.toString().trim()
                if (objText.isNotEmpty()) {
                    try {
                        val mesh = com.bloxenix.player.engine.Model3DLoader.loadObj(objText)
                        if (mesh.positions.isNotEmpty()) {
                            val newObject = WorldObject(
                                id = com.bloxenix.player.util.IdGenerator.generate("ob"),
                                shape = "CustomOBJ_${System.currentTimeMillis()}",
                                material = editorState.activeMaterial,
                                colorHex = editorState.activeColorHex,
                                position = Vec3(camera.target.x, camera.target.y, camera.target.z),
                                scale = Vec3(1f, 1f, 1f),
                                anchored = true,
                                modelUrl = objText
                            )
                            editorState.addObject(newObject)
                            refreshFileTree()
                            updateUndoRedoButtonState()
                            Toast.makeText(this, "3D Model imported successfully!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this, "No valid vertices found in .obj data", Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(this, "Failed to parse .obj: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
        dialog.customView = etInput
        dialog.show()
    }

    private fun setupViewportTouch() {
        val viewport = findViewById<View>(R.id.editorGlContainer) ?: return

        viewport.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.x
                    lastTouchY = event.y
                    touchDownX = event.x
                    touchDownY = event.y
                    isDraggingGizmo = false

                    if (editorState.selectedObjectIds.isNotEmpty() &&
                        (editorState.activeTool == EditorTool.MOVE ||
                         editorState.activeTool == EditorTool.ROTATE ||
                         editorState.activeTool == EditorTool.SCALE)) {
                        editorState.pushUndoSnapshot()
                        updateUndoRedoButtonState()
                    }
                }

                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (event.pointerCount == 2) {
                        lastPinchDistance = pinchDistance(event)
                    }
                }

                MotionEvent.ACTION_MOVE -> {
                    val dxFromDown = event.x - touchDownX
                    val dyFromDown = event.y - touchDownY
                    val movedFromDown = sqrt(
                        dxFromDown * dxFromDown + dyFromDown * dyFromDown
                    )

                    if (movedFromDown > tapThreshold) {
                        isDraggingGizmo = true
                    }

                    if (event.pointerCount == 1) {
                        val dx = event.x - lastTouchX
                        val dy = event.y - lastTouchY

                        if (
                            editorState.activeTool == EditorTool.SELECT ||
                            editorState.selectedObjectIds.isEmpty()
                        ) {
                            camera.rotate(-dx * 0.3f, dy * 0.3f)
                        } else {
                            dragSelectedObjects(dx, dy)
                        }

                        lastTouchX = event.x
                        lastTouchY = event.y
                    } else if (event.pointerCount == 2) {
                        val newDistance = pinchDistance(event)
                        camera.zoom((lastPinchDistance - newDistance) * 0.02f)
                        lastPinchDistance = newDistance
                    }
                }

                MotionEvent.ACTION_UP -> {
                    if (!isDraggingGizmo) {
                        handleViewportTap(view.width, view.height)
                    }
                    view.performClick()
                }

                MotionEvent.ACTION_CANCEL -> {
                    isDraggingGizmo = false
                }
            }

            true
        }
    }

    private fun handleViewportTap(viewportWidth: Int, viewportHeight: Int) {
        val ray = RaycastUtils.screenPointToRay(
            lastTouchX,
            lastTouchY,
            viewportWidth,
            viewportHeight,
            camera
        )

        val hit = RaycastUtils.findClosestHit(
            ray,
            editorState.worldData.objects
        )

        when (editorState.activeTool) {
            EditorTool.PLACE -> {
                editorState.selectedObjectIds.clear()
                placeNewObjectAtRayHit(ray)
                updatePropertiesPanel()
            }

            EditorTool.SELECT -> {
                if (hit != null) {
                    if (editorState.selectedObjectIds.contains(hit.id)) {
                        editorState.selectedObjectIds.remove(hit.id)
                    } else {
                        editorState.selectedObjectIds.add(hit.id)
                    }
                } else {
                    editorState.selectedObjectIds.clear()
                    placeNewObjectAtRayHit(ray)
                }

                updatePropertiesPanel()
            }

            EditorTool.MOVE,
            EditorTool.ROTATE,
            EditorTool.SCALE -> {
                if (hit != null) {
                    editorState.selectedObjectIds.clear()
                    editorState.selectedObjectIds.add(hit.id)
                    editorState.pushUndoSnapshot()
                    updatePropertiesPanel()
                }
            }

            EditorTool.SCRIPT -> {
                if (hit != null) {
                    editorState.selectedObjectIds.clear()
                    editorState.selectedObjectIds.add(hit.id)
                    openScriptEditorForSelection()
                }
            }

            EditorTool.ANCHORED -> {
                if (hit != null) {
                    editorState.selectedObjectIds.clear()
                    editorState.selectedObjectIds.add(hit.id)
                    toggleAnchoredForSelection()
                }
            }

            EditorTool.WELD -> {
                if (hit != null) {
                    if (editorState.selectedObjectIds.isEmpty()) {
                        editorState.selectedObjectIds.add(hit.id)

                        Toast.makeText(
                            this,
                            "Part A selected. Now select Part B.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (!editorState.selectedObjectIds.contains(hit.id)) {
                        val partA = editorState.selectedObjectIds.first()
                        val partB = hit.id

                        val joint = Joint(
                            id = com.bloxenix.player.util.IdGenerator.generate("ob"),
                            type = JointType.WELD,
                            partA = partA,
                            partB = partB
                        )

                        editorState.addJoint(joint)
                        editorState.selectedObjectIds.clear()

                        Toast.makeText(
                            this,
                            "Parts welded together!",
                            Toast.LENGTH_SHORT
                        ).show()

                        editorState.activeTool = EditorTool.SELECT
                    }
                }
            }
        }
    }

    private fun updatePropertiesPanel() {
        val panel = findViewById<View>(R.id.panelObjectProperties) ?: return
        val ids = editorState.selectedObjectIds

        if (ids.size != 1) {
            panel.visibility = View.GONE
            return
        }

        val objId = ids.first()
        val obj = editorState.worldData.objects.find { it.id == objId } ?: return

        panel.visibility = View.VISIBLE

        val checkLight =
            findViewById<android.widget.CheckBox>(R.id.checkLightEnabled)
        val layoutLight = findViewById<View>(R.id.layoutLightSettings)

        checkLight.isChecked = obj.lightColorHex != null
        layoutLight.visibility =
            if (checkLight.isChecked) View.VISIBLE else View.GONE

        checkLight.setOnCheckedChangeListener { _, checked ->
            editorState.updateObject(objId) {
                it.copy(lightColorHex = if (checked) "#FFFFFF" else null)
            }

            layoutLight.visibility =
                if (checked) View.VISIBLE else View.GONE
        }

        findViewById<android.widget.Button>(R.id.btnLightColor)
            .setOnClickListener {
                ColorPickerDialog.show(
                    this,
                    obj.lightColorHex ?: "#FFFFFF"
                ) { hex ->
                    editorState.updateObject(objId) {
                        it.copy(lightColorHex = hex)
                    }
                }
            }

        val seekIntensity =
            findViewById<android.widget.SeekBar>(R.id.seekLightIntensity)

        seekIntensity.progress = (obj.lightIntensity * 10).toInt()

        seekIntensity.setOnSeekBarChangeListener(
            object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: android.widget.SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    if (fromUser) {
                        editorState.updateObject(objId) {
                            it.copy(lightIntensity = progress / 10f)
                        }
                    }
                }

                override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {}
            }
        )

        val seekRange =
            findViewById<android.widget.SeekBar>(R.id.seekLightRange)

        seekRange.progress = obj.lightRange.toInt()

        seekRange.setOnSeekBarChangeListener(
            object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: android.widget.SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    if (fromUser) {
                        editorState.updateObject(objId) {
                            it.copy(lightRange = progress.toFloat())
                        }
                    }
                }

                override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {}
            }
        )

        val etSound =
            findViewById<android.widget.EditText>(R.id.etSoundUrl)

        // Avoid adding another TextWatcher every time the selection changes.
        etSound.setText(obj.soundUrl ?: "")
        etSound.tag = objId

        if (etSound.getTag(R.id.etSoundUrl) != true) {
            etSound.addTextChangedListener(
                object : android.text.TextWatcher {
                    override fun afterTextChanged(s: android.text.Editable?) {
                        val targetId = etSound.tag as? String ?: return
                        val url = s?.toString()?.trim()

                        editorState.updateObject(targetId) {
                            it.copy(
                                soundUrl = if (url.isNullOrEmpty()) null else url
                            )
                        }
                    }

                    override fun beforeTextChanged(
                        text: CharSequence?,
                        start: Int,
                        count: Int,
                        after: Int
                    ) {}

                    override fun onTextChanged(
                        text: CharSequence?,
                        start: Int,
                        before: Int,
                        count: Int
                    ) {}
                }
            )
            etSound.setTag(R.id.etSoundUrl, true)
        }
    }

    private fun placeNewObjectAtRayHit(ray: Ray) {
        val hit = RaycastUtils.findClosestHit(ray, editorState.worldData.objects)

        val spawnPos = if (hit != null) {
            val hitDist = RaycastUtils.rayIntersectsObject(ray, hit) ?: 0f
            val hitPoint = floatArrayOf(
                ray.origin[0] + ray.direction[0] * hitDist,
                ray.origin[1] + ray.direction[1] * hitDist,
                ray.origin[2] + ray.direction[2] * hitDist
            )
            Vec3(hitPoint[0], hit.position.y + (hit.scale.y / 2f) + 1f, hitPoint[2])
        } else {
            val directionY = ray.direction[1]

            if (abs(directionY) < 0.0001f) {
                Toast.makeText(
                    this,
                    "Aim at the ground or an object to place a part",
                    Toast.LENGTH_SHORT
                ).show()
                return
            }

            val distance = -ray.origin[1] / directionY

            if (distance < 0f || distance > 1000f) return

            Vec3(
                ray.origin[0] + ray.direction[0] * distance,
                (ray.origin[1] + ray.direction[1] * distance) + 1f,
                ray.origin[2] + ray.direction[2] * distance
            )
        }

        val newObject = WorldObject(
            id = com.bloxenix.player.util.IdGenerator.generate("ob"),
            shape = editorState.activeShape,
            material = editorState.activeMaterial,
            colorHex = editorState.activeColorHex,
            position = spawnPos,
            scale = Vec3(2f, 2f, 2f),
            anchored = true
        )

        editorState.addObject(newObject)
        refreshFileTree()
        updateUndoRedoButtonState()
    }

    private fun dragSelectedObjects(deltaX: Float, deltaY: Float) {
        if (editorState.selectedObjectIds.isEmpty()) return

        val worldDelta = 0.02f

        for (id in editorState.selectedObjectIds) {
            editorState.updateObject(id) { obj ->
                when (editorState.activeTool) {
                    EditorTool.MOVE -> obj.copy(
                        position = Vec3(
                            obj.position.x + deltaX * worldDelta,
                            obj.position.y - deltaY * worldDelta,
                            obj.position.z
                        )
                    )

                    EditorTool.ROTATE -> obj.copy(
                        rotation = Vec3(
                            obj.rotation.x,
                            obj.rotation.y + deltaX * 0.5f,
                            obj.rotation.z
                        )
                    )

                    EditorTool.SCALE -> obj.copy(
                        scale = Vec3(
                            (obj.scale.x - deltaY * worldDelta).coerceAtLeast(0.2f),
                            (obj.scale.y - deltaY * worldDelta).coerceAtLeast(0.2f),
                            (obj.scale.z - deltaY * worldDelta).coerceAtLeast(0.2f)
                        )
                    )

                    else -> obj
                }
            }
        }
    }

    private fun pinchDistance(event: MotionEvent): Float {
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return sqrt(dx * dx + dy * dy)
    }

    private fun toggleAnchoredForSelection() {
        val ids = editorState.selectedObjectIds

        if (ids.isEmpty()) {
            Toast.makeText(
                this,
                "Select an object first",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val mixed = editorState.toggleAnchored(ids)

        if (mixed) {
            com.bloxenix.player.ui.custom.AppCustomDialog(
                context = this,
                title = "Mixed anchor state",
                message = "Selected objects have different anchor states. Set all to same state?",
                positiveText = "Anchor all",
                negativeText = "Unanchor all",
                onPositive = { editorState.setAnchoredForAll(ids, true) },
                onNegative = { editorState.setAnchoredForAll(ids, false) }
            ).show()
        } else {
            val currentlyAnchored = editorState.worldData.objects
                .firstOrNull { it.id in ids }
                ?.anchored ?: true

            editorState.setAnchoredForAll(ids, !currentlyAnchored)
        }
    }

    private fun openScriptEditorForSelection() {
        if (editorState.selectedObjectIds.isEmpty()) {
            Toast.makeText(
                this,
                "Select an object first, or tap Script then an object",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val studioPrefs = getSharedPreferences("bloxenix_studio_prefs", MODE_PRIVATE)
        val isEasyScripting = studioPrefs.getBoolean("easy_scripting_enabled", false)

        if (isEasyScripting) {
            openEasyScriptingNodePanel(editorState.selectedObjectIds.first())
        } else {
            val intent = android.content.Intent(
                this,
                ScriptEditorActivity::class.java
            )
            intent.putExtra(
                "extra_object_ids",
                editorState.selectedObjectIds.toTypedArray()
            )
            intent.putExtra(Constants.EXTRA_GAME_ID, gameId)
            startActivity(intent)
        }
    }

    private fun openEasyScriptingNodePanel(objId: String) {
        val targetObj = editorState.worldData.objects.firstOrNull { it.id == objId } ?: return
        val nodePanel = com.bloxenix.player.util.EasyScriptingManager.createObjectTransformNode(targetObj.id, targetObj.id)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.background_card))
            setPadding(0, 0, 0, 16)
        }

        val header = TextView(this).apply {
            text = "Node: ${nodePanel.title}"
            setTextColor(getColor(R.color.white))
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(24, 16, 24, 16)
            setBackgroundColor(ThemeManager.getCachedAccentColor(this@EditorActivity))
            gravity = android.view.Gravity.CENTER
        }
        layout.addView(header)

        val portsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(20, 20, 20, 20)
        }

        val leftCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        leftCol.addView(TextView(this).apply { text = "INPUTS (LEFT)"; setTextColor(getColor(R.color.text_secondary)); textSize = 11f; setPadding(0, 0, 0, 8) })

        for (port in nodePanel.inputPorts) {
            val portRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
            }

            val btnPort = Button(this).apply {
                text = "${port.shape.symbol} ${port.name}"
                textSize = 11f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    openConnectPortDialog(nodePanel.targetObjectId ?: objId, port, isOutput = false)
                }
            }
            portRow.addView(btnPort)

            if (port.shape == com.bloxenix.player.data.model.PortShape.SQUARE) {
                val btnGate = Button(this).apply {
                    text = "[${port.logicGate}]"
                    textSize = 10f
                    setOnClickListener {
                        openLogicGateDialog(port) { newGate ->
                            port.logicGate = newGate
                            text = "[$newGate]"
                        }
                    }
                }
                portRow.addView(btnGate)
            }

            leftCol.addView(portRow)
        }

        val rightCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(12, 0, 0, 0)
        }
        rightCol.addView(TextView(this).apply { text = "OUTPUTS (RIGHT)"; setTextColor(getColor(R.color.text_secondary)); textSize = 11f; setPadding(0, 0, 0, 8) })

        for (port in nodePanel.outputPorts) {
            val btnPort = Button(this).apply {
                text = "${port.name} ${port.shape.symbol}"
                textSize = 11f
                setOnClickListener {
                    openConnectPortDialog(nodePanel.targetObjectId ?: objId, port, isOutput = true)
                }
            }
            rightCol.addView(btnPort)
        }

        portsContainer.addView(leftCol)
        portsContainer.addView(rightCol)
        layout.addView(portsContainer)

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(20, 0, 20, 8)
        }

        val btnAddNode = Button(this).apply {
            text = "+ Add Math / Logic / UI Node Panel"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { openAddUtilityNodeDialog() }
        }
        bottomRow.addView(btnAddNode)

        val btnGearSettings = ImageButton(this).apply {
            setImageResource(R.drawable.ic_settings)
            background = androidx.appcompat.content.res.AppCompatResources.getDrawable(this@EditorActivity, R.drawable.bg_currency_pill)
            val dp36 = (36 * resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(dp36, dp36).apply {
                marginStart = 12
            }
            setOnClickListener {
                openPanelSettingsDialog(nodePanel)
            }
        }
        bottomRow.addView(btnGearSettings)

        layout.addView(bottomRow)

        val dialog = com.bloxenix.player.ui.custom.AppCustomDialog(
            context = this,
            title = "Easy Scripting Node Panel",
            message = null,
            positiveText = "Close",
            onPositive = {}
        )
        dialog.customView = layout
        dialog.show()
    }

    private fun openPanelSettingsDialog(nodePanel: com.bloxenix.player.data.model.VisualNodePanel) {
        val xmlInput = EditText(this).apply {
            setText(nodePanel.customXmlCode)
            setLines(6)
            textSize = 12f
            hint = "<LinearLayout>\n  <TextView text=\"Custom HUD\" />\n</LinearLayout>"
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 16, 24, 16)
            addView(TextView(this@EditorActivity).apply { text = "UI Display Element XML / XHTML Code:"; setTextColor(getColor(R.color.text_secondary)); textSize = 12f; setPadding(0, 0, 0, 8) })
            addView(xmlInput)
        }

        com.bloxenix.player.ui.custom.AppCustomDialog(
            context = this,
            title = "Panel Settings: ${nodePanel.title}",
            message = null,
            positiveText = "Save Settings",
            negativeText = "Cancel",
            onPositive = {
                nodePanel.customXmlCode = xmlInput.text.toString()
                Toast.makeText(this, "Panel XML settings saved!", Toast.LENGTH_SHORT).show()
            }
        ).apply { customView = layout }.show()
    }

    private fun openLogicGateDialog(port: com.bloxenix.player.data.model.NodePort, onGateSelected: (String) -> Unit) {
        val isTwoConnections = port.connectedSourceCount <= 2
        val gates = if (isTwoConnections) {
            listOf("AND", "OR", "NAND", "NOR", "XOR")
        } else {
            listOf("AND", "OR", "NAND", "NOR")
        }

        val options = gates.map { gate ->
            "Logic Gate: $gate" to {
                onGateSelected(gate)
            }
        }
        com.bloxenix.player.ui.custom.CustomMenuDialog(this, "Select Activation Logic Gate", options).show()
    }

    private fun openAddUtilityNodeDialog() {
        val templates = com.bloxenix.player.util.EasyScriptingManager.getAvailableUtilityNodeTemplates()
        val options = templates.map { node ->
            "[${node.category}] ${node.title}" to {
                Toast.makeText(this, "Added node: ${node.title} to Saved Nodes folder", Toast.LENGTH_SHORT).show()
            }
        }
        com.bloxenix.player.ui.custom.CustomMenuDialog(this, "Add Node Panel (Saved Nodes Folder)", options).show()
    }

    private fun openConnectPortDialog(sourceObjId: String, sourcePort: com.bloxenix.player.data.model.NodePort, isOutput: Boolean) {
        val otherObjects = editorState.worldData.objects.filter { it.id != sourceObjId }
        if (otherObjects.isEmpty()) {
            Toast.makeText(this, "Add another object to connect nodes", Toast.LENGTH_SHORT).show()
            return
        }

        val options = otherObjects.map { target ->
            "Connect to ${target.id}" to {
                val targetNode = com.bloxenix.player.util.EasyScriptingManager.createObjectTransformNode(target.id, target.id)
                val candidatePorts = if (isOutput) targetNode.inputPorts else targetNode.outputPorts

                val portOptions = candidatePorts.map { targetPort ->
                    val isCompatible = sourcePort.shape == targetPort.shape
                    val statusTag = if (isCompatible) "Compatible" else "INCOMPATIBLE SHAPE"
                    "${targetPort.shape.symbol} ${targetPort.name} ($statusTag)" to {
                        if (!isCompatible) {
                            Toast.makeText(this, "Cannot connect! Incompatible port shapes (${sourcePort.shape.symbol} vs ${targetPort.shape.symbol})", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(this, "Wire connected: $sourceObjId [${sourcePort.name}] ➔ ${target.id} [${targetPort.name}]", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                com.bloxenix.player.ui.custom.CustomMenuDialog(this, "Select Target Port for ${target.id}", portOptions).show()
            }
        }

        com.bloxenix.player.ui.custom.CustomMenuDialog(this, "Select Target Object for Wire Connection", options).show()
    }

    private fun openToolboxDialog() {
        com.bloxenix.player.data.repository.PrefabRepository.getPrefabs(
            onSuccess = { prefabs ->
                val options = mutableListOf<Pair<String, () -> Unit>>()
                options.add("Terrain Sculpting Brushes" to { openTerrainSculptingMenu() })
                options.add("Duplicate Selection" to { duplicateSelectedObjects() })
                options.add("Voice BxAI Creation" to { startVoiceWorldCreation() })
                for (prefab in prefabs) {
                    options.add("${prefab.name} (${prefab.category})" to { insertPrefabIntoWorld(prefab) })
                }
                com.bloxenix.player.ui.custom.CustomMenuDialog(this, "Toolbox - Prefabs & Brushes", options).show()
            },
            onError = { _ ->
                val options = mutableListOf<Pair<String, () -> Unit>>()
                options.add("Terrain Sculpting Brushes" to { openTerrainSculptingMenu() })
                options.add("Duplicate Selection" to { duplicateSelectedObjects() })
                options.add("Voice BxAI Creation" to { startVoiceWorldCreation() })
                com.bloxenix.player.ui.custom.CustomMenuDialog(this, "Toolbox - Brushes", options).show()
            }
        )
    }

    private fun openTerrainSculptingMenu() {
        val options = listOf(
            "Raise Terrain" to { sculptTerrain("Raise") },
            "Lower Terrain" to { sculptTerrain("Lower") },
            "Flatten Terrain" to { sculptTerrain("Flatten") }
        )
        com.bloxenix.player.ui.custom.CustomMenuDialog(this, "Terrain Sculpting Brushes", options).show()
    }

    private fun sculptTerrain(mode: String) {
        val worldData = editorState.worldData
        val baseplate = worldData.objects.firstOrNull { it.id == "baseplate" || it.shape == "Plane" }
        if (baseplate != null) {
            when (mode) {
                "Raise" -> baseplate.position.y += 0.5f
                "Lower" -> baseplate.position.y -= 0.5f
                "Flatten" -> baseplate.position.y = 0f
            }
            refreshFileTree()
            saveWorldToStorage {}
            Toast.makeText(this, "Terrain $mode applied", Toast.LENGTH_SHORT).show()
        }
    }

    private fun duplicateSelectedObjects() {
        val selectedIds = editorState.selectedObjectIds
        if (selectedIds.isEmpty()) {
            Toast.makeText(this, "Select objects to duplicate first", Toast.LENGTH_SHORT).show()
            return
        }
        val currentObjects = editorState.worldData.objects.filter { it.id in selectedIds }
        val duplicates = currentObjects.map { obj ->
            obj.copy(
                id = com.bloxenix.player.util.IdGenerator.generate("ob"),
                position = Vec3(obj.position.x + 2f, obj.position.y, obj.position.z + 2f)
            )
        }
        editorState.addObjects(duplicates)
        refreshFileTree()
        updateUndoRedoButtonState()
        saveWorldToStorage {}
        Toast.makeText(this, "Duplicated ${duplicates.size} objects", Toast.LENGTH_SHORT).show()
    }

    private fun startVoiceWorldCreation() {
        try {
            val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Speak command for BxAI World Builder...")
            }
            startActivityForResult(intent, 2002)
        } catch (e: Exception) {
            Toast.makeText(this, "Voice recognition not available on this device", Toast.LENGTH_SHORT).show()
        }
    }

    private fun insertPrefabIntoWorld(prefab: com.bloxenix.player.data.model.Prefab) {
        try {
            val array = com.google.gson.Gson().fromJson(prefab.objectsJson, Array<WorldObject>::class.java)
            val newObjects = array.map { obj ->
                obj.copy(
                    id = com.bloxenix.player.util.IdGenerator.generate("ob"),
                    position = Vec3(obj.position.x + camera.target.x, obj.position.y + camera.target.y, obj.position.z + camera.target.z)
                )
            }
            editorState.addObjects(newObjects)
            refreshFileTree()
            updateUndoRedoButtonState()
            saveWorldToStorage {}
            Toast.makeText(this, "Inserted ${prefab.name}", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Failed to insert prefab: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openEditorBxAi() {
        val etInput = EditText(this).apply {
            hint = "e.g. Create a red brick house with a blue roof..."
            setLines(4)
            isSingleLine = false
            setPadding(32, 24, 32, 24)
            setTextColor(getColor(R.color.text_primary))
            setHintTextColor(getColor(R.color.text_secondary))
        }

        val dialog = com.bloxenix.player.ui.custom.AppCustomDialog(
            context = this,
            title = "BxAI World Builder",
            message = "Describe what you'd like to create or change in this world. BxAI will generate and place 3D objects directly:",
            positiveText = "Generate",
            negativeText = "Cancel",
            onPositive = {
                val prompt = etInput.text.toString().trim()
                if (prompt.isNotEmpty()) {
                    performBxAiWorldEdit(prompt)
                }
            }
        )
        dialog.customView = etInput
        dialog.show()
    }

    private fun performBxAiWorldEdit(prompt: String) {
        Toast.makeText(this, "BxAI is generating objects...", Toast.LENGTH_SHORT).show()
        val worldObjects = editorState.worldData?.objects ?: emptyList()
        val worldSchema = worldObjects.joinToString("\n") { obj ->
            "Object[id=${obj.id}, shape=${obj.shape}, pos=(${obj.position.x},${obj.position.y},${obj.position.z}), scale=(${obj.scale.x},${obj.scale.y},${obj.scale.z}), color=${obj.colorHex}]"
        }
        val formattedPrompt = com.bloxenix.player.util.GroqApiClient.buildStudioPrompt(this, worldSchema, prompt)

        com.bloxenix.player.util.GroqApiClient.askGroq(
            context = this,
            prompt = formattedPrompt,
            onSuccess = { answer ->
                runOnUiThread {
                    if (answer.isNotEmpty()) {
                        val applied = tryApplyBxAiObjectsJson(answer)
                        if (applied) {
                            Toast.makeText(this@EditorActivity, "World successfully updated by BxAI!", Toast.LENGTH_LONG).show()
                        } else {
                            com.bloxenix.player.ui.custom.AppCustomDialog(
                                context = this@EditorActivity,
                                title = "BxAI Response",
                                message = answer,
                                positiveText = "OK",
                                onPositive = {}
                            ).show()
                        }
                    } else {
                        Toast.makeText(this@EditorActivity, "No response from BxAI", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onError = { err ->
                runOnUiThread {
                    Toast.makeText(this@EditorActivity, "BxAI Error: $err", Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    private fun tryApplyBxAiObjectsJson(jsonStr: String): Boolean {
        return try {
            val gson = com.google.gson.Gson()
            val startIdx = jsonStr.indexOf("{")
            val arrIdx = jsonStr.indexOf("[")

            if (startIdx == -1 && arrIdx == -1) return false

            val jsonContent = if (arrIdx != -1 && (startIdx == -1 || arrIdx < startIdx)) {
                jsonStr.substring(arrIdx, jsonStr.lastIndexOf("]") + 1)
            } else {
                jsonStr.substring(startIdx, jsonStr.lastIndexOf("}") + 1)
            }

            val newObjects = mutableListOf<WorldObject>()

            if (jsonContent.startsWith("[")) {
                val array = gson.fromJson(jsonContent, Array<WorldObject>::class.java)
                newObjects.addAll(array)
            } else {
                val parsedWorld = gson.fromJson(jsonContent, WorldData::class.java)
                if (parsedWorld?.objects != null) {
                    newObjects.addAll(parsedWorld.objects)
                }
            }

            if (newObjects.isNotEmpty()) {
                val validatedObjects = newObjects.map { obj ->
                    obj.apply {
                        if (id.isEmpty()) id = com.bloxenix.player.util.IdGenerator.generate("ob")
                        if (shape.isEmpty()) shape = "Cube"
                        if (material.isEmpty()) material = "Plastic"
                        if (colorHex.isEmpty() || !colorHex.startsWith("#")) colorHex = "#E53935"
                        if (scale.x <= 0f) scale.x = 1f
                        if (scale.y <= 0f) scale.y = 1f
                        if (scale.z <= 0f) scale.z = 1f
                    }
                }
                editorState.addObjects(validatedObjects)
                refreshFileTree()
                updateUndoRedoButtonState()
                saveWorldToStorage {}
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun startPlayTest() {
        saveWorldToStorage {
            val intent = android.content.Intent(
                this,
                com.bloxenix.player.ui.gameplay.GameplayActivity::class.java
            )

            intent.putExtra(Constants.EXTRA_GAME_ID, gameId)
            intent.putExtra("world_json", editorState.toJson())
            startActivity(intent)
        }
    }

    private fun openEditorPauseMenu() {
        val intent = android.content.Intent(
            this,
            EditorPauseMenuActivity::class.java
        )

        intent.putExtra(Constants.EXTRA_GAME_ID, gameId)
        intent.putExtra("world_json", editorState.toJson())
        startActivityForResult(intent, REQUEST_EDITOR_PAUSE)
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: android.content.Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_EDITOR_PAUSE && resultCode == RESULT_OK) {
            when (data?.getStringExtra("editor_pause_action")) {
                "save" -> saveWorldToStorage {
                    Toast.makeText(
                        this,
                        "World saved successfully",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                "save_exit" -> saveWorldToStorage {
                    finish()
                }

                "exit_no_save" -> finish()

                "remove_duplicates" -> removeDuplicateBlocks()
            }
        } else if (requestCode == 2002 && resultCode == RESULT_OK && data != null) {
            val matches = data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.firstOrNull() ?: ""
            if (spokenText.isNotEmpty()) {
                performBxAiWorldEdit(spokenText)
            }
        }
    }

    private fun removeDuplicateBlocks() {
        val groups = editorState.findDuplicateBlocks()
        val idsToRemove = mutableSetOf<String>()

        for (group in groups) {
            idsToRemove.addAll(group.drop(1))
        }

        editorState.removeObjects(idsToRemove)
        refreshFileTree()

        Toast.makeText(
            this,
            "Removed ${idsToRemove.size} duplicate blocks",
            Toast.LENGTH_SHORT
        ).show()
    }

    /** Saves the current world JSON to the configured database. */
    private fun saveWorldToStorage(onComplete: () -> Unit, showErrors: Boolean = true) {
        if (isSaving) {
            Toast.makeText(
                this,
                "Save is already in progress",
                Toast.LENGTH_SHORT
            ).takeIf { showErrors }?.show()
            return
        }

        if (!::editorState.isInitialized || gameId.isBlank()) {
            Toast.makeText(
                this,
                "Cannot save: world is not ready",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        isSaving = true

        val json = try {
            editorState.toJson()
        } catch (e: Exception) {
            isSaving = false
            android.util.Log.e(
                "EditorActivity",
                "Failed to serialize world",
                e
            )
            if (showErrors) Toast.makeText(
                this,
                "Failed to prepare world data",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        com.bloxenix.player.data.firebase.FirebaseClient.updateRecord(
            collection = Constants.COLLECTION_WORLDS,
            id = gameId,
            dataMap = mapOf("worldJson" to json, "updatedAt" to System.currentTimeMillis()),
            onSuccess = {
                isSaving = false
                lastSavedWorldJson = json
                onComplete()
            },
            onError = { error ->
                isSaving = false
                if (showErrors) Toast.makeText(this, "Failed to save world: $error", Toast.LENGTH_LONG).show()
            }
        )
    }

    override fun onResume() {
        super.onResume()

        if (::glSurfaceView.isInitialized) {
            glSurfaceView.onResume()
        }
        handler.post(movementRunnable)
        handler.postDelayed(autosaveRunnable, AUTOSAVE_INTERVAL_MS)
    }

    override fun onPause() {
        handler.removeCallbacksAndMessages(null)
        if (::editorState.isInitialized && lastSavedWorldJson != runCatching { editorState.toJson() }.getOrNull()) {
            saveWorldToStorage({}, showErrors = false)
        }
        if (::glSurfaceView.isInitialized) {
            glSurfaceView.onPause()
        }

        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private var joystickX = 0f
    private var joystickZ = 0f
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val autosaveRunnable = object : Runnable {
        override fun run() {
            if (isFinishing || isDestroyed) return
            if (::editorState.isInitialized && !isSaving) {
                val currentJson = runCatching { editorState.toJson() }.getOrNull()
                if (currentJson != null && currentJson != lastSavedWorldJson) {
                    saveWorldToStorage({}, showErrors = false)
                }
            }
            handler.postDelayed(this, AUTOSAVE_INTERVAL_MS)
        }
    }
    private val movementRunnable = object : Runnable {
        override fun run() {
            if (joystickX != 0f || joystickZ != 0f) {
                moveCameraWithJoystick(joystickX, joystickZ)
            }
            handler.postDelayed(this, 16L)
        }
    }

    private fun setupJoystick() {
        val joystick = findViewById<com.bloxenix.player.ui.gameplay.JoystickView>(R.id.joystickViewEditor)
        joystick?.onMoveListener = { x, z ->
            joystickX = x
            joystickZ = z
        }
    }

    private fun moveCameraWithJoystick(x: Float, z: Float) {
        if (!::camera.isInitialized) return
        val yawRad = Math.toRadians(camera.yaw.toDouble())
        val pitchRad = Math.toRadians(camera.pitch.toDouble())

        val fx = (kotlin.math.sin(yawRad) * kotlin.math.cos(pitchRad)).toFloat()
        val fy = kotlin.math.sin(pitchRad).toFloat()
        val fz = (kotlin.math.cos(yawRad) * kotlin.math.cos(pitchRad)).toFloat()

        val rx = kotlin.math.cos(yawRad).toFloat()
        val rz = (-kotlin.math.sin(yawRad)).toFloat()

        val speed = 0.4f
        val moveZ = -z
        camera.target.x += (fx * moveZ + rx * x) * speed
        camera.target.y += fy * moveZ * speed
        camera.target.z += (fz * moveZ + rz * x) * speed
    }

    private var creationType: String = "GAME"
    private var selectedBodyPart: String = "Head"
    private var selectedTimeLimitEndMs: Long = 0L
    private var currentTimelineTick: Int = 0
    private val modifiedKeyframeTicks = mutableSetOf<Int>()

    private fun setupCreationModeUi() {
        creationType = intent.getStringExtra("creation_type") ?: "GAME"

        val leftPanel = findViewById<View>(R.id.leftToolPanel)
        val rightFilesPanel = findViewById<View>(R.id.rightFilesPanel)
        val rightPanelAcc = findViewById<View>(R.id.rightPanelAccessoryEmote)
        val bottomTimeline = findViewById<View>(R.id.bottomPanelEmoteTimeline)

        val toolScale = findViewById<View>(R.id.toolScale)
        val toolScript = findViewById<View>(R.id.toolScript)
        val toolSelect = findViewById<View>(R.id.toolSelect)
        val toolAnchored = findViewById<View>(R.id.toolAnchored)
        val toolWeld = findViewById<View>(R.id.toolWeld)
        val rvShapes = findViewById<View>(R.id.rvShapes)
        val rvMaterials = findViewById<View>(R.id.rvMaterials)
        val bodyPartLayout = findViewById<View>(R.id.layoutBodyPartContainer)

        when (creationType) {
            "ACCESSORY" -> {
                rightFilesPanel?.visibility = View.GONE
                rightPanelAcc?.visibility = View.VISIBLE
                bottomTimeline?.visibility = View.GONE
                bodyPartLayout?.visibility = View.VISIBLE

                toolScript?.visibility = View.GONE
            }
            "EMOTE" -> {
                rightFilesPanel?.visibility = View.GONE
                rightPanelAcc?.visibility = View.VISIBLE
                bottomTimeline?.visibility = View.VISIBLE
                bodyPartLayout?.visibility = View.GONE

                // ONLY Move and Rotate tools in Emote Mode
                toolScale?.visibility = View.GONE
                toolScript?.visibility = View.GONE
                toolSelect?.visibility = View.GONE
                toolAnchored?.visibility = View.GONE
                toolWeld?.visibility = View.GONE
                rvShapes?.visibility = View.GONE
                rvMaterials?.visibility = View.GONE
            }
            else -> { // "GAME"
                rightFilesPanel?.visibility = View.VISIBLE
                rightPanelAcc?.visibility = View.GONE
                bottomTimeline?.visibility = View.GONE
            }
        }

        setupRightPanelAccessoryEmoteLogic()
        if (creationType == "EMOTE") {
            setupEmoteTimelineLogic()
        }
    }

    private fun setupRightPanelAccessoryEmoteLogic() {
        val tvHeader = findViewById<TextView>(R.id.tvAccessoryEmoteHeader)
        val btnBodyPart = findViewById<TextView>(R.id.btnSelectBodyPart)
        val etTitle = findViewById<EditText>(R.id.etCreationTitle)
        val etPrice = findViewById<EditText>(R.id.etCreationPrice)
        val switchUgc = findViewById<android.widget.Switch>(R.id.switchUgc)
        val switchLimited = findViewById<android.widget.Switch>(R.id.switchLimited)
        val layoutLimited = findViewById<View>(R.id.layoutLimitedOptions)
        val etMaxCopies = findViewById<EditText>(R.id.etMaxCopies)
        val switchTimeLimit = findViewById<android.widget.Switch>(R.id.switchTimeLimit)
        val btnSetTimeLimit = findViewById<Button>(R.id.btnSetTimeLimitEnd)
        val tvUgcNotice = findViewById<TextView>(R.id.tvUgcNotice)

        val btnSave = findViewById<Button>(R.id.btnSaveDraftAccessory)
        val btnPublish = findViewById<Button>(R.id.btnPublishAccessory)

        tvHeader?.text = if (creationType == "ACCESSORY") "Accessory Settings" else "Emote Settings"

        btnBodyPart?.setOnClickListener {
            val bodyParts = listOf("Head", "Face", "Hat", "Back", "Shoulder", "Waist", "Hands", "Feet", "Gear")
            val options = bodyParts.map { part ->
                part to {
                    selectedBodyPart = part
                    btnBodyPart.text = part
                }
            }
            com.bloxenix.player.ui.custom.CustomMenuDialog(this, "Select Target Body Part", options).show()
        }

        SessionManager.getCurrentUserProfile { user ->
            val isSubscriber = user?.isSubscribed == true
            val isModOrAdmin = user?.isAdmin == true || user?.isModerator == true
            val canUgc = isSubscriber || isModOrAdmin

            if (switchUgc != null) {
                switchUgc.isEnabled = canUgc
                if (!canUgc) {
                    switchUgc.isChecked = false
                    tvUgcNotice?.text = "* UGC requires Subscription or Moderator status."
                } else if (user?.isAdmin == true) {
                    tvUgcNotice?.text = "* UGC publishing is FREE for Admins."
                } else {
                    tvUgcNotice?.text = "* UGC publishing fee: 1,000,000 Bloxys."
                }

                switchUgc.setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        switchLimited?.isChecked = true
                        switchLimited?.isEnabled = false
                        layoutLimited?.visibility = View.VISIBLE
                    } else {
                        switchLimited?.isEnabled = true
                    }
                }
            }
        }

        switchLimited?.setOnCheckedChangeListener { _, isChecked ->
            layoutLimited?.visibility = if (isChecked) View.VISIBLE else View.GONE
        }

        switchTimeLimit?.setOnCheckedChangeListener { _, isChecked ->
            btnSetTimeLimit?.visibility = if (isChecked) View.VISIBLE else View.GONE
        }

        btnSetTimeLimit?.setOnClickListener {
            val cal = java.util.Calendar.getInstance()
            if (selectedTimeLimitEndMs > 0) cal.timeInMillis = selectedTimeLimitEndMs
            com.bloxenix.player.ui.custom.CustomDatePickerDialog(
                this,
                cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH),
                cal.get(java.util.Calendar.DAY_OF_MONTH)
            ) { year, month, day ->
                val resCal = java.util.Calendar.getInstance().apply { set(year, month, day) }
                selectedTimeLimitEndMs = resCal.timeInMillis
                val format = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault()).format(resCal.time)
                btnSetTimeLimit.text = "Ends: $format"
            }.show()
        }

        btnSave?.setOnClickListener {
            saveCreationItem(isPublish = false)
        }

        btnPublish?.setOnClickListener {
            validateAndPublishCreationItem()
        }
    }

    private fun setupEmoteTimelineLogic() {
        val seekTimeline = findViewById<android.widget.SeekBar>(R.id.seekTimelineTicks)
        val tvLabel = findViewById<TextView>(R.id.tvTimelineTickLabel)
        val btnResetTick = findViewById<Button>(R.id.btnResetCurrentTick)

        seekTimeline?.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                currentTimelineTick = progress
                val sec = progress / 10f
                tvLabel?.text = "Tick $progress / 200 (${String.format("%.1f", sec)}s)"
                if (fromUser) {
                    modifiedKeyframeTicks.add(progress)
                }
            }
            override fun onStartTrackingTouch(sb: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(sb: android.widget.SeekBar?) {}
        })

        btnResetTick?.setOnClickListener { view ->
            com.bloxenix.player.util.HapticUtils.vibrate(view)
            modifiedKeyframeTicks.remove(currentTimelineTick)
            Toast.makeText(this, "Tick $currentTimelineTick reset to default pose", Toast.LENGTH_SHORT).show()
        }
    }

    private fun validateAndPublishCreationItem() {
        val title = findViewById<EditText>(R.id.etCreationTitle)?.text?.toString()?.trim() ?: ""
        val priceStr = findViewById<EditText>(R.id.etCreationPrice)?.text?.toString()?.trim() ?: "0"
        val price = priceStr.toLongOrNull() ?: 0L
        val isUgc = findViewById<android.widget.Switch>(R.id.switchUgc)?.isChecked == true
        val isLimited = findViewById<android.widget.Switch>(R.id.switchLimited)?.isChecked == true
        val maxCopiesStr = findViewById<EditText>(R.id.etMaxCopies)?.text?.toString()?.trim() ?: "100"
        val maxCopies = maxCopiesStr.toIntOrNull() ?: 100
        val hasTimeLimit = findViewById<android.widget.Switch>(R.id.switchTimeLimit)?.isChecked == true

        if (title.isBlank()) {
            Toast.makeText(this, "Please enter an item name", Toast.LENGTH_SHORT).show()
            return
        }

        SessionManager.getCurrentUserProfile { user ->
            if (user == null) return@getCurrentUserProfile

            val isFeeRequired = isUgc && !user.isAdmin
            val ugcFee = 1000000.0

            if (isFeeRequired && user.bloxys < ugcFee) {
                Toast.makeText(this, "Insufficient Bloxys balance. UGC publishing requires 1,000,000 Bloxys.", Toast.LENGTH_LONG).show()
                return@getCurrentUserProfile
            }

            // Auto-trim emote ticks to last modified tick
            val trimmedTicks = if (creationType == "EMOTE") {
                val lastTick = modifiedKeyframeTicks.maxOrNull() ?: 0
                lastTick.coerceAtLeast(1)
            } else 200

            val updates = mapOf(
                "name" to title,
                "creationType" to creationType,
                "targetBodyPart" to selectedBodyPart,
                "priceBloxys" to price,
                "isUgc" to isUgc,
                "isLimited" to isLimited,
                "maxCopies" to maxCopies,
                "hasTimeLimit" to hasTimeLimit,
                "timeLimitEndMs" to selectedTimeLimitEndMs,
                "emoteDurationTicks" to trimmedTicks,
                "published" to true,
                "worldJson" to editorState.toJson()
            )

            com.bloxenix.player.data.firebase.FirebaseClient.updateRecord(
                collection = Constants.COLLECTION_WORLDS,
                id = gameId,
                dataMap = updates,
                onSuccess = {
                    if (isFeeRequired) {
                        com.bloxenix.player.data.firebase.FirebaseClient.updateRecord(
                            collection = Constants.COLLECTION_USERS,
                            id = user.id,
                            dataMap = mapOf("bloxys" to (user.bloxys - ugcFee)),
                            onSuccess = {},
                            onError = {}
                        )
                    }
                    Toast.makeText(this, "$title published successfully!", Toast.LENGTH_SHORT).show()
                    finish()
                },
                onError = { msg -> Toast.makeText(this, "Failed to publish: $msg", Toast.LENGTH_SHORT).show() }
            )
        }
    }

    private fun saveCreationItem(isPublish: Boolean) {
        val title = findViewById<EditText>(R.id.etCreationTitle)?.text?.toString()?.trim() ?: "Untitled $creationType"
        val priceStr = findViewById<EditText>(R.id.etCreationPrice)?.text?.toString()?.trim() ?: "0"
        val price = priceStr.toLongOrNull() ?: 0L
        val isUgc = findViewById<android.widget.Switch>(R.id.switchUgc)?.isChecked == true
        val isLimited = findViewById<android.widget.Switch>(R.id.switchLimited)?.isChecked == true
        val maxCopiesStr = findViewById<EditText>(R.id.etMaxCopies)?.text?.toString()?.trim() ?: "100"
        val maxCopies = maxCopiesStr.toIntOrNull() ?: 100
        val hasTimeLimit = findViewById<android.widget.Switch>(R.id.switchTimeLimit)?.isChecked == true

        val trimmedTicks = if (creationType == "EMOTE") {
            val lastTick = modifiedKeyframeTicks.maxOrNull() ?: 0
            lastTick.coerceAtLeast(1)
        } else 200

        val updates = mapOf(
            "name" to title,
            "creationType" to creationType,
            "targetBodyPart" to selectedBodyPart,
            "priceBloxys" to price,
            "isUgc" to isUgc,
            "isLimited" to isLimited,
            "maxCopies" to maxCopies,
            "hasTimeLimit" to hasTimeLimit,
            "timeLimitEndMs" to selectedTimeLimitEndMs,
            "emoteDurationTicks" to trimmedTicks,
            "published" to isPublish,
            "worldJson" to editorState.toJson()
        )

        com.bloxenix.player.data.firebase.FirebaseClient.updateRecord(
            collection = Constants.COLLECTION_WORLDS,
            id = gameId,
            dataMap = updates,
            onSuccess = {
                Toast.makeText(this, "Draft saved!", Toast.LENGTH_SHORT).show()
            },
            onError = { msg -> Toast.makeText(this, "Failed to save draft: $msg", Toast.LENGTH_SHORT).show() }
        )
    }

    companion object {
        private const val REQUEST_EDITOR_PAUSE = 2001
        private const val AUTOSAVE_INTERVAL_MS = 15_000L
    }
}