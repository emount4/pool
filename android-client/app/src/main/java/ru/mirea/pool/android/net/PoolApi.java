package ru.mirea.pool.android.net;

import java.util.List;
import java.util.Map;
import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.*;
import ru.mirea.pool.android.model.ApiModels.*;

public interface PoolApi {
    @POST("auth/login") Call<AuthResponse> login(@Body LoginRequest request);
    @POST("auth/register") Call<AuthResponse> register(@Body Registration request);
    @POST("auth/refresh") Call<AuthResponse> refresh(@Body RefreshRequest request);
    @POST("auth/logout") Call<Void> logout(@Body RefreshRequest request);
    @GET("auth/me") Call<CurrentUser> me();
    @POST("auth/change-password") Call<AuthResponse> changePassword(@Body PasswordRequest request);

    @GET("analytics/summary") Call<Summary> summary(@Query("from") String from, @Query("to") String to);
    @GET("visits") Call<Page<Visit>> visits(@QueryMap Map<String, String> filters, @Query("page") int page, @Query("size") int size);
    @GET("visits/{id}") Call<Visit> visit(@Path("id") String id);
    @POST("visits") Call<Visit> createVisit(@Body VisitRequest visit);
    @PUT("visits/{id}") Call<Visit> updateVisit(@Path("id") String id, @Body VisitRequest visit);
    @DELETE("visits/{id}") Call<Void> archive(@Path("id") String id);
    @POST("visits/{id}/restore") Call<Visit> restore(@Path("id") String id);
    @POST("visits/{id}/cancel") Call<Visit> cancel(@Path("id") String id);
    @DELETE("visits/{id}/permanent") Call<Void> deleteVisit(@Path("id") String id);
    @GET("visits/available-slots") Call<List<Slot>> slots(@Query("date") String date, @Query("duration") int duration,
            @Query("clientId") long clientId, @Query("except") String except);
    @POST("visits/bulk") Call<List<Result>> bulk(@Body BulkRequest request);

    @GET("visits/export") Call<ResponseBody> export(@QueryMap Map<String, String> filters);
    @Multipart @POST("visits/import/preview") Call<Preview> preview(@Part MultipartBody.Part file, @Query("mode") String mode);
    @POST("visits/import/apply") Call<List<Result>> importVisits(@Body ApplyRequest request);

    @GET("lanes") Call<List<Lane>> lanes();
    @POST("lanes") Call<Lane> createLane(@Body LaneRequest request);
    @PUT("lanes/{number}") Call<Lane> updateLane(@Path("number") int number, @Body LaneRequest request);
    @GET("clients") Call<List<Client>> clients(@Query("query") String query);
    @POST("clients") Call<Client> createClient(@Body ClientRequest request);

    @GET("visits/{visitId}/notes") Call<List<Note>> notes(@Path("visitId") String visitId);
    @POST("visits/{visitId}/notes") Call<Note> createNote(@Path("visitId") String visitId, @Body NoteRequest request);
    @PUT("visits/{visitId}/notes/{id}") Call<Note> updateNote(@Path("visitId") String visitId, @Path("id") String id, @Body NoteRequest request);
    @DELETE("visits/{visitId}/notes/{id}") Call<Void> deleteNote(@Path("visitId") String visitId, @Path("id") String id);

    @GET("admin/users") Call<Page<CurrentUser>> users(@Query("page") int page, @Query("size") int size);
    @POST("admin/users") Call<TemporaryPassword> createUser(@Body UserRequest request);
    @PUT("admin/users/{id}") Call<CurrentUser> updateUser(@Path("id") String id, @Body UserRequest request);
    @POST("admin/users/{id}/reset-password") Call<TemporaryPassword> resetPassword(@Path("id") String id);
    @GET("admin/audit") Call<Page<Event>> audit(@Query("query") String query, @Query("page") int page,
            @Query("size") int size, @Query("ascending") boolean ascending);
}
