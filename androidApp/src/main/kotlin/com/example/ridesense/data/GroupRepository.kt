package com.example.ridesense.data

import com.example.ridesense.network.ApiService
import com.example.ridesense.network.GroupCreateRequest
import com.example.ridesense.network.GroupInviteRequest
import com.example.ridesense.network.GroupMemberResponse
import com.example.ridesense.network.GroupRespondRequest
import com.example.ridesense.network.GroupResponse

class GroupRepository(private val api: ApiService) {

    suspend fun createGroup(name: String): ApiResult<GroupResponse> =
        safeApiCall { api.createGroup(GroupCreateRequest(name)) }

    suspend fun getAllGroups(): ApiResult<List<GroupResponse>> =
        safeApiCall { api.getAllGroups() }

    suspend fun invite(groupId: Int, userId: Int?, phone: String?): ApiResult<Unit> =
        safeApiCall { api.inviteToGroup(groupId, GroupInviteRequest(userId, phone)) }

    suspend fun respond(groupId: Int, accepted: Boolean): ApiResult<Unit> =
        safeApiCall { api.respondToGroupInvite(groupId, GroupRespondRequest(if (accepted) "accepted" else "declined")) }

    suspend fun getMembers(groupId: Int): ApiResult<List<GroupMemberResponse>> =
        safeApiCall { api.getGroupMembers(groupId) }

    suspend fun leave(groupId: Int): ApiResult<Unit> =
        safeApiCall { api.leaveGroup(groupId) }
}
