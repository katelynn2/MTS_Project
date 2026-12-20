package com.example.pinjambang.data.remote

import android.content.Context
import com.example.pinjambang.data.model.ApiResponse
import com.example.pinjambang.data.model.AuthData
import com.example.pinjambang.data.model.AuthRequest
import com.example.pinjambang.data.model.CreateBorrowRequest
import com.example.pinjambang.data.model.CreateItemRequest
import com.example.pinjambang.data.model.ItemDto
import com.example.pinjambang.data.model.LedgerEntryDto
import com.example.pinjambang.data.model.TransactionDto
import com.example.pinjambang.data.model.UserDto
import com.example.pinjambang.data.model.WalletDto
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface PinjamBangApi {
    @POST("auth/login")
    suspend fun login(@Body body: AuthRequest): ApiResponse<AuthData>

    @POST("auth/register")
    suspend fun register(@Body body: AuthRequest): ApiResponse<AuthData>

    @GET("users/me")
    suspend fun getMe(): ApiResponse<UserDto>

    @GET("items")
    suspend fun getItems(
        @Query("q") q: String? = null,
        @Query("category") category: String? = null,
        @Query("status") status: String? = null,
        @Query("limit") limit: Int? = null
    ): ApiResponse<List<ItemDto>>

    @GET("items/{id}")
    suspend fun getItemDetail(@Path("id") id: Int): ApiResponse<ItemDto>

    @GET("items/my-items")
    suspend fun getMyItems(): ApiResponse<List<ItemDto>>

    @POST("items")
    suspend fun createItem(@Body body: CreateItemRequest): ApiResponse<ItemDto>

    @POST("transactions")
    suspend fun createBorrowTransaction(@Body body: CreateBorrowRequest): ApiResponse<TransactionDto>

    @GET("wallet")
    suspend fun getWallet(): ApiResponse<WalletDto>

    @GET("wallet/ledger")
    suspend fun getWalletLedger(): ApiResponse<List<LedgerEntryDto>>
}

object ApiClient {
    const val BASE_URL = "http://10.0.2.2:3000/"
    private const val PREFS_NAME = "pinjambang_prefs"
    private const val KEY_TOKEN = "jwt_token"

    @Volatile
    var authToken: String? = null

    fun saveToken(context: Context, token: String?) {
        authToken = token
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TOKEN, token)
            .apply()
    }

    fun loadToken(context: Context): String? {
        val token = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TOKEN, null)
        authToken = token
        return token
    }

    private val authInterceptor = Interceptor { chain ->
        val builder = chain.request().newBuilder()
        authToken?.takeIf { it.isNotBlank() }?.let {
            builder.addHeader("Authorization", "Bearer $it")
        }
        chain.proceed(builder.build())
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    val api: PinjamBangApi by lazy {
        val client = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PinjamBangApi::class.java)
    }
}