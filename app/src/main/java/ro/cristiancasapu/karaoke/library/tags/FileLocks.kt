package ro.cristiancasapu.karaoke.library.tags

import java.util.concurrent.locks.ReentrantLock

/**
 * One lock per file path, shared by every tag write and every move/rename (spec „Favorite și stele”, safety), so
 * the rating writer and the organizer never work on the same file at once. Plain thread locks: the callers run on
 * WorkManager and IO threads. A path's entry is dropped when nobody holds or waits for it.
 */
object FileLocks {
    private class Entry { val lock = ReentrantLock(); var users = 0 }

    private val map = HashMap<String, Entry>()

    fun <T> withPath(path: String, block: () -> T): T {
        val e = synchronized(map) { map.getOrPut(path) { Entry() }.also { it.users++ } }
        e.lock.lock()
        try {
            return block()
        } finally {
            e.lock.unlock()
            synchronized(map) { if (--e.users == 0) map.remove(path) }
        }
    }

    internal fun size(): Int = synchronized(map) { map.size }
}
