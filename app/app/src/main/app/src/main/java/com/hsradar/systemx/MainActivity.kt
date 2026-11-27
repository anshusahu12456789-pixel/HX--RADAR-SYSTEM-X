
package com.hsradar.systemx

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import java.io.IOException
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothSocket: BluetoothSocket? = null
    private var connected = false

    private lateinit var statusText: TextView
    private lateinit var logText: TextView
    private lateinit var root: LinearLayout

    private val uuid: UUID =
        UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private val green = Color.rgb(0, 255, 120)
    private val background = Color.rgb(3, 15, 12)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()

        createInterface()
        checkBluetoothPermission()
    }

    private fun createInterface() {

        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(20, 25, 20, 20)
        root.setBackgroundColor(background)

        val title = TextView(this)
        title.text = "HS RADAR SYSTEM X"
        title.textSize = 25f
        title.setTextColor(green)
        title.gravity = Gravity.CENTER
        root.addView(title)

        val subtitle = TextView(this)
        subtitle.text = "ADVANCED BLUETOOTH CONTROL"
        subtitle.textSize = 12f
        subtitle.setTextColor(Color.WHITE)
        subtitle.gravity = Gravity.CENTER
        root.addView(subtitle)

        statusText = TextView(this)
        statusText.text = "BLUETOOTH: DISCONNECTED"
        statusText.textSize = 16f
        statusText.setTextColor(Color.YELLOW)
        statusText.setPadding(0, 25, 0, 20)
        root.addView(statusText)

        addButton("CONNECT HC-05") {
            showPairedDevices()
        }

        addButton("AUTO MODE") {
            sendCommand("AUTO")
        }

        addButton("MANUAL MODE") {
            sendCommand("MANUAL")
        }

        addButton("SERVO LEFT") {
            sendCommand("LEFT")
        }

        addButton("SERVO CENTER") {
            sendCommand("CENTER")
        }

        addButton("SERVO RIGHT") {
            sendCommand("RIGHT")
        }

        addButton("RADAR START") {
            sendCommand("START")
        }

        addButton("RADAR STOP") {
            sendCommand("STOP")
        }

        addButton("GREEN LED ON") {
            sendCommand("GREEN_ON")
        }

        addButton("RED LED ON") {
            sendCommand("RED_ON")
        }

        addButton("YELLOW LED ON") {
            sendCommand("YELLOW_ON")
        }

        addButton("ALL LEDS OFF") {
            sendCommand("ALL_LEDS_OFF")
        }

        addButton("BUZZER ON") {
            sendCommand("BUZZER_ON")
        }

        addButton("BUZZER OFF") {
            sendCommand("BUZZER_OFF")
        }

        addButton("STATUS") {
            sendCommand("STATUS")
        }

        val logTitle = TextView(this)
        logTitle.text = "SYSTEM MESSAGES"
        logTitle.setTextColor(green)
        logTitle.textSize = 16f
        logTitle.setPadding(0, 20, 0, 5)
        root.addView(logTitle)

        logText = TextView(this)
        logText.text = "Waiting for Bluetooth..."
        logText.setTextColor(Color.WHITE)
        logText.textSize = 13f

        val scroll = ScrollView(this)
        scroll.addView(logText)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(root)
    }

    private fun addButton(label: String, action: () -> Unit) {

        val button = Button(this)
        button.text = label
        button.setTextColor(green)
        button.setBackgroundColor(Color.rgb(15, 45, 32))

        button.setOnClickListener {
            action()
        }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        params.setMargins(0, 5, 0, 5)
        root.addView(button, params)
    }

    private fun checkBluetoothPermission() {

        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                arrayOf(Manifest.permission.BLUETOOTH_CONNECT),
                100
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        )

        if (requestCode == 100 &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {

            statusText.text = "BLUETOOTH: READY"
        } else if (requestCode == 100) {
            statusText.text = "BLUETOOTH PERMISSION DENIED"
        }
    }

    private fun showPairedDevices() {

        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED) {

            checkBluetoothPermission()
            return
        }

        try {
            val adapter = bluetoothAdapter

            if (adapter == null) {
                statusText.text = "BLUETOOTH NOT SUPPORTED"
                return
            }

            if (!adapter.isEnabled) {
                statusText.text = "PLEASE TURN ON BLUETOOTH"
                return
            }

            val devices = adapter.bondedDevices.toList()

            if (devices.isEmpty()) {
                statusText.text = "PAIR HC-05 IN PHONE SETTINGS"
                return
            }

            val names = devices.map {
                "${it.name ?: "Unknown device"}\n${it.address}"
            }.toTypedArray()

            AlertDialog.Builder(this)
                .setTitle("SELECT HC-05")
                .setItems(names) { _, which ->
                    connectDevice(devices[which])
                }
                .setNegativeButton("CANCEL", null)
                .show()

        } catch (e: SecurityException) {
            statusText.text = "BLUETOOTH PERMISSION REQUIRED"
        }
    }

    private fun connectDevice(device: BluetoothDevice) {

        statusText.text = "CONNECTING TO HC-05..."

        thread {
            try {
                bluetoothSocket?.close()

                val socket =
                    device.createRfcommSocketToServiceRecord(uuid)

                socket.connect()
                bluetoothSocket = socket
                connected = true

                runOnUiThread {
                    statusText.text = "HC-05: CONNECTED"
                    statusText.setTextColor(green)
                    addLog("Bluetooth connected")
                }

                receiveMessages(socket)

            } catch (e: Exception) {

                connected = false

                runOnUiThread {
                    statusText.text = "CONNECTION FAILED"
                    addLog("Error: ${e.message}")
                }
            }
        }
    }

    private fun sendCommand(command: String) {

        if (!connected || bluetoothSocket == null) {
            addLog("Not connected to HC-05")
            return
        }

        thread {
            try {
                bluetoothSocket?.outputStream?.write(
                    (command + "\n").toByteArray(Charsets.UTF_8)
                )
                bluetoothSocket?.outputStream?.flush()

                runOnUiThread {
                    addLog("SENT: $command")
                }

            } catch (e: IOException) {
                connected = false
                runOnUiThread {
                    statusText.text = "CONNECTION LOST"
                    addLog("Send failed")
                }
            }
        }
    }

    private fun receiveMessages(socket: BluetoothSocket) {

        thread {
            val reader = socket.inputStream.bufferedReader()

            try {
                while (connected) {
                    val message = reader.readLine() ?: break

                    runOnUiThread {
                        addLog("HC-05: $message")
                    }
                }
            } catch (e: IOException) {
                // Connection closed
            }

            connected = false

            runOnUiThread {
                statusText.text = "HC-05: DISCONNECTED"
            }
        }
    }

    private fun addLog(message: String) {

        logText.append("\n$message")
    }

    override fun onDestroy() {
        connected = false

        try {
            bluetoothSocket?.close()
        } catch (e: IOException) {
            // Ignore close error
        }

        super.onDestroy()
    }
}
