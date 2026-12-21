package com.example.pinjambang.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.widget.ImageView
import android.widget.Toast
import androidx.core.content.ContextCompat
import coil.load
import com.example.pinjambang.R
import com.example.pinjambang.data.model.BorrowStatus
import com.example.pinjambang.data.remote.ApiClient
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object Categories {
    data class Category(val name: String, val emoji: String)

    val ALL = listOf(
        Category("Academic", "📚"),
        Category("Electronics", "📱"),
        Category("Sports", "⚽"),
        Category("Utensils", "🍴"),
        Category("Household", "🏠"),
        Category("Other", "📦")
    )

    val names: List<String> get() = ALL.map { it.name }

    fun emojiFor(category: String?): String =
        ALL.firstOrNull { it.name.equals(category, ignoreCase = true) }?.emoji ?: "📦"
}

object Format {
    private val number = NumberFormat.getIntegerInstance(Locale.US)

    fun points(value: Int): String = "${number.format(value)} pts"

    fun date(iso: String?): String {
        if (iso.isNullOrBlank()) return "-"
        return runCatching {
            val utc = TimeZone.getTimeZone("UTC")
            val isTimestamp = iso.length > 10 && iso[10] == 'T' && !iso.startsWith(iso.take(10) + "T00:00:00.000Z")
            val parsed = if (isTimestamp) {
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = utc }.parse(iso.take(19))!!
            } else {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }.parse(iso.take(10))!!
            }
            SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).apply {
                if (!isTimestamp) timeZone = utc
            }.format(parsed)
        }.getOrDefault(iso)
    }

    fun days(from: String?, to: String?): String {
        val n = runCatching {
            val f = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            val ms = f.parse(to!!.take(10))!!.time - f.parse(from!!.take(10))!!.time
            maxOf(1L, ms / 86_400_000L)
        }.getOrDefault(1L)
        return if (n == 1L) "1 day" else "$n days"
    }
}


object BorrowUi {
    data class Tag(
        val label: String,
        val background: Int,
        val text: Int
    )

    fun tag(status: String, asOwner: Boolean): Tag =
        when (status) {

            BorrowStatus.PENDING ->
                Tag(
                    "Pending",
                    0xFFFFE9D2.toInt(),
                    0xFFC96A10.toInt()
                )

            BorrowStatus.APPROVED ->
                Tag(
                    if (asOwner) "Ready to Hand Over" else "Accepted",
                    0xFFD3F2D5.toInt(),
                    0xFF1E7A25.toInt()
                )

            BorrowStatus.HANDED_OVER ->
                Tag(
                    if (asOwner) "Awaiting Receipt" else "Confirm Receipt",
                    0xFFE1E8FF.toInt(),
                    0xFF3456A4.toInt()
                )

            BorrowStatus.RECEIVED ->
                Tag(
                    if (asOwner) "Lent Out" else "Borrowed",
                    0xFFD3F2D5.toInt(),
                    0xFF1E7A25.toInt()
                )

            BorrowStatus.RETURNED ->
                Tag(
                    if (asOwner) "Confirm Return" else "Awaiting Confirmation",
                    0xFFFFE9D2.toInt(),
                    0xFFC96A10.toInt()
                )

            BorrowStatus.COMPLETED ->
                Tag(
                    "Completed",
                    0xFFDDEBFF.toInt(),
                    0xFF2F5FB0.toInt()
                )

            BorrowStatus.REJECTED ->
                Tag(
                    "Rejected",
                    0xFFFADBD8.toInt(),
                    0xFFB03A2E.toInt()
                )

            BorrowStatus.CANCELLED ->
                Tag(
                    "Cancelled",
                    0xFFEEEEEE.toInt(),
                    0xFF6B6661.toInt()
                )

            else ->
                Tag(
                    status,
                    0xFFEEEEEE.toInt(),
                    0xFF6B6661.toInt()
                )
        }

    fun apply(
        view: android.widget.TextView,
        status: String,
        asOwner: Boolean
    ) {
        val t = tag(status, asOwner)

        view.text = t.label

        view.backgroundTintList =
            android.content.res.ColorStateList.valueOf(t.background)

        view.setTextColor(t.text)
    }
}

fun ImageView.loadItemImage(imageUrl: String?, category: String?) {
    val placeholder = EmojiDrawable(context, Categories.emojiFor(category))
    val url = ApiClient.imageUrl(imageUrl)
    if (url == null) {
        setImageDrawable(placeholder)
        return
    }
    load(url) {
        crossfade(true)
        placeholder(placeholder)
        error(placeholder)
    }
}

fun Context.toast(message: String, long: Boolean = false) {
    Toast.makeText(this, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
}

const val NETWORK_ERROR = "Cannot reach the server. Check your connection and try again."

private class EmojiDrawable(context: Context, private val emoji: String) : Drawable() {
    private val bg = Paint().apply { color = ContextCompat.getColor(context, R.color.surface_cream) }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    override fun draw(canvas: Canvas) {
        val b = bounds
        canvas.drawRect(b, bg)
        text.textSize = minOf(b.width(), b.height()) * 0.42f
        val y = b.exactCenterY() - (text.descent() + text.ascent()) / 2
        canvas.drawText(emoji, b.exactCenterX(), y, text)
    }

    override fun setAlpha(alpha: Int) { text.alpha = alpha; bg.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { text.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
