package com.example.netblocker

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import java.io.FileInputStream

class BlockVpnService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var reader: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val blocked = intent?.getStringArrayListExtra("pkgs") ?: arrayListOf()
        stopVpn()
        if (blocked.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }

        val builder = Builder()
            .setSession("NetBlocker")
            .addAddress("10.0.0.2", 32)
            .addRoute("0.0.0.0", 0)

        blocked.forEach {
            try { builder.addAllowedApplication(it) } catch (_: Exception) {}
        }

        tun = builder.establish() ?: return START_NOT_STICKY
        val input = FileInputStream(tun!!.fileDescriptor)

        reader = Thread {
            val buf = ByteArray(32767)
            try {
                while (input.read(buf) >= 0) { }
            } catch (_: Exception) { }
        }.also { it.start() }

        return START_STICKY
    }

    private fun stopVpn() {
        reader?.interrupt()
        reader = null
        tun?.close()
        tun = null
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }
}
