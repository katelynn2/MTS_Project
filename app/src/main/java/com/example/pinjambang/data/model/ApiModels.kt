package com.example.pinjambang.data.model

data class ApiResponse<T>(
    val success: Boolean,
    val message: String? = null,
    val data: T? = null
)

data class AuthRequest(
    val email: String,
    val password: String,
    val studentId: String? = null,
    val name: String? = null
)

data class AuthData(
    val accessToken: String? = null,
    val token: String? = null
)

data class UserDto(
    val id: Int,
    val studentId: String? = null,
    val name: String,
    val email: String
)

data class ItemDto(
    val id: Int,
    val ownerId: Int? = null,
    val name: String,
    val category: String? = null,
    val description: String? = null,
    val condition: String? = null,
    val imageUrl: String? = null,
    val points: Int,
    val location: String? = null,
    val status: String
)

data class CreateItemRequest(
    val name: String,
    val category: String,
    val description: String,
    val condition: String = "Good",
    val points: Int,
    val location: String = "Campus"
)

data class CreateBorrowRequest(
    val itemId: Int,
    val borrowDate: String,
    val returnDate: String,
    val points: Int,
    val note: String
)

data class TransactionDto(
    val id: Int,
    val itemId: Int,
    val itemName: String? = null,
    val ownerId: Int,
    val borrowerId: Int,
    val points: Int,
    val status: String
)

data class WalletDto(
    val availablePoints: Int = 0,
    val heldPoints: Int = 0
)

data class LedgerEntryDto(
    val id: Int,
    val entryType: String,
    val amount: Int,
    val description: String? = null,
    val createdAt: String? = null
)