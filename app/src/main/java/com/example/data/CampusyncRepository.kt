package com.example.data

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class CampusyncRepository {
    private val client by lazy { SupabaseProvider.client }

    suspend fun signIn(email: String, password: String): ProfileRow {
        client.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
        return fetchCurrentProfile()
    }

    suspend fun fetchCurrentProfile(): ProfileRow {
        val userId = client.auth.currentUserOrNull()?.id
            ?: error("Belum login. Sesi pengguna tidak ditemukan.")
        return client.from("profiles")
            .select {
                filter { eq("id", userId) }
            }
            .decodeSingle<ProfileRow>()
    }

    fun currentUserId(): String? = client.auth.currentUserOrNull()?.id

    suspend fun signOut() {
        client.auth.signOut()
    }

    suspend fun fetchRooms(): List<RoomRow> {
        return client.from("rooms")
            .select()
            .decodeList<RoomRow>()
            .sortedBy { it.code }
    }

    suspend fun checkInRoom(
        roomId: String,
        durationMinutes: Int = 60,
        note: String? = null
    ): RoomRow {
        val params = buildJsonObject {
            put("p_room_id", roomId)
            put("p_duration_minutes", durationMinutes)
            put("p_note", note)
        }
        return client.postgrest.rpc(
            function = "check_in_room",
            parameters = params
        ).decodeAs<RoomRow>()
    }

    suspend fun endRoomSession(roomId: String): RoomRow {
        val params = buildJsonObject {
            put("p_room_id", roomId)
        }
        return client.postgrest.rpc(
            function = "end_room_session",
            parameters = params
        ).decodeAs<RoomRow>()
    }
    suspend fun submitRoomReport(roomId: String, message: String) {
        val userId = client.auth.currentUserOrNull()?.id
            ?: error("Harap login terlebih dahulu")
        val cleanMessage = message.trim()
        require(cleanMessage.isNotEmpty()) { "Isi laporan tidak boleh kosong." }
        client.from("room_reports").insert(
            NewRoomReport(
                roomId = roomId,
                reporterId = userId,
                message = cleanMessage
            )
        )
    }
}

