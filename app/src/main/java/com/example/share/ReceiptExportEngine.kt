package com.example.share

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.data.CurrencyFormatter
import com.example.data.KhataParty
import com.example.data.LedgerTransaction
import com.example.data.TxType
import com.example.domain.CalendarDate
import com.example.domain.CashDenominationEngine
import com.example.domain.CashTallySummary
import com.example.ui.viewmodel.LedgerSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max

enum class ShareFormat { JPG, PDF }
enum class ShareTarget { WHATSAPP, ALL_APPS }

data class StatementLineItem(
    val primaryText: String,
    val secondaryText: String,
    val amountText: String,
    val isPositive: Boolean? = null
)

data class StatementDocumentData(
    val filePrefix: String,
    val title: String,
    val subtitle: String,
    val summaryLabel: String,
    val summaryValue: String,
    val summaryPositive: Boolean? = null,
    val highlightLeftLabel: String,
    val highlightLeftValue: String,
    val highlightRightLabel: String,
    val highlightRightValue: String,
    val rows: List<StatementLineItem>,
    val plainTextSummary: String
)

object ReceiptExportEngine {

    fun fromParty(
        party: KhataParty,
        transactions: List<LedgerTransaction>,
        currencySymbol: String
    ): StatementDocumentData {
        val statusLabel = when {
            party.netBalanceCents > 0L -> "You Will Get"
            party.netBalanceCents < 0L -> "You Will Give"
            else -> "Settled"
        }
        val netText = CurrencyFormatter.formatCents(abs(party.netBalanceCents), currencySymbol)
        val gaveText = CurrencyFormatter.formatCents(party.totalGivenCents, currencySymbol)
        val gotText = CurrencyFormatter.formatCents(party.totalGotCents, currencySymbol)

        val rows = transactions.map { tx ->
            val isGot = tx.txTypeEnum() == TxType.GOT
            val dateStr = CalendarDate.fromLocalEpochMillis(tx.txDateEpochMs).formatDisplay()
            val notePart = tx.note?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            StatementLineItem(
                primaryText = "${if (isGot) "You Got" else "You Gave"} (${tx.category})",
                secondaryText = "$dateStr$notePart",
                amountText = (if (isGot) "+" else "-") +
                    CurrencyFormatter.formatCents(tx.amountCents, currencySymbol),
                isPositive = isGot
            )
        }

        val plain = buildString {
            appendLine("*AtharvNandan • HisabCalc Statement*")
            appendLine("Party: ${party.name}")
            if (!party.phone.isNullOrBlank()) appendLine("Phone: ${party.phone}")
            appendLine("Date: ${CalendarDate.today().formatDisplay()}")
            appendLine("--------------------")
            appendLine("$statusLabel: $netText")
            appendLine("Total Gave: $gaveText | Total Got: $gotText")
            if (rows.isNotEmpty()) {
                appendLine("--------------------")
                rows.take(15).forEach { r ->
                    appendLine("${r.secondaryText}: ${r.amountText} (${r.primaryText})")
                }
                if (rows.size > 15) appendLine("... +${rows.size - 15} more entries")
            }
        }.trim()

        val cleanSlug = party.name.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifEmpty { "party" }
        return StatementDocumentData(
            filePrefix = "khata_$cleanSlug",
            title = "${party.name} — Khata Statement",
            subtitle = listOfNotNull(party.categoryEnum().label, party.phone, CalendarDate.today().formatDisplay())
                .joinToString(" • "),
            summaryLabel = statusLabel,
            summaryValue = netText,
            summaryPositive = when {
                party.netBalanceCents > 0L -> true
                party.netBalanceCents < 0L -> false
                else -> null
            },
            highlightLeftLabel = "Total You Gave",
            highlightLeftValue = gaveText,
            highlightRightLabel = "Total You Got",
            highlightRightValue = gotText,
            rows = rows,
            plainTextSummary = plain
        )
    }

