package com.splitall.app.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.splitall.app.data.db.ExpenseWithDetails
import com.splitall.app.data.db.SplitAllDatabase
import com.splitall.app.data.db.entity.ExpenseEntity
import com.splitall.app.data.db.entity.GroupEntity
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.db.entity.PaymentEntity
import com.splitall.app.data.db.entity.ShareEntity
import com.splitall.app.data.db.entity.TransferEntity
import com.splitall.app.data.export.SummaryPdfWriter
import com.splitall.app.engine.ExpenseEntry
import com.splitall.app.engine.ReportBuilder
import com.splitall.app.engine.SettlementCalculator
import com.splitall.app.engine.SplitCalculator
import com.splitall.app.engine.SummaryCalculator
import com.splitall.app.engine.TransferEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Builds CSV/PDF exports and JSON backups, and restores from a backup. */
class ExportRepository(
    private val context: Context,
    private val db: SplitAllDatabase,
) {

    private val isoDate: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    private data class GroupData(
        val group: GroupEntity,
        val members: List<MemberEntity>,
        val expenses: List<ExpenseWithDetails>,
        val summary: SummaryCalculator.Summary,
        val settlements: List<SettlementCalculator.Settlement>,
        val report: ReportBuilder.Report,
    )

    private suspend fun loadGroupData(groupId: Long): GroupData? {
        val group = db.groupDao().getById(groupId) ?: return null
        val members = db.memberDao().getForGroup(groupId)
        val expenses = db.expenseDao().getWithDetailsForGroup(groupId)
        val transfers = db.transferDao().getForGroup(groupId)
        val entries: List<ExpenseEntry> = expenses.mapNotNull { it.toExpenseEntry() }
        val transferEntries: List<TransferEntry> = transfers.map { it.toTransferEntry() }
        val summary = SummaryCalculator.compute(members.map { it.id }, entries, transferEntries)
        val balances = summary.memberLines.associate { it.memberId to it.netMinor }
        return GroupData(
            group = group,
            members = members,
            expenses = expenses,
            summary = summary,
            settlements = SettlementCalculator.computeSettlements(balances),
            report = ReportBuilder.build(members.map { it.id }, entries, transferEntries),
        )
    }

    // ---------- CSV export ----------

    suspend fun exportGroupCsv(groupId: Long): File? {
        val data = loadGroupData(groupId) ?: return null
        val names = data.members.associate { it.id to it.name }
        val sb = StringBuilder()

        sb.appendLine("Date,Time,Description,Category,Paid by,Amount,Currency,Split method,Split")
        for (detail in data.expenses) {
            val expense = detail.expense
            val payers = detail.payments.joinToString("; ") { payment ->
                "${names[payment.memberId] ?: "?"}:${csvMoney(payment.amountMinor)}"
            }
            val shares = runCatching {
                SplitCalculator.calculate(expense.amountMinor, detail.toSplitSpec())
            }.getOrNull().orEmpty()
            val split = shares.entries.joinToString("; ") { (memberId, amount) ->
                "${names[memberId] ?: "?"}:${csvMoney(amount)}"
            }
            sb.appendLine(
                listOf(
                    LocalDate.ofEpochDay(expense.dateEpochDay).format(isoDate),
                    expense.timeMinutesOfDay?.let { minutes ->
                        "${(minutes / 60).toString().padStart(2, '0')}:${(minutes % 60).toString().padStart(2, '0')}"
                    }.orEmpty(),
                    expense.description.csv(),
                    expense.category.name.csv(),
                    payers.csv(),
                    csvMoney(expense.amountMinor),
                    data.group.currency,
                    expense.splitMethod.name.csv(),
                    split.csv(),
                ).joinToString(",")
            )
        }

        sb.appendLine()
        sb.appendLine("Balances")
        sb.appendLine("Member,Paid,Share,Settled out,Settled in,Net")
        for (line in data.summary.memberLines) {
            sb.appendLine(
                listOf(
                    (names[line.memberId] ?: "?").csv(),
                    csvMoney(line.paidMinor),
                    csvMoney(line.shareMinor),
                    csvMoney(line.sentMinor),
                    csvMoney(line.receivedMinor),
                    csvMoney(line.netMinor),
                ).joinToString(",")
            )
        }

        sb.appendLine()
        sb.appendLine("Shares matrix")
        sb.append("Member")
        data.summary.expenseLines.forEach { line ->
            sb.append(",").append(line.description.ifBlank { "Expense ${line.id}" }.csv())
        }
        sb.appendLine()
        for (member in data.members) {
            sb.append(member.name.csv())
            data.summary.expenseLines.forEach { line ->
                sb.append(",").append(csvMoney(line.shares[member.id] ?: 0L))
            }
            sb.appendLine()
        }

        if (data.summary.transferLines.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Transfers")
            sb.appendLine("Date,From,To,Amount,Note")
            for (line in data.summary.transferLines) {
                sb.appendLine(
                    listOf(
                        LocalDate.ofEpochDay(line.dateEpochDay).format(isoDate),
                        (names[line.fromMemberId] ?: "?").csv(),
                        (names[line.toMemberId] ?: "?").csv(),
                        csvMoney(line.amountMinor),
                        line.note.csv(),
                    ).joinToString(",")
                )
            }
        }

        return writeExportFile(
            "splitall-${sanitize(data.group.name)}.csv",
            "text/csv",
            sb.toString(),
        )
    }

    // ---------- PDF export ----------

    suspend fun exportGroupPdf(groupId: Long): File? {
        val data = loadGroupData(groupId) ?: return null
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "splitall-${sanitize(data.group.name)}-summary.pdf")
        return try {
            SummaryPdfWriter().write(
                file = file,
                groupName = data.group.name,
                currency = data.group.currency,
                members = data.members,
                report = data.report,
                settlements = data.settlements,
                totalSpentMinor = data.summary.totalSpentMinor,
                totalPaidMinor = data.summary.totalPaidMinor,
                totalTransferredMinor = data.summary.totalTransferredMinor,
                shareByMember = data.summary.memberLines.associate { it.memberId to it.shareMinor },
            )
            file
        } catch (_: Exception) {
            null
        }
    }

    // ---------- JSON backup ----------

    suspend fun backupJson(): File? {
        val root = JSONObject()
        root.put("version", BACKUP_VERSION)
        root.put("createdAt", System.currentTimeMillis())

        val groups = JSONArray()
        db.groupDao().getAllOnce().forEach { group ->
            groups.put(
                JSONObject()
                    .put("id", group.id)
                    .put("name", group.name)
                    .put("currency", group.currency)
                    .put("createdAt", group.createdAt)
            )
        }
        root.put("groups", groups)

        val members = JSONArray()
        db.memberDao().getAllOnce().forEach { member ->
            members.put(
                JSONObject()
                    .put("id", member.id)
                    .put("groupId", member.groupId)
                    .put("name", member.name)
                    .put("colorArgb", member.colorArgb)
            )
        }
        root.put("members", members)

        val expenses = JSONArray()
        db.expenseDao().getAllOnce().forEach { expense ->
            val json = JSONObject()
                .put("id", expense.id)
                .put("groupId", expense.groupId)
                .put("description", expense.description)
                .put("amountMinor", expense.amountMinor)
                .put("splitMethod", expense.splitMethod.name)
                .put("category", expense.category.name)
                .put("dateEpochDay", expense.dateEpochDay)
                .put("createdAt", expense.createdAt)
            expense.timeMinutesOfDay?.let { json.put("timeMinutesOfDay", it) }
            expenses.put(json)
        }
        root.put("expenses", expenses)

        val payments = JSONArray()
        db.expenseDao().getAllPaymentsOnce().forEach { payment ->
            payments.put(
                JSONObject()
                    .put("id", payment.id)
                    .put("expenseId", payment.expenseId)
                    .put("memberId", payment.memberId)
                    .put("amountMinor", payment.amountMinor)
            )
        }
        root.put("payments", payments)

        val shares = JSONArray()
        db.expenseDao().getAllSharesOnce().forEach { share ->
            shares.put(
                JSONObject()
                    .put("id", share.id)
                    .put("expenseId", share.expenseId)
                    .put("memberId", share.memberId)
                    .put("weight", share.weight)
                    .put("exactAmountMinor", share.exactAmountMinor)
                    .put("percentBp", share.percentBp)
            )
        }
        root.put("shares", shares)

        val transfers = JSONArray()
        db.transferDao().getAllOnce().forEach { transfer ->
            transfers.put(
                JSONObject()
                    .put("id", transfer.id)
                    .put("groupId", transfer.groupId)
                    .put("fromMemberId", transfer.fromMemberId)
                    .put("toMemberId", transfer.toMemberId)
                    .put("amountMinor", transfer.amountMinor)
                    .put("dateEpochDay", transfer.dateEpochDay)
                    .put("note", transfer.note)
                    .put("createdAt", transfer.createdAt)
            )
        }
        root.put("transfers", transfers)

        return writeExportFile("splitall-backup.json", "application/json", root.toString(2))
    }

    /** Replaces all data with the contents of the backup. Returns rows restored, or -1 on failure. */
    suspend fun restoreJson(uri: Uri): Int {
        return try {
            val text = context.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: return -1
            val root = JSONObject(text)
            val groups = root.optJSONArray("groups") ?: JSONArray()
            val members = root.optJSONArray("members") ?: JSONArray()
            val expenses = root.optJSONArray("expenses") ?: JSONArray()
            val payments = root.optJSONArray("payments") ?: JSONArray()
            val shares = root.optJSONArray("shares") ?: JSONArray()
            // Older backups have no transfers array: restore them as empty.
            val transfers = root.optJSONArray("transfers") ?: JSONArray()

            db.withTransaction {
                db.transferDao().clearAll()
                db.expenseDao().clearShares()
                db.expenseDao().clearPayments()
                db.expenseDao().clearAll()
                db.memberDao().clearAll()
                db.groupDao().clearAll()

                for (i in 0 until groups.length()) {
                    val group = groups.getJSONObject(i)
                    db.groupDao().insertAll(
                        listOf(
                            GroupEntity(
                                id = group.getLong("id"),
                                name = group.getString("name"),
                                currency = group.optString("currency", "EUR"),
                                createdAt = group.optLong("createdAt", System.currentTimeMillis()),
                            )
                        )
                    )
                }
                for (i in 0 until members.length()) {
                    val member = members.getJSONObject(i)
                    db.memberDao().insertAllReplacing(
                        listOf(
                            MemberEntity(
                                id = member.getLong("id"),
                                groupId = member.getLong("groupId"),
                                name = member.getString("name"),
                                colorArgb = member.getLong("colorArgb"),
                            )
                        )
                    )
                }
                for (i in 0 until expenses.length()) {
                    val expense = expenses.getJSONObject(i)
                    db.expenseDao().insertAllReplacing(
                        listOf(
                            ExpenseEntity(
                                id = expense.getLong("id"),
                                groupId = expense.getLong("groupId"),
                                description = expense.optString("description", ""),
                                amountMinor = expense.getLong("amountMinor"),
                                splitMethod = enumValueOf(expense.optString("splitMethod", "EQUAL")),
                                category = enumValueOf(expense.optString("category", "OTHER")),
                                dateEpochDay = expense.getLong("dateEpochDay"),
                                // Version 3 backups may carry an optional time of day.
                                timeMinutesOfDay = if (expense.has("timeMinutesOfDay")) {
                                    expense.getInt("timeMinutesOfDay")
                                } else {
                                    null
                                },
                                createdAt = expense.optLong("createdAt", System.currentTimeMillis()),
                            )
                        )
                    )
                }
                for (i in 0 until payments.length()) {
                    val payment = payments.getJSONObject(i)
                    db.expenseDao().insertPaymentsReplacing(
                        listOf(
                            PaymentEntity(
                                id = payment.getLong("id"),
                                expenseId = payment.getLong("expenseId"),
                                memberId = payment.getLong("memberId"),
                                amountMinor = payment.getLong("amountMinor"),
                            )
                        )
                    )
                }
                for (i in 0 until shares.length()) {
                    val share = shares.getJSONObject(i)
                    db.expenseDao().insertSharesReplacing(
                        listOf(
                            ShareEntity(
                                id = share.getLong("id"),
                                expenseId = share.getLong("expenseId"),
                                memberId = share.getLong("memberId"),
                                weight = share.optLong("weight", 1L),
                                exactAmountMinor = share.optLong("exactAmountMinor", 0L),
                                percentBp = share.optLong("percentBp", 0L),
                            )
                        )
                    )
                }
                for (i in 0 until transfers.length()) {
                    val transfer = transfers.getJSONObject(i)
                    db.transferDao().insertAllReplacing(
                        listOf(
                            TransferEntity(
                                id = transfer.getLong("id"),
                                groupId = transfer.getLong("groupId"),
                                fromMemberId = transfer.getLong("fromMemberId"),
                                toMemberId = transfer.getLong("toMemberId"),
                                amountMinor = transfer.getLong("amountMinor"),
                                dateEpochDay = transfer.getLong("dateEpochDay"),
                                note = transfer.optString("note", ""),
                                createdAt = transfer.optLong("createdAt", System.currentTimeMillis()),
                            )
                        )
                    )
                }
            }
            groups.length() + members.length() + expenses.length() +
                payments.length() + shares.length() + transfers.length()
        } catch (_: Exception) {
            -1
        }
    }

    // ---------- Sharing ----------

    fun shareFile(file: File, mime: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // The repository holds the Application context, so the chooser needs
        // FLAG_ACTIVITY_NEW_TASK to be launchable from outside an Activity.
        val chooser = Intent.createChooser(intent, null)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    // ---------- Internals ----------

    private fun writeExportFile(fileName: String, mime: String, content: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    private fun sanitize(name: String): String =
        name.trim().replace(Regex("[^A-Za-z0-9-_ ]"), "").replace(' ', '-')
            .ifEmpty { "group" }
            .take(40)

    /** Locale-independent money for spreadsheets: "12.34", "-5.00". */
    private fun csvMoney(minor: Long): String {
        val sign = if (minor < 0) "-" else ""
        val abs = kotlin.math.abs(minor)
        return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    }

    private fun String.csv(): String = "\"${replace("\"", "\"\"")}\""

    companion object {
        private const val BACKUP_VERSION = 3
    }
}
