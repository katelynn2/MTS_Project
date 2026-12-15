package com.example.mtslecproject

import android.content.Intent
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class AuthChoicePage: AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_auth_choice)

        val btnToLogin = findViewById<Button>(R.id.btnToLogin)
        val btnToSignUp = findViewById<Button>(R.id.btnToSignUp)

        btnToLogin.setOnClickListener {
            startActivity(Intent(this, LoginPage::class.java))
        }

        btnToSignUp.setOnClickListener {
            startActivity(Intent(this, SignUpActivity::class.java))
        }
    }
}