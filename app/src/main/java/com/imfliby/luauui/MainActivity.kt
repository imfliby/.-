package com.imfliby.luauui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.View
import org.luaj.vm2.Globals
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    private lateinit var bridge: WindUIBridge
    private var globals: Globals? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        startFresh()
    }

    private fun immersive() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )
    }

    private fun startFresh() {
        bridge = WindUIBridge(this)
        bridge.retryAction = { startFresh() }
        setContentView(bridge.root)
        immersive()
        loadScript()
    }

    private fun loadScript() {
        Thread {
            val remote = try {
                fetchUrl(SCRIPT_URL)
            } catch (e: Exception) {
                null
            }
            runOnUiThread { execute(remote ?: readAsset("ui.lua")) }
        }.start()
    }

    private fun execute(source: String) {
        try {
            val g = LuaEnv.create(this, bridge)
            globals = g
            g.load(StringReader(LuauCompat.luauToLua(source)), "ui.lua").call()
            if (!bridge.windowCreated) {
                g.load(StringReader(LuauCompat.luauToLua(readAsset("demo.lua"))), "demo.lua").call()
            } else {
                bridge.scriptOk()
            }
        } catch (e: Throwable) {
            bridge.showError("Erreur de script", e.message ?: e.toString())
        }
    }

    private fun readAsset(name: String): String =
        assets.open(name).bufferedReader().use { it.readText() }

    private fun fetchUrl(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 10000
        conn.setRequestProperty("User-Agent", "LuauUI-Android")
        if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP " + conn.responseCode)
        return conn.inputStream.use { it.readBytes().decodeToString() }
    }

    companion object {
        const val SCRIPT_URL = "https://raw.githubusercontent.com/imfliby/.-/main/ui.lua"
    }
}
