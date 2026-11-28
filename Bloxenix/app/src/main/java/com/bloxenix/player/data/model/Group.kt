package com.bloxenix.player.data.model

data class Group(
    var id: String = "",
    var name: String = "",
    var description: String = "",
    var iconUrl: String = "",
    var ownerId: String = "",
    var defaultRoleId: String = "",
    var isPrivate: Boolean = false,
    var createdAt: Long = 0
)

data class GroupRole(
    var id: String = "",
    var groupId: String = "",
    var name: String = "",
    var rank: Int = 1, // 0-255
    var canPostMessages: Boolean = false,
    var canUseAsCreator: Boolean = false,
    var canManageRequests: Boolean = false,
    var canManageMembers: Boolean = false,
    var canManageRoles: Boolean = false,
    var canEditGroupInfo: Boolean = false
)

data class GroupMember(
    var userId: String = "",
    var groupId: String = "",
    var roleId: String = "",
    var joinedAt: Long = 0
)

data class GroupJoinRequest(
    var id: String = "",
    var userId: String = "",
    var userNickname: String = "",
    var groupId: String = "",
    var message: String = "",
    var createdAt: Long = 0
)