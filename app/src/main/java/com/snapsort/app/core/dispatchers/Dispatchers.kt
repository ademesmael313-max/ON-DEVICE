package com.snapsort.app.core.dispatchers

import javax.inject.Qualifier

/**
 * Qualifiers for coroutine dispatchers so data-layer code never touches
 * the main thread for disk or OCR work.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MainDispatcher
