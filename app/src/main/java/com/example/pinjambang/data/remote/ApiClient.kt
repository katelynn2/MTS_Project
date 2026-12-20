package com.example.pinjambang.data.remote

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.example.pinjambang.BuildConfig
import com.example.pinjambang.MainActivity
import com.example.pinjambang.data.model.ApiResponse
import com.example.pinjambang.data.model.AuthData
import com.example.pinjambang.data.model.AuthRequest
import com.example.pinjambang.data.model.BorrowBody
import com.example.pinjambang.data.model.CreateBorrowRequest
import com.example.pinjambang.data.model.CreateItemRequest
import com.example.pinjambang.data.model.ItemDto
import com.example.pinjambang.data.model.LedgerEntryDto
import com.example.pinjambang.data.model.LoginBody
import com.example.pinjambang.data.model.Page
import com.example.pinjambang.data.model.RegisterBody
import com.example.pinjambang.data.model.TransactionDto
import com.example.pinjambang.data.model.UpdateItemRequest
import com.example.pinjambang.data.model.UploadResult
import com.example.pinjambang.data.model.UserDto
import com.example.pinjambang.data.model.WalletDto
import com.google.gson.JsonParser
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/** Raw NestJS routes, exactly as pinjambang-backend serves them. */
internal interface BackendService {
    @POST("auth/login")
    suspend fun login(@Body body: LoginBody): Response<AuthData>

    @POST("auth/register")
    suspend fun register(@Body body: RegisterBody): Response<AuthData>

    @GET("users/me")
    suspend fun getMe(): Response<UserDto>

    @GET("items")
    suspend fun getItems(
        @Query("search") search: String?,
        @Query("category") category: String?,
        @Query("status") status: String?,
        @Query("limit") limit: Int?
    ): Response<Page<ItemDto>>

    @GET("items/{id}")
    suspend fun getItem(@Path("id") id: Int): Response<ItemDto>

    @GET("items/mine")
    suspend fun getMyItems(@Query("limit") limit: Int = 100): Response<Page<ItemDto>>

    @POST("items")
    suspend fun createItem(@Body body: CreateItemRequest): Response<ItemDto>

    @PATCH("items/{id}")
    suspend fun updateItem(@Path("id") id: Int, @Body body: UpdateItemRequest): Response<ItemDto>

    @DELETE("items/{id}")
    suspend fun deleteItem(@Path("id") id: Int): Response<Unit>

    @Multipart
    @POST("uploads/image")
    suspend fun uploadImage(@Part file: MultipartBody.Part): Response<UploadResult>

    @POST("borrowings")
    suspend fun createBorrowing(@Body body: BorrowBody): Response<TransactionDto>

    @GET("borrowings")
    suspend fun getBorrowings(
        @Query("role") role: String?,
        @Query("status") status: String?,
        @Query("limit") limit: Int = 100
    ): Response<Page<TransactionDto>>

    @GET("borrowings/{id}")
    suspend fun getBorrowing(@Path("id") id: Int): Response<TransactionDto>

    @PATCH("borrowings/{id}/{action}")
    suspend fun borrowingAction(
        @Path("id") id: Int,
        @Path("action") action: String
    ): Response<TransactionDto>

    @GET("wallet")
    suspend fun getWallet(): Response<WalletDto>

    @GET("wallet/ledger")
    suspend fun getLedger(@Query("limit") limit: Int = 100): Response<Page<LedgerEntryDto>>
}

/**
 * API used by the screens. Every call returns [ApiResponse]:
 * HTTP errors become success = false with the backend's message.
 * Network failures (server down, wrong URL) still throw IOException,
 * which the screens catch and report.
 */
class PinjamBangApi internal constructor(private val service: BackendService) {

    suspend fun login(body: AuthRequest) =
        call { service.login(LoginBody(body.email, body.password)) }

    suspend fun register(body: AuthRequest) = call {
        service.register(
            RegisterBody(
                studentId = body.studentId.orEmpty(),
                name = body.name.orEmpty(),
                email = body.email,
                password = body.password
            )
        )
    }

    suspend fun getMe() = call { service.getMe() }

    suspend fun getItems(
        q: String? = null,
        category: String? = null,
        status: String? = null,
        limit: Int? = null
    ): ApiResponse<List<ItemDto>> =
        call { service.getItems(q, category, status, limit) }.mapData { it.data }

    suspend fun getItemDetail(id: Int) = call { service.getItem(id) }

    suspend fun getMyItems(): ApiResponse<List<ItemDto>> =
        call { service.getMyItems() }.mapData { it.data }

    suspend fun createItem(body: CreateItemRequest) = call { service.createItem(body) }

    suspend fun updateItem(id: Int, body: UpdateItemRequest) =
        call { service.updateItem(id, body) }

    /** Owner can set AVAILABLE or UNAVAILABLE; BORROWED is set by the backend on approval. */
    suspend fun setItemStatus(id: Int, status: String) =
        updateItem(id, UpdateItemRequest(status = status))

    suspend fun deleteItem(id: Int) = call { service.deleteItem(id) }

