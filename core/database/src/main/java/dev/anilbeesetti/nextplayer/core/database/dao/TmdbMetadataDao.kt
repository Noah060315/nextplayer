package dev.anilbeesetti.nextplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.anilbeesetti.nextplayer.core.database.entities.TmdbMetadataEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TmdbMetadataDao {

    @Query("SELECT * FROM tmdb_metadata")
    fun observeAll(): Flow<List<TmdbMetadataEntity>>

    @Query("SELECT * FROM tmdb_metadata")
    suspend fun getAll(): List<TmdbMetadataEntity>

    @Query("SELECT * FROM tmdb_metadata WHERE uri = :uri")
    suspend fun get(uri: String): TmdbMetadataEntity?

    @Upsert
    suspend fun upsert(entity: TmdbMetadataEntity)

    @Upsert
    suspend fun upsertAll(entities: List<TmdbMetadataEntity>)

    @Query("DELETE FROM tmdb_metadata WHERE uri IN (:uris)")
    suspend fun deleteByUris(uris: List<String>)

    @Query("DELETE FROM tmdb_metadata")
    suspend fun clearAll()
}
