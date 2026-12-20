package com.renewbook.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.renewbook.app.data.BookRepository
import com.renewbook.app.model.BookData
import com.renewbook.app.model.PaymentRecord
import com.renewbook.app.model.Subscription
import com.renewbook.app.reminder.ReminderCenter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 通知点进来要打开哪一条订阅 */
object DeepLink {
    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending

    fun openSubscription(id: String) {
        _pending.value = id
    }

    fun consume() {
        _pending.value = null
    }
}

class BookViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = BookRepository(app)

    val data: StateFlow<BookData> = repository.data.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        BookData()
    )

    fun save(subscription: Subscription) {
        viewModelScope.launch {
            repository.upsert(subscription)
            // 日期变了，旧通知就没意义了，直接撤掉；新的那轮由每天的检查补上
            ReminderCenter.cancelNotification(getApplication<Application>(), subscription.id)
        }
    }

    /**
     * 删除后 15 秒内可以撤销：
     * 先把整条订阅和它的续费记录扣在内存里，等撤销或超时再真正落库。
     * 这样撤销时能原样放回去（含历史支出），而不是重新建一条空的。
     */
    private var pendingUndo: PendingDelete? = null
    private var pendingJob: Job? = null

    private class PendingDelete(
        val subscription: Subscription,
        val records: List<PaymentRecord>
    )

    fun delete(id: String) {
        val current = data.value
        val sub = current.find(id) ?: return
        pendingUndo = PendingDelete(
            subscription = sub,
            records = current.records.filter { it.subscriptionId == id }
        )
        pendingJob?.cancel()
        viewModelScope.launch {
            repository.delete(id)
            ReminderCenter.cancelNotification(getApplication<Application>(), id)
        }
        // 到时后彻底放弃这条撤销记录（数据已经出库，这里只是清内存）
        pendingJob = viewModelScope.launch {
            delay(UNDO_WINDOW_MS)
            pendingUndo = null
        }
    }

    fun hasPendingUndo(): Boolean = pendingUndo != null

    /** 撤销删除：把订阅和它的续费记录原样放回去 */
    fun undoDelete(): Boolean {
        val pending = pendingUndo ?: return false
        pendingUndo = null
        pendingJob?.cancel()
        pendingJob = null
        viewModelScope.launch {
            repository.restore(pending.subscription, pending.records)
        }
        return true
    }

    private companion object {
        const val UNDO_WINDOW_MS = 15_000L
    }

    fun markPaid(id: String) {
        viewModelScope.launch {
            repository.markPaid(id)
            ReminderCenter.cancelNotification(getApplication<Application>(), id)
        }
    }

    /** 只记录项目「重新续费」：转成正常订阅，日期顺延到下一期，并重新开始提醒 */
    fun renewAgain(id: String, today: java.time.LocalDate = java.time.LocalDate.now()) {
        viewModelScope.launch {
            val sub = data.value.find(id) ?: return@launch
            // 从「今天」往后推一个周期，避免顺延完还是过去的日期
            var next = sub.advance(today)
            var guard = 0
            while (next.isBefore(today.plusDays(1)) && guard < 240) {
                next = sub.advance(next)
                guard++
            }
            repository.upsert(
                sub.copy(
                    recordOnly = false,
                    notificationsEnabled = true,
                    nextDue = next,
                    autoRenew = false
                )
            )
            ReminderCenter.cancelNotification(getApplication<Application>(), id)
        }
    }

    fun undoPaid(id: String) {
        viewModelScope.launch {
            repository.undoLastPayment(id)
            ReminderCenter.cancelNotification(getApplication<Application>(), id)
        }
    }
}
