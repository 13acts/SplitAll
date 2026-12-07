package com.splitall.app.data.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.splitall.app.engine.SettlementCalculator
import com.splitall.app.engine.SummaryCalculator
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * Renders the group summary as a multi-page A4 PDF using only the platform
 * [PdfDocument] API — no third-party library, no permissions, fully offline.
 */
class SummaryPdfWriter {

    fun write(
        file: File,
        groupName: String,
        currency: String,
        memberNames: Map<Long, String>,
        summary: SummaryCalculator.Summary,
        settlements: List<SettlementCalculator.Settlement>,
    ) {
        val doc = PdfDocument()
        val page = Page(doc)
        page.begin()

        page.title(groupName)
        page.muted("SplitAll summary · $currency · ${LocalDate.now()}")
        page.spacer(20f)
        page.kv("Total spent", money(summary.totalSpentMinor, currency))
        page.kv("Total paid", money(summary.totalPaidMinor, currency))
        page.kv("Transfers recorded", money(summary.totalTransferredMinor, currency))
        page.spacer(20f)

        page.heading("Balances")
        page.table(
            columns = listOf(
                Col(1.6f),
                Col(1f, Align.RIGHT),
                Col(1f, Align.RIGHT),
                Col(1f, Align.RIGHT),
                Col(1f, Align.RIGHT),
                Col(1f, Align.RIGHT),
            ),
            header = listOf("Member", "Paid", "Share", "Sent", "Received", "Net"),
            rows = summary.memberLines.map { line ->
                listOf(
                    memberNames[line.memberId] ?: "?",
                    money(line.paidMinor, currency),
                    money(line.shareMinor, currency),
                    money(line.sentMinor, currency),
                    money(line.receivedMinor, currency),
                    money(line.netMinor, currency),
                )
            },
        )

        page.spacer(20f)
        page.heading("Settle up")
        if (settlements.isEmpty()) {
            page.text("Everyone is settled up.")
        } else {
            page.table(
                columns = listOf(Col(1.4f), Col(1.4f), Col(1f, Align.RIGHT)),
                header = listOf("From", "To", "Amount"),
                rows = settlements.map { settlement ->
                    listOf(
                        memberNames[settlement.fromMemberId] ?: "?",
                        memberNames[settlement.toMemberId] ?: "?",
                        money(settlement.amountMinor, currency),
                    )
                },
            )
        }

        if (summary.expenseLines.isNotEmpty()) {
            page.spacer(20f)
            page.heading("Expenses")
            page.table(
                columns = listOf(
                    Col(0.9f),
                    Col(1.7f),
                    Col(0.9f, Align.RIGHT),
                    Col(2.2f),
                    Col(2.2f),
                ),
                header = listOf("Date", "Description", "Amount", "Paid by", "Split"),
                rows = summary.expenseLines.map { line ->
                    listOf(
                        LocalDate.ofEpochDay(line.dateEpochDay).toString(),
                        line.description.ifBlank { "—" },
                        money(line.amountMinor, currency),
                        line.payments.entries.joinToString("; ") { (id, amount) ->
                            "${memberNames[id] ?: "?"} ${money(amount, currency)}"
                        },
                        line.shares.entries.joinToString("; ") { (id, amount) ->
                            "${memberNames[id] ?: "?"} ${money(amount, currency)}"
                        },
                    )
                },
            )
        }

        if (summary.transferLines.isNotEmpty()) {
            page.spacer(20f)
            page.heading("Transfers")
            page.table(
                columns = listOf(
                    Col(0.9f),
                    Col(1.2f),
                    Col(1.2f),
                    Col(0.9f, Align.RIGHT),
                    Col(1.6f),
                ),
                header = listOf("Date", "From", "To", "Amount", "Note"),
                rows = summary.transferLines.map { line ->
                    listOf(
                        LocalDate.ofEpochDay(line.dateEpochDay).toString(),
                        memberNames[line.fromMemberId] ?: "?",
                        memberNames[line.toMemberId] ?: "?",
                        money(line.amountMinor, currency),
                        line.note.ifBlank { "—" },
                    )
                },
            )
        }

        page.end()
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
    }

