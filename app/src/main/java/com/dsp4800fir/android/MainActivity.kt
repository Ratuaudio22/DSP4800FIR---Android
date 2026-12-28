import android.hardware.usb.UsbConstants
package com.dsp4800fir.android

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
        statusText.text = "DSP4800FIR terdeteksi"

        detailText.text = """
            Nama: ${device.deviceName}
            VID: %04X
            PID: %04X
            Interface: ${device.interfaceCount}

            Izin USB: ${usbManager.hasPermission(device)}

            Tahap 1: Deteksi USB.
            Protokol kontrol DSP belum diaktifkan.
        """.trimIndent().format(device.vendorId, device.productId)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(usbReceiver)
        } catch (_: Exception) {
        }
    }
}
