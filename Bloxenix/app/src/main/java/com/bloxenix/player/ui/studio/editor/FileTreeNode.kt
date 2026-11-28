package com.bloxenix.player.ui.studio.editor

data class FileTreeNode(
    val name: String,
    val isFolder: Boolean,
    val path: String,
    val children: MutableList<FileTreeNode> = mutableListOf()
)

object FileTreeBuilder {
    fun buildDefaultTree(objectIds: List<String>): FileTreeNode {
        val root = FileTreeNode("DataModel", true, "/")

        // 1. Workspace
        val workspace = FileTreeNode("Workspace", true, "/Workspace")
        workspace.children.add(FileTreeNode("Camera", false, "/Workspace/Camera"))
        workspace.children.add(FileTreeNode("Terrain", false, "/Workspace/Terrain"))
        workspace.children.add(FileTreeNode("SpawnLocation", false, "/Workspace/SpawnLocation"))

        val partsFolder = FileTreeNode("Parts & Models", true, "/Workspace/Parts")
        for (id in objectIds) {
            val objNode = FileTreeNode(id, true, "/Workspace/Parts/$id")
            objNode.children.add(FileTreeNode("Part", false, "/Workspace/Parts/$id/Part"))
            objNode.children.add(FileTreeNode("Scripts", true, "/Workspace/Parts/$id/Scripts"))
            partsFolder.children.add(objNode)
        }
        workspace.children.add(partsFolder)
        root.children.add(workspace)

        // 2. ReplicatedStorage
        val replicatedStorage = FileTreeNode("ReplicatedStorage", true, "/ReplicatedStorage")
        replicatedStorage.children.add(FileTreeNode("SharedModules", true, "/ReplicatedStorage/SharedModules"))
        replicatedStorage.children.add(FileTreeNode("ClientEvents", true, "/ReplicatedStorage/ClientEvents"))
        root.children.add(replicatedStorage)

        // 3. ServerScriptService
        val serverScriptService = FileTreeNode("ServerScriptService", true, "/ServerScriptService")
        serverScriptService.children.add(FileTreeNode("MainServerScript", false, "/ServerScriptService/MainServerScript.lua"))
        serverScriptService.children.add(FileTreeNode("GameManager", false, "/ServerScriptService/GameManager.lua"))
        root.children.add(serverScriptService)

        // 4. ServerStorage
        val serverStorage = FileTreeNode("ServerStorage", true, "/ServerStorage")
        serverStorage.children.add(FileTreeNode("SecretAssets", true, "/ServerStorage/SecretAssets"))
        root.children.add(serverStorage)

        // 5. StarterGui
        val starterGui = FileTreeNode("StarterGui", true, "/StarterGui")
        starterGui.children.add(FileTreeNode("MainScreenGui", true, "/StarterGui/MainScreenGui"))
        starterGui.children.add(FileTreeNode("HealthBar", false, "/StarterGui/HealthBar"))
        starterGui.children.add(FileTreeNode("ChatGui", false, "/StarterGui/ChatGui"))
        root.children.add(starterGui)

        // 6. StarterPack
        val starterPack = FileTreeNode("StarterPack", true, "/StarterPack")
        starterPack.children.add(FileTreeNode("Tool", false, "/StarterPack/Tool"))
        root.children.add(starterPack)

        // 7. StarterPlayer
        val starterPlayer = FileTreeNode("StarterPlayer", true, "/StarterPlayer")
        starterPlayer.children.add(FileTreeNode("StarterPlayerScripts", true, "/StarterPlayer/StarterPlayerScripts"))
        starterPlayer.children.add(FileTreeNode("StarterCharacterScripts", true, "/StarterPlayer/StarterCharacterScripts"))
        root.children.add(starterPlayer)

        // 8. Lighting
        val lighting = FileTreeNode("Lighting", true, "/Lighting")
        lighting.children.add(FileTreeNode("Atmosphere", false, "/Lighting/Atmosphere"))
        lighting.children.add(FileTreeNode("Sky", false, "/Lighting/Sky"))
        root.children.add(lighting)

        // 9. SoundService
        val soundService = FileTreeNode("SoundService", true, "/SoundService")
        soundService.children.add(FileTreeNode("BackgroundMusic", false, "/SoundService/BackgroundMusic"))
        root.children.add(soundService)

        // 10. Teams
        val teams = FileTreeNode("Teams", true, "/Teams")
        teams.children.add(FileTreeNode("RedTeam", false, "/Teams/RedTeam"))
        teams.children.add(FileTreeNode("BlueTeam", false, "/Teams/BlueTeam"))
        root.children.add(teams)

        return root
    }
}
