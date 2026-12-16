package com.aciknamaz.app.data.repository

import android.content.Context
import com.aciknamaz.app.data.remote.ApiJson
import com.aciknamaz.app.data.remote.EzanVaktiSource
import com.aciknamaz.app.data.remote.HttpJsonClient
import com.aciknamaz.app.data.remote.MtopalLocationSource
import com.aciknamaz.app.domain.DistrictItem
import com.aciknamaz.app.domain.LocationSelection
import com.aciknamaz.app.domain.StateItem
import com.aciknamaz.app.domain.normalizeName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

class LocationRepository(
    context: Context,
    private val http: HttpJsonClient,
    private val settingsRepository: SettingsRepository,
) {
    private val cacheDir = File(context.filesDir, "cache/locations")
    private val mtopal = MtopalLocationSource(http)

    suspend fun states(): Result<List<StateItem>> = runCatching {
        val file = File(cacheDir, "states.json")
        readList(file, StateItem.serializer())?.let { return@runCatching it }
        val body = http.get("${EzanVaktiSource.BASE}/api/locations/states?countryId=${EzanVaktiSource.TR_COUNTRY_ID}")
        val list = parsePrimaryLocations(body).map { StateItem(it.first, it.second) }
        if (list.isEmpty()) throw IllegalStateException("İl listesi boş")
        writeList(file, list, StateItem.serializer())
        list
    }

    suspend fun districts(stateId: String): Result<List<DistrictItem>> = runCatching {
        val file = File(cacheDir, "districts_$stateId.json")
        readList(file, DistrictItem.serializer())?.let { return@runCatching it }
        val body = http.get("${EzanVaktiSource.BASE}/api/locations/districts?stateId=$stateId")
        val list = parsePrimaryLocations(body).map { DistrictItem(it.first, it.second) }
        if (list.isEmpty()) throw IllegalStateException("İlçe listesi boş")
        writeList(file, list, DistrictItem.serializer())
        list
    }

    suspend fun saveLocation(state: StateItem, district: DistrictItem) {
        val base = LocationSelection(
            countryId = EzanVaktiSource.TR_COUNTRY_ID,
            stateId = state.id,
            districtId = district.id,
            stateName = state.name,
            districtName = district.name,
        )
        val resolved = runCatching { attachFallbackIds(base) }.getOrDefault(base)
        settingsRepository.update { it.copy(location = resolved) }
    }

    private suspend fun attachFallbackIds(location: LocationSelection): LocationSelection {
        val states = cachedMtopalStates()
        val fallbackState = states.firstOrNull {
            normalizeName(it.second) == normalizeName(location.stateName)
        } ?: return location
        val districts = cachedMtopalDistricts(fallbackState.first)
        val fallbackDistrict = districts.firstOrNull {
            normalizeName(it.second) == normalizeName(location.districtName)
        } ?: return location.copy(fallbackStateId = fallbackState.first)
        return location.copy(
            fallbackStateId = fallbackState.first,
            fallbackDistrictId = fallbackDistrict.first,
        )
    }

    private suspend fun cachedMtopalStates(): List<Pair<String, String>> {
        val file = File(cacheDir, "fallback_states.json")
        val cached = readList(file, StateItem.serializer())
        if (cached != null) return cached.map { it.id to it.name }
        val list = mtopal.states()
        writeList(file, list.map { StateItem(it.first, it.second) }, StateItem.serializer())
        return list
    }

    private suspend fun cachedMtopalDistricts(stateId: String): List<Pair<String, String>> {
        val file = File(cacheDir, "fallback_districts_$stateId.json")
        val cached = readList(file, StateItem.serializer())
        if (cached != null) return cached.map { it.id to it.name }
        val list = mtopal.districts(stateId)
        writeList(file, list.map { StateItem(it.first, it.second) }, StateItem.serializer())
        return list
    }

    private fun parsePrimaryLocations(body: String): List<Pair<String, String>> {
        val data = (ApiJson.parseToJsonElement(body) as? JsonObject)?.get("data") as? JsonArray ?: return emptyList()
        return data.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = (obj["_id"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            val name = (obj["name"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            if (id != null && name != null) id to name else null
        }
    }

    private suspend fun <T> readList(file: File, serializer: KSerializer<T>): List<T>? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        runCatching { ApiJson.decodeFromString(ListSerializer(serializer), file.readText()) }.getOrNull()
    }

    private suspend fun <T> writeList(file: File, list: List<T>, serializer: KSerializer<T>) {
        withContext(Dispatchers.IO) {
            file.parentFile?.mkdirs()
            file.writeText(ApiJson.encodeToString(ListSerializer(serializer), list))
        }
    }
}
