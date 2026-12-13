package nl.arnoldkolkman.laadwacht.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import nl.arnoldkolkman.laadwacht.data.db.AppDatabase
import nl.arnoldkolkman.laadwacht.data.db.FavoriteDao
import nl.arnoldkolkman.laadwacht.data.db.NotifyStateDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "laadwacht.db").build()

    @Provides
    fun favoriteDao(db: AppDatabase): FavoriteDao = db.favorites()

    @Provides
    fun notifyStateDao(db: AppDatabase): NotifyStateDao = db.notifyState()
}
