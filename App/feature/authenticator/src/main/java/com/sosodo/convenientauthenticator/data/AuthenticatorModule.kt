package com.sosodo.convenientauthenticator.data

import android.content.Context
import androidx.work.WorkManager
import com.sosodo.convenientauthenticator.domain.AuthenticatorRepository
import com.sosodo.convenientauthenticator.domain.SyncRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ViewModelScoped
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object AuthenticatorModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context) = AuthenticatorDatabase.open(context)

    @Provides
    fun dao(database: AuthenticatorDatabase) = database.entries()

    @Provides
    @Singleton
    fun api(session: Session) = createEntryApi(session)

    @Provides
    fun workManager(@ApplicationContext context: Context) = WorkManager.getInstance(context)
}

@Module
@InstallIn(ViewModelComponent::class)
internal interface RepositoryModule {
    @Binds
    fun store(source: LocalDataSource): EntryStore

    @Binds
    @ViewModelScoped
    fun entries(repository: DefaultAuthenticatorRepository): AuthenticatorRepository

    @Binds
    fun sync(repository: DefaultSyncRepository): SyncRepository
}
