package com.renewbook.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.renewbook.app.data.BookRepository
import com.renewbook.app.data.SettingsRepository
import com.renewbook.app.model.BookData
import com.renewbook.app.model.CleanupSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate

/** 存储页的提示条内容 */
sealed interface StorageMessage {
    data class Success(val text: String) : StorageMessage
    data class Error(val text: String) : StorageMessage
}

class StorageViewModel(app: Application) : AndroidViewModel(app) {

    private val book = BookRepository(app)
    private val settings = SettingsRepository(app)

    val cleanup: StateFlow<CleanupSettings> = settings.cleanup.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        CleanupSettings()
    )

    val data: StateFlow<BookData> = book.data.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        BookData()
    )

    private val _message = MutableStateFlow<StorageMessage?>(null)
    val message: StateFlow<StorageMessage?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    private suspend fun currentCleanup(): CleanupSettings = cleanup.value

    fun setExpiredSubDays(days: Int) {
        viewModelScope.launch {
            val base: CleanupSettings = currentCleanup()
            settings.setCleanup(base.copy(expiredSubDays = days))
        }
    }

    fun setHandledRecordDays(days: Int) {
        viewModelScope.launch {
            val base: CleanupSettings = currentCleanup()
            settings.setCleanup(base.copy(handledRecordDays = days))
        }
    }

    /** 按当前设置立刻清一次 */
    fun purgeNow() {
        viewModelScope.launch {
            val base: CleanupSettings = currentCleanup()
            val before = book.snapshot()
            val after = book.purgeExpired(base.expiredSubDays, base.handledRecordDays)
            val removedSubs = before.subscriptions.size - after.subscriptions.size
            val removedRecords = before.records.size - after.records.size
            _message.value = if (removedSubs == 0 && removedRecords == 0) {
                StorageMessage.Success("没有需要清理的内容")
            } else {
                StorageMessage.Success("已清理 $removedSubs 个过期订阅、$removedRecords 条历史记录")
            }
        }
    }

    /** 首次进存储页时，把之前版本里「默认 autoRenew=true」迁移成默认关闭 */
    fun migrateLegacyDefaults() {
        viewModelScope.launch {
            val current = book.snapshot()
            current.subscriptions.forEach { sub ->
                val stored = book.rawAutoRenew(sub.id)
                if (stored == null) {
                    book.upsert(sub.copy(autoRenew = false))
                }
            }
        }
    }

    fun clearHandledRecords() {
        viewModelScope.launch {
            val before = book.snapshot().records.count { it.wasOverdue }
            book.clearHandledRecords()
            _message.value = StorageMessage.Success(
                if (before == 0) "没有已处理的历史记录" else "已清掉 $before 条已处理的历史记录"
            )
        }
    }

    fun clearExpiredSubscriptions() {
        viewModelScope.launch {
            val base: CleanupSettings = currentCleanup()
            val before = book.snapshot().subscriptions.size
            val after = book.clearExpiredSubscriptions(base.expiredSubDays)
            val removed = before - after.subscriptions.size
            _message.value = StorageMessage.Success(
                if (removed == 0) "没有超过 ${base.expiredSubDays} 天的过期订阅" else "已清掉 $removed 个过期订阅"
            )
        }
    }

    /** 导出：覆盖写入用户选的文件 */
    fun exportTo(uri: Uri) {
        viewModelScope.launch {
            try {
                val snapshot = book.snapshot()
                val json = book.exportJson(snapshot)
                withContext(Dispatchers.IO) {
                    val stream: OutputStream =
                        getApplication<Application>().contentResolver.openOutputStream(uri)
                            ?: error("打不开文件")
                    stream.bufferedWriter(Charsets.UTF_8).use { writer -> writer.write(json) }
                }
                _message.value = StorageMessage.Success(
                    "已导出 ${snapshot.subscriptions.size} 个订阅、${snapshot.records.size} 条记录"
                )
            } catch (e: Exception) {
                _message.value = StorageMessage.Error("导出失败：${e.message ?: "未知错误"}")
            }
        }
    }

    /** 导入：校验后确认，确认时整份覆盖 */
    fun importFrom(uri: Uri, onParsed: (ImportPreview) -> Unit) {
        viewModelScope.launch {
            try {
                val raw: String? = withContext(Dispatchers.IO) {
                    val input: InputStream? =
                        getApplication<Application>().contentResolver.openInputStream(uri)
                    input?.bufferedReader(Charsets.UTF_8)?.use { reader -> reader.readText() }
                }
                val parsed = raw?.let { book.importJson(it) }
                if (parsed == null) {
                    _message.value = StorageMessage.Error("文件不是续费簿的备份，或者已经损坏")
                    return@launch
                }
                onParsed(ImportPreview(parsed))
            } catch (e: Exception) {
                _message.value = StorageMessage.Error("读取失败：${e.message ?: "未知错误"}")
            }
        }
    }

    fun confirmImport(preview: ImportPreview) {
        viewModelScope.launch {
            val imported = book.replaceAll(preview.data)
            _message.value = StorageMessage.Success(
                "已导入并覆盖：${imported.subscriptions.size} 个订阅、${imported.records.size} 条记录"
            )
        }
    }
}

/** 导入前的预览信息 */
data class ImportPreview(val data: BookData) {
    val subscriptionCount: Int get() = data.subscriptions.size
    val recordCount: Int get() = data.records.size
    val pendingCount: Int get() = data.upcoming(LocalDate.now()).size
    val expiredCount: Int get() = data.overdue(LocalDate.now()).size + data.overdueRecords(LocalDate.now()).size
    val handledCount: Int get() = data.records.count { it.wasOverdue }
}

/** 给界面展示的一行统计 */
fun BookData.summaryLine(): String {
    val today = LocalDate.now()
    val pending = upcoming(today).size
    val expired = overdue(today).size + overdueRecords(today).size
    val handled = records.count { it.wasOverdue }
    return "${subscriptions.size} 个订阅 · ${records.size} 条记录（待续 $pending / 过期 $expired / 已处理 $handled）"
}
