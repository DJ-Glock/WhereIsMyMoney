package ru.glockapps.whereismymoney.model.services.modules

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ru.glockapps.whereismymoney.model.api.HolidaysApi
import ru.glockapps.whereismymoney.model.api.NagerHolidaysClient

@Suppress("Unused")
@Module
@InstallIn(SingletonComponent::class)
abstract class HolidaysService {
    @Binds
    abstract fun bindHolidaysApi(client: NagerHolidaysClient): HolidaysApi
}
