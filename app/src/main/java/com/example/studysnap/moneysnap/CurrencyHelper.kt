package com.example.studysnap.moneysnap

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object CurrencyHelper {

    private val formatter: DecimalFormat by lazy {
        val symbols = DecimalFormatSymbols(Locale("id", "ID"))
        symbols.groupingSeparator = '.'
        val df = DecimalFormat("#,###", symbols)
        df
    }

    fun formatRupiah(amount: Int): String {
        return "Rp ${formatter.format(amount)}"
    }

    fun formatRupiah(amount: Long): String {
        return "Rp ${formatter.format(amount)}"
    }
}
