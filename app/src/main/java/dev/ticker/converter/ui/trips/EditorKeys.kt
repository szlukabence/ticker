package dev.ticker.converter.ui.trips

import java.util.concurrent.atomic.AtomicInteger

/**
 * ViewModel keys for the editor dialogs. They only ever grow for the life of the process, so a dialog that opens
 * again never finds the ViewModel (and its old draft or "saving" flag) of an earlier one, even when the screen
 * that opened it was rebuilt and its own counters went back to zero.
 */
object EditorKeys {
    private val counter = AtomicInteger()
    fun next(): Int = counter.incrementAndGet()
}
