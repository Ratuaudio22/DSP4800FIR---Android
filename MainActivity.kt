package com.dsp4800fir.android

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var usbManager: UsbManager
    private lateinit var statusText: TextView
    private lateinit var detailText: TextView
    private val permissionAction = "com.dsp4800fir.android.USB_PERMISSION"

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                permissionAction -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    val device = usbDeviceFrom(intent)
                    if (granted && device != null) showDevice(device, "Izin USB diberikan")
                    else statusText.text = "Izin USB belum diberikan"
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED -> refreshDevices()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usbManager = getSystemService(Context.USB_SERVICE) as UsbManager
        buildScreen()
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

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFF101923.toInt())
        }

        val title = TextView(this).apply {
            text = "DSP4800FIR"
            textSize = 27f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        page.addView(title)

        val subtitle = TextView(this).apply {
            text = "DSP Controller • USB OTG setup"
            textSize = 14f
            setTextColor(0xFFB7C8D8.toInt())
            setPadding(0, 4, 0, 22)
        }
        page.addView(subtitle)

        statusText = TextView(this).apply {
            text = "Memeriksa USB..."
            textSize = 17f
            setTextColor(0xFF80CBC4.toInt())
            setPadding(0, 12, 0, 12)
        }
        page.addView(statusText)

        val scanButton = Button(this).apply {
            text = "Pindai perangkat USB"
            setOnClickListener { refreshDevices() }
        }
        page.addView(scanButton, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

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

        val footer = TextView(this).apply {
            text = "Versi 0.1.0 • Tahap 1: deteksi USB saja"
            textSize = 12f
            setTextColor(0xFF90A4AE.toInt())
            setPadding(0, 12, 0, 0)
        }
        page.addView(footer)
        setContentView(page)
    }

    private fun refreshDevices() {
        val devices = usbManager.deviceList.values.toList()
        if (devices.isEmpty()) {
            statusText.text = "USB belum terdeteksi"
            detailText.text = "Sambungkan DSP4800FIR menggunakan kabel USB OTG.\n\nTarget perangkat yang pernah dicatat:\nVID: 0483\nPID: 5750"
            return
        }
        val target = devices.firstOrNull {
            it.vendorId == 0x0483 && it.productId == 0x5750
        }
        if (target != null) {
            if (usbManager.hasPermission(target)) showDevice(target, "DSP4800FIR terdeteksi")
            else requestUsbPermission(target)
        } else {
            statusText.text = "Perangkat USB ditemukan"
            detailText.text = devices.joinToString("\n\n") { describeDevice(it) } +
                "\n\nPerangkat target VID 0483 / PID 5750 belum ditemukan."
        }
    }

    private fun requestUsbPermission(device: UsbDevice) {
        val intent = Intent(permissionAction).setPackage(packageName)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        val pendingIntent = PendingIntent.getBroadcast(this, 0, intent, flags)
        usbManager.requestPermission(device, pendingIntent)
        statusText.text = "Meminta izin akses USB..."
    }

    private fun showDevice(device: UsbDevice, message: String) {
        statusText.text = message
        detailText.text = describeDevice(device) +
            "\n\nIzin aplikasi: ${usbManager.hasPermission(device)}" +
            "\n\nCatatan: aplikasi belum mengirim perintah kontrol DSP. Protokol harus dianalisis dari rekaman USB terlebih dahulu."
    }

    private fun describeDevice(d: UsbDevice): String {
        val out = StringBuilder()
        out.appendLine("Nama: ${d.deviceName}")
        out.appendLine("VID: %04X".format(d.vendorId))
        out.appendLine("PID: %04X".format(d.productId))
        out.appendLine("USB device ID: ${d.deviceId}")
        out.appendLine("Jumlah interface: ${d.interfaceCount}")
        for (i in 0 until d.interfaceCount) {
            val intf = d.getInterface(i)
            out.appendLine("\nInterface $i")
            out.appendLine("  Class: 0x%02X".format(intf.interfaceClass))
            out.appendLine("  Subclass: 0x%02X".format(intf.interfaceSubclass))
            out.appendLine("  Protocol: 0x%02X".format(intf.interfaceProtocol))
            out.appendLine("  Endpoint count: ${intf.endpointCount}")
            for (e in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(e)
                out.appendLine("    Endpoint $e: address=0x%02X type=%d direction=%d maxPacket=%d".format(
                    ep.address, ep.type, ep.direction, ep.maxPacketSize
                ))
            }
        }
        return out.toString()
    }

    private fun usbDeviceFrom(intent: Intent): UsbDevice? {
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(usbReceiver) } catch (_: Exception) {}
    }
}
