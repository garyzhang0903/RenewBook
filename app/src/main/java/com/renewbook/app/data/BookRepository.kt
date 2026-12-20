package com.renewbook.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.renewbook.app.model.BookData
import com.renewbook.app.model.Cycle
import com.renewbook.app.model.PaymentRecord
import com.renewbook.app.model.Subscription
import com.renewbook.app.util.MAX_AMOUNT_CENTS
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.util.UUID

private val Context.bookStore by preferencesDataStore(name = "renew_book")

/**
 * 全部数据存在一个 DataStore 文件里（JSON），支持增删改、标记续费、撤销。
 * 数据量很小（几十条订阅），整份读写的开销可以忽略。
 */
class BookRepository(private val context: Context) {

    private val jsonKey = stringPreferencesKey("book_json")

    val data: Flow<BookData> = context.bookStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> decode(prefs[jsonKey]) }

    /** 导出用：当前全部数据 */
    suspend fun snapshot(): BookData = data.first()

    /** 把整份数据原样写回（导入用，覆盖式） */
    suspend fun replaceAll(incoming: BookData): BookData = mutate { incoming }

    /** 导出成带版本号的 JSON 文本 */
    fun exportJson(data: BookData): String = encode(data)

    /** 从导出的 JSON 还原，格式不对返回 null */
    fun importJson(raw: String): BookData? {
        if (raw.isBlank()) return null
        val parsed = runCatching { decode(raw) }.getOrNull() ?: return null
        val hasArray = raw.contains("\"subscriptions\"") && raw.contains("\"records\"")
        return if (hasArray) parsed else null
    }

    /**
     * 过期订阅超过 days 天（days > 0）就清掉；已处理的记录各自按 recordDays 清。
     * 还没被清理的续费历史一律保留。
     */
    suspend fun purgeExpired(days: Int, recordDays: Int, today: LocalDate = LocalDate.now()): BookData =
        mutate { current ->
            val subsCutoff = if (days > 0) today.minusDays(days.toLong()) else null
            val recordCutoff = if (recordDays > 0) today.minusDays(recordDays.toLong()) else null
            current.copy(
                subscriptions = if (subsCutoff == null) current.subscriptions
                else current.subscriptions.filterNot { sub ->
                    sub.nextDue.isBefore(today) && sub.nextDue.isBefore(subsCutoff)
                },
                records = if (recordCutoff == null) current.records
                else current.records.filterNot { it.wasOverdue && it.paidDate.isBefore(recordCutoff) }
            )
        }

    /** 一键清掉「已处理」的续费历史 */
    suspend fun clearHandledRecords(): BookData = mutate { current ->
        current.copy(records = current.records.filterNot { it.wasOverdue })
    }

    /** 一键清掉已经期、且早于 days 天的订阅 */
    suspend fun clearExpiredSubscriptions(days: Int, today: LocalDate = LocalDate.now()): BookData =
        mutate { current ->
            val cutoff = today.minusDays(days.coerceAtLeast(0).toLong())
            current.copy(
                subscriptions = current.subscriptions.filterNot { sub ->
                    sub.nextDue.isBefore(today) && !sub.nextDue.isAfter(cutoff)
                }
            )
        }

    /** 旧数据里没写 autoRenew 字段时返回 null（用于判断要不要迁移默认值） */
    suspend fun rawAutoRenew(id: String): Boolean? {
        var result: Boolean? = null
        context.bookStore.edit { prefs ->
            val raw = prefs[jsonKey] ?: return@edit
            runCatching {
                val subs = JSONObject(raw).optJSONArray("subscriptions") ?: JSONArray()
                for (i in 0 until subs.length()) {
                    val o = subs.getJSONObject(i)
                    if (o.optString("id") == id && o.has("autoRenew")) {
                        result = o.optBoolean("autoRenew", false)
                        break
                    }
                }
            }
        }
        return result
    }

    suspend fun upsert(sub: Subscription): BookData = mutate { current ->
        val safe = sub.copy(amountCents = sub.amountCents.coerceIn(1, MAX_AMOUNT_CENTS))
        val list = current.subscriptions.toMutableList()
        val index = list.indexOfFirst { it.id == safe.id }
        if (index >= 0) list[index] = safe else list.add(safe)
        current.copy(subscriptions = list.sortedBy { it.nextDue })
    }

    suspend fun delete(id: String): BookData = mutate { current ->
        current.copy(
            subscriptions = current.subscriptions.filterNot { it.id == id },
            records = current.records.filterNot { it.subscriptionId == id }
        )
    }

    /** 撤销删除：把订阅和它的续费记录原样放回去（重复放回也只会有一份） */
    suspend fun restore(sub: Subscription, records: List<PaymentRecord>): BookData = mutate { current ->
        val subs = current.subscriptions.toMutableList()
        subs.removeAll { it.id == sub.id }
        subs.add(sub)
        val kept = current.records.filterNot { record -> records.any { it.id == record.id } }
        current.copy(
            subscriptions = subs.sortedBy { it.nextDue },
            records = kept + records
        )
    }

    /** 标记已续费：写一条记录，并把下次续费日往后推一个周期 */
    suspend fun markPaid(id: String, paidOn: LocalDate = LocalDate.now()): BookData = mutate { current ->
        val sub = current.subscriptions.firstOrNull { it.id == id } ?: return@mutate current
        val record = PaymentRecord(
            id = UUID.randomUUID().toString(),
            subscriptionId = sub.id,
            name = sub.name,
            amountCents = sub.amountCents,
            dueDate = sub.nextDue,
            paidDate = paidOn,
            wasOverdue = sub.nextDue.isBefore(paidOn)
        )
        val updated = sub.copy(
            nextDue = sub.advance(sub.nextDue),
            paidCount = sub.paidCount + 1,
            totalPaidCents = sub.totalPaidCents + sub.amountCents,
            lastPaidOn = paidOn
        )
        current.copy(
            subscriptions = current.subscriptions
                .map { if (it.id == id) updated else it }
                .sortedBy { it.nextDue },
            records = current.records + record
        )
    }

    /** 撤销最近一次「已续费」：日期、次数、支出一起退回去 */
    suspend fun undoLastPayment(id: String): BookData = mutate { current ->
        val record = current.records.lastOrNull { it.subscriptionId == id } ?: return@mutate current
        val sub = current.subscriptions.firstOrNull { it.id == id } ?: return@mutate current
        val remaining = current.records.filter { it.subscriptionId == id && it.id != record.id }
        val restored = sub.copy(
            nextDue = record.dueDate,
            paidCount = (sub.paidCount - 1).coerceAtLeast(0),
            totalPaidCents = (sub.totalPaidCents - record.amountCents).coerceAtLeast(0),
            lastPaidOn = remaining.lastOrNull()?.paidDate
        )
        current.copy(
            subscriptions = current.subscriptions
                .map { if (it.id == id) restored else it }
                .sortedBy { it.nextDue },
            records = current.records.filterNot { it.id == record.id }
        )
    }

    private suspend fun mutate(block: (BookData) -> BookData): BookData {
        var result = BookData()
        context.bookStore.edit { prefs ->
            val current = decode(prefs[jsonKey])
            result = block(current)
            prefs[jsonKey] = encode(result)
        }
        return result
    }

    private companion object {
        fun encode(data: BookData): String {
            val subs = JSONArray()
            data.subscriptions.forEach { sub ->
                subs.put(
                    JSONObject()
                        .put("id", sub.id)
                        .put("name", sub.name)
                        .put("amount", sub.amountCents)
                        .put("cycle", sub.cycle.name)
                        .put("customDays", sub.customDays)
                        .put("nextDue", sub.nextDue.toEpochDay())
                        .put("remind", sub.remindDaysBefore)
                        .put("autoRenew", sub.autoRenew)
                        .put("repeat", sub.repeatReminder)
                        .put("notify", sub.notificationsEnabled)
                        .put("recordOnly", sub.recordOnly)
                        .put("note", sub.note)
                        .put("createdAt", sub.createdAt.toEpochDay())
                        .put("paidCount", sub.paidCount)
                        .put("totalPaid", sub.totalPaidCents)
                        .put("lastPaidOn", sub.lastPaidOn?.toEpochDay() ?: JSONObject.NULL)
                )
            }
            val records = JSONArray()
            data.records.forEach { record ->
                records.put(
                    JSONObject()
                        .put("id", record.id)
                        .put("subId", record.subscriptionId)
                        .put("name", record.name)
                        .put("amount", record.amountCents)
                        .put("due", record.dueDate.toEpochDay())
                        .put("paid", record.paidDate.toEpochDay())
                        .put("overdue", record.wasOverdue)
                )
            }
            return JSONObject()
                .put("subscriptions", subs)
                .put("records", records)
                .toString()
        }

        fun decode(raw: String?): BookData {
            if (raw.isNullOrBlank()) return BookData()
            return runCatching {
                val root = JSONObject(raw)
                val subsArray = root.optJSONArray("subscriptions") ?: JSONArray()
                val subscriptions = ArrayList<Subscription>(subsArray.length())
                for (i in 0 until subsArray.length()) {
                    val o = subsArray.getJSONObject(i)
                    subscriptions.add(
                        Subscription(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            amountCents = o.optLong("amount"),
                            cycle = runCatching { Cycle.valueOf(o.optString("cycle", "MONTHLY")) }
                                .getOrDefault(Cycle.MONTHLY),
                            customDays = o.optInt("customDays", 30),
                            nextDue = LocalDate.ofEpochDay(o.optLong("nextDue", LocalDate.now().toEpochDay())),
                            remindDaysBefore = o.optInt("remind", 3),
                            autoRenew = o.optBoolean("autoRenew", false),
                            repeatReminder = o.optBoolean("repeat", false),
                            notificationsEnabled = o.optBoolean("notify", true),
                            recordOnly = o.optBoolean("recordOnly", false),
                            note = o.optString("note"),
                            createdAt = LocalDate.ofEpochDay(
                                o.optLong("createdAt", LocalDate.now().toEpochDay())
                            ),
                            paidCount = o.optInt("paidCount", 0),
                            totalPaidCents = o.optLong("totalPaid"),
                            lastPaidOn = if (o.isNull("lastPaidOn")) null
                            else LocalDate.ofEpochDay(o.optLong("lastPaidOn"))
                        )
                    )
                }
                val recordsArray = root.optJSONArray("records") ?: JSONArray()
                val records = ArrayList<PaymentRecord>(recordsArray.length())
                for (i in 0 until recordsArray.length()) {
                    val o = recordsArray.getJSONObject(i)
                    records.add(
                        PaymentRecord(
                            id = o.optString("id"),
                            subscriptionId = o.optString("subId"),
                            name = o.optString("name"),
                            amountCents = o.optLong("amount"),
                            dueDate = LocalDate.ofEpochDay(o.optLong("due")),
                            paidDate = LocalDate.ofEpochDay(o.optLong("paid")),
                            wasOverdue = o.optBoolean("overdue", false)
                        )
                    )
                }
                BookData(subscriptions = subscriptions, records = records)
            }.getOrDefault(BookData())
        }
    }
}
