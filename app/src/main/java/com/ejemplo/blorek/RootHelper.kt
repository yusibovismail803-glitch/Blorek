package com.ejemplo.blorek

import android.content.Context
import java.io.File

object RootHelper {

    data class Resultado(val exito: Boolean, val mensaje: String)

    fun disponible(): Boolean {
        val rutas = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/data/adb/magisk/magisk",
            "/data/adb/ksu/bin/ksud"
        )
        for (ruta in rutas) {
            if (File(ruta).exists()) return true
        }
        return try {
            val proceso = ProcessBuilder("/system/bin/sh", "-c", "command -v su")
                .redirectErrorStream(true)
                .start()
            val salida = proceso.inputStream.bufferedReader().use { it.readText() }
            proceso.waitFor()
            salida.trim().isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    fun aplicar(contexto: Context): Resultado {
        return try {
            val hosts = MotorBloqueo.generarHosts(contexto)
            val comando = "mount -o bind '${hosts.absolutePath}' /system/etc/hosts"
            ejecutarSu(comando)
        } catch (e: Exception) {
            Resultado(false, e.message ?: "error")
        }
    }

    fun restaurar(): Resultado {
        return try {
            ejecutarSu("umount /system/etc/hosts")
        } catch (e: Exception) {
            Resultado(false, e.message ?: "error")
        }
    }

    private fun ejecutarSu(comando: String): Resultado {
        val proceso = ProcessBuilder("su", "-c", comando)
            .redirectErrorStream(true)
            .start()
        val salida = proceso.inputStream.bufferedReader().use { it.readText() }
        val codigo = proceso.waitFor()
        return if (codigo == 0) {
            Resultado(true, salida.ifBlank { "ok" })
        } else {
            Resultado(false, salida.ifBlank { "exit $codigo" })
        }
    }
}
