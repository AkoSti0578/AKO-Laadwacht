package nl.arnoldkolkman.laadwacht.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val locationId: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val operatorName: String?,
    /** Naderingsstraal van de geofence, 500–10.000 m. */
    val radiusMeters: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Anti-spam- en herhaalcheckstatus per locatie. */
@Entity(tableName = "notify_state")
data class NotifyStateEntity(
    @PrimaryKey val locationId: String,
    val lastNotifiedAt: Long? = null,
    val lastAvailable: Int? = null,
    val lastCheckedAt: Long? = null,
)

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites")
    suspend fun all(): List<FavoriteEntity>

    @Query("SELECT * FROM favorites WHERE locationId = :id")
    suspend fun get(id: String): FavoriteEntity?

    @Query("SELECT * FROM favorites WHERE locationId = :id")
    fun observe(id: String): Flow<FavoriteEntity?>

    @Upsert
    suspend fun upsert(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE locationId = :id")
    suspend fun delete(id: String)
}

@Dao
interface NotifyStateDao {
    @Query("SELECT * FROM notify_state WHERE locationId = :id")
    suspend fun get(id: String): NotifyStateEntity?

    @Upsert
    suspend fun upsert(state: NotifyStateEntity)

    @Query("DELETE FROM notify_state WHERE locationId = :id")
    suspend fun delete(id: String)
}

@Database(entities = [FavoriteEntity::class, NotifyStateEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favorites(): FavoriteDao
    abstract fun notifyState(): NotifyStateDao
}
