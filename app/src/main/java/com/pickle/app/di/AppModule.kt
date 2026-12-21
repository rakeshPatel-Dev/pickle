package com.pickle.app.di

import android.content.Context
import androidx.room.Room
import com.pickle.app.BuildConfig
import com.pickle.app.data.local.CacheDao
import com.pickle.app.data.local.OutboxDao
import com.pickle.app.data.local.PickleDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideSupabaseClient(json: Json): SupabaseClient = createSupabaseClient(
        supabaseUrl = BuildConfig.SUPABASE_URL,
        supabaseKey = BuildConfig.SUPABASE_ANON_KEY
    ) {
        defaultSerializer = KotlinXSerializer(json)
        httpEngine = OkHttp.create()
        install(Auth) {
            alwaysAutoRefresh = true
            autoLoadFromStorage = true
            autoSaveToStorage = true
        }
        install(Postgrest)
        install(Realtime)
    }

    @Provides
    @Singleton
    fun provideHttpClient(json: Json): HttpClient = HttpClient(Android) {
        install(ContentNegotiation) { json(json) }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PickleDatabase =
        Room.databaseBuilder(context, PickleDatabase::class.java, "pickle.db").build()

    @Provides
    fun provideCacheDao(database: PickleDatabase): CacheDao = database.cacheDao()

    @Provides
    fun provideOutboxDao(database: PickleDatabase): OutboxDao = database.outboxDao()
}
