package com.splitall.app.data.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.engine.ReportBuilder
import com.splitall.app.engine.SettlementCalculator
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Renders the group summary as the same matrix as the Summary tab, on A4
 * landscape pages. Uses only the platform [PdfDocument] API — no third-party
 * library, no permissions, fully offline.
 */
class SummaryPdfWriter {

    fun write(
        file: File,
        groupName: String,
        currency: String,
        members: List<MemberEntity>,
        report: ReportBuilder.Report,
        settlements: List<SettlementCalculator.Settlement>,
        totalSpentMinor: Long,
        totalPaidMinor: Long,
        totalTransferredMinor: Long,
        shareByMember: Map<Long, Long>,
    ) {
        val doc = PdfDocument()
        val page = Page(doc)
        page.begin()

        page.title(groupName)
        page.muted("Created with SplitAll · $currency · ${LocalDate.now()}")
        page.spacer(18f)
        page.totals(
            listOf(
                "Total spent" to money(totalSpentMinor, currency),
                "Total paid" to money(totalPaidMinor, currency),
                "Transfers recorded" to money(totalTransferredMinor, currency),
            )
        )
        page.spacer(16f)

        page.matrix(
            members = members,
            rows = report.rows.asReversed(),
            netByMember = report.netByMember,
            currency = currency,
        )

        if (report.rows.any { it.kind == ReportBuilder.RowKind.EXPENSE }) {
            page.spacer(18f)
            page.heading("Total expenditure")
            page.table(
                header = listOf("Member", "Share", "%"),
                weights = listOf(0.6f, 0.24f, 0.16f),
                aligns = listOf(Align.LEFT, Align.RIGHT, Align.RIGHT),
                rows = members.map { member ->
                    val share = shareByMember[member.id] ?: 0L
                    listOf(member.name, plain(share), percent(share, totalSpentMinor))
                } + listOf(listOf("Total", plain(totalSpentMinor), "100.0%")),
                boldLastRow = true,
            )
        }

        page.spacer(18f)
        page.heading("Suggested payments")
        if (settlements.isEmpty()) {
            page.text("Everyone is settled up.")
        } else {
            for (settlement in settlements) {
                page.text(
                    "${memberName(members, settlement.fromMemberId)} pays " +
                        "${memberName(members, settlement.toMemberId)}: " +
                        money(settlement.amountMinor, currency)
                )
            }
        }

        page.end()
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
    }

    private fun memberName(members: List<MemberEntity>, id: Long): String =
        members.firstOrNull { it.id == id }?.name ?: "?"

    private fun money(minor: Long, currency: String): String {
        val sign = if (minor < 0) "-" else ""
        val abs = kotlin.math.abs(minor)
        return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')} $currency"
    }

    private enum class Align { LEFT, RIGHT }

    private class Page(private val doc: PdfDocument) {
        // A4 landscape at ~150 dpi.
        private val width = 1754
        private val height = 1240
        private val margin = 56f
        private val footerSpace = 56f
        private val contentWidth: Float get() = width - 2 * margin

        private var page: PdfDocument.Page? = null
        private var canvas: Canvas = Canvas()
        private var pageNumber = 0
        private var y = 0f

        private val titlePaint = paint(44f, Color.BLACK, true)
        private val headingPaint = paint(26f, Color.BLACK, true)
        private val bodyPaint = paint(18f, Color.BLACK, false)
        private val mutedPaint = paint(16f, Color.rgb(90, 100, 94), false)
        private val headerPaint = paint(15f, Color.BLACK, true)
        private val cellPaint = paint(15f, Color.BLACK, false)
        private val cellBoldPaint = paint(15f, Color.BLACK, true)
        private val moneyPaint = paint(14f, Color.BLACK, false)
        private val moneyBoldPaint = paint(14f, Color.BLACK, true)
        private val footerPaint = paint(13f, Color.rgb(130, 138, 132), false)

        private val green = Color.rgb(46, 125, 50)
        private val red = Color.rgb(198, 40, 40)
        private val gold = Color.rgb(201, 162, 39)
        private val headerBg = Color.rgb(226, 239, 230)
        private val altBg = Color.rgb(246, 250, 246)
        private val netBg = Color.rgb(233, 239, 234)
        private val lineColor = Color.rgb(200, 212, 203)

        private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy")

        fun begin() {
            newPage()
        }

