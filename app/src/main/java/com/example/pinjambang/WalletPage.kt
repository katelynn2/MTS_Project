
package com.example.pinjambang

import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.LedgerEntryDto
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityWalletBinding
import com.example.pinjambang.databinding.ItemWalletTransactionBinding
import com.example.pinjambang.ui.Format
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.launch
import kotlin.math.abs

class WalletPage : AppCompatActivity() {

    private lateinit var binding: ActivityWalletBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityWalletBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBackWallet.setOnClickListener {
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        loadWalletData()
    }

    private fun loadWalletData() {
        lifecycleScope.launch {
            try {
                val walletResponse = ApiClient.api.getWallet()

                if (!walletResponse.success || walletResponse.data == null) {
                    toast(walletResponse.message ?: "Failed to load wallet")
                    return@launch
                }

                val wallet = walletResponse.data

                binding.tvWalletBalance.text =
                    Format.points(wallet.availablePoints)

                binding.tvWalletHeld.visibility = View.GONE

                val ledgerResponse = ApiClient.api.getWalletLedger()

                if (ledgerResponse.success) {
                    renderTransactions(
                        ledgerResponse.data.orEmpty()
                    )
                } else {
                    toast(
                        ledgerResponse.message ?: "Failed to load history"
                    )
                }

            } catch (e: Exception) {
                toast(NETWORK_ERROR)
            }
        }
    }

    private fun renderTransactions(entries: List<LedgerEntryDto>) {
        binding.containerTransactions.removeAllViews()

        // Ignore zero-amount entries because they do not change the balance.
        val visible = entries.filter { it.amount != 0 }

        binding.tvWalletEmpty.visibility =
            if (visible.isEmpty()) View.VISIBLE else View.GONE

        for (tx in visible) {
            val row = ItemWalletTransactionBinding.inflate(
                layoutInflater,
                binding.containerTransactions,
                false
            )

            val isDebit = tx.amount < 0

            row.ivTxIcon.setImageResource(
                if (isDebit) {
                    R.drawable.ic_tx_debit
                } else {
                    R.drawable.ic_tx_credit
                }
            )

            row.tvTxAmount.text =
                "${if (isDebit) "-" else "+"} ${Format.points(abs(tx.amount))}"

            row.tvTxAmount.setTextColor(
                Color.parseColor(
                    if (isDebit) "#EB3223" else "#1E9A26"
                )
            )

            row.tvTxLabel.text =
                "${label(tx)} · ${Format.date(tx.createdAt)}"

            binding.containerTransactions.addView(row.root)
        }
    }

    private fun label(tx: LedgerEntryDto): String {
        return when (tx.entryType) {
            "SIGNUP_BONUS" -> "Welcome bonus"

            "HOLD" -> "Points reserved for borrowing"

            "RELEASE" -> "Borrowing reservation released"

            "PAYMENT" -> "Borrowing payment"

            "EARNING" -> "Earned from lending"

            "REDEMPTION" -> tx.description ?: "Reward redemption"

            else -> tx.description ?: tx.entryType
        }
    }
}
