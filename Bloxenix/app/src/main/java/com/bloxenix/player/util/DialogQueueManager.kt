package com.bloxenix.player.util

import java.util.LinkedList

object DialogQueueManager {
    private val queue = LinkedList<() -> Unit>()
    private var isShowingDialog = false

    fun enqueue(dialogLauncher: () -> Unit) {
        queue.add(dialogLauncher)
        processNext()
    }

    @Synchronized
    private fun processNext() {
        if (isShowingDialog) return
        if (queue.isEmpty()) return

        val next = queue.poll() ?: return
        isShowingDialog = true
        try {
            next()
        } catch (_: Throwable) {
            isShowingDialog = false
            processNext()
        }
    }

    fun onDialogDismissed() {
        isShowingDialog = false
        processNext()
    }

    fun clear() {
        queue.clear()
        isShowingDialog = false
    }
}
