package com.example.pinjambang

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityMainBinding
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.launch

/**
 * Welcome screen and app entry point.
 * Flow: Welcome -> AuthChoicePage -> LoginPage / SignUpPage -> HomePage.
 * With a saved, still-valid token it goes straight to HomePage.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        // System bar insets are handled for every screen in PinjamBangApp.

        binding.btnGetStarted.setOnClickListener {
            startActivity(Intent(this, AuthChoicePage::class.java))
        }

        if (intent.getBooleanExtra(EXTRA_SESSION_EXPIRED, false)) {
            toast("Your session has expired. Please log in again.", long = true)
        }

        if (ApiClient.isLoggedIn()) checkSession()
    }

    /** Hides "Get Started" while the saved token is checked, so the screen does not flash. */
    private fun checkSession() {
        binding.btnGetStarted.visibility = View.INVISIBLE
        lifecycleScope.launch {
            try {
                val me = ApiClient.api.getMe()
                if (me.success && me.data != null) {
                    openHome(this@MainActivity, me.data.name)
                    return@launch
                }
                if (me.httpCode == 401) ApiClient.saveToken(this@MainActivity, null)
            } catch (_: Exception) {
                toast("Cannot reach the server. You can still log in when it is back.")
            }
            binding.btnGetStarted.visibility = View.VISIBLE
        }
    }

    companion object {
        const val EXTRA_SESSION_EXPIRED = "extra_session_expired"

        /** Opens Home as the only screen in the back stack (Back then exits the app). */
        fun openHome(context: Context, userName: String?) {
            context.startActivity(
                Intent(context, HomePage::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    putExtra(HomePage.EXTRA_USER_NAME, userName)
                }
            )
        }
    }
}
