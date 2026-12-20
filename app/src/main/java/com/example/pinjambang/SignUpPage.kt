package com.example.pinjambang

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.AuthRequest
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivitySignupBinding
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.launch

class SignUpPage : AppCompatActivity() {

    private lateinit var binding: ActivitySignupBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySignupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnSignUpSubmit.setOnClickListener { submit() }
        binding.tvGoLogin.setOnClickListener {
            startActivity(Intent(this, LoginPage::class.java))
            finish()
        }
    }

    private fun submit() {
        val studentId = binding.etSignUpStudentId.text.toString().trim()
        val name = binding.etSignUpName.text.toString().trim()
        val email = binding.etSignUpEmail.text.toString().trim()
        val password = binding.etSignUpPassword.text.toString()

        when {
            studentId.isEmpty() -> return fieldError(binding.etSignUpStudentId, "Enter your student ID")
            name.isEmpty() -> return fieldError(binding.etSignUpName, "Enter your name")
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                return fieldError(binding.etSignUpEmail, "Enter a valid email")
            password.length < 8 -> return fieldError(binding.etSignUpPassword, "At least 8 characters")
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                val res = ApiClient.api.register(
                    AuthRequest(email = email, password = password, studentId = studentId, name = name)
                )
                val token = res.data?.accessToken
                if (res.success && !token.isNullOrBlank()) {
                    // Registering also logs in, so go straight to Home.
                    ApiClient.saveToken(this@SignUpPage, token)
                    toast("Welcome, $name! You got 100 points to start.", long = true)
                    MainActivity.openHome(this@SignUpPage, name)
                    return@launch
                }
                toast(res.message ?: "Sign up failed", long = true)
            } catch (_: Exception) {
                toast(NETWORK_ERROR, long = true)
            }
            setLoading(false)
        }
    }

    private fun fieldError(field: android.widget.EditText, message: String) {
        field.error = message
        field.requestFocus()
    }

    private fun setLoading(loading: Boolean) {
        binding.btnSignUpSubmit.isEnabled = !loading
        binding.btnSignUpSubmit.text = if (loading) "Creating account..." else "Sign Up"
    }
}
