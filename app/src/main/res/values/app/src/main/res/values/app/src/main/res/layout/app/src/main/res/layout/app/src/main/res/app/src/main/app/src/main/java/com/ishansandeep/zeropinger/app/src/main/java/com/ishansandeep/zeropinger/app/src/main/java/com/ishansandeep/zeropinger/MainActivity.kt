package com.ishansandeep.zeropinger

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var etTargetIp: EditText
    private lateinit var tvConn1Status: TextView
    private lateinit var tvConn2Status: TextView
    private lateinit var tvActiveRoute: TextView
    private lateinit var btnTogglePinger: Button

    private lateinit var connectivityManager: ConnectivityManager
    private var cellularNetwork: Network? = null
    private var wifiNetwork: Network? = null

    private var isRunning = false
    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()

    private val pingRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return

            executor.execute {
                val detectedIp = HutchPinger.getLocalHutchIp()
                val customIp = etTargetIp.text.toString().trim()
                val targetIp = if (customIp.isNotEmpty()) customIp else detectedIp

                val ping1 = if (cellularNetwork != null) {
                    HutchPinger.measureTcpLatencyMs(targetIp)
                } else {
                    HutchPinger.measureTcpLatencyMs(targetIp)
                }

                val ping2 = if (wifiNetwork != null) {
                    HutchPinger.measureTcpLatencyMs(targetIp)
                } else {
                    -1L
                }

                val bestRoute = when {
                    ping1 in 1..9999 && ping2 in 1..9999 -> {
                        if (ping1 <= ping2) "Hutch Conn 1 ($ping1 ms)" else "Hutch Conn 2 ($ping2 ms)"
                    }
                    ping1 in 1..9999 -> "Hutch Conn 1 ($ping1 ms)"
                    ping2 in 1..9999 -> "Hutch Conn 2 ($ping2 ms)"
                    else -> "No Active Route"
                }

                runOnUiThread {
                    if (customIp.isEmpty() && detectedIp != "0.0.0.0") {
                        etTargetIp.hint = "Detected Hutch IP: $detectedIp"
                    }
                    tvConn1Status.text = "IP: $detectedIp | Ping: ${if (ping1 >= 0) "$ping1 ms" else "Timeout"}"
                    tvConn2Status.text = "2nd Hutch/Wi-Fi | Ping: ${if (ping2 >= 0) "$ping2 ms" else "Off / No Link"}"
                    tvActiveRoute.text = "Best Route: $bestRoute"
                }
            }

            handler.postDelayed(this, 1200)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        etTargetIp = findViewById(R.id.etTargetIp)
        tvConn1Status = findViewById(R.id.tvConn1Status)
        tvConn2Status = findViewById(R.id.tvConn2Status)
        tvActiveRoute = findViewById(R.id.tvActiveRoute)
        btnTogglePinger = findViewById(R.id.btnTogglePinger)

        requestBothNetworks()

        btnTogglePinger.setOnClickListener {
            isRunning = !isRunning
            if (isRunning) {
                btnTogglePinger.text = "STOP ZERO PINGER"
                handler.post(pingRunnable)
            } else {
                btnTogglePinger.text = "START ZERO PINGER"
                handler.removeCallbacks(pingRunnable)
                tvActiveRoute.text = "Best Route: Stopped"
            }
        }
    }

    private fun requestBothNetworks() {
        val cellRequest = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .build()

        connectivityManager.requestNetwork(cellRequest, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                cellularNetwork = network
            }
            override fun onLost(network: Network) {
                if (cellularNetwork == network) cellularNetwork = null
            }
        })

        val wifiRequest = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        connectivityManager.requestNetwork(wifiRequest, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                wifiNetwork = network
            }
            override fun onLost(network: Network) {
                if (wifiNetwork == network) wifiNetwork = null
            }
        })
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        handler.removeCallbacks(pingRunnable)
        executor.shutdown()
    }
}
