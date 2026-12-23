package com.ricardo.diariotreino.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "configuracoes")

val JsonApp = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

class Configuracoes(private val context: Context) {
    private val chaveMeta = intPreferencesKey("meta_semanal")
    private val chaveRascunho = stringPreferencesKey("rascunho_treino")

    val metaSemanal: Flow<Int> = context.dataStore.data.map { it[chaveMeta] ?: 5 }

    suspend fun definirMeta(valor: Int) {
        context.dataStore.edit { it[chaveMeta] = valor.coerceIn(1, 7) }
    }

    suspend fun lerRascunho(): TreinoRascunho? {
        val texto = context.dataStore.data.first()[chaveRascunho] ?: return null
        return runCatching { JsonApp.decodeFromString<TreinoRascunho>(texto) }.getOrNull()
    }

    suspend fun salvarRascunho(r: TreinoRascunho?) {
        context.dataStore.edit {
            if (r == null) it.remove(chaveRascunho)
            else it[chaveRascunho] = JsonApp.encodeToString(TreinoRascunho.serializer(), r)
        }
    }
}