    /** Uploads a JPEG/PNG/WebP photo; data.url is the path to store in image_url. */
    suspend fun uploadImage(bytes: ByteArray, mimeType: String): ApiResponse<UploadResult> {
        val ext = when (mimeType) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val part = MultipartBody.Part.createFormData(
            "file",
            "photo.$ext",
            bytes.toRequestBody(mimeType.toMediaType())
        )
        return call { service.uploadImage(part) }
    }

    suspend fun createBorrowTransaction(body: CreateBorrowRequest) = call {
        service.createBorrowing(
            BorrowBody(
                itemId = body.itemId,
                borrowDate = body.borrowDate,
                returnDate = body.returnDate,
                note = body.note.ifBlank { null }
            )
        )
    }

    /** role: "owner" = requests for my items, "borrower" = requests I made. */
    suspend fun getBorrowings(role: String, status: String? = null): ApiResponse<List<TransactionDto>> =
        call { service.getBorrowings(role, status) }.mapData { it.data }

    suspend fun getBorrowing(id: Int) = call { service.getBorrowing(id) }

    suspend fun approveBorrowing(id: Int) = call { service.borrowingAction(id, "approve") }
    suspend fun rejectBorrowing(id: Int) = call { service.borrowingAction(id, "reject") }
    suspend fun cancelBorrowing(id: Int) = call { service.borrowingAction(id, "cancel") }
    suspend fun completeBorrowing(id: Int) = call { service.borrowingAction(id, "complete") }

    suspend fun getWallet() = call { service.getWallet() }

    suspend fun getWalletLedger(): ApiResponse<List<LedgerEntryDto>> =
        call { service.getLedger() }.mapData { it.data }

    private suspend fun <T> call(block: suspend () -> Response<T>): ApiResponse<T> {
        val res = block()
        if (res.isSuccessful) {
            return ApiResponse(success = true, data = res.body(), httpCode = res.code())
        }
        // 401 on a request that carried a token = session expired. (Wrong password on
        // login is also 401, but that request has no token, so it is not treated as expiry.)
        if (res.code() == 401 && res.raw().request.header("Authorization") != null) {
            ApiClient.expireSession()
        }
        return ApiResponse(success = false, message = errorMessage(res), httpCode = res.code())
    }

    private fun <T, R> ApiResponse<T>.mapData(transform: (T) -> R) =
        ApiResponse(success, message, data?.let(transform), httpCode)

    /** NestJS errors look like { message: "text" | ["text", ...], statusCode }. */
    private fun errorMessage(res: Response<*>): String {
        val raw = runCatching { res.errorBody()?.string() }.getOrNull()
        val parsed = runCatching {
            val msg = JsonParser.parseString(raw).asJsonObject.get("message")
            if (msg.isJsonArray) msg.asJsonArray.joinToString("\n") { it.asString }
            else msg.asString
        }.getOrNull()
        return parsed ?: "Request failed (HTTP ${res.code()})"
    }
}

object ApiClient {
    /** Set in app/build.gradle.kts (API_BASE_URL). Emulator: http://10.0.2.2:3001/ */
    val BASE_URL: String = BuildConfig.API_BASE_URL
    private const val PREFS_NAME = "pinjambang_prefs"
    private const val KEY_TOKEN = "jwt_token"

    @Volatile
    var authToken: String? = null

    private var appContext: Context? = null

    /** Called once from PinjamBangApp.onCreate. */
    fun init(context: Context) {
        appContext = context.applicationContext
        loadToken(context)
    }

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

    fun isLoggedIn(): Boolean = !authToken.isNullOrBlank()

    /** Logs out locally and returns to the welcome screen, clearing the back stack. */
    fun logout(context: Context, sessionExpired: Boolean = false) {
        saveToken(context, null)
        context.startActivity(
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                putExtra(MainActivity.EXTRA_SESSION_EXPIRED, sessionExpired)
            }
        )
    }

    @Volatile
    private var expiring = false

    internal fun expireSession() {
        val ctx = appContext ?: return
        if (expiring || authToken == null) return
        expiring = true
        Handler(Looper.getMainLooper()).post {
            logout(ctx, sessionExpired = true)
            expiring = false
        }
    }

    /** Turns a stored image_url ("/uploads/x.jpg" or a full URL) into a loadable URL. */
    fun imageUrl(path: String?): String? = when {
        path.isNullOrBlank() -> null
        path.startsWith("http://") || path.startsWith("https://") -> path
        path.startsWith("/") -> BASE_URL.trimEnd('/') + path
        else -> null
    }

    private val authInterceptor = Interceptor { chain ->
        val builder = chain.request().newBuilder()
        authToken?.takeIf { it.isNotBlank() }?.let {
            builder.addHeader("Authorization", "Bearer $it")
        }
        chain.proceed(builder.build())
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        // BASIC, not BODY: BODY would log passwords and image bytes.
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
        else HttpLoggingInterceptor.Level.NONE
        redactHeader("Authorization")
    }

    val api: PinjamBangApi by lazy {
        val client = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        val service = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(BackendService::class.java)

        PinjamBangApi(service)
    }
}