    fun fromLedger(
        summary: LedgerSummary,
        transactions: List<LedgerTransaction>,
        currencySymbol: String
    ): StatementDocumentData {
        val netCents = summary.totalCashInCents - summary.totalCashOutCents
        val rows = transactions.map { tx ->
            val isGot = tx.txTypeEnum() == TxType.GOT
            val dateStr = CalendarDate.fromLocalEpochMillis(tx.txDateEpochMs).formatDisplay()
            val titlePart = tx.partyName ?: tx.category
            val notePart = tx.note?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            StatementLineItem(
                primaryText = "$titlePart (${tx.category})",
                secondaryText = "$dateStr$notePart",
                amountText = (if (isGot) "+" else "-") +
                    CurrencyFormatter.formatCents(tx.amountCents, currencySymbol),
                isPositive = isGot
            )
        }

        val plain = buildString {
            appendLine("*AtharvNandan • HisabKitab Summary*")
            appendLine("Date: ${CalendarDate.today().formatDisplay()}")
            appendLine("You Will Get: ${CurrencyFormatter.formatCents(summary.totalReceivableCents, currencySymbol)}")
            appendLine("You Will Give: ${CurrencyFormatter.formatCents(summary.totalPayableCents, currencySymbol)}")
            appendLine("Total Cash In: ${CurrencyFormatter.formatCents(summary.totalCashInCents, currencySymbol)}")
            appendLine("Total Cash Out: ${CurrencyFormatter.formatCents(summary.totalCashOutCents, currencySymbol)}")
            appendLine("Net Cashflow: ${CurrencyFormatter.formatCents(netCents, currencySymbol, includeSign = true)}")
        }.trim()

        return StatementDocumentData(
            filePrefix = "hisabkitab_ledger",
            title = "HisabKitab & Khata Report",
            subtitle = "Generated ${CalendarDate.today().formatDisplay()} • ${transactions.size} entries",
            summaryLabel = "Net Cashflow",
            summaryValue = CurrencyFormatter.formatCents(netCents, currencySymbol, includeSign = true),
            summaryPositive = netCents >= 0L,
            highlightLeftLabel = "You Will Get",
            highlightLeftValue = CurrencyFormatter.formatCents(summary.totalReceivableCents, currencySymbol),
            highlightRightLabel = "You Will Give",
            highlightRightValue = CurrencyFormatter.formatCents(summary.totalPayableCents, currencySymbol),
            rows = rows,
            plainTextSummary = plain
        )
    }

    fun fromCashTally(
        summary: CashTallySummary,
        currencySymbol: String
    ): StatementDocumentData {
        val activeRows = summary.rows.filter { it.count > 0 }
        val rows = buildList {
            activeRows.forEach { row ->
                add(
                    StatementLineItem(
                        primaryText = "${row.denomination.label} × ${row.count} pcs",
                        secondaryText = if (row.denomination.isCoin) "Coin Denomination" else "Currency Note",
                        amountText = CurrencyFormatter.formatCents(row.subtotalCents, currencySymbol),
                        isPositive = true
                    )
                )
            }
            if (summary.otherPlusCents > 0L) {
                add(
                    StatementLineItem(
                        primaryText = "Online / Other (+)",
                        secondaryText = "Added Amount",
                        amountText = "+${CurrencyFormatter.formatCents(summary.otherPlusCents, currencySymbol)}",
                        isPositive = true
                    )
                )
            }
            if (summary.otherMinusCents > 0L) {
                add(
                    StatementLineItem(
                        primaryText = "Other (-)",
                        secondaryText = "Deducted Amount",
                        amountText = "-${CurrencyFormatter.formatCents(summary.otherMinusCents, currencySymbol)}",
                        isPositive = false
                    )
                )
            }
        }
        val targetText = summary.targetCents?.let {
            CurrencyFormatter.formatCents(it, currencySymbol)
        } ?: "Not Set"
        val diffText = summary.differenceCents?.let { diff ->
            when {
                diff == 0L -> "Exact Match"
                diff > 0L -> "+${CurrencyFormatter.formatCents(diff, currencySymbol)}"
                else -> "-${CurrencyFormatter.formatCents(abs(diff), currencySymbol)}"
            }
        } ?: "${summary.totalPieces} pcs"

        return StatementDocumentData(
            filePrefix = "cash_tally",
            title = "Cash Denomination Slip",
            subtitle = "${CalendarDate.today().formatDisplay()} • ${summary.amountInWords}",
            summaryLabel = "Grand Cash Total",
            summaryValue = CurrencyFormatter.formatCents(summary.totalCents, currencySymbol),
            summaryPositive = true,
            highlightLeftLabel = if (summary.targetCents != null) "Target Cash" else "Total Pieces",
            highlightLeftValue = if (summary.targetCents != null) targetText else "${summary.totalPieces} pcs",
            highlightRightLabel = if (summary.differenceCents != null) "Difference" else "Active Notes",
            highlightRightValue = if (summary.differenceCents != null) diffText else "${activeRows.size} types",
            rows = rows,
            plainTextSummary = CashDenominationEngine.formatShareableSummary(summary, currencySymbol)
        )
    }

