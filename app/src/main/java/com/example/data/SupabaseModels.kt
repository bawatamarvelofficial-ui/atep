package com.example.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileRow(
    val id: String,
    @SerialName("full_name") val fullName: String? = null,
    val role: String = "student",
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class RoomRow(
    val id: String,
    val code: String,
    val name: String,
    val capacity: Int = 0,
    val status: String = "available",
    @SerialName("current_note") val currentNote: String? = null,
    @SerialName("occupied_by") val occupiedBy: String? = null,
    @SerialName("occupied_until") val occupiedUntil: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class NewRoomReport(
    @SerialName("room_id") val roomId: String,
    @SerialName("reporter_id") val reporterId: String,
    val message: String,
    val status: String = "open"
)

@Serializable
data class CheckInParams(
    @SerialName("p_room_id") val roomId: String,
    @SerialName("p_duration_minutes") val durationMinutes: Int = 60,
    @SerialName("p_note") val note: String? = null
)

@Serializable
data class EndSessionParams(
    @SerialName("p_room_id") val roomId: String
)

