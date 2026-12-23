package fr.candelaresi.serelina.ui.platform

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

private const val SERVICE = "fr.candelaresi.serelina.session"
private const val INSTALLED = "installed"

/**
 * Le jeton dans le trousseau de l'iPhone (Keychain), sur cet appareil seulement : ni iCloud, ni nouveau téléphone.
 *
 * Le trousseau est écrit en C : on lui passe des dictionnaires à libérer soi-même.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class KeychainTokenStore : TokenStore {
    init {
        // Supprimer l'app ne vide pas le trousseau : sans ça, la réinstaller rouvrirait la session d'avant.
        val settings = NSUserDefaults.standardUserDefaults
        if (!settings.boolForKey(INSTALLED)) {
            clear()
            settings.setBool(true, INSTALLED)
        }
    }

    override fun read(): String? = memScoped {
        val found = alloc<CFTypeRefVar>()
        val status = withItem({ CFDictionaryAddValue(it, kSecReturnData, kCFBooleanTrue) }) { SecItemCopyMatching(it, found.ptr) }
        if (status != errSecSuccess) return null
        val data = CFBridgingRelease(found.value) as? NSData ?: return null
        NSString.create(data, NSUTF8StringEncoding)?.toString()
    }

    override fun write(token: String) {
        clear()
        val data = NSString.create(string = token).dataUsingEncoding(NSUTF8StringEncoding)
        // Un refus du trousseau n'est pas une panne : la session durera le temps de ce lancement.
        withItem({
            it.addObject(kSecValueData, data)
            CFDictionaryAddValue(it, kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
        }) { SecItemAdd(it, null) }
    }

    override fun clear() {
        withItem { SecItemDelete(it) }
    }

    /** Décrit notre entrée du trousseau, complétée par [extra], le temps de [use]. */
    private fun <T> withItem(extra: (CFMutableDictionaryRef?) -> Unit = {}, use: (CFMutableDictionaryRef?) -> T): T {
        val item = CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
        CFDictionaryAddValue(item, kSecClass, kSecClassGenericPassword)
        item.addObject(kSecAttrService, SERVICE)
        extra(item)
        return use(item).also { CFRelease(item) }
    }

    /** Le dictionnaire garde sa propre référence : on rend la nôtre aussitôt. */
    private fun CFMutableDictionaryRef?.addObject(key: CFStringRef?, value: Any?) {
        val reference = CFBridgingRetain(value)
        CFDictionaryAddValue(this, key, reference)
        CFRelease(reference)
    }
}