    suspend fun generateAndShare(
        context: Context,
        data: StatementDocumentData,
        format: ShareFormat,
        target: ShareTarget
    ): Result<Unit> {
        return try {
            val file = withContext(Dispatchers.IO) {
                when (format) {
                    ShareFormat.JPG -> renderJpgFile(context, data)
                    ShareFormat.PDF -> renderPdfFile(context, data)
                }
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val mimeType = if (format == ShareFormat.JPG) "image/jpeg" else "application/pdf"
            launchShareIntent(
                context = context,
                uri = uri,
                mimeType = mimeType,
                caption = data.plainTextSummary,
                target = target
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sharePlainTextToWhatsApp(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val whatsappPkg = findInstalledWhatsAppPackage(context)
        if (whatsappPkg != null) {
            intent.setPackage(whatsappPkg)
            try {
                context.startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                intent.setPackage(null)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Share via"))
    }

    private fun launchShareIntent(
        context: Context,
        uri: Uri,
        mimeType: String,
        caption: String,
        target: ShareTarget
    ) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (target == ShareTarget.WHATSAPP) {
            val whatsappPkg = findInstalledWhatsAppPackage(context)
            if (whatsappPkg != null) {
                intent.setPackage(whatsappPkg)
                try {
                    context.startActivity(intent)
                    return
                } catch (_: ActivityNotFoundException) {
                    intent.setPackage(null)
                }
            }
        }
        context.startActivity(Intent.createChooser(intent, "Share statement"))
    }

    private fun findInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                return pkg
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun prepareReceiptFile(context: Context, prefix: String, ext: String): File {
        val dir = File(context.cacheDir, "shared_receipts")
        if (!dir.exists()) dir.mkdirs()
        // Keep cache tidy
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 3600_000L }
            ?.forEach { it.delete() }
        return File(dir, "${prefix}_${System.currentTimeMillis()}.$ext")
    }

    private fun renderJpgFile(context: Context, data: StatementDocumentData): File {
        val maxRows = 45
        val visibleRows = data.rows.take(maxRows)
        val width = 1080
        val headerHeight = 220
        val summaryCardHeight = 290
        val rowHeight = 112
        val extraFooterNotice = if (data.rows.size > maxRows) 60 else 0
        val emptyBlockHeight = if (visibleRows.isEmpty()) 140 else visibleRows.size * rowHeight
        val footerHeight = 110
        val totalHeight = max(840, headerHeight + summaryCardHeight + emptyBlockHeight + extraFooterNotice + footerHeight + 90)

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#F5F7F5"))

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#083C30") }
        canvas.drawRect(0f, 0f, width.toFloat(), headerHeight.toFloat(), headerPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6B84C")
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("AtharvNandan • HisabCalc", 52f, 68f, brandPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(ellipsize(data.title, 34), 52f, 130f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBE4DD")
            textSize = 27f
        }
        canvas.drawText(ellipsize(data.subtitle, 62), 52f, 178f, subPaint)

        // Summary Card
        val cardTop = headerHeight + 28f
        val cardRect = RectF(40f, cardTop, width - 40f, cardTop + summaryCardHeight - 24f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(cardRect, 28f, 28f, cardPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#54645E")
            textSize = 28f
        }
        canvas.drawText(data.summaryLabel, 76f, cardTop + 56f, labelPaint)

        val bigValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (data.summaryPositive) {
                true -> Color.parseColor("#0E8A56")
                false -> Color.parseColor("#C7383E")
                null -> Color.parseColor("#18211E")
            }
            textSize = 56f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(data.summaryValue, 76f, cardTop + 124f, bigValuePaint)

        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E3EAE5")
            strokeWidth = 2f
        }
        canvas.drawLine(76f, cardTop + 154f, width - 76f, cardTop + 154f, dividerPaint)

        canvas.drawText(data.highlightLeftLabel, 76f, cardTop + 196f, labelPaint)
        canvas.drawText(data.highlightRightLabel, width / 2f + 20f, cardTop + 196f, labelPaint)

        val statValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18211E")
            textSize = 34f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(data.highlightLeftValue, 76f, cardTop + 238f, statValuePaint)
        canvas.drawText(data.highlightRightValue, width / 2f + 20f, cardTop + 238f, statValuePaint)

        // Rows
        var y = cardTop + summaryCardHeight + 16f
        val rowPrimaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#16201D")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowSecPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#60706A")
            textSize = 25f
        }
        val rowAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 32f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        if (visibleRows.isEmpty()) {
            val emptyCard = RectF(40f, y, width - 40f, y + 110f)
            canvas.drawRoundRect(emptyCard, 20f, 20f, cardPaint)
            canvas.drawText("No line items recorded in this statement.", 76f, y + 66f, rowSecPaint)
            y += 130f
        } else {
            visibleRows.forEach { item ->
                val itemRect = RectF(40f, y, width - 40f, y + rowHeight - 14f)
                canvas.drawRoundRect(itemRect, 20f, 20f, cardPaint)
                canvas.drawText(ellipsize(item.primaryText, 34), 70f, y + 42f, rowPrimaryPaint)
                canvas.drawText(ellipsize(item.secondaryText, 44), 70f, y + 78f, rowSecPaint)

                rowAmountPaint.color = when (item.isPositive) {
                    true -> Color.parseColor("#0E8A56")
                    false -> Color.parseColor("#C7383E")
                    null -> Color.parseColor("#16201D")
                }
                canvas.drawText(item.amountText, width - 70f, y + 60f, rowAmountPaint)
                y += rowHeight
            }
            if (data.rows.size > maxRows) {
                canvas.drawText(
                    "+ ${data.rows.size - maxRows} additional entries (export PDF for complete list)",
                    52f,
                    y + 36f,
                    rowSecPaint
                )
                y += 60f
            }
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7B75")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "AtharvNandan • HisabCalc Offline & Cloud Ledger",
            width / 2f,
            totalHeight - 40f,
            footerPaint
        )

        val outFile = prepareReceiptFile(context, data.filePrefix, "jpg")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        bitmap.recycle()
        return outFile
    }

    private fun renderPdfFile(context: Context, data: StatementDocumentData): File {
        val pageWidth = 595
        val pageHeight = 842
        val pdf = PdfDocument()

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#083C30") }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6B84C")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBE4DD")
            textSize = 11f
        }
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F3F7F5") }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#54645E")
            textSize = 11f
        }
        val bigValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (data.summaryPositive) {
                true -> Color.parseColor("#0E8A56")
                false -> Color.parseColor("#C7383E")
                null -> Color.parseColor("#18211E")
            }
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val statValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18211E")
            textSize = 13f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val rowPrimaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#16201D")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowSecPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#60706A")
            textSize = 9.5f
        }
        val rowAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E1E7E3")
            strokeWidth = 1f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7B75")
            textSize = 9.5f
        }

        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas

        // Page 1 Header
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerPaint)
        canvas.drawText("AtharvNandan • HisabCalc", 28f, 30f, brandPaint)
        canvas.drawText(ellipsize(data.title, 44), 28f, 56f, titlePaint)
        canvas.drawText(ellipsize(data.subtitle, 78), 28f, 76f, subPaint)

