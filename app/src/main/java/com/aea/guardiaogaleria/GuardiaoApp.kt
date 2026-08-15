package com.aea.guardiaogaleria

import android.app.Application
import com.aea.guardiaogaleria.data.AppDatabase
import com.aea.guardiaogaleria.data.FileRepository
import com.aea.guardiaogaleria.data.AppPreferences
import com.aea.guardiaogaleria.data.ErrorLogger

class GuardiaoApp : Application() {
    val database by lazy { AppDatabase.create(this) }
    val preferences by lazy { AppPreferences(this) }
    val errorLogger by lazy { ErrorLogger(this, preferences) }
    val repository by lazy { FileRepository(this, database.guardiaoDao(), errorLogger) }

    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            errorLogger.write(
                operation = "FALHA_FATAL_NAO_TRATADA",
                error = error,
                extra = "Thread: ${thread.name}"
            )
            previous?.uncaughtException(thread, error)
        }
    }
}
