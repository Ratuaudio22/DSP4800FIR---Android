package com.dsp4800fir.android

import android.hardware.usb.UsbConstants

import android.app.Activity
import android.app.PendingIntent
import android.content.*
import android.hardware.usb.*
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {

    private lateinit var usbManager: UsbManager
    private lateinit var statusText: TextView
    private lateinit var detailText: TextView

    private val permissionAction =
        "com.dsp4800fir.android.USB_PERMISSION"

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                permissionAction -> {
                    val granted = intent.getBooleanExtra(
                        UsbManager.EXTRA_PERMISSION_GRANTED, false
                    )
                    val device = if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(
                            UsbManager.EXTRA_DEVICE, UsbDevice::class.java
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra<UsbDevice>(
                            UsbManager.EXTRA_DEVICE
                        )
                    }

                    if (granted && device != null) {
                        showDevice(device)
                    } else {
                        statusText.text = "Izin USB belum diberikan"
                    }
                }

                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED -> refreshDevices()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        usbManager = getSystemService(Context.USB_SERVICE) as UsbManager

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFF101923.toInt())
        }

        val title = TextView(this).apply {
            text = "DSP4800FIR"
            textSize = 27f
            setTextColor(0xFFFFFFFF.toInt())
        }
        page.addView(title)

        statusText = TextView(this).apply {
            text = "Memeriksa USB..."
            textSize = 18f
            setTextColor(0xFF80CBC4.toInt())
            setPadding(0, 20, 0, 20)
        }
        page.addView(statusText)

        val scan = Button(this).apply {
            text = "Pindai perangkat USB"
            setOnClickListener { refreshDevices() }
        }
        page.addView(scan)

        val readTest = Button(this).apply {
            text = "UJI BACA USB (TANPA MENGIRIM DATA)"
            setOnClickListener { testReadOnly() }
        }
        page.addView(readTest)

        detailText = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFE4EDF5.toInt())
            setPadding(0, 20, 0, 12)
            typeface = android.graphics.Typeface.MONOSPACE
        }

        val scroll = ScrollView(this)
        scroll.addView(detailText)
        page.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        setContentView(page)

        val filter = IntentFilter().apply {
            addAction(permissionAction)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(usbReceiver, filter)
        }

        refreshDevices()
    }

    private fun refreshDevices() {
        val devices = usbManager.deviceList.values

        val target = devices.firstOrNull {
            it.vendorId == 0x0483 && it.productId == 0x5750
        }

        if (target == null) {
            statusText.text = "DSP4800FIR belum terdeteksi"
            detailText.text =
                "Sambungkan DSP menggunakan kabel USB OTG.\nVID: 0483\nPID: 5750"
            return
        }

        if (usbManager.hasPermission(target)) {
            showDevice(target)
        } else {
            val intent = Intent(permissionAction).setPackage(packageName)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0

            val pending = PendingIntent.getBroadcast(this, 0, intent, flags)
            usbManager.requestPermission(target, pending)
            statusText.text = "Meminta izin USB..."
        }
    }   
