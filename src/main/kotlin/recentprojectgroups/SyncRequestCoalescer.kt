package recentprojectgroups

import java.util.concurrent.atomic.AtomicBoolean

internal class SyncRequestCoalescer(
    private val schedule: (() -> Unit) -> Unit,
    private val sync: () -> Unit,
) {
    private val queued = AtomicBoolean(false)

    fun request() {
        if (!queued.compareAndSet(false, true)) return
        try {
            schedule {
                // 任务开始后收到的请求可以排入下一轮 EDT 回调。
                queued.set(false)
                sync()
            }
        } catch (error: Throwable) {
            queued.set(false)
            throw error
        }
    }
}
