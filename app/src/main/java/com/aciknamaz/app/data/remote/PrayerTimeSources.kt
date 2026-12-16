package com.aciknamaz.app.data.remote

import com.aciknamaz.app.domain.DayTimes
import com.aciknamaz.app.domain.LocationSelection
import com.aciknamaz.app.domain.normalizeName
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.YearMonth

val ApiJson = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

interface PrayerTimeSource {
    val name: String
    suspend fun fetchMonth(location: LocationSelection, yearMonth: YearMonth): List<DayTimes>
}

@Serializable
data class PrimaryTimesDto(
    val imsak: String? = null,
    val gunes: String? = null,
    val ogle: String? = null,
    val ikindi: String? = null,
    val aksam: String? = null,
    val yatsi: String? = null,
)

@Serializable
data class PrimaryDayDto(
    val date: String? = null,
    val times: PrimaryTimesDto? = null,
)

@Serializable
data class PrimaryResponseDto(
    val success: Boolean = false,
    val data: List<PrimaryDayDto> = emptyList(),
)

@Serializable
data class MtopalDayDto(
    @SerialName("Imsak") val imsak: String? = null,
    @SerialName("Gunes") val gunes: String? = null,
    @SerialName("Ogle") val ogle: String? = null,
    @SerialName("Ikindi") val ikindi: String? = null,
    @SerialName("Aksam") val aksam: String? = null,
    @SerialName("Yatsi") val yatsi: String? = null,
    @SerialName("MiladiTarihKisa") val date: String? = null,
)

class EzanVaktiSource(private val http: HttpJsonClient) : PrayerTimeSource {
    override val name = "Ezan Vakti İmsakiyem"

    override suspend fun fetchMonth(location: LocationSelection, yearMonth: YearMonth): List<DayTimes> {
        val start = yearMonth.atDay(1).toString()
        val end = yearMonth.atEndOfMonth().toString()
        val url = "$BASE/api/prayer-times/${location.districtId}/range?startDate=$start&endDate=$end"
        val body = http.get(url)
        return PrayerTimeMapper.parsePrimary(body, yearMonth)
    }

    companion object {
        const val BASE = "https://ezanvakti.imsakiyem.com"
        const val TR_COUNTRY_ID = "2"
    }
}

class MtopalLocationSource(private val http: HttpJsonClient) {
    suspend fun states(): List<Pair<String, String>> {
        val body = http.get("${MtopalSource.BASE}/sehirler/2")
        return ApiJson.decodeFromString<List<MtopalStateDto>>(body).mapNotNull { dto ->
            val id = dto.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = dto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            id to name
        }
    }

    suspend fun districts(stateId: String): List<Pair<String, String>> {
        val body = http.get("${MtopalSource.BASE}/ilceler/$stateId")
        return ApiJson.decodeFromString<List<MtopalDistrictDto>>(body).mapNotNull { dto ->
            val id = dto.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = dto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            id to name
        }
    }
}

@Serializable
data class MtopalStateDto(
    @SerialName("SehirID") val id: String? = null,
    @SerialName("SehirAdi") val name: String? = null,
)

@Serializable
data class MtopalDistrictDto(
    @SerialName("IlceID") val id: String? = null,
    @SerialName("IlceAdi") val name: String? = null,
)

class MtopalSource(
    private val http: HttpJsonClient,
    private val locationSource: MtopalLocationSource = MtopalLocationSource(http),
) : PrayerTimeSource {
    override val name = "Namaz Vakti API (mtopal)"

    override suspend fun fetchMonth(location: LocationSelection, yearMonth: YearMonth): List<DayTimes> {
        val districtId = resolveDistrictId(location)
        val body = http.get("${BASE}/vakitler/$districtId")
        return PrayerTimeMapper.parseMtopal(body, yearMonth)
    }

    private suspend fun resolveDistrictId(location: LocationSelection): String {
        location.fallbackDistrictId?.let { return it }
        val stateId = location.fallbackStateId ?: run {
            val states = locationSource.states()
            states.firstOrNull { normalizeName(it.second) == normalizeName(location.stateName) }?.first
                ?: throw IllegalStateException("İl eşleşmesi bulunamadı: ${location.stateName}")
        }
        val districts = locationSource.districts(stateId)
        return districts.firstOrNull {
            normalizeName(it.second) == normalizeName(location.districtName)
        }?.first ?: throw IllegalStateException("İlçe eşleşmesi bulunamadı: ${location.districtName}")
    }

    companion object {
        const val BASE = "https://namazvakti.mtopal.dev"
    }
}