private fun showDevice(device: UsbDevice) {
    val info = StringBuilder()

    info.append("DSP4800FIR TERDETEKSI\n\n")
    info.append("Nama: ${device.deviceName}\n")
    info.append("VID: %04X\n".format(device.vendorId))
    info.append("PID: %04X\n".format(device.productId))
    info.append("Jumlah Interface: ${device.interfaceCount}\n")
    info.append("Izin USB: ${usbManager.hasPermission(device)}\n\n")

    for (i in 0 until device.interfaceCount) {
        val usbInterface = device.getInterface(i)

        info.append("INTERFACE $i\n")
        info.append("Class: ${usbInterface.interfaceClass}\n")
        info.append("Subclass: ${usbInterface.interfaceSubclass}\n")
        info.append("Protocol: ${usbInterface.interfaceProtocol}\n")
        info.append("Jumlah Endpoint: ${usbInterface.endpointCount}\n\n")

        for (j in 0 until usbInterface.endpointCount) {
            val endpoint = usbInterface.getEndpoint(j)

            val arah = if (
                endpoint.direction == UsbConstants.USB_DIR_IN
            ) "IN" else "OUT"

            val jenis = when (endpoint.type) {
                UsbConstants.USB_ENDPOINT_XFER_CONTROL -> "CONTROL"
                UsbConstants.USB_ENDPOINT_XFER_ISOC -> "ISOCHRONOUS"
                UsbConstants.USB_ENDPOINT_XFER_BULK -> "BULK"
                UsbConstants.USB_ENDPOINT_XFER_INT -> "INTERRUPT"
                else -> "UNKNOWN"
            }

            info.append("Endpoint ${j + 1}\n")
            info.append("Alamat: 0x%02X\n".format(endpoint.address))
            info.append("Arah: $arah\n")
            info.append("Jenis: $jenis\n")
            info.append("Max Packet: ${endpoint.maxPacketSize}\n\n")
        }
    }

    info.append("Tahap 2: Pemeriksaan endpoint USB.\n")
    info.append("Belum mengirim perintah DSP.")

    detailText.text = info.toString()
}
 

    private fun testReadOnly() {
        val device = usbManager.deviceList.values.firstOrNull {
            it.vendorId == 0x0483 && it.productId == 0x5750
        }

        if (device == null) {
            statusText.text = "DSP4800FIR tidak terdeteksi"
            return
        }
        if (!usbManager.hasPermission(device)) {
            statusText.text = "Izin USB belum tersedia. Tekan Pindai perangkat USB."
            return
        }

        val usbInterface = (0 until device.interfaceCount)
            .map { device.getInterface(it) }
            .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_HID }

        if (usbInterface == null) {
            statusText.text = "Interface HID tidak ditemukan"
            return
        }

        val inputEndpoint = (0 until usbInterface.endpointCount)
            .map { usbInterface.getEndpoint(it) }
            .firstOrNull {
                it.direction == UsbConstants.USB_DIR_IN &&
                    it.type == UsbConstants.USB_ENDPOINT_XFER_INT
            }

        if (inputEndpoint == null) {
            statusText.text = "Endpoint Interrupt IN tidak ditemukan"
            return
        }

        statusText.text = "Menguji pembacaan USB saja..."
        Thread {
            val connection = usbManager.openDevice(device)
            if (connection == null) {
                runOnUiThread { statusText.text = "Gagal membuka koneksi USB" }
                return@Thread
            }

            var claimed = false
            try {
                claimed = connection.claimInterface(usbInterface, true)
                if (!claimed) {
                    runOnUiThread { statusText.text = "Gagal membuka interface HID" }
                    return@Thread
                }

                if (Build.VERSION.SDK_INT < 26) {
                    runOnUiThread {
                        statusText.text = "Uji UsbRequest berbatas waktu memerlukan Android 8.0 atau lebih baru."
                    }
                    return@Thread
                }

                val request = UsbRequest()
                val packet = java.nio.ByteBuffer.allocateDirect(inputEndpoint.maxPacketSize)
                try {
                    if (!request.initialize(connection, inputEndpoint)) {
                        runOnUiThread { statusText.text = "Gagal menyiapkan permintaan baca USB" }
                        return@Thread
                    }

                    val queued = request.queue(packet, packet.capacity())
                    if (!queued) {
                        runOnUiThread { statusText.text = "Gagal memasukkan permintaan baca USB" }
                        return@Thread
                    }

                    val completed = connection.requestWait(1500)
                    if (completed === request) {
                        packet.flip()
                        val bytes = ByteArray(packet.remaining())
                        packet.get(bytes)
                        if (bytes.isNotEmpty()) {
                            val hex = bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
                            runOnUiThread {
                                statusText.text = "Pembacaan USB berhasil: ${bytes.size} byte"
                                detailText.append("\\n\\nHASIL UJI BACA HID (IN):\\n$hex")
                            }
                        } else {
                            runOnUiThread {
                                statusText.text = "Respons USB kosong. Endpoint terdeteksi; belum mengirim perintah."
                            }
                        }
                    } else {
                        runOnUiThread {
                            statusText.text = "Timeout baca HID. Endpoint terdeteksi; belum mengirim perintah."
                        }
                    }
                } finally {
                    request.cancel()
                    request.close()
                }
            } catch (e: Exception) {
                val errorDetail = e.message?.takeIf { it.isNotBlank() }
                    ?: e.javaClass.simpleName
                runOnUiThread {
                    statusText.text = "Uji baca gagal: $errorDetail"
                    detailText.append("\n\nDETAIL ERROR USB:\n${e.javaClass.name}\n${e.toString()}")
                }
            } finally {
                if (claimed) connection.releaseInterface(usbInterface)
                connection.close()
            }
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(usbReceiver)
        } catch (_: Exception) {
        }
    }
}
