package com.example.pinjambang

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.AuthRequest
import com.example.pinjambang.data.remote.ApiClient
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val existingToken = ApiClient.loadToken(this)
        if (!existingToken.isNullOrBlank()) {
            checkSessionAndGoHome()
        }
    }

    private fun checkSessionAndGoHome() {
        lifecycleScope.launch {
            try {
                val meRes = ApiClient.api.getMe()
                if (meRes.success && meRes.data != null) {
                    openHome(userName = meRes.data.name)
                } else {
                    ApiClient.saveToken(this@MainActivity, null)
                }
            } catch (_: Exception) {
                // Tetap di MainActivity kalau token expired atau server belum aktif
            }
        }
    }

    fun loginWithCredentials(email: String, password: String) {
        lifecycleScope.launch {
            try {
                val res = ApiClient.api.login(AuthRequest(email = email, password = password))
                val token = res.data?.accessToken ?: res.data?.token
                if (res.success && !token.isNullOrBlank()) {
                    ApiClient.saveToken(this@MainActivity, token)
                    val meName = runCatching { ApiClient.api.getMe().data?.name }.getOrNull()
                    openHome(userName = meName ?: email.substringBefore("@"))
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        res.message ?: "Login failed.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (_: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    "Network error while logging in.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun registerAccount(studentId: String, name: String, email: String, password: String) {
        lifecycleScope.launch {
            try {
                val res = ApiClient.api.register(
                    AuthRequest(
                        studentId = studentId,
                        name = name,
                        email = email,
                        password = password
                    )
                )
                val token = res.data?.accessToken ?: res.data?.token
                if (res.success) {
                    if (!token.isNullOrBlank()) {
                        ApiClient.saveToken(this@MainActivity, token)
                        openHome(userName = name)
                    } else {
                        loginWithCredentials(email, password)
                    }
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        res.message ?: "Register failed.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (_: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    "Network error while registering.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun openHome(userName: String) {
        startActivity(
            Intent(this, HomePage::class.java).apply {
                putExtra(HomePage.EXTRA_USER_NAME, userName)
            }
        )
        finish()
    }
}