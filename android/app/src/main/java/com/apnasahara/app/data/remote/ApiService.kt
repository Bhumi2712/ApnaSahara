package com.apnasahara.app.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// ---------------------------------------------------------------------------
// Auth DTOs
// ---------------------------------------------------------------------------

data class UserCreateRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("name") val name: String,
    @SerializedName("phone") val phone: String,
    @SerializedName("language") val language: String = "hi"
)

data class UserResponse(
    @SerializedName("id") val id: String,
    @SerializedName("email") val email: String,
    @SerializedName("name") val name: String,
    @SerializedName("phone") val phone: String,
    @SerializedName("language") val language: String,
    @SerializedName("created_at") val createdAt: String
)

data class UserLoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class TokenResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("token_type") val tokenType: String = "bearer"
)

// ---------------------------------------------------------------------------
// Emergency DTOs
// ---------------------------------------------------------------------------

data class EmergencyAlertRequest(
    @SerializedName("user_id") val userId: String,
    @SerializedName("latitude") val latitude: Double,
    @SerializedName("longitude") val longitude: Double,
    @SerializedName("contacts") val contacts: List<String>,
    @SerializedName("timestamp") val timestamp: String,
    @SerializedName("message") val message: String = ""
)

data class EmergencyAlertResponse(
    @SerializedName("alert_id") val alertId: String,
    @SerializedName("status") val status: String,
    @SerializedName("contacts_notified") val contactsNotified: List<String> = emptyList(),
    @SerializedName("location_shared") val locationShared: Boolean = false,
    @SerializedName("timestamp") val timestamp: String = ""
)

data class EmergencyAcknowledgeRequest(
    @SerializedName("alert_id") val alertId: String,
    @SerializedName("acknowledger_id") val acknowledgerId: String,
    @SerializedName("acknowledger_name") val acknowledgerName: String
)

// ---------------------------------------------------------------------------
// Family DTOs
// ---------------------------------------------------------------------------

data class FamilyMemberDto(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("phone_number") val phoneNumber: String = "",
    @SerializedName("relationship") val relationship: String = "",
    @SerializedName("last_active_time") val lastActiveTime: Long = 0,
    @SerializedName("is_connected") val isConnected: Boolean = false
)

data class FamilyDashboardResponse(
    @SerializedName("user_id") val userId: String,
    @SerializedName("user_name") val userName: String,
    @SerializedName("last_active") val lastActive: String,
    @SerializedName("reminders_today") val remindersToday: Int = 0,
    @SerializedName("reminders_completed") val remindersCompleted: Int = 0,
    @SerializedName("emergency_status") val emergencyStatus: String = "safe",
    @SerializedName("family_members") val familyMembers: List<FamilyMemberDto> = emptyList()
)

data class FamilyConnectRequest(
    @SerializedName("user_id") val userId: String,
    @SerializedName("family_member_id") val familyMemberId: String,
    @SerializedName("relationship") val relationship: String
)

// ---------------------------------------------------------------------------
// Voice / AI DTOs
// ---------------------------------------------------------------------------

data class VoiceProcessRequest(
    @SerializedName("text") val text: String,
    @SerializedName("language") val language: String = "hi",
    @SerializedName("user_id") val userId: String = "",
    @SerializedName("context") val context: Map<String, String>? = null
)

data class VoiceProcessResponse(
    @SerializedName("intent") val intent: String,
    @SerializedName("entities") val entities: Map<String, String> = emptyMap(),
    @SerializedName("response_text") val responseText: String,
    @SerializedName("action") val action: Map<String, String>? = null,
    @SerializedName("confidence") val confidence: Float = 1.0f,
    @SerializedName("requires_confirmation") val requiresConfirmation: Boolean = false
)

// ---------------------------------------------------------------------------
// Reminder DTOs
// ---------------------------------------------------------------------------

data class ReminderDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("title") val title: String,
    @SerializedName("description") val description: String = "",
    @SerializedName("type") val type: String = "general",
    @SerializedName("date_time") val dateTime: String = "",
    @SerializedName("repeat_type") val repeatType: String = "none",
    @SerializedName("is_completed") val isCompleted: Boolean = false
)

data class ReminderListResponse(
    @SerializedName("user_id") val userId: String,
    @SerializedName("count") val count: Int,
    @SerializedName("reminders") val reminders: List<ReminderDto> = emptyList()
)

data class ReminderSyncRequest(
    @SerializedName("user_id") val userId: String,
    @SerializedName("reminders") val reminders: List<ReminderDto> = emptyList()
)

// ---------------------------------------------------------------------------
// Notification & Generic DTOs
// ---------------------------------------------------------------------------

data class NotificationRequest(
    @SerializedName("user_id") val userId: String,
    @SerializedName("title") val title: String,
    @SerializedName("body") val body: String,
    @SerializedName("type") val type: String = "general",
    @SerializedName("data") val data: Map<String, String>? = null
)

data class ApiStatusResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String? = null
)

interface ApiService {

    @GET("health")
    suspend fun healthCheck(): Response<ApiStatusResponse>

    // Auth
    @POST("auth/register")
    suspend fun register(@Body request: UserCreateRequest): Response<UserResponse>

    @POST("auth/login")
    suspend fun login(@Body request: UserLoginRequest): Response<TokenResponse>

    // Voice / AI
    @POST("voice/process")
    suspend fun processVoice(@Body request: VoiceProcessRequest): Response<VoiceProcessResponse>

    // Emergency
    @POST("emergency/sos")
    suspend fun sendEmergencyAlert(@Body request: EmergencyAlertRequest): Response<EmergencyAlertResponse>

    @PUT("emergency/acknowledge/{alertId}")
    suspend fun acknowledgeEmergency(
        @Path("alertId") alertId: String,
        @Body request: EmergencyAcknowledgeRequest
    ): Response<ApiStatusResponse>

    // Family
    @GET("family/dashboard/{userId}")
    suspend fun getFamilyDashboard(@Path("userId") userId: String): Response<FamilyDashboardResponse>

    @POST("family/connect")
    suspend fun connectFamilyMember(@Body request: FamilyConnectRequest): Response<ApiStatusResponse>

    // Reminders
    @GET("reminders/{userId}")
    suspend fun getReminders(@Path("userId") userId: String): Response<ReminderListResponse>

    @POST("reminders/sync")
    suspend fun syncReminders(@Body request: ReminderSyncRequest): Response<ApiStatusResponse>

    // Notifications
    @POST("notifications/send")
    suspend fun sendNotification(@Body request: NotificationRequest): Response<ApiStatusResponse>
}
