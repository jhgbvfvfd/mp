package com.example.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface VpsApiService {
    @GET("api/health")
    suspend fun healthCheck(): Response<HealthResponseDto>

    @GET("api/rooms")
    suspend fun getRooms(
        @Query("mode") mode: String? = null,
        @Query("q") query: String? = null
    ): Response<RoomsListResponseDto>

    @POST("api/rooms")
    suspend fun createRoom(@Body body: CreateRoomRequestDto): Response<CreateRoomResponseDto>

    @GET("api/rooms/{roomId}")
    suspend fun lookupRoom(@Path("roomId") roomId: String): Response<SingleRoomResponseDto>

    @PATCH("api/rooms/{roomId}")
    suspend fun updateRoom(
        @Path("roomId") roomId: String,
        @Body body: UpdateRoomRequestDto
    ): Response<SingleRoomResponseDto>

    @HTTP(method = "DELETE", path = "api/rooms/{roomId}", hasBody = true)
    suspend fun deleteRoom(
        @Path("roomId") roomId: String,
        @Body body: DeleteRoomRequestDto
    ): Response<Unit>

    @POST("api/rooms/{roomId}/heartbeat")
    suspend fun sendHeartbeat(
        @Path("roomId") roomId: String,
        @Body body: HeartbeatRequestDto
    ): Response<SingleRoomResponseDto>

    @POST("api/rooms/{roomId}/join")
    suspend fun joinRoom(
        @Path("roomId") roomId: String,
        @Body body: JoinRoomRequestDto
    ): Response<JoinRoomResponseDto>

    @POST("api/rooms/{roomId}/leave")
    suspend fun leaveRoom(
        @Path("roomId") roomId: String,
        @Body body: LeaveRoomRequestDto
    ): Response<SingleRoomResponseDto>

    @POST("api/rooms/{roomId}/kick")
    suspend fun kickPlayer(
        @Path("roomId") roomId: String,
        @Body body: KickPlayerRequestDto
    ): Response<SingleRoomResponseDto>
}
