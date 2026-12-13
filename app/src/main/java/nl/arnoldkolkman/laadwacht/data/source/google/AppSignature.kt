package nl.arnoldkolkman.laadwacht.data.source.google

import android.content.Context
import android.content.pm.PackageManager
import java.security.MessageDigest

/**
 * SHA-1 van het signeercertificaat. Google gebruikt het samen met de package-naam
 * (headers X-Android-Package / X-Android-Cert) om een API-key te beperken tot deze app.
 */
object AppSignature {
    fun sha1(context: Context): String? = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val cert = info.signingInfo?.apkContentsSigners?.firstOrNull() ?: return null
        MessageDigest.getInstance("SHA-1").digest(cert.toByteArray()).joinToString("") { "%02X".format(it) }
    }.getOrNull()
}
