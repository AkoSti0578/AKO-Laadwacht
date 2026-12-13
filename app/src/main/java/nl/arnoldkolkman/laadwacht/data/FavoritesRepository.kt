package nl.arnoldkolkman.laadwacht.data

import kotlinx.coroutines.flow.Flow
import nl.arnoldkolkman.laadwacht.data.db.FavoriteDao
import nl.arnoldkolkman.laadwacht.data.db.FavoriteEntity
import nl.arnoldkolkman.laadwacht.data.db.NotifyStateDao
import nl.arnoldkolkman.laadwacht.geofence.GeofenceManager
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FavoritesRepository @Inject constructor(
    private val dao: FavoriteDao,
    private val notifyState: NotifyStateDao,
    private val geofences: GeofenceManager,
) {
    val favorites: Flow<List<FavoriteEntity>> = dao.observeAll()

    fun observe(id: String): Flow<FavoriteEntity?> = dao.observe(id)

    suspend fun save(location: ChargingLocation, name: String, radiusMeters: Int) {
        val existing = dao.get(location.id)
        dao.upsert(
            FavoriteEntity(
                locationId = location.id,
                name = name.ifBlank { location.address },
                latitude = location.latitude,
                longitude = location.longitude,
                address = location.address,
                operatorName = location.operatorName,
                radiusMeters = radiusMeters.coerceIn(MIN_RADIUS, MAX_RADIUS),
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            ),
        )
        geofences.sync()
    }

    suspend fun update(favorite: FavoriteEntity, name: String, radiusMeters: Int) {
        dao.upsert(favorite.copy(name = name.ifBlank { favorite.address }, radiusMeters = radiusMeters.coerceIn(MIN_RADIUS, MAX_RADIUS)))
        geofences.sync()
    }

    suspend fun remove(id: String) {
        dao.delete(id)
        notifyState.delete(id)
        geofences.sync()
    }

    companion object {
        const val MIN_RADIUS = 500
        const val MAX_RADIUS = 10_000
    }
}