        fun end() {
            finishPage()
        }

        private fun newPage() {
            finishPage()
            pageNumber += 1
            val info = PdfDocument.PageInfo.Builder(width, height, pageNumber).create()
            val started = doc.startPage(info)
            page = started
            canvas = started.canvas
            y = margin
        }

        private fun finishPage() {
            val current = page ?: return
            canvas.drawText("SplitAll · page $pageNumber", margin, height - 26f, footerPaint)
            doc.finishPage(current)
            page = null
        }

        private fun ensure(space: Float) {
            if (y + space > height - margin - footerSpace) newPage()
        }

        fun spacer(amount: Float) {
            y += amount
        }

        fun title(text: String) {
            ensure(64f)
            canvas.drawText(text, margin, y + 44f, titlePaint)
            y += 56f
        }

        fun muted(text: String) {
            ensure(28f)
            canvas.drawText(text, margin, y + 18f, mutedPaint)
            y += 28f
        }

        fun heading(text: String) {
            ensure(52f)
            y += 8f
            canvas.drawText(text, margin, y + 26f, headingPaint)
            y += 40f
        }

        fun totals(entries: List<Pair<String, String>>) {
            ensure(30f)
            var x = margin
            val columnWidth = contentWidth / entries.size
            for ((label, value) in entries) {
                canvas.drawText(label, x, y + 18f, mutedPaint)
                val valueWidth = bodyPaint.measureText(value)
                canvas.drawText(value, x + columnWidth - valueWidth - 24f, y + 18f, bodyPaint)
                x += columnWidth
            }
            y += 30f
        }

        fun text(value: String) {
            val lines = wrap(value, bodyPaint, contentWidth, 4)
            ensure(lines.size * 24f)
            for (line in lines) {
                canvas.drawText(line, margin, y + 18f, bodyPaint)
                y += 24f
            }
        }

        /** The paid/owed matrix, one row per expense or payment. */
        fun matrix(
            members: List<MemberEntity>,
            rows: List<ReportBuilder.Row>,
            netByMember: Map<Long, Long>,
            currency: String,
        ) {
            val memberCount = members.size.coerceAtLeast(1)
            val leadWidth = if (memberCount <= 5) 900f else 760f
            val titleWidth = leadWidth * 0.34f
            val amountWidth = leadWidth * 0.16f
            val byWidth = leadWidth * 0.22f
            val dateWidth = leadWidth * 0.16f
            val createdWidth = leadWidth * 0.12f
            val memberWidth = (contentWidth - leadWidth) / memberCount

            val xs = FloatArray(5 + memberCount)
            xs[0] = margin
            xs[1] = xs[0] + titleWidth
            xs[2] = xs[1] + amountWidth
            xs[3] = xs[2] + byWidth
            xs[4] = xs[3] + dateWidth
            var acc = xs[4] + createdWidth
            for (i in members.indices) {
                xs[5 + i] = acc
                acc += memberWidth
            }
            val widths = floatArrayOf(titleWidth, amountWidth, byWidth, dateWidth, createdWidth) +
                FloatArray(memberCount) { memberWidth }

            val headerHeight = 42f
            val rowHeight = 30f
            val pad = 6f

            fun drawHeader() {
                ensure(headerHeight + 3f)
                canvas.drawRect(margin, y, margin + contentWidth, y + headerHeight, fill(headerBg))
                val labels = listOf("Title", "Amount", "By", "Date", "Created") +
                    members.map { it.name }
                labels.forEachIndexed { i, label ->
                    val text = fit(label, headerPaint, widths[i] - 2 * pad)
                    canvas.drawText(text, xs[i] + pad, y + headerHeight / 2 + 6f, headerPaint)
                }
                y += headerHeight
                canvas.drawRect(margin, y, margin + contentWidth, y + 3f, fill(gold))
                y += 3f
            }

            drawHeader()

            rows.forEachIndexed { index, row ->
                if (y + rowHeight > height - margin - footerSpace) {
                    newPage()
                    drawHeader()
                }
                if (index % 2 == 1) {
                    canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, fill(altBg))
                }
                val baseline = y + rowHeight / 2 + 5f

                drawCell(fit(row.title, cellPaint, widths[0] - 2 * pad), xs[0] + pad, baseline, cellPaint)
                drawRight(fit(plain(row.amountMinor), cellPaint, widths[1] - 2 * pad), xs[1], widths[1], baseline, cellPaint)
                val payerNames = row.payerIds
                    .mapNotNull { id -> members.firstOrNull { it.id == id }?.name }
                    .joinToString(", ")
                drawCell(fit(payerNames, cellPaint, widths[2] - 2 * pad), xs[2] + pad, baseline, cellPaint)
                drawCell(fit(dateText(row), cellPaint, widths[3] - 2 * pad), xs[3] + pad, baseline, cellPaint)
                drawCell(fit(createdText(row.createdAtMillis), cellPaint, widths[4] - 2 * pad), xs[4] + pad, baseline, cellPaint)

                members.forEachIndexed { i, member ->
                    val cell = row.cells[member.id]
                    val cellX = xs[5 + i]
                    val half = widths[5 + i] / 2f
                    val paid = cell?.paidMinor ?: 0L
                    val owed = cell?.owedMinor ?: 0L
                    if (paid != 0L) {
                        val text = fit(plain(paid), moneyPaint, half - 2 * pad)
                        val paint = Paint(moneyPaint).apply { color = green }
                        drawCell(text, cellX + pad, baseline, paint)
                    }
                    if (owed != 0L) {
                        val text = fit("-" + plain(owed), moneyPaint, half - 2 * pad)
                        val paint = Paint(moneyPaint).apply { color = red }
                        drawRight(text, cellX + half, half - pad, baseline, paint)
                    }
                }
                y += rowHeight
                canvas.drawLine(margin, y, margin + contentWidth, y, stroke(lineColor))
            }

