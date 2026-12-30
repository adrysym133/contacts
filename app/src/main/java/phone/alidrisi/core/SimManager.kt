package phone.alidrisi.core

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.widget.Toast
import phone.alidrisi.data.model.SimInfo

/**
 * Automatically detects active physical SIM and eSIM cards via SubscriptionManager
 * and maps them accurately to TelecomManager PhoneAccountHandle objects for dual-SIM dialing.
 */
class SimManager(private val context: Context) {

    @SuppressLint("MissingPermission")
    fun getActiveSims(): List<SimInfo> {
        if (!PermissionsHelper.hasPermission(context, android.Manifest.permission.READ_PHONE_STATE)) {
            return emptyList()
        }
        val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            ?: return emptyList()
        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager

        val activeSubs: List<SubscriptionInfo> = try {
            subManager.activeSubscriptionInfoList.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Throwable) {
            emptyList()
        }

        val handles: List<PhoneAccountHandle> = try {
            telecomManager?.callCapablePhoneAccounts.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Throwable) {
            emptyList()
        }

        return activeSubs.sortedBy { it.simSlotIndex }.mapIndexed { idx, info ->
            val matchedHandle = handles.firstOrNull { handle ->
                handle.id == info.subscriptionId.toString() ||
                    handle.id.contains(info.iccId ?: "__none__")
            } ?: handles.getOrNull(info.simSlotIndex)
                ?: handles.getOrNull(idx)

            val rawNumber = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                try {
                    subManager.getPhoneNumber(info.subscriptionId)
                } catch (_: Throwable) {
                    @Suppress("DEPRECATION")
                    info.number.orEmpty()
                }
            } else {
                @Suppress("DEPRECATION")
                info.number.orEmpty()
            }

            val isEmbedded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.isEmbedded
            } else {
                false
            }

            SimInfo(
                subscriptionId = info.subscriptionId,
                slotIndex = info.simSlotIndex,
                displayName = info.displayName?.toString()?.takeIf { it.isNotBlank() }
                    ?: "SIM ${info.simSlotIndex + 1}",
                carrierName = info.carrierName?.toString()?.takeIf { it.isNotBlank() }
                    ?: info.displayName?.toString().orEmpty(),
                number = rawNumber,
                isEmbedded = isEmbedded,
                iconTint = info.iconTint,
                phoneAccountHandle = matchedHandle
            )
        }
    }

    /**
     * Places a phone call using the specified SIM slot / PhoneAccountHandle.
     * Falls back cleanly to ACTION_DIAL when CALL_PHONE permission is missing.
     */
    @SuppressLint("MissingPermission")
    fun placeCall(rawNumber: String, simInfo: SimInfo? = null, isArabic: Boolean = true): Boolean {
        val normalized = ArabicTextUtils.toWesternDigits(rawNumber).trim()
        if (normalized.isEmpty()) return false
        val uri = Uri.fromParts("tel", normalized, null)

        val hasCallPhone = PermissionsHelper.hasPermission(context, android.Manifest.permission.CALL_PHONE)
        if (!hasCallPhone) {
            return try {
                val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(dialIntent)
                true
            } catch (_: Throwable) {
                Toast.makeText(
                    context,
                    if (isArabic) "تعذّر فتح شاشة الاتصال" else "Unable to open dialer",
                    Toast.LENGTH_SHORT
                ).show()
                false
            }
        }

        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        if (telecomManager != null && PermissionsHelper.isDefaultDialer(context)) {
            return try {
                val extras = Bundle()
                if (simInfo?.phoneAccountHandle != null) {
                    extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simInfo.phoneAccountHandle)
                }
                telecomManager.placeCall(uri, extras)
                true
            } catch (_: SecurityException) {
                fallbackActionCall(uri, simInfo)
            } catch (_: Throwable) {
                fallbackActionCall(uri, simInfo)
            }
        }
        return fallbackActionCall(uri, simInfo)
    }

    private fun fallbackActionCall(uri: Uri, simInfo: SimInfo?): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_CALL, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (simInfo != null) {
                    putExtra("com.android.phone.extra.slot", simInfo.slotIndex)
                    putExtra("simSlot", simInfo.slotIndex)
                    simInfo.phoneAccountHandle?.let {
                        putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it)
                    }
                }
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            try {
                context.startActivity(Intent(Intent.ACTION_DIAL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                true
            } catch (_: Throwable) {
                false
            }
        }
    }
}
