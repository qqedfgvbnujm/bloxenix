package com.bloxenix.player.util

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.firebase.safeGetAsJsonArray
import java.util.UUID

object PartyManager {

    private var currentPartyId: String? = null

    fun createParty(leaderId: String, onCreated: (String) -> Unit) {
        val partyId = IdGenerator.generate(IdGenerator.PREFIX_PARTY)
        currentPartyId = partyId
        val partyData = mapOf(
            "id" to partyId,
            "leaderId" to leaderId,
            "members" to listOf(leaderId),
            "createdAt" to System.currentTimeMillis()
        )
        FirebaseClient.createRecord("parties", partyData, { onCreated(partyId) }, { onCreated(partyId) })
    }

    fun joinParty(partyId: String, userId: String, onJoined: (Boolean) -> Unit) {
        currentPartyId = partyId
        FirebaseClient.getRecord("parties", partyId, { json ->
            val members = json.safeGetAsJsonArray("members").toMutableList()
            if (!members.contains(userId)) members.add(userId)
            FirebaseClient.updateRecord("parties", partyId, mapOf("members" to members), { onJoined(true) }, { onJoined(false) })
        }, { onJoined(false) })
    }

    fun leaveParty(userId: String) {
        val partyId = currentPartyId ?: return
        FirebaseClient.getRecord("parties", partyId, { json ->
            val members = json.safeGetAsJsonArray("members").toMutableList()
            members.remove(userId)
            FirebaseClient.updateRecord("parties", partyId, mapOf("members" to members), {}, {})
            currentPartyId = null
        }, {})
    }

    fun getCurrentPartyId(): String? = currentPartyId
}