        // Summary box
        canvas.drawRoundRect(RectF(28f, 112f, pageWidth - 28f, 214f), 12f, 12f, cardFill)
        canvas.drawText(data.summaryLabel, 44f, 134f, labelPaint)
        canvas.drawText(data.summaryValue, 44f, 160f, bigValuePaint)
        canvas.drawLine(44f, 172f, pageWidth - 44f, 172f, linePaint)
        canvas.drawText(data.highlightLeftLabel, 44f, 190f, labelPaint)
        canvas.drawText(data.highlightLeftValue, 44f, 206f, statValuePaint)
        canvas.drawText(data.highlightRightLabel, pageWidth / 2f + 16f, 190f, labelPaint)
        canvas.drawText(data.highlightRightValue, pageWidth / 2f + 16f, 206f, statValuePaint)

        var y = 240f
        if (data.rows.isEmpty()) {
            canvas.drawText("No line items recorded in this statement.", 28f, y, rowSecPaint)
        } else {
            data.rows.forEach { item ->
                if (y > pageHeight - 70f) {
                    canvas.drawText("Page $pageNum • AtharvNandan HisabCalc", 28f, pageHeight - 24f, footerPaint)
                    pdf.finishPage(page)

                    pageNum++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    canvas.drawText("${data.title} (cont.)", 28f, 38f, rowPrimaryPaint)
                    canvas.drawLine(28f, 48f, pageWidth - 28f, 48f, linePaint)
                    y = 70f
                }

                canvas.drawText(ellipsize(item.primaryText, 48), 28f, y, rowPrimaryPaint)
                canvas.drawText(ellipsize(item.secondaryText, 64), 28f, y + 14f, rowSecPaint)

                rowAmountPaint.color = when (item.isPositive) {
                    true -> Color.parseColor("#0E8A56")
                    false -> Color.parseColor("#C7383E")
                    null -> Color.parseColor("#16201D")
                }
                canvas.drawText(item.amountText, pageWidth - 28f, y + 8f, rowAmountPaint)
                canvas.drawLine(28f, y + 24f, pageWidth - 28f, y + 24f, linePaint)
                y += 38f
            }
        }

        canvas.drawText("Page $pageNum • AtharvNandan HisabCalc", 28f, pageHeight - 24f, footerPaint)
        pdf.finishPage(page)

        val outFile = prepareReceiptFile(context, data.filePrefix, "pdf")
        FileOutputStream(outFile).use { fos ->
            pdf.writeTo(fos)
        }
        pdf.close()
        return outFile
    }

    private fun ellipsize(text: String, maxChars: Int): String =
        if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
}
