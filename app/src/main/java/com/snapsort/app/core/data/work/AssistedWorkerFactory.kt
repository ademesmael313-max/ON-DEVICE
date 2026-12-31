package com.snapsort.app.core.data.work

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Bridge between WorkManager and Hilt-assisted workers.
 *
 * The workers' `@AssistedInject` constructors make Dagger generate
 * `*_Factory` classes with a `create(Context, WorkerParameters)`
 * method. This factory resolves them through a Hilt entry point
 * and dispatches by worker class name, so worker creation needs
 * no generated multibinding map (and no androidx.hilt annotation
 * processors).
 */
class AssistedWorkerFactory(context: Context) : WorkerFactory() {

    private val creators: Map<String, (Context, WorkerParameters) -> ListenableWorker> =
        EntryPointAccessors.fromApplication(
            context,
            WorkerFactoriesEntryPoint::class.java
        ).let { entryPoint ->
            val scanFactory = entryPoint.scanWorkerFactory()
            val ocrFactory = entryPoint.ocrWorkerFactory()
            val classificationFactory = entryPoint.classificationWorkerFactory()
            mapOf(
                ScanWorker::class.java.name to { appContext: Context, params: WorkerParameters ->
                    scanFactory.create(appContext, params)
                },
                OcrWorker::class.java.name to { appContext: Context, params: WorkerParameters ->
                    ocrFactory.create(appContext, params)
                },
                ClassificationWorker::class.java.name to { appContext: Context, params: WorkerParameters ->
                    classificationFactory.create(appContext, params)
                }
            )
        }

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? =
        creators[workerClassName]?.invoke(appContext, workerParameters)
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkerFactoriesEntryPoint {
    fun scanWorkerFactory(): ScanWorker_Factory
    fun ocrWorkerFactory(): OcrWorker_Factory
    fun classificationWorkerFactory(): ClassificationWorker_Factory
}
