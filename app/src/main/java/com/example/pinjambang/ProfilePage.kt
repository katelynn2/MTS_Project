package com.example.pinjambang

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityProfileBinding
import com.example.pinjambang.ui.Format
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.launch

class ProfilePage : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        BottomNavHelper.setup(this, binding.bottomNavProfile, NavTab.PROFILE)
        binding.btnProfileWallet.setOnClickListener {
            startActivity(Intent(this, WalletPage::class.java))
        }
        binding.btnProfileLogout.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Log out?")
                .setMessage("You will need to log in again to borrow or lend.")
                .setNegativeButton("Back", null)
                .setPositiveButton("Log out") { _, _ -> ApiClient.logout(this) }
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            try {
                val res = ApiClient.api.getMe()
                val me = res.data
                if (!res.success || me == null) {
                    toast(res.message ?: "Failed to load profile")
                    return@launch
                }
                binding.tvProfileInitial.text = me.name.trim().take(1).uppercase()
                binding.tvProfileName.text = me.name
                binding.tvProfileStudentId.text = "Student ID ${me.studentId ?: "-"}"
                binding.tvProfileEmail.text = me.email
                binding.tvProfileAvailable.text = Format.points(me.wallet?.availablePoints ?: 0)
                binding.tvProfileHeld.text = Format.points(me.wallet?.heldPoints ?: 0)
            } catch (_: Exception) {
                toast(NETWORK_ERROR)
            }
        }
    }
}
