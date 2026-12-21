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

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnGetStarted.setOnClickListener {
            startActivity(Intent(this, LoginPage::class.java))
        }

        binding.tvWelcomeLogin.setOnClickListener {
            startActivity(Intent(this, LoginPage::class.java))
        }

        if (intent.getBooleanExtra(EXTRA_SESSION_EXPIRED, false)) {
            toast("Your session has expired. Please log in again.", long = true)
        }

        if (ApiClient.isLoggedIn()) {
            checkSession()
        }
    }

    private fun checkSession() {
        binding.btnGetStarted.visibility = View.INVISIBLE
        binding.tvWelcomeLogin.visibility = View.INVISIBLE

        lifecycleScope.launch {
            try {
                val response = ApiClient.api.getMe()

                if (response.success && response.data != null) {
                    openHome(this@MainActivity, response.data.name)
                    return@launch
                }

                if (response.httpCode == 401) {
                    ApiClient.saveToken(this@MainActivity, null)
                }
            } catch (_: Exception) {
                toast("Cannot connect to server. Please try again.")
            }

            binding.btnGetStarted.visibility = View.VISIBLE
            binding.tvWelcomeLogin.visibility = View.VISIBLE
        }
    }

    companion object {
        const val EXTRA_SESSION_EXPIRED = "extra_session_expired"

        fun openHome(context: Context, userName: String?) {
            context.startActivity(
                Intent(context, HomePage::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TASK
                    )
                    putExtra(HomePage.EXTRA_USER_NAME, userName)
                }
            )
        }
    }
}
