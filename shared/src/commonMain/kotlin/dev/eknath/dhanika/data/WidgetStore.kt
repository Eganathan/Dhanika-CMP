package dev.eknath.dhanika.data

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import dev.eknath.state.Answer
import dev.eknath.state.answerOf
import dev.eknath.dhanika.widget.defaultWidgetLayout
import dev.eknath.widgetkit.WidgetLayout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

/** A widget someone built. [layout] is the library's JSON: names and settings, never amounts. */
@Entity(tableName = "widget_designs")
@Serializable
data class SavedDesign(@PrimaryKey(autoGenerate = true) val id: Long = 0, val layout: String)

/** Which design a widget on the Home Screen shows. [widgetId] comes from the system. */
@Entity(tableName = "widget_places")
data class WidgetPlace(@PrimaryKey val widgetId: Int, val designId: Long)

@Dao
interface WidgetDao {
    @Query("SELECT * FROM widget_designs ORDER BY id") fun designs(): Flow<List<SavedDesign>>
    @Query("SELECT * FROM widget_places") fun places(): Flow<List<WidgetPlace>>
    @Upsert suspend fun save(design: SavedDesign): Long
    @Upsert suspend fun save(place: WidgetPlace)
    @Query("DELETE FROM widget_designs WHERE id = :id") suspend fun deleteDesign(id: Long)
    @Query("DELETE FROM widget_places WHERE widgetId = :widgetId") suspend fun deletePlace(widgetId: Int)
}

data class Design(val id: Long, val layout: WidgetLayout)

class WidgetStore(private val dao: WidgetDao) {
    /** Never empty: before anything is saved there is one to start from, with id 0. */
    val designs: Flow<List<Design>> = dao.designs().map { saved ->
        saved.map { Design(it.id, read(it.layout)) }.ifEmpty { listOf(Design(0, defaultWidgetLayout)) }
    }

    /** What the widget [widgetId] shows. One without a design of its own, or with a deleted one, shows the first. */
    fun layoutOf(widgetId: Int): Flow<WidgetLayout> = combine(designs, dao.places()) { designs, places ->
        val chosen = places.find { it.widgetId == widgetId }?.designId
        (designs.find { it.id == chosen } ?: designs.first()).layout
    }.distinctUntilChanged()

    suspend fun save(design: Design): Answer<*> = answerOf { dao.save(SavedDesign(design.id, design.layout.toJson())) }
    suspend fun delete(id: Long): Answer<*> = answerOf { dao.deleteDesign(id) }
    suspend fun place(widgetId: Int, designId: Long) = dao.save(WidgetPlace(widgetId, designId))
    suspend fun removePlace(widgetId: Int) = dao.deletePlace(widgetId)

    private fun read(json: String): WidgetLayout = try {
        WidgetLayout.fromJson(json)
    } catch (e: IllegalArgumentException) {
        defaultWidgetLayout
    }
}
