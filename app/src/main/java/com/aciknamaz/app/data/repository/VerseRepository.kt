package com.aciknamaz.app.data.repository

import android.content.Context
import com.aciknamaz.app.data.remote.ApiJson
import com.aciknamaz.app.domain.Verse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer

class VerseRepository(context: Context) {
    private val appContext = context.applicationContext
    @Volatile
    private var cached: List<Verse>? = null

    suspend fun verses(): List<Verse> = withContext(Dispatchers.IO) {
        cached ?: load().also { cached = it }
    }

    private fun load(): List<Verse> {
        val text = appContext.assets.open("verses.json").bufferedReader().use { it.readText() }
        val list = ApiJson.decodeFromString(ListSerializer(Verse.serializer()), text)
        if (list.isEmpty()) throw IllegalStateException("Ayet listesi boş")
        return list
    }
}
