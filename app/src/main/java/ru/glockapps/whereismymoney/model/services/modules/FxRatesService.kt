package ru.glockapps.whereismymoney.model.services.modules

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ru.glockapps.whereismymoney.model.rest_api.FXRatesAPIClient
import ru.glockapps.whereismymoney.model.rest_api.FxRatesApi

@Suppress("Unused")
@Module
@InstallIn(SingletonComponent::class)
abstract class FxRatesService {
    @Binds
    abstract fun bindFxRatesApi(client: FXRatesAPIClient): FxRatesApi
}