            // Net footer with thicker gold rules.
            if (y + 34f > height - margin - footerSpace) {
                newPage()
                drawHeader()
            }
            canvas.drawRect(margin, y, margin + contentWidth, y + 3f, fill(gold))
            y += 3f
            val netHeight = 34f
            canvas.drawRect(margin, y, margin + contentWidth, y + netHeight, fill(netBg))
            val baseline = y + netHeight / 2 + 5f
            drawCell("Net", xs[0] + pad, baseline, cellBoldPaint)
            members.forEachIndexed { i, member ->
                val net = netByMember[member.id] ?: 0L
                val text = fit(signed(net), moneyBoldPaint, widths[5 + i] - 2 * pad)
                val paint = Paint(moneyBoldPaint).apply {
                    color = when {
                        net > 0 -> green
                        net < 0 -> red
                        else -> Color.BLACK
                    }
                }
                drawRight(text, xs[5 + i], widths[5 + i] - pad, baseline, paint)
            }
            y += netHeight
            canvas.drawRect(margin, y, margin + contentWidth, y + 3f, fill(gold))
            y += 3f
        }

        /** A small member/share/percent table used by the expenditure section. */
        fun table(
            header: List<String>,
            rows: List<List<String>>,
            weights: List<Float>,
            aligns: List<Align>,
            boldLastRow: Boolean = false,
        ) {
            val widths = weights.map { contentWidth * it }
            val xs = FloatArray(header.size)
            var acc = margin
            for (i in header.indices) {
                xs[i] = acc
                acc += widths[i]
            }
            val rowHeight = 28f
            val pad = 8f

            fun drawHeader() {
                ensure(rowHeight + 2f)
                canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, fill(headerBg))
                header.forEachIndexed { i, label ->
                    canvas.drawText(
                        fit(label, headerPaint, widths[i] - 2 * pad),
                        xs[i] + pad,
                        y + rowHeight / 2 + 5f,
                        headerPaint,
                    )
                }
                y += rowHeight
                canvas.drawRect(margin, y, margin + contentWidth, y + 2f, fill(gold))
                y += 2f
            }

