package fr.candelaresi.serelina.ui.platform

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEYSTORE = "AndroidKeyStore"
private const val KEY_ALIAS = "serelina.session"
private const val PREFERENCE = "token"
private const val AES_GCM = "AES/GCM/NoPadding"
private const val IV_BYTES = 12
private const val TAG_BITS = 128

/**
 * Le jeton, chiffré par une clé qui ne sort jamais de la puce du téléphone (Android Keystore, le pendant de DPAPI).
 * Écrit à la main : la bibliothèque d'Android qui le faisait (`EncryptedSharedPreferences`) est abandonnée.
 */
internal class KeystoreTokenStore(context: Context) : TokenStore {
    private val preferences = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    override fun read(): String? {
        val stored = preferences.getString(PREFERENCE, null) ?: return null
        // Une clé perdue ou un fichier abîmé ne se répare pas : la personne se reconnecte.
        return vault { decrypt(Base64.decode(stored, Base64.NO_WRAP)) }.also { if (it == null) clear() }
    }

    override fun write(token: String) {
        // Quelques téléphones ont un coffre défaillant : la session durera alors le temps de ce lancement.
        val stored = vault { Base64.encodeToString(encrypt(token), Base64.NO_WRAP) } ?: return clear()
        preferences.edit().putString(PREFERENCE, stored).apply()
    }

    override fun clear() = preferences.edit().remove(PREFERENCE).apply()

    /** Ce que lève le coffre d'Android quand il est abîmé ; `ProviderException` n'est pas une `GeneralSecurityException`. */
    private inline fun <T> vault(action: () -> T): T? = try {
        action()
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: ProviderException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun encrypt(token: String): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return cipher.iv + cipher.doFinal(token.encodeToByteArray())
    }

    private fun decrypt(bytes: ByteArray): String {
        // Avant le constructeur ci-dessous, qui lève une autre exception sur un contenu trop court.
        require(bytes.size > IV_BYTES)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
        return cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        return keyStore.getKey(KEY_ALIAS, null) as SecretKey? ?: newKey()
    }

    private fun newKey(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
        init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        generateKey()
    }
}
