package io.github.origami019.meallens.di

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.origami019.meallens.data.secret.EncryptedSecretStore
import io.github.origami019.meallens.data.secret.KeystoreSecretCipher
import io.github.origami019.meallens.data.secret.SecretCipher
import io.github.origami019.meallens.domain.secret.SecretStore
import javax.inject.Singleton

private val Context.secretDataStore by preferencesDataStore(name = "meallens_secrets")

@Module
@InstallIn(SingletonComponent::class)
object SecurityModule {
    @Provides
    @Singleton
    fun provideSecretCipher(): SecretCipher = KeystoreSecretCipher()

    @Provides
    @Singleton
    fun provideSecretStore(
        @ApplicationContext context: Context,
        cipher: SecretCipher,
    ): SecretStore = EncryptedSecretStore(context.secretDataStore, cipher)
}
