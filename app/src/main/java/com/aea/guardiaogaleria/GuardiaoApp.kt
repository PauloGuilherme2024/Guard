package com.aea.guardiaogaleria

import android.app.Application
import com.aea.guardiaogaleria.data.AppDatabase
import com.aea.guardiaogaleria.data.FileRepository

class GuardiaoApp : Application() {
    val database by lazy { AppDatabase.create(this) }
    val repository by lazy { FileRepository(this, database.guardiaoDao()) }
}
