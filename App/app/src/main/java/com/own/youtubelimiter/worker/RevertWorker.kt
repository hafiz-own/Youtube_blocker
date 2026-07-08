package com.own.youtubelimiter.worker

import android.content.Context
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.own.youtubelimiter.data.SettingsManager

class RevertWorker(context: Context, workerParams: WorkerParameters) : Worker(context, workerParams) {
    override fun doWork(): Result {
        Log.d("RevertWorker", "Idle timeout reached. Reverting YouTube limit to 0")
        val settingsManager = SettingsManager(applicationContext)
        settingsManager.limitMinutes = 0
        return Result.success()
    }
}
