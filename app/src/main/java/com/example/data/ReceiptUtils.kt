package com.example.data

import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object FormatUtils {
    private val moneyFormat = DecimalFormat("#,##0.00")
    private val qtyFormat = DecimalFormat("#,##0.##")
    private val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    private val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
    private val receiptNumberFormat = SimpleDateFormat("yyMMdd", Locale.getDefault())

    private fun formatPrefix(symbol: String): String {
        val clean = symbol.trim().ifBlank { GroceryDefaults.DEFAULT_CURRENCY_SYMBOL }
        val lastChar = clean.last()
        return if (lastChar.isLetter() || lastChar == '.') "$clean " else clean
    }

    fun money(amount: Double, symbol: String = GroceryDefaults.DEFAULT_CURRENCY_SYMBOL): String {
        val sign = if (amount < -0.005) "-" else ""
        return "$sign${formatPrefix(symbol)}${moneyFormat.format(abs(amount))}"
    }

    fun compactMoney(amount: Double, symbol: String = GroceryDefaults.DEFAULT_CURRENCY_SYMBOL): String {
        val sign = if (amount < -0.005) "-" else ""
        val prefix = formatPrefix(symbol)
        val value = abs(amount)
        return when {
            value >= 1_000_000 -> "$sign$prefix${DecimalFormat("0.0").format(value / 1_000_000)}M"
            value >= 10_000 -> "$sign$prefix${DecimalFormat("0.0").format(value / 1_000)}K"
            else -> "$sign$prefix${moneyFormat.format(value)}"
        }
    }

    fun qty(quantity: Double): String = qtyFormat.format(quantity)

    fun date(epochMs: Long): String =
        if (epochMs <= 0L) "—" else dateFormat.format(Date(epochMs))

    fun dateTime(epochMs: Long): String =
        if (epochMs <= 0L) "—" else dateTimeFormat.format(Date(epochMs))

    fun time(epochMs: Long): String =
        if (epochMs <= 0L) "—" else timeFormat.format(Date(epochMs))

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    fun generateReceiptNumber(existingCount: Int): String {
        val datePart = receiptNumberFormat.format(Date())
        val seq = (existingCount + 1).toString().padStart(4, '0')
        return "GM-$datePart-$seq"
    }

    fun filterStartEpochMs(filter: DateFilter): Long {
        val cal = Calendar.getInstance()
        return when (filter) {
            DateFilter.DAILY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            DateFilter.WEEKLY -> {
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            DateFilter.MONTHLY -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            DateFilter.ALL -> 0L
        }
    }

    fun isToday(epochMs: Long): Boolean = epochMs >= filterStartEpochMs(DateFilter.DAILY)
}

object ReceiptUtils {
    fun buildPlainTextReceipt(sale: Sale, profile: ShopProfile): String {
        val sym = profile.currencySymbol
        return buildString {
            appendLine("================================")
            appendLine(profile.shopName.uppercase(Locale.getDefault()))
            profile.address?.takeIf { it.isNotBlank() }?.let { appendLine(it) }
            profile.phone?.takeIf { it.isNotBlank() }?.let { appendLine("Tel: $it") }
            appendLine("================================")
            appendLine("Receipt: ${sale.receiptNumber}")
            appendLine("Date:    ${FormatUtils.dateTime(sale.saleDateEpochMs)}")
            sale.customerName?.takeIf { it.isNotBlank() }?.let {
                appendLine("Customer: $it")
            }
            appendLine("Payment: ${sale.paymentMethodEnum.label}")
            appendLine("--------------------------------")
            sale.items.forEach { item ->
                appendLine(item.productName)
                appendLine(
                    "  ${FormatUtils.qty(item.quantity)} ${item.unit} x ${
                        FormatUtils.money(item.unitPrice, sym)
                    }  =  ${FormatUtils.money(item.lineTotal, sym)}"
                )
            }
            appendLine("--------------------------------")
            appendLine("Subtotal:   ${FormatUtils.money(sale.subtotal, sym)}")
            if (sale.discountAmount > 0.005) {
                appendLine("Discount:  -${FormatUtils.money(sale.discountAmount, sym)}")
            }
            if (sale.taxAmount > 0.005) {
                appendLine("Tax:        ${FormatUtils.money(sale.taxAmount, sym)}")
            }
            appendLine("TOTAL:      ${FormatUtils.money(sale.totalAmount, sym)}")
            appendLine("Paid:       ${FormatUtils.money(sale.amountPaid, sym)}")
            if (sale.balanceDue > 0.005) {
                appendLine("Balance Due:${FormatUtils.money(sale.balanceDue, sym)}")
            } else if (sale.amountPaid > sale.totalAmount + 0.005) {
                appendLine("Change:     ${FormatUtils.money(sale.amountPaid - sale.totalAmount, sym)}")
            }
            appendLine("================================")
            profile.receiptFooter?.takeIf { it.isNotBlank() }?.let { appendLine(it) }
        }
    }

    private fun escapeHtml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")

    fun buildHtmlReceipt(sale: Sale, profile: ShopProfile): String {
        val sym = profile.currencySymbol
        val rows = sale.items.joinToString("\n") { item ->
            """
            <tr>
              <td style="padding:6px 0;border-bottom:1px dashed #ddd;">
                <strong>${escapeHtml(item.productName)}</strong><br/>
                <span style="color:#555;font-size:11px;">${escapeHtml(FormatUtils.qty(item.quantity))} ${escapeHtml(item.unit)} &times; ${escapeHtml(FormatUtils.money(item.unitPrice, sym))}</span>
              </td>
              <td style="text-align:right;padding:6px 0;border-bottom:1px dashed #ddd;vertical-align:top;">
                ${escapeHtml(FormatUtils.money(item.lineTotal, sym))}
              </td>
            </tr>
            """.trimIndent()
        }
        val customerBlock = sale.customerName?.takeIf { it.isNotBlank() }?.let {
            "<div>Customer: ${escapeHtml(it)}</div>"
        } ?: ""
        val discountRow = if (sale.discountAmount > 0.005) {
            "<tr><td>Discount</td><td style='text-align:right;'>-${escapeHtml(FormatUtils.money(sale.discountAmount, sym))}</td></tr>"
        } else ""
        val taxRow = if (sale.taxAmount > 0.005) {
            "<tr><td>Tax</td><td style='text-align:right;'>${escapeHtml(FormatUtils.money(sale.taxAmount, sym))}</td></tr>"
        } else ""
        val balanceRow = if (sale.balanceDue > 0.005) {
            "<tr><td><strong>Balance Due</strong></td><td style='text-align:right;'><strong>${escapeHtml(FormatUtils.money(sale.balanceDue, sym))}</strong></td></tr>"
        } else ""

        return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8"/>
          <style>
            body { font-family: monospace; color: #1a1f1d; max-width: 340px; margin: 16px auto; font-size: 13px; }
            .center { text-align: center; }
            .divider { border-top: 2px solid #0f5c4d; margin: 10px 0; }
            table { width: 100%; border-collapse: collapse; }
            .total { font-size: 16px; font-weight: bold; color: #0f5c4d; }
          </style>
        </head>
        <body>
          <div class="center">
            <h2 style="margin:0;color:#0f5c4d;">${escapeHtml(profile.shopName)}</h2>
            ${profile.address?.takeIf { it.isNotBlank() }?.let { "<div>${escapeHtml(it)}</div>" } ?: ""}
            ${profile.phone?.takeIf { it.isNotBlank() }?.let { "<div>Tel: ${escapeHtml(it)}</div>" } ?: ""}
          </div>
          <div class="divider"></div>
          <div>Receipt: <strong>${escapeHtml(sale.receiptNumber)}</strong></div>
          <div>Date: ${escapeHtml(FormatUtils.dateTime(sale.saleDateEpochMs))}</div>
          <div>Payment: ${escapeHtml(sale.paymentMethodEnum.label)}</div>
          $customerBlock
          <div class="divider"></div>
          <table>$rows</table>
          <table style="margin-top:10px;">
            <tr><td>Subtotal</td><td style="text-align:right;">${escapeHtml(FormatUtils.money(sale.subtotal, sym))}</td></tr>
            $discountRow
            $taxRow
            <tr class="total"><td style="padding-top:6px;">TOTAL</td><td style="text-align:right;padding-top:6px;">${escapeHtml(FormatUtils.money(sale.totalAmount, sym))}</td></tr>
            <tr><td>Amount Paid</td><td style="text-align:right;">${escapeHtml(FormatUtils.money(sale.amountPaid, sym))}</td></tr>
            $balanceRow
          </table>
          <div class="divider"></div>
          <div class="center" style="color:#555;font-size:12px;">
            ${escapeHtml(profile.receiptFooter ?: "Thank you for shopping with us!")}
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    fun shareText(context: Context, title: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(sendIntent, title))
    }

    fun printHtmlReceipt(context: Context, sale: Sale, profile: ShopProfile) {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                if (printManager != null && view != null) {
                    val jobName = "Receipt_${sale.receiptNumber}"
                    val adapter = view.createPrintDocumentAdapter(jobName)
                    printManager.print(jobName, adapter, PrintAttributes.Builder().build())
                }
            }
        }
        val html = buildHtmlReceipt(sale, profile)
        webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
    }
}
