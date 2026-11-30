package com.losk.lemacdatalab.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Cifra y descifra textos. Se usa una interfaz para poder reemplazarla en pruebas. */
interface Cifrador {
    fun cifrar(texto: String): String
    fun descifrar(texto: String): String
}

/** Sin cifrado: solo para pruebas en las que no existe el Android Keystore. */
object SinCifrado : Cifrador {
    override fun cifrar(texto: String) = texto
    override fun descifrar(texto: String) = texto
}

/**
 * Cifrado con una clave AES guardada en el Android Keystore (contraparte 2.2).
 * - La clave nunca sale del Keystore: ni la app ni un respaldo pueden leerla.
 * - Se usa para el token de la API y para los textos libres de los registros en Room
 *   (categoría, contexto, estrategia, nota y versiones anteriores).
 * Formato guardado: "enc1:" + Base64(IV de 12 bytes + texto cifrado).
 * Un valor sin el prefijo se devuelve tal cual (datos antiguos sin cifrar).
 */
class KeystoreCifrador(private val alias: String = "lemac_datos") : Cifrador {

    private fun clave(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existente = keyStore.getKey(alias, null) as SecretKey?
        if (existente != null) return existente

        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val especificacion = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generador.init(especificacion)
        return generador.generateKey()
    }

    override fun cifrar(texto: String): String {
        if (texto.isEmpty()) return texto
        val cipher = Cipher.getInstance(TRANSFORMACION)
        cipher.init(Cipher.ENCRYPT_MODE, clave())
        val cifrado = cipher.doFinal(texto.toByteArray(Charsets.UTF_8))
        return PREFIJO + Base64.getEncoder().encodeToString(cipher.iv + cifrado)
    }

    override fun descifrar(texto: String): String {
        if (!texto.startsWith(PREFIJO)) return texto
        return try {
            val bytes = Base64.getDecoder().decode(texto.removePrefix(PREFIJO))
            val iv = bytes.copyOfRange(0, 12)
            val datos = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMACION)
            cipher.init(Cipher.DECRYPT_MODE, clave(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(datos), Charsets.UTF_8)
        } catch (e: Exception) {
            // Si la clave ya no existe (p. ej. se borraron los datos de la app) no se puede recuperar el texto.
            ""
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMACION = "AES/GCM/NoPadding"
        const val PREFIJO = "enc1:"
    }
}
