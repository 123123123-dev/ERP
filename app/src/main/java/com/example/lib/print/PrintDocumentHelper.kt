package com.example.lib.print

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.lib.math.InventoryScienceEngine
import com.example.types.CurrencyCode
import com.example.types.Invoice
import com.example.types.PayrollSlip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PrintDocumentHelper {

    fun printHtmlDocument(context: Context, jobName: String, htmlContent: String, isThermal80mm: Boolean = false) {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val adapter = view.createPrintDocumentAdapter(jobName)
                val attributes = PrintAttributes.Builder()
                    .setMediaSize(
                        if (isThermal80mm) PrintAttributes.MediaSize.ISO_A6 else PrintAttributes.MediaSize.ISO_A4
                    )
                    .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
                    .build()
                printManager.print(jobName, adapter, attributes)
            }
        }
        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
    }

    fun buildThermalReceiptHtml(
        invoice: Invoice,
        companyName: String,
        branchName: String,
        currency: CurrencyCode
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US)
            .format(invoice.createdAt?.toDate() ?: Date())
        val rows = invoice.items.joinToString("") { item ->
            """
            <tr>
              <td>${escapeHtml(item.name)}<br><small>${item.quantity} x ${InventoryScienceEngine.formatMoney(item.unitPrice, currency)}</small></td>
              <td style="text-align:right">${InventoryScienceEngine.formatMoney(item.lineTotal, currency)}</td>
            </tr>
            """.trimIndent()
        }
        return """
        <html><head><style>
          @page { size: 80mm auto; margin: 4mm; }
          body { font-family: monospace; width: 72mm; margin: 0 auto; font-size: 11px; color: #111; }
          h2, p { margin: 2px 0; text-align: center; }
          hr { border: none; border-top: 1px dashed #333; margin: 6px 0; }
          table { width: 100%; border-collapse: collapse; }
          td { padding: 3px 0; vertical-align: top; }
          .tot td { font-weight: bold; font-size: 13px; }
        </style></head><body>
          <h2>${escapeHtml(companyName)}</h2>
          <p>${escapeHtml(branchName)}</p>
          <p>Receipt: ${escapeHtml(invoice.invoiceNumber)}</p>
          <p>$dateStr</p>
          <hr>
          <p style="text-align:left">Customer: ${escapeHtml(invoice.customerName)}</p>
          <hr>
          <table>$rows</table>
          <hr>
          <table>
            <tr><td>Subtotal</td><td style="text-align:right">${InventoryScienceEngine.formatMoney(invoice.subtotal, currency)}</td></tr>
            <tr><td>Discount</td><td style="text-align:right">-${InventoryScienceEngine.formatMoney(invoice.discountAmount, currency)}</td></tr>
            <tr><td>Tax (${invoice.taxRate}%)</td><td style="text-align:right">${InventoryScienceEngine.formatMoney(invoice.taxAmount, currency)}</td></tr>
            <tr class="tot"><td>TOTAL</td><td style="text-align:right">${InventoryScienceEngine.formatMoney(invoice.totalAmount, currency)}</td></tr>
            <tr><td>Paid (${invoice.paymentMethod})</td><td style="text-align:right">${InventoryScienceEngine.formatMoney(invoice.paidAmount, currency)}</td></tr>
          </table>
          <hr>
          <p>Thank you for your business!</p>
        </body></html>
        """.trimIndent()
    }

    fun buildA4InvoiceHtml(
        invoice: Invoice,
        companyName: String,
        tagline: String,
        branchName: String,
        currency: CurrencyCode
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US)
            .format(invoice.createdAt?.toDate() ?: Date())
        val rows = invoice.items.joinToString("") { item ->
            """
            <tr>
              <td>${escapeHtml(item.sku)}</td>
              <td>${escapeHtml(item.name)}</td>
              <td style="text-align:right">${item.quantity}</td>
              <td style="text-align:right">${InventoryScienceEngine.formatMoney(item.unitPrice, currency)}</td>
              <td style="text-align:right">${InventoryScienceEngine.formatMoney(item.lineTotal, currency)}</td>
            </tr>
            """.trimIndent()
        }
        val balanceDue = (invoice.totalAmount - invoice.paidAmount).coerceAtLeast(0.0)
        return """
        <html><head><style>
          @page { size: A4; margin: 16mm; }
          body { font-family: sans-serif; color: #0f172a; font-size: 12px; }
          .header { display: flex; justify-content: space-between; border-bottom: 2px solid #10b981; padding-bottom: 12px; margin-bottom: 18px; }
          h1 { margin: 0; font-size: 22px; color: #0f172a; }
          table { width: 100%; border-collapse: collapse; margin-top: 12px; }
          th { background: #0f172a; color: #fff; text-align: left; padding: 8px; }
          td { border-bottom: 1px solid #e2e8f0; padding: 8px; }
          .summary { width: 280px; margin-left: auto; margin-top: 16px; }
          .badge { display: inline-block; padding: 4px 10px; background: #d1fae5; color: #065f46; border-radius: 4px; font-weight: bold; }
        </style></head><body>
          <div class="header">
            <div>
              <h1>${escapeHtml(companyName)}</h1>
              <div>${escapeHtml(tagline)}</div>
              <div>Branch: ${escapeHtml(branchName)}</div>
            </div>
            <div style="text-align:right">
              <div style="font-size:18px;font-weight:bold">TAX INVOICE</div>
              <div>#${escapeHtml(invoice.invoiceNumber)}</div>
              <div>Date: $dateStr</div>
              <div class="badge">${escapeHtml(invoice.status)}</div>
            </div>
          </div>
          <div><strong>Bill To:</strong> ${escapeHtml(invoice.customerName)} (${escapeHtml(invoice.customerPhone)})</div>
          <table>
            <thead><tr><th>SKU</th><th>Item</th><th style="text-align:right">Qty</th><th style="text-align:right">Unit Price</th><th style="text-align:right">Total</th></tr></thead>
            <tbody>$rows</tbody>
          </table>
          <table class="summary">
            <tr><td>Subtotal</td><td style="text-align:right">${InventoryScienceEngine.formatMoney(invoice.subtotal, currency)}</td></tr>
            <tr><td>Discount</td><td style="text-align:right">-${InventoryScienceEngine.formatMoney(invoice.discountAmount, currency)}</td></tr>
            <tr><td>GST/FBR Tax (${invoice.taxRate}%)</td><td style="text-align:right">${InventoryScienceEngine.formatMoney(invoice.taxAmount, currency)}</td></tr>
            <tr><td><strong>Grand Total</strong></td><td style="text-align:right"><strong>${InventoryScienceEngine.formatMoney(invoice.totalAmount, currency)}</strong></td></tr>
            <tr><td>Amount Paid</td><td style="text-align:right">${InventoryScienceEngine.formatMoney(invoice.paidAmount, currency)}</td></tr>
            <tr><td><strong>Balance Due</strong></td><td style="text-align:right"><strong>${InventoryScienceEngine.formatMoney(balanceDue, currency)}</strong></td></tr>
          </table>
        </body></html>
        """.trimIndent()
    }

    fun buildPayrollSlipHtml(
        slip: PayrollSlip,
        companyName: String,
        currency: CurrencyCode
    ): String {
        return """
        <html><head><style>
          @page { size: A4; margin: 18mm; }
          body { font-family: sans-serif; color: #0f172a; font-size: 13px; }
          h1 { color: #0f172a; border-bottom: 2px solid #10b981; padding-bottom: 8px; }
          table { width: 100%; border-collapse: collapse; margin-top: 16px; }
          td { padding: 8px; border-bottom: 1px solid #cbd5e1; }
        </style></head><body>
          <h1>${escapeHtml(companyName)} — Salary Slip</h1>
          <p><strong>Slip #:</strong> ${escapeHtml(slip.slipNumber)} | <strong>Period:</strong> ${escapeHtml(slip.periodLabel)}</p>
          <p><strong>Employee:</strong> ${escapeHtml(slip.staffName)} (${escapeHtml(slip.staffRole)})</p>
          <table>
            <tr><td>Base Salary</td><td style="text-align:right">${InventoryScienceEngine.formatMoney(slip.baseSalary, currency)}</td></tr>
            <tr><td>Sales Volume Attributed</td><td style="text-align:right">${InventoryScienceEngine.formatMoney(slip.salesVolume, currency)}</td></tr>
            <tr><td>Commission Earned</td><td style="text-align:right">${InventoryScienceEngine.formatMoney(slip.commissionAmount, currency)}</td></tr>
            <tr><td>Deductions</td><td style="text-align:right">-${InventoryScienceEngine.formatMoney(slip.deductions, currency)}</td></tr>
            <tr><td><strong>Net Pay (${escapeHtml(slip.status)})</strong></td><td style="text-align:right"><strong>${InventoryScienceEngine.formatMoney(slip.netPay, currency)}</strong></td></tr>
          </table>
        </body></html>
        """.trimIndent()
    }

    fun buildWhatsAppReminderMessage(
        invoice: Invoice,
        companyName: String,
        currency: CurrencyCode
    ): String {
        val balanceDue = (invoice.totalAmount - invoice.paidAmount).coerceAtLeast(0.0)
        val formattedDue = InventoryScienceEngine.formatMoney(balanceDue, currency)
        return "Hello ${invoice.customerName}, this is a gentle reminder from $companyName regarding Invoice ${invoice.invoiceNumber}. Outstanding balance: $formattedDue (Status: ${invoice.status}). Thank you!"
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun openWhatsAppReminder(context: Context, phone: String, message: String) {
        val cleanedPhone = phone.replace(Regex("[^0-9]"), "")
        val encoded = Uri.encode(message)
        val url = if (cleanedPhone.isNotEmpty()) {
            "https://wa.me/$cleanedPhone?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun escapeHtml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
