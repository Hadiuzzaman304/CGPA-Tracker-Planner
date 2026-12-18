package com.cgpatracker.app

import android.app.Application
import com.cgpatracker.app.data.CgpaRepository

class CgpaTrackerApp : Application() {
    val repository: CgpaRepository by lazy { CgpaRepository(applicationContext) }
}
