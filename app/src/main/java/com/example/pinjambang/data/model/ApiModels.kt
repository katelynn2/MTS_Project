package com.example.pinjambang.data.model

import com.google.gson.annotations.SerializedName

/**
 * What every screen receives from [com.example.pinjambang.data.remote.PinjamBangApi].
 * The backend itself returns plain JSON; ApiClient wraps it so that
 * HTTP errors arrive as success = false with the server's message.
 */
data class ApiResponse<T>(
    val success: Boolean,
    val message: String? = null,
    val data: T? = null,
    val httpCode: Int? = null
)

/** Screen-facing login/register input; mapped to the backend body in ApiClient. */
data class AuthRequest(
    val email: String,
    val password: String,
    val studentId: String? = null,
    val name: String? = null
)

data class AuthData(
    @SerializedName("access_token") val accessToken: String? = null,
    val user: UserDto? = null
) {
    val token: String? get() = accessToken
}

data class UserDto(
    @SerializedName("user_id") val id: Int,
    @SerializedName("student_id") val studentId: String? = null,
    @SerializedName("student_name") val name: String,
    @SerializedName("student_email") val email: String,
    val wallet: WalletDto? = null
)

data class OwnerDto(
    @SerializedName("user_id") val id: Int,
    @SerializedName("student_name") val name: String? = null
)

data class ItemDto(
    @SerializedName("item_id") val id: Int,
    @SerializedName("owner_id") val ownerId: Int? = null,
    val owner: OwnerDto? = null,
    val name: String,
    val category: String? = null,
    val description: String? = null,
    val condition: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    val points: Int,
    val location: String? = null,
    val status: String
) {
    /** Owner's name when the backend sent it, else a generic label. */
    val ownerLabel: String
        get() = owner?.name ?: ownerId?.let { "User #$it" } ?: "Campus Owner"
}

data class CreateItemRequest(
    val name: String,
    val category: String,
    val description: String,
    val condition: String = "Good",
    val points: Int,
    val location: String = "Campus",
    @SerializedName("image_url") val imageUrl: String? = null
)

/** PATCH /items/:id body; null fields are left out by Gson and stay unchanged. */
data class UpdateItemRequest(
    val name: String? = null,
    val category: String? = null,
    val description: String? = null,
    val condition: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    val points: Int? = null,
    val location: String? = null,
    val status: String? = null
)

/** Screen-facing borrow input. Points are set by the backend from the item. */
data class CreateBorrowRequest(
    val itemId: Int,
    val borrowDate: String,
    val returnDate: String,
    val points: Int,
    val note: String
)

/** A borrow request, as GET /borrowings returns it. */
data class TransactionDto(
    @SerializedName("borrowing_transactions_id") val id: Int,
    @SerializedName("item_id") val itemId: Int,
    @SerializedName("owner_id") val ownerId: Int,
    @SerializedName("borrower_id") val borrowerId: Int,
    val points: Int,
    val status: String,
    @SerializedName("borrow_date") val borrowDate: String? = null,
    @SerializedName("return_date") val returnDate: String? = null,
    val note: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    val item: ItemSummaryDto? = null,
    val borrower: OwnerDto? = null,
    val owner: OwnerDto? = null
) {
    val itemName: String? get() = item?.name
}

data class ItemSummaryDto(
    @SerializedName("item_id") val id: Int,
    val name: String,
    val category: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    val status: String? = null,
    val location: String? = null
)

object BorrowStatus {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val HANDED_OVER = "HANDED_OVER"
    const val RECEIVED = "RECEIVED"
    const val RETURNED = "RETURNED"
    const val REJECTED = "REJECTED"
    const val CANCELLED = "CANCELLED"
    const val COMPLETED = "COMPLETED"
}

object ItemStatus {
    const val AVAILABLE = "AVAILABLE"
    const val BORROWED = "BORROWED"
    const val UNAVAILABLE = "UNAVAILABLE"
}

data class UploadResult(val url: String)

data class WalletDto(
    @SerializedName("available_points")
    val availablePoints: Int = 0,

    @SerializedName("held_points")
    val heldPoints: Int = 0,

    @SerializedName("committed_points")
    val committedPoints: Int = 0,

    @SerializedName("spendable_points")
    val spendablePoints: Int = 0
)

data class LedgerEntryDto(
    val id: Int,
    @SerializedName("entry_type") val entryType: String,
    val amount: Int,
    val description: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
)

// ---- Wire formats used only inside ApiClient ----

data class LoginBody(
    @SerializedName("student_email") val email: String,
    val password: String
)

data class RegisterBody(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("student_name") val name: String,
    @SerializedName("student_email") val email: String,
    val password: String
)

data class BorrowBody(
    @SerializedName("item_id") val itemId: Int,
    @SerializedName("borrow_date") val borrowDate: String,
    @SerializedName("return_date") val returnDate: String,
    val note: String?
)

/** Paginated list response: { data, meta }. */
data class Page<T>(
    val data: List<T>,
    val meta: PageMeta
)

data class PageMeta(
    val page: Int,
    val limit: Int,
    val total: Int,
    val totalPages: Int
)
