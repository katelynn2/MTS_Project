package com.example.mtslecproject

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class LoginPage: AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        val etUsername = findViewById<EditText>(R.id.etLoginUsername)
        val etPassword = findViewById<EditText>(R.id.etLoginPassword)
        val btnLogin = findViewById<Button>(R.id.btnLoginSubmit)
        val btnGoSignUp = findViewById<Button>(R.id.btnGoSignUp)

        btnLogin.setOnClickListener {
            val username = etUsername.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (username.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Username dan password wajib diisi", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Login berhasil! Halo, $username", Toast.LENGTH_SHORT).show()
                // TODO: Pindah ke halaman Home jika sudah dibuat
                // startActivity(Intent(this, HomePage::class.java))
                // finish()
            }
        }

        btnGoSignUp.setOnClickListener {
            startActivity(Intent(this, SignUpPage::class.java))
        }
    }
}