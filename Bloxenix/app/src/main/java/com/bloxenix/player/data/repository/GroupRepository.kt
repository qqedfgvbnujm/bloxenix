package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.*
import com.bloxenix.player.util.Constants
import java.util.UUID

object GroupRepository {

    fun createGroup(owner: User, name: String, description: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        val cost = 100L
        if (!owner.isSubscribed && owner.bloxys < cost) {
            onError("Not enough Bloxys. Group creation costs $cost Bloxys (Free for subscribers).")
            return
        }

        val groupId = com.bloxenix.player.util.IdGenerator.generate(com.bloxenix.player.util.IdGenerator.PREFIX_GROUP)
        val group = Group(
            id = groupId,
            name = name,
            description = description,
            ownerId = owner.id,
            defaultRoleId = "member",
            createdAt = System.currentTimeMillis()
        )

        val groupMap = FirebaseClient.gson.fromJson(FirebaseClient.gson.toJson(group), Map::class.java) as Map<String, Any?>
        FirebaseClient.createRecord(Constants.COLLECTION_GROUPS, groupMap, {
            if (!owner.isSubscribed) {
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, owner.id, mapOf("bloxys" to owner.bloxys - cost), {}, {})
            }
            onSuccess(groupId)
        }, { err -> onError(err) })
    }

    fun getGroupsForUser(userId: String, onSuccess: (List<Pair<Group, GroupRole>>) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_GROUP_MEMBERS,
            filter = "userId = '$userId'",
            onSuccess = { memberItems ->
                val results = mutableListOf<Pair<Group, GroupRole>>()
                if (memberItems.isEmpty()) {
                    onSuccess(emptyList())
                    return@getRecordsList
                }

                var remaining = memberItems.size
                for (item in memberItems) {
                    val groupId = item.get("groupId")?.asString ?: continue
                    val roleId = item.get("roleId")?.asString ?: "member"

                    FirebaseClient.getRecord(Constants.COLLECTION_GROUPS, groupId, { gJson ->
                        val group = FirebaseClient.gson.fromJson(gJson, Group::class.java)?.apply { id = gJson.get("id")?.asString ?: groupId }
                        val role = GroupRole(id = roleId, groupId = groupId, name = roleId, rank = if(roleId == "owner") 255 else 1)
                        if (group != null) {
                            results.add(group to role)
                        }
                        remaining--
                        if (remaining == 0) onSuccess(results)
                    }, {
                        remaining--
                        if (remaining == 0) onSuccess(results)
                    })
                }
            },
            onError = { onSuccess(emptyList()) }
        )
    }

    fun getGroupRoles(groupId: String, onSuccess: (List<GroupRole>) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = "group_roles",
            filter = "groupId = '$groupId'",
            sort = "-rank",
            onSuccess = { items ->
                val roles = items.mapNotNull { FirebaseClient.gson.fromJson(it, GroupRole::class.java) }
                if (roles.isNotEmpty()) {
                    onSuccess(roles)
                } else {
                    onSuccess(listOf(
                        GroupRole("owner", groupId, "Owner", 255, true, true, true, true, true, true),
                        GroupRole("member", groupId, "Member", 1, true)
                    ))
                }
            },
            onError = {
                onSuccess(listOf(
                    GroupRole("owner", groupId, "Owner", 255, true, true, true, true, true, true),
                    GroupRole("member", groupId, "Member", 1, true)
                ))
            }
        )
    }

    fun createGroupRole(groupId: String, name: String, rank: Int, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val roleId = com.bloxenix.player.util.IdGenerator.generate(com.bloxenix.player.util.IdGenerator.PREFIX_ROLE)
        val role = GroupRole(id = roleId, groupId = groupId, name = name, rank = rank, canPostMessages = true, canUseAsCreator = true)
        val map = FirebaseClient.gson.fromJson(FirebaseClient.gson.toJson(role), Map::class.java) as Map<String, Any?>
        FirebaseClient.createRecord("group_roles", map, { onSuccess() }, { err -> onError(err) })
    }

    fun updateGroupInfo(groupId: String, name: String, description: String, isPrivate: Boolean, onSuccess: () -> Unit) {
        FirebaseClient.updateRecord(
            collection = Constants.COLLECTION_GROUPS,
            id = groupId,
            dataMap = mapOf("name" to name, "description" to description, "isPrivate" to isPrivate),
            onSuccess = { onSuccess() },
            onError = {}
        )
    }

    fun manageJoinRequest(requestId: String, accept: Boolean, onSuccess: () -> Unit) {
        if (accept) {
            FirebaseClient.getRecord(Constants.COLLECTION_GROUP_REQUESTS, requestId, { doc ->
                val groupId = doc.get("groupId")?.asString ?: ""
                val userId = doc.get("userId")?.asString ?: ""
                val memberMap = mapOf("userId" to userId, "groupId" to groupId, "roleId" to "member", "joinedAt" to System.currentTimeMillis())
                FirebaseClient.createRecord(Constants.COLLECTION_GROUP_MEMBERS, memberMap, {
                    FirebaseClient.deleteRecord(Constants.COLLECTION_GROUP_REQUESTS, requestId, { onSuccess() }, { onSuccess() })
                }, { onSuccess() })
            }, { onSuccess() })
        } else {
            FirebaseClient.deleteRecord(Constants.COLLECTION_GROUP_REQUESTS, requestId, { onSuccess() }, { onSuccess() })
        }
    }
}
