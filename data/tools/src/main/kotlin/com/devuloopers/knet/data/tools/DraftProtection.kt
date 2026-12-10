package com.devuloopers.knet.data.tools

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Crypt32Util
import com.sun.jna.platform.win32.WinCrypt
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import java.io.IOException
import java.nio.file.Path
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64

/** Encrypts and authenticates draft bytes without storing a recoverable key beside them. */
internal interface DraftProtector {
    fun encrypt(plaintext: ByteArray): ByteArray
    fun decrypt(ciphertext: ByteArray): ByteArray
}

internal fun platformDraftProtector(directory: Path): DraftProtector {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    return when {
        os.startsWith("windows") -> WindowsDraftProtector
        os.startsWith("mac") -> AesDraftProtector(MacDraftKeyStore(keyAccount(directory)))
        os.startsWith("linux") -> AesDraftProtector(LinuxDraftKeyStore(keyAccount(directory)))
        else -> UnavailableDraftProtector
    }
}

private object WindowsDraftProtector : DraftProtector {
    // DPAPI creates the protected blob directly, using the logged-in Windows user's profile.
    override fun encrypt(plaintext: ByteArray): ByteArray =
        Crypt32Util.cryptProtectData(plaintext, WinCrypt.CRYPTPROTECT_UI_FORBIDDEN)

    override fun decrypt(ciphertext: ByteArray): ByteArray =
        Crypt32Util.cryptUnprotectData(ciphertext, WinCrypt.CRYPTPROTECT_UI_FORBIDDEN)
}

private object UnavailableDraftProtector : DraftProtector {
    override fun encrypt(plaintext: ByteArray): ByteArray = throw IOException("Protected storage is unavailable")
    override fun decrypt(ciphertext: ByteArray): ByteArray = throw IOException("Protected storage is unavailable")
}

internal interface DraftKeyStore {
    fun read(): ByteArray?
    fun create(key: ByteArray)
}

/** AES-GCM for platforms whose keyrings store the small key rather than the comparison buffer. */
internal class AesDraftProtector(private val keys: DraftKeyStore) : DraftProtector {
    private val random = SecureRandom()

    override fun encrypt(plaintext: ByteArray): ByteArray {
        val key = keys.read() ?: ByteArray(KEY_BYTES).also { fresh ->
            random.nextBytes(fresh)
            try { keys.create(fresh) } catch (failure: Exception) {
                fresh.fill(0)
                throw failure
            }
        }
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        return try {
            nonce + cipher(Cipher.ENCRYPT_MODE, key, nonce).doFinal(plaintext)
        } finally {
            key.fill(0)
        }
    }

    override fun decrypt(ciphertext: ByteArray): ByteArray {
        if (ciphertext.size < NONCE_BYTES + TAG_BITS / 8) throw IOException("Incomplete encrypted draft")
        val key = keys.read() ?: throw IOException("The draft key is unavailable")
        return try {
            val nonce = ciphertext.copyOfRange(0, NONCE_BYTES)
            cipher(Cipher.DECRYPT_MODE, key, nonce).doFinal(ciphertext, NONCE_BYTES, ciphertext.size - NONCE_BYTES)
        } finally {
            key.fill(0)
        }
    }

    private fun cipher(mode: Int, key: ByteArray, nonce: ByteArray): Cipher {
        if (key.size != KEY_BYTES) throw IOException("Invalid draft key")
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD("KNet Tools draft v1".encodeToByteArray())
        }
    }
}

private fun keyAccount(directory: Path): String =
    MessageDigest.getInstance("SHA-256").digest(directory.toString().encodeToByteArray()).toHexString()

private class MacDraftKeyStore(account: String) : DraftKeyStore {
    private val name = DRAFT_KEY_SERVICE.encodeToByteArray()
    private val accountName = account.encodeToByteArray()
    private val security by lazy { Native.load("Security", SecurityKit::class.java) }

    override fun read(): ByteArray? {
        val length = IntByReference()
        val content = PointerByReference()
        val status = security.SecKeychainFindGenericPassword(null, name.size, name, accountName.size, accountName,
            length, content, null)
        if (status == MAC_ITEM_NOT_FOUND) return null
        if (status != 0) throw IOException("Unable to access the login keychain")
        val pointer = content.value ?: throw IOException("The login keychain returned no data")
        return try {
            if (length.value != KEY_BYTES) throw IOException("Invalid login keychain entry")
            pointer.getByteArray(0, length.value)
        } finally {
            security.SecKeychainItemFreeContent(null, pointer)
        }
    }

    override fun create(key: ByteArray) {
        val status = security.SecKeychainAddGenericPassword(null, name.size, name, accountName.size, accountName,
            key.size, key, null)
        if (status != 0) throw IOException("Unable to create a key in the login keychain")
    }
}

// The generic-password functions operate on the macOS login keychain without placing secrets in command arguments.
internal interface SecurityKit : Library {
    fun SecKeychainFindGenericPassword(keychain: Pointer?, serviceLength: Int, service: ByteArray,
        accountLength: Int, account: ByteArray, passwordLength: IntByReference, password: PointerByReference,
        item: PointerByReference?): Int

    fun SecKeychainAddGenericPassword(keychain: Pointer?, serviceLength: Int, service: ByteArray,
        accountLength: Int, account: ByteArray, passwordLength: Int, password: ByteArray, item: PointerByReference?): Int

    fun SecKeychainItemFreeContent(attributes: Pointer?, password: Pointer): Int
}

private class LinuxDraftKeyStore(private val account: String) : DraftKeyStore {
    private val attributes = listOf("service", DRAFT_KEY_SERVICE, "account", account)

    override fun read(): ByteArray? {
        val (exitCode, result) = secretTool(listOf("lookup") + attributes)
        return when (exitCode) {
            0 -> Base64.decode(result.trim())
            1 -> null
            else -> throw IOException("Unable to access the desktop keyring")
        }
    }

    override fun create(key: ByteArray) {
        val (exitCode) = secretTool(listOf("store", "--label=KNet Text Diff") + attributes, Base64.encode(key))
        if (exitCode != 0) throw IOException("Unable to save the key to the desktop keyring")
    }

    private fun secretTool(arguments: List<String>, input: String? = null): Pair<Int, String> {
        val process = ProcessBuilder(listOf("secret-tool") + arguments).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        try {
            process.outputStream.use { stream -> if (input != null) stream.write(input.encodeToByteArray()) }
            if (!process.waitFor(8, TimeUnit.SECONDS)) throw IOException("The desktop keyring did not respond")
            val output = process.inputStream.use { it.readNBytes(128).decodeToString() }
            return process.exitValue() to output
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }
}

private const val DRAFT_KEY_SERVICE = "com.devuloopers.knet.text-diff"
private const val MAC_ITEM_NOT_FOUND = -25300
private const val KEY_BYTES = 32
private const val NONCE_BYTES = 12
private const val TAG_BITS = 128
