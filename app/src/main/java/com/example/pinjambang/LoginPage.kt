package com.example.pinjambang

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.AuthRequest
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityLoginBinding
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.launch

class LoginPage : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        intent.getStringExtra(EXTRA_EMAIL)?.let { binding.etLoginEmail.setText(it) }

        binding.btnLoginSubmit.setOnClickListener { submit() }
        binding.etLoginPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        binding.btnGoSignUp.setOnClickListener {
            startActivity(Intent(this, SignUpPage::class.java))
            finish()
        }
    }

    private fun submit() {
        val email = binding.etLoginEmail.text.toString().trim()
        val password = binding.etLoginPassword.text.toString()

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etLoginEmail.error = "Enter a valid email"
            binding.etLoginEmail.requestFocus()
            return
        }
        if (password.isEmpty()) {
            binding.etLoginPassword.error = "Enter your password"
            binding.etLoginPassword.requestFocus()
            return
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                val res = ApiClient.api.login(AuthRequest(email = email, password = password))
                val token = res.data?.accessToken
                if (res.success && !token.isNullOrBlank()) {
                    ApiClient.saveToken(this@LoginPage, token)
                    MainActivity.openHome(this@LoginPage, res.data.user?.name)
                    return@launch
                }
                toast(res.message ?: "Login failed")
            } catch (_: Exception) {
                toast(NETWORK_ERROR, long = true)
            }
            setLoading(false)
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnLoginSubmit.isEnabled = !loading
        binding.btnLoginSubmit.text = if (loading) "Logging in..." else "Login"
    }

    companion object {
        const val EXTRA_EMAIL = "extra_email"
    }
}
