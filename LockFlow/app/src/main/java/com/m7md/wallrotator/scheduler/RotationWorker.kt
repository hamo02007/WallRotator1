package com.m7md.wallrotator.scheduler

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.m7md.wallrotator.data.rotation.WallpaperRotator
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.IOException

@HiltWorker
class RotationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val rotator: WallpaperRotator,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = try {
        rotator.advanceIfDue(WallpaperRotator.WORKER_TOLERANCE_MS)
        Result.success()
    } catch (_: IOException) {
        Result.retry()
    }
}
