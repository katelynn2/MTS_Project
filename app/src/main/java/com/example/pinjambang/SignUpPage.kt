
package com.example.pinjambang

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.inputmethod.EditorInfo
import android.widget.EditText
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

        binding.btnSignUpSubmit.setOnClickListener {
            submit()
        }

        binding.etSignUpPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else {
                false
            }
        }

        binding.tvGoLogin.setOnClickListener {
            startActivity(Intent(this, LoginPage::class.java))
            finish()
        }
    }

    private fun submit() {
        val username = binding.etSignUpUsername.text.toString().trim()
        val email = binding.etSignUpEmail.text.toString().trim()
        val password = binding.etSignUpPassword.text.toString()

        when {
            !Regex("^[A-Za-z0-9._-]{3,30}$").matches(username) -> {
                fieldError(
                    binding.etSignUpUsername,
                    "Use 3-30 letters, numbers, dots, or underscores"
                )
                return
            }

            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                fieldError(binding.etSignUpEmail, "Enter a valid email")
                return
            }

            password.length < 8 -> {
                fieldError(binding.etSignUpPassword, "At least 8 characters")
                return
            }

            password.length > 72 -> {
                fieldError(binding.etSignUpPassword, "Maximum 72 characters")
                return
            }
        }

        setLoading(true)

        lifecycleScope.launch {
            try {
                val response = ApiClient.api.register(
                    AuthRequest(
                        email = email,
                        password = password,
                        studentId = username,
                        name = username
                    )
                )

                val token = response.data?.accessToken

                if (response.success && !token.isNullOrBlank()) {
                    ApiClient.saveToken(this@SignUpPage, token)

                    toast("Account created successfully.")

                    MainActivity.openHome(
                        this@SignUpPage,
                        response.data.user?.name ?: username
                    )
                    return@launch
                }

                toast(
                    response.message ?: "Sign up failed",
                    long = true
                )

            } catch (_: Exception) {
                toast(NETWORK_ERROR, long = true)
            }

            setLoading(false)
        }
    }

    private fun fieldError(
        field: EditText,
        message: String
    ) {
        field.error = message
        field.requestFocus()
    }

    private fun setLoading(loading: Boolean) {
        binding.btnSignUpSubmit.isEnabled = !loading
        binding.btnSignUpSubmit.text =
            if (loading) "Creating account..." else "Sign up"
        binding.btnSignUpSubmit.alpha =
            if (loading) 0.6f else 1f
    }
}
