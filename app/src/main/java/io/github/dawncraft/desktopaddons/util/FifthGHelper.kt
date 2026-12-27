package io.github.dawncraft.desktopaddons.util

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build
import io.github.dawncraft.desktopaddons.BuildConfig
import io.github.dawncraft.desktopaddons.service.PrivilegeService
import io.github.dawncraft.desktopaddons.service.PrivilegeServiceLocator

private fun Class<*>.getTelephonyManager(): Any? = getMethod("getDefault").invoke(null)

abstract class FifthGHelper {
    abstract suspend fun isFifthGSupported(): Boolean
    abstract suspend fun isFifthGEnabled(): Boolean
    abstract suspend fun setFifthGEnabled(enable: Boolean)

    companion object {
        val instance: FifthGHelper? = when (Build.BRAND) {
            "Xiaomi", "Redmi" -> MIUI()
            "Huawei", "HONOR" -> EMUI(PrivilegeServiceLocator.service)
            else -> null
        }
    }

    private class MIUI : FifthGHelper() {
        private val className = "miui.telephony.TelephonyManager"

        override suspend fun isFifthGSupported(): Boolean = runCatching {
            val clazz = Class.forName(className)
            val tm = clazz.getTelephonyManager()
            clazz.getMethod("isFiveGCapable").invoke(tm) as Boolean
        }.getOrDefault(false)

        override suspend fun isFifthGEnabled(): Boolean = runCatching {
            val clazz = Class.forName(className)
            val tm = clazz.getTelephonyManager()
            clazz.getMethod("isUserFiveGEnabled").invoke(tm) as Boolean
        }.getOrDefault(false)

        override suspend fun setFifthGEnabled(enable: Boolean) {
            runCatching {
                val clazz = Class.forName(className)
                val tm = clazz.getTelephonyManager()
                clazz.getMethod("setUserFiveGEnabled", Boolean::class.javaPrimitiveType).invoke(tm, enable)
            }
        }
    }

    @SuppressLint("PrivateApi")
    private class EMUI(
        private val privilegeService: PrivilegeService,
    ) : FifthGHelper() {
        private val className = "android.telephony.HwTelephonyManager"
        private val networkType5G = 1

        private suspend fun grantRuntimePermission(packageName: String, permission: String, user: Int) {
            privilegeService.transactSystemService(
                serviceName = "package",
                interfaceName = "android.content.pm.IPackageManager",
                methodName = "grantRuntimePermission",
                writeArgs = { data ->
                    data.writeString(packageName)
                    data.writeString(permission)
                    data.writeInt(user)
                },
            )
        }

        private fun Class<*>.getDefaultSlotId(tm: Any?): Int =
            getMethod("getDefault4GSlotId").invoke(tm) as Int

        override suspend fun isFifthGSupported(): Boolean {
            if (!privilegeService.isAvailable()) {
                return false
            }
            return runCatching {
                val clazz = Class.forName(className)
                val tm = clazz.getTelephonyManager()
                clazz.getMethod("isNrSupported").invoke(tm) as Boolean
            }.getOrDefault(false)
        }

        override suspend fun isFifthGEnabled(): Boolean {
            grantRuntimePermission(BuildConfig.APPLICATION_ID, Manifest.permission.READ_PHONE_STATE, 0)
            return runCatching {
                val clazz = Class.forName(className)
                val tm = clazz.getTelephonyManager()
                val slotId = clazz.getDefaultSlotId(tm)
                val ability = clazz.getMethod(
                    "getServiceAbility",
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                ).invoke(tm, slotId, networkType5G) as Int
                ability == networkType5G
            }.getOrDefault(false)
        }

        override suspend fun setFifthGEnabled(enable: Boolean) {
            grantRuntimePermission(BuildConfig.APPLICATION_ID, Manifest.permission.MODIFY_PHONE_STATE, 0)
            runCatching {
                val clazz = Class.forName(className)
                val tm = clazz.getTelephonyManager()
                val slotId = clazz.getDefaultSlotId(tm)
                clazz.getMethod(
                    "setServiceAbility",
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                ).invoke(tm, slotId, networkType5G, if (enable) 1 else 0)
            }
        }
    }
}
