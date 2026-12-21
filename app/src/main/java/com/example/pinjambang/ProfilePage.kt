
package com.example.pinjambang

import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityProfileBinding
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.launch

class ProfilePage : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        BottomNavHelper.setup(
            this,
            binding.bottomNavProfile,
            NavTab.PROFILE
        )

        binding.rowProfileWallet.setOnClickListener {
            startActivity(
                android.content.Intent(
                    this,
                    WalletPage::class.java
                )
            )
        }

        binding.rowProfileSwitch.setOnClickListener {
            confirmLogout(
                "Switch account?",
                "You will be signed out and can log in with another account.",
                "Switch account"
            )
        }

        binding.btnProfileLogout.setOnClickListener {
            confirmLogout(
                "Log out?",
                "Are you sure you want to log out?",
                "Log out"
            )
        }
    }

    override fun onResume() {
        super.onResume()
        loadProfile()
    }

    private fun loadProfile() {
        lifecycleScope.launch {
            try {
                val response = ApiClient.api.getMe()
                val me = response.data

                if (!response.success || me == null) {
                    toast(response.message ?: "Failed to load profile")
                    return@launch
                }

                binding.tvProfileName.text = me.name
                binding.tvProfileStudentId.text =
                    "Student ID ${me.studentId ?: "-"}"
                binding.tvProfileEmail.text = me.email

            } catch (e: Exception) {
                toast(NETWORK_ERROR)
            }
        }
    }

    private fun confirmLogout(
        title: String,
        message: String,
        positiveText: String
    ) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton("Cancel", null)
            .setPositiveButton(positiveText) { _, _ ->
                ApiClient.logout(this)
            }
            .show()
    }
}