    private fun money(minor: Long, currency: String): String {
        val sign = if (minor < 0) "-" else ""
        val abs = kotlin.math.abs(minor)
        return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')} $currency"
    }

    private enum class Align { LEFT, RIGHT }

    private data class Col(val weight: Float, val align: Align = Align.LEFT)

    private class Page(private val doc: PdfDocument) {
        private val width = 1240
        private val height = 1754
        private val margin = 56f
        private val footerSpace = 56f
        private val contentWidth: Float get() = width - 2 * margin

        private var page: PdfDocument.Page? = null
        private var canvas: Canvas = Canvas()
        private var pageNumber = 0
        private var y = 0f

        private val titlePaint = paint(44f, Color.BLACK, true)
        private val headingPaint = paint(28f, Color.BLACK, true)
        private val bodyPaint = paint(20f, Color.BLACK, false)
        private val mutedPaint = paint(18f, Color.rgb(90, 100, 94), false)
        private val headerPaint = paint(18f, Color.BLACK, true)
        private val footerPaint = paint(14f, Color.rgb(130, 138, 132), false)

        private val headerBg = Color.rgb(226, 239, 230)
        private val altBg = Color.rgb(247, 250, 247)
        private val lineColor = Color.rgb(200, 212, 203)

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
            ensure(56f)
            y += 10f
            canvas.drawText(text, margin, y + 26f, headingPaint)
            y += 44f
        }

        fun kv(label: String, value: String) {
            ensure(30f)
            canvas.drawText(label, margin, y + 20f, bodyPaint)
            val valueX = width - margin - bodyPaint.measureText(value)
            canvas.drawText(value, valueX, y + 20f, bodyPaint)
            y += 30f
        }

        fun text(value: String) {
            val lines = wrap(value, bodyPaint, contentWidth, 4)
            ensure(lines.size * 26f)
            for (line in lines) {
                canvas.drawText(line, margin, y + 20f, bodyPaint)
                y += 26f
            }
        }

        fun table(columns: List<Col>, header: List<String>, rows: List<List<String>>) {
            val widths = columns.map { contentWidth * it.weight }
            val xs = FloatArray(columns.size)
            var acc = margin
            for (i in columns.indices) {
                xs[i] = acc
                acc += widths[i]
            }
            val headerHeight = 44f
            val lineHeight = 24f
            val pad = 8f

            fun drawHeader() {
                ensure(headerHeight)
                canvas.drawRect(margin, y, margin + contentWidth, y + headerHeight, fill(headerBg))
                header.forEachIndexed { i, label ->
                    canvas.drawText(label, xs[i] + pad, y + headerHeight / 2 + 7f, headerPaint)
                }
                y += headerHeight
            }

            drawHeader()
            rows.forEachIndexed { index, row ->
                val cells = row.mapIndexed { i, value ->
                    wrap(value, bodyPaint, widths[i] - 2 * pad, 3)
                }
                val lines = cells.maxOfOrNull { it.size } ?: 1
                val rowHeight = lines * lineHeight + 2 * pad
                if (y + rowHeight > height - margin - footerSpace) {
                    newPage()
                    drawHeader()
                }
                if (index % 2 == 1) {
                    canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, fill(altBg))
                }
                cells.forEachIndexed { i, cellLines ->
                    cellLines.forEachIndexed { lineIndex, line ->
                        val textWidth = bodyPaint.measureText(line)
                        val textX = when (columns[i].align) {
                            Align.RIGHT -> xs[i] + widths[i] - pad - textWidth
                            Align.LEFT -> xs[i] + pad
                        }
                        canvas.drawText(line, textX, y + pad + 18f + lineIndex * lineHeight, bodyPaint)
                    }
                }
                y += rowHeight
                canvas.drawLine(margin, y, margin + contentWidth, y, stroke(lineColor))
            }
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
