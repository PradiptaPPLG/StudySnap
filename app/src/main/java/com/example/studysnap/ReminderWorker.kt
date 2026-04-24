package com.example.studysnap

import android.content.Context
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters

class ReminderWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    private val TAG = "ReminderWorker"

    override fun doWork(): Result {
        Log.d(TAG, "Worker execution started")
        val title = inputData.getString("title") ?: "Deadline Tugas"
        val message = inputData.getString("message") ?: "Ada tugas yang deadline besok!"

        val notificationHelper = NotificationHelper(context)
        notificationHelper.showNotification(title, message)

        Log.d(TAG, "Worker execution finished successfully")
        return Result.success()
    }
}
