package com.cartoonplayer.app

import android.app.Application
import androidx.room.Room
import com.cartoonplayer.app.data.AppDatabase
import com.cartoonplayer.app.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class CartoonApp : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var repository: LibraryRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        val db = Room.databaseBuilder(this, AppDatabase::class.java, "cartoon.db")
            .fallbackToDestructiveMigration()
            .build()
        repository = LibraryRepository(this, db, prefs, appScope)
    }
}
