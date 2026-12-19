package com.orion.stream

import android.app.Application
import com.orion.stream.data.OrionRepository

class OrionApp : Application() {
    lateinit var repository: OrionRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = OrionRepository(this)
    }
}
