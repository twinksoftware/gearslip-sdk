package app.seb3thehacker.gearslip.sdk

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.FutureTask

/** Works out answers off the binder thread and drops those nobody waits for any more. */
internal class PendingAnswers(private val workers: ExecutorService = Executors.newCachedThreadPool()) {

    private val pending = ConcurrentHashMap<String, Future<*>>()

    /** Runs [work], then hands its result to [deliver] unless [cancel] came first. */
    fun <T> start(id: String, work: () -> T, deliver: (T) -> Unit) {
        lateinit var task: FutureTask<Unit>
        task = FutureTask {
            val result = work()
            // Only one of this and cancel() gets to remove the entry.
            if (pending.remove(id, task)) deliver(result)
        }
        pending.put(id, task)?.cancel(true)
        workers.execute(task)
    }

    fun cancel(id: String) {
        pending.remove(id)?.cancel(true)
    }

    fun cancelAll() = pending.keys.toList().forEach(::cancel)

    fun close() {
        cancelAll()
        workers.shutdownNow()
    }
}
