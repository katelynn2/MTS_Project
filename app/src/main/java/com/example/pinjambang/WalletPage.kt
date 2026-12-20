package com.example.pinjambang

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.LedgerEntryDto
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityWalletBinding
import com.example.pinjambang.databinding.ItemWalletTransactionBinding
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

class WalletPage : AppCompatActivity() {

    private lateinit var binding: ActivityWalletBinding
    private val formatter = NumberFormat.getIntegerInstance(Locale.US)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWalletBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBackWallet.setOnClickListener { finish() }

        loadWalletData()
    }

    private fun loadWalletData() {
        lifecycleScope.launch {
            try {
                val walletResponse = ApiClient.api.getWallet()
                val available = walletResponse.data?.availablePoints ?: 0
                binding.tvWalletBalance.text = "${formatter.format(available)} pts"

                val ledgerResponse = ApiClient.api.getWalletLedger()
                renderTransactions(ledgerResponse.data.orEmpty())
            } catch (_: Exception) {
                Toast.makeText(
                    this@WalletPage,
                    "Failed to load wallet data.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun renderTransactions(entries: List<LedgerEntryDto>) {
        binding.containerTransactions.removeAllViews()
        val inflater = LayoutInflater.from(this)

        for (tx in entries) {
            val rowBinding = ItemWalletTransactionBinding.inflate(
                inflater,
                binding.containerTransactions,
                false
            )
            val isDebit = tx.entryType.contains("HOLD", ignoreCase = true) ||
                    tx.entryType.contains("OUT", ignoreCase = true) ||
                    tx.entryType.contains("DEBIT", ignoreCase = true) ||
                    tx.amount < 0

            val colorHex = if (isDebit) "#EB3223" else "#1E9A26"
            val sign = if (isDebit) "-" else "+"

            rowBinding.ivTxIcon.setImageResource(
                if (isDebit) R.drawable.ic_tx_debit else R.drawable.ic_tx_credit
            )
            rowBinding.tvTxAmount.text = "$sign ${formatter.format(abs(tx.amount))} pts"
            rowBinding.tvTxAmount.setTextColor(Color.parseColor(colorHex))
            rowBinding.tvTxLabel.text = tx.description ?: tx.entryType

            binding.containerTransactions.addView(rowBinding.root)
        }
    }
}