package dev.ticker.converter.trips

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/** Room's own migration test runs on a device and would wipe the app, so the exported schemas are compared here. */
class TripsSchemaTest {
    private fun database(version: Int): JsonObject = Json.parseToJsonElement(
        File("schemas/dev.ticker.converter.trips.data.TripsDatabase/$version.json").readText(),
    ).jsonObject.getValue("database").jsonObject

    private fun fields(db: JsonObject, table: String): List<JsonObject> = db.getValue("entities").jsonArray
        .map { it.jsonObject }.single { it.getValue("tableName").jsonPrimitive.content == table }
        .getValue("fields").jsonArray.map { it.jsonObject }

    @Test fun v2AddsNullableCategoryOnly() {
        val one = database(1)
        val two = database(2)
        assertEquals(2, two.getValue("version").jsonPrimitive.int)
        val category = fields(two, "entry").single { it.getValue("columnName").jsonPrimitive.content == "category" }
        assertEquals("TEXT", category.getValue("affinity").jsonPrimitive.content)
        assertFalse(category["notNull"]?.jsonPrimitive?.boolean ?: false)
        assertEquals(fields(one, "entry"), fields(two, "entry") - category)
        assertEquals(fields(one, "trip"), fields(two, "trip"))
    }

    @Test fun autoMigrationIsGenerated() {
        Class.forName("dev.ticker.converter.trips.data.TripsDatabase_AutoMigration_1_2_Impl", false, javaClass.classLoader)
    }
}
