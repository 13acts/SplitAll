package com.splitall.app.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.splitall.app.data.db.SplitAllDatabase
import com.splitall.app.data.db.entity.ExpenseEntity
import com.splitall.app.data.db.entity.GroupEntity
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.db.entity.PaymentEntity
import com.splitall.app.data.db.entity.ShareEntity
import com.splitall.app.engine.Money
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Builds CSV exports and JSON backups, and restores from a backup. */
class ExportRepository(
    private val context: Context,
    private val db: SplitAllDatabase,
) {

    // ---------- CSV export ----------

    suspend fun exportGroupCsv(groupId: Long): File? {
        val group = db.groupDao().getById(groupId) ?: return null
        val members = db.memberDao().getForGroup(groupId)
        val memberName = members.associate { it.id to it.name }
        val expenses = db.expenseDao().getWithDetailsForGroup(groupId)
            .map { Triple(it.expense, it.payments, it.shares) }

        val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
        val sb = StringBuilder()
        sb.appendLine("Date,Description,Category,Payers,Amount,Currency,Split method,Splits")
        for ((expense, payments, shares) in expenses) {
            val payers = payments.joinToString("; ") { p ->
                "${memberName[p.memberId] ?: "?"}:${Money.formatPlainMinor(p.amountMinor)}"
            }
            val splits = shares.joinToString("; ") { s ->
                val detail = when (expense.splitMethod) {
                    com.splitall.app.data.model.SplitMethod.EXACT -> Money.formatPlainMinor(s.exactAmountMinor)
                    com.splitall.app.data.model.SplitMethod.SHARES -> s.weight.toString()
                    com.splitall.app.data.model.SplitMethod.PERCENT -> (s.percentBp / 100.0).toString()
                    com.splitall.app.data.model.SplitMethod.EQUAL -> Money.formatPlainMinor(
                        if (shares.isEmpty()) 0 else expense.amountMinor / shares.size
                    )
                }
                "${memberName[s.memberId] ?: "?"}:$detail"
            }
            sb.appendLine(
                listOf(
                    LocalDate.ofEpochDay(expense.dateEpochDay).format(dateFormatter),
                    expense.description.csv(),
                    expense.category.name.csv(),
                    payers.csv(),
                    Money.formatPlainMinor(expense.amountMinor),
                    group.currency,
                    expense.splitMethod.name.csv(),
                    splits.csv(),
                ).joinToString(",")
            )
        }
        return writeExportFile("splitall-${sanitize(group.name)}.csv", "text/csv", sb.toString())
    }

    // ---------- JSON backup ----------

    suspend fun backupJson(): File? {
        val root = JSONObject()
        root.put("version", BACKUP_VERSION)
        root.put("createdAt", System.currentTimeMillis())

        val groups = JSONArray()
        db.groupDao().getAllOnce().forEach { g ->
            groups.put(
                JSONObject()
                    .put("id", g.id)
                    .put("name", g.name)
                    .put("currency", g.currency)
                    .put("createdAt", g.createdAt)
            )
        }
        root.put("groups", groups)

        val members = JSONArray()
        db.memberDao().getAllOnce().forEach { m ->
            members.put(
                JSONObject()
                    .put("id", m.id)
                    .put("groupId", m.groupId)
                    .put("name", m.name)
                    .put("colorArgb", m.colorArgb)
            )
        }
        root.put("members", members)

        val expenses = JSONArray()
        db.expenseDao().getAllOnce().forEach { e ->
            expenses.put(
                JSONObject()
                    .put("id", e.id)
                    .put("groupId", e.groupId)
                    .put("description", e.description)
                    .put("amountMinor", e.amountMinor)
                    .put("splitMethod", e.splitMethod.name)
                    .put("category", e.category.name)
                    .put("dateEpochDay", e.dateEpochDay)
                    .put("createdAt", e.createdAt)
            )
        }
        root.put("expenses", expenses)

        val payments = JSONArray()
        db.expenseDao().getAllPaymentsOnce().forEach { p ->
            payments.put(
                JSONObject()
                    .put("id", p.id)
                    .put("expenseId", p.expenseId)
                    .put("memberId", p.memberId)
                    .put("amountMinor", p.amountMinor)
            )
        }
        root.put("payments", payments)

        val shares = JSONArray()
        db.expenseDao().getAllSharesOnce().forEach { s ->
            shares.put(
                JSONObject()
                    .put("id", s.id)
                    .put("expenseId", s.expenseId)
                    .put("memberId", s.memberId)
                    .put("weight", s.weight)
                    .put("exactAmountMinor", s.exactAmountMinor)
                    .put("percentBp", s.percentBp)
            )
        }
        root.put("shares", shares)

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

            db.withTransaction {
                db.expenseDao().clearShares()
                db.expenseDao().clearPayments()
                db.expenseDao().clearAll()
                db.memberDao().clearAll()
                db.groupDao().clearAll()

                for (i in 0 until groups.length()) {
                    val g = groups.getJSONObject(i)
                    db.groupDao().insertAll(
                        listOf(
                            GroupEntity(
                                id = g.getLong("id"),
                                name = g.getString("name"),
                                currency = g.optString("currency", "EUR"),
                                createdAt = g.optLong("createdAt", System.currentTimeMillis()),
                            )
                        )
                    )
                }
                for (i in 0 until members.length()) {
                    val m = members.getJSONObject(i)
                    db.memberDao().insertAllReplacing(
                        listOf(
                            MemberEntity(
                                id = m.getLong("id"),
                                groupId = m.getLong("groupId"),
                                name = m.getString("name"),
                                colorArgb = m.getLong("colorArgb"),
                            )
                        )
                    )
                }
                for (i in 0 until expenses.length()) {
                    val e = expenses.getJSONObject(i)
                    db.expenseDao().insertAllReplacing(
                        listOf(
                            ExpenseEntity(
                                id = e.getLong("id"),
                                groupId = e.getLong("groupId"),
                                description = e.optString("description", ""),
                                amountMinor = e.getLong("amountMinor"),
                                splitMethod = enumValueOf(e.optString("splitMethod", "EQUAL")),
                                category = enumValueOf(e.optString("category", "OTHER")),
                                dateEpochDay = e.getLong("dateEpochDay"),
                                createdAt = e.optLong("createdAt", System.currentTimeMillis()),
                            )
                        )
                    )
                }
                for (i in 0 until payments.length()) {
                    val p = payments.getJSONObject(i)
                    db.expenseDao().insertPaymentsReplacing(
                        listOf(
                            PaymentEntity(
                                id = p.getLong("id"),
                                expenseId = p.getLong("expenseId"),
                                memberId = p.getLong("memberId"),
                                amountMinor = p.getLong("amountMinor"),
                            )
                        )
                    )
                }
                for (i in 0 until shares.length()) {
                    val s = shares.getJSONObject(i)
                    db.expenseDao().insertSharesReplacing(
                        listOf(
                            ShareEntity(
                                id = s.getLong("id"),
                                expenseId = s.getLong("expenseId"),
                                memberId = s.getLong("memberId"),
                                weight = s.optLong("weight", 1L),
                                exactAmountMinor = s.optLong("exactAmountMinor", 0L),
                                percentBp = s.optLong("percentBp", 0L),
                            )
                        )
                    )
                }
            }
            groups.length() + members.length() + expenses.length() + payments.length() + shares.length()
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

    private fun String.csv(): String = "\"${replace("\"", "\"\"")}\""

    companion object {
        private const val BACKUP_VERSION = 1
    }
}
