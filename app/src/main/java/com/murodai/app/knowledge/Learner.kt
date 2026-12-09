package com.murodai.app.knowledge

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.murodai.app.MurodApplication
import java.util.concurrent.TimeUnit

/**
 * Avtomatik o'rganish: obuna bo'lingan RSS manbalar va mavzular bo'yicha yangi ma'lumotlarni
 * internetdan olib bilim bazasiga qo'shadi. Fon vazifasi (WorkManager) har 6 soatda, faqat internet bo'lsa.
 */
class Learner(private val db: KnowledgeDb, private val web: WebAccess) {

    data class Report(val added: Int, val errors: List<String>)

    suspend fun updateAll(): Report {
        var added = 0
        val errors = mutableListOf<String>()
        for (f in db.feeds()) {
            try {
                web.feed(f.url).take(15).forEach { item ->
                    if (item.link.isNotBlank() && !db.hasUrl(item.link)) {
                        db.addDoc(item.title, "${item.title}\n\n${item.summary}", f.title.ifBlank { f.url }, item.link, "rss")
                        added++
                    }
                }
                db.touchFeed(f.id)
            } catch (t: Throwable) { errors += "${f.url}: ${t.message}" }
        }
        for (t in db.topics()) {
            try {
                added += learnTopic(t.topic, maxPages = 2)
                db.touchTopic(t.id)
            } catch (e: Throwable) { errors += "${t.topic}: ${e.message}" }
        }
        return Report(added, errors)
    }

    /** Mavzu bo'yicha internetdan qidirib, eng yaxshi sahifalarni o'qib bazaga saqlaydi. */
    suspend fun learnTopic(topic: String, maxPages: Int = 3): Int {
        var added = 0
        for (r in web.search(topic, maxPages + 2)) {
            if (added >= maxPages) break
            if (db.hasUrl(r.url)) continue
            val page = runCatching { web.read(r.url, 12_000) }.getOrNull() ?: continue
            if (page.text.length < 200) continue
            db.addDoc(page.title.ifBlank { r.title }, page.text, "Mavzu: $topic", r.url, "web")
            added++
        }
        return added
    }

    companion object {
        const val WORK = "murod-auto-learn"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) { wm.cancelUniqueWork(WORK); return }
            val req = PeriodicWorkRequestBuilder<LearnWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}

class LearnWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = (applicationContext as MurodApplication).graph
        return runCatching { graph.learner.updateAll() }.fold({ Result.success() }, { Result.retry() })
    }
}