            drawHeader()
            rows.forEachIndexed { index, row ->
                val bold = boldLastRow && index == rows.lastIndex
                val extra = if (bold) 2f else 0f
                if (y + rowHeight + extra > height - margin - footerSpace) {
                    newPage()
                    drawHeader()
                }
                if (bold) {
                    canvas.drawRect(margin, y, margin + contentWidth, y + 2f, fill(gold))
                    y += 2f
                    canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, fill(netBg))
                } else if (index % 2 == 1) {
                    canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, fill(altBg))
                }
                val baseline = y + rowHeight / 2 + 5f
                row.forEachIndexed { i, value ->
                    val paint = if (bold) cellBoldPaint else cellPaint
                    val text = fit(value, paint, widths[i] - 2 * pad)
                    when (aligns[i]) {
                        Align.RIGHT -> drawRight(text, xs[i], widths[i] - pad, baseline, paint)
                        Align.LEFT -> canvas.drawText(text, xs[i] + pad, baseline, paint)
                    }
                }
                y += rowHeight
                canvas.drawLine(margin, y, margin + contentWidth, y, stroke(lineColor))
            }
        }

        private fun dateText(row: ReportBuilder.Row): String {
            val date = LocalDate.ofEpochDay(row.dateEpochDay).format(dateFormat)
            val minutes = row.timeMinutesOfDay ?: return date
            return "$date ${(minutes / 60).toString().padStart(2, '0')}:${(minutes % 60).toString().padStart(2, '0')}"
        }

        private fun createdText(millis: Long): String {
            if (millis <= 0L) return "—"
            return Instant.ofEpochMilli(millis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .format(dateFormat)
        }

        private fun signed(minor: Long): String {
            val sign = when {
                minor > 0 -> "+"
                minor < 0 -> "-"
                else -> ""
            }
            return sign + plain(kotlin.math.abs(minor))
        }

        private fun drawCell(text: String, x: Float, baseline: Float, paint: Paint) {
            canvas.drawText(text, x, baseline, paint)
        }

        private fun drawRight(text: String, columnX: Float, columnWidth: Float, baseline: Float, paint: Paint) {
            val textWidth = paint.measureText(text)
            canvas.drawText(text, columnX + columnWidth - textWidth, baseline, paint)
        }

        /** Shortens text with an ellipsis when it does not fit its column. */
        private fun fit(text: String, paint: Paint, maxWidth: Float): String {
            if (text.isEmpty() || paint.measureText(text) <= maxWidth) return text
            var trimmed = text
            while (trimmed.isNotEmpty() && paint.measureText("$trimmed…") > maxWidth) {
                trimmed = trimmed.dropLast(1)
            }
            return "$trimmed…"
        }

        private fun wrap(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
            if (text.isEmpty()) return listOf("")
            val words = text.split(' ').flatMap { breakWord(it, paint, maxWidth) }
            val lines = mutableListOf<String>()
            var current = ""
            var truncated = false
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) {
                    current = candidate
                } else {
                    lines.add(current)
                    if (lines.size == maxLines) {
                        truncated = true
                        break
                    }
                    current = word
                }
            }
            if (lines.size < maxLines && current.isNotEmpty()) lines.add(current)
            if (truncated && lines.isNotEmpty()) {
                var trimmed = lines.last()
                while (trimmed.isNotEmpty() && paint.measureText("$trimmed…") > maxWidth) {
                    trimmed = trimmed.dropLast(1)
                }
                lines[lines.size - 1] = "$trimmed…"
            }
            return lines.ifEmpty { listOf("") }
        }

        private fun breakWord(word: String, paint: Paint, maxWidth: Float): List<String> {
            if (paint.measureText(word) <= maxWidth) return listOf(word)
            val chunks = mutableListOf<String>()
            val current = StringBuilder()
            for (char in word) {
                if (current.isNotEmpty() && paint.measureText("$current$char") > maxWidth) {
                    chunks.add(current.toString())
                    current.clear()
                }
                current.append(char)
            }
            if (current.isNotEmpty()) chunks.add(current.toString())
            return chunks
        }

        private fun paint(size: Float, color: Int, bold: Boolean) = Paint().apply {
            isAntiAlias = true
            this.color = color
            textSize = size
            typeface = Typeface.create(
                Typeface.SANS_SERIF,
                if (bold) Typeface.BOLD else Typeface.NORMAL,
            )
        }

        private fun fill(color: Int) = Paint().apply {
            this.color = color
            style = Paint.Style.FILL
        }

        private fun stroke(color: Int) = Paint().apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
    }
}

/** Locale-independent money without a currency code: "12.34". */
private fun plain(minor: Long): String {
    val sign = if (minor < 0) "-" else ""
    val abs = kotlin.math.abs(minor)
    return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
}

private fun percent(share: Long, total: Long): String =
    if (total <= 0L) "0.0%" else String.format(Locale.US, "%.1f%%", share * 100.0 / total)
