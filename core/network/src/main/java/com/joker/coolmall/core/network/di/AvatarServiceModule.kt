package com.joker.coolmall.core.network.di

import com.joker.coolmall.core.network.service.AvatarService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import okhttp3.OkHttpClient
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
internal object AvatarServiceModule {
    /** Keeps profile responses and upload grants off the HTTP logging client. */
    @Provides
    @Singleton
    fun provideAvatarService(retrofit: Retrofit, @FileUploadQualifier client: OkHttpClient): AvatarService =
        retrofit.newBuilder().client(client).build().create(AvatarService::class.java)
}
