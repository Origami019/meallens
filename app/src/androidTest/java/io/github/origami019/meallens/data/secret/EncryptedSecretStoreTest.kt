package io.github.origami019.meallens.data.secret

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.origami019.meallens.data.local.AiProvider
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EncryptedSecretStoreTest {
    private lateinit var scope: CoroutineScope
    private lateinit var file: File
    private lateinit var store: EncryptedSecretStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        file = context.preferencesDataStoreFile("test_secrets_${UUID.randomUUID()}")
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { file }
        store = EncryptedSecretStore(dataStore, KeystoreSecretCipher())
    }

    @After
    fun tearDown() {
        scope.cancel()
        file.delete()
    }

    @Test
    fun savesReadsAndClearsBothProviders() = runBlocking {
        store.saveApiKey(AiProvider.QWEN, "sk-qwen-test-123")
        store.saveApiKey(AiProvider.DEEPSEEK, "sk-deepseek-test-456")

        assertEquals("sk-qwen-test-123", store.getApiKey(AiProvider.QWEN))
        assertEquals("sk-deepseek-test-456", store.getApiKey(AiProvider.DEEPSEEK))
        assertTrue(store.hasApiKey(AiProvider.QWEN))

        store.clearApiKey(AiProvider.QWEN)

        assertNull(store.getApiKey(AiProvider.QWEN))
        assertFalse(store.hasApiKey(AiProvider.QWEN))
        assertEquals("sk-deepseek-test-456", store.getApiKey(AiProvider.DEEPSEEK))
    }

    @Test
    fun plaintextKeyIsNotWrittenToTheDataStoreFile() = runBlocking {
        val plaintext = "sk-plaintext-must-not-appear"
        store.saveApiKey(AiProvider.QWEN, plaintext)

        assertTrue(file.exists())
        val raw = file.readBytes().toString(Charsets.ISO_8859_1)
        assertFalse(raw.contains(plaintext))
        assertEquals(plaintext, store.getApiKey(AiProvider.QWEN))
    }

    @Test
    fun keySurvivesNewDataStoreInstance() = runBlocking {
        store.saveApiKey(AiProvider.QWEN, "sk-restart-test")
        scope.cancel()

        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val restartedDataStore = PreferenceDataStoreFactory.create(scope = scope) { file }
        val restartedStore = EncryptedSecretStore(restartedDataStore, KeystoreSecretCipher())

        assertEquals("sk-restart-test", restartedStore.getApiKey(AiProvider.QWEN))
    }
}
