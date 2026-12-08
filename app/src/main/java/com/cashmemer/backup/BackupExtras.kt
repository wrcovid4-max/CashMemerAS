package com.cashmemer.backup

import android.content.Context
import com.cashmemer.core.data.SettingsStore
import kotlinx.coroutines.flow.first
import org.json.JSONObject

/** Things a backup file needs besides receipts, products and members: the default digital signature and its lock. */
object BackupExtras {
    suspend fun attach(context: Context, json: String): String = runCatching {
        val s = SettingsStore(context).settings.first()
        JSONObject(json).put(
            "profile",
            JSONObject()
                .put("defaultSignatureBase64", s.defaultSignatureBase64 ?: JSONObject.NULL)
                .put("signatureLocked", s.signatureLocked)
                .put("signatureUpdatedAt", s.signatureUpdatedAt),
        ).toString(2)
    }.getOrDefault(json)

    suspend fun restore(context: Context, json: String) {
        runCatching {
            val p = JSONObject(json).optJSONObject("profile")
            if (p != null && !p.isNull("defaultSignatureBase64")) {
                val sig = p.optString("defaultSignatureBase64")
                if (sig.isNotBlank()) {
                    SettingsStore(context).applyRemoteSignature(sig, p.optBoolean("signatureLocked", false), p.optLong("signatureUpdatedAt", System.currentTimeMillis()))
                }
            }
        }
    }
}
