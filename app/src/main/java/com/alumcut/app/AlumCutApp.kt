package com.alumcut.app

import android.app.Application
import com.alumcut.app.data.AlumCutDatabase
import com.alumcut.app.data.AlumCutRepository

class AlumCutApp : Application() {
    val database: AlumCutDatabase by lazy { AlumCutDatabase.getInstance(this) }
    val repository: AlumCutRepository by lazy { AlumCutRepository(database) }
}
