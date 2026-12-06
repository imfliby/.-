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
    private lateinit var neo: NeoBridge
    private var globals: Globals? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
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
        neo = NeoBridge(this, bridge.root)
        bridge.retryAction = { startFresh() }
        setContentView(bridge.root)
        immersive()
        loadScript()
    }

    private fun loadScript() {
        Thread {
            try {
                val source = fetchUrl(SCRIPT_URL)
                runOnUiThread { execute(source) }
            } catch (e: Exception) {
                runOnUiThread {
                    bridge.showError(
                        "Connexion impossible",
                        "Impossible de charger ui.lua depuis le raw : " + (e.message ?: e.toString())
                    )
                }
            }
        }.start()
    }

    private fun execute(source: String) {
        try {
            val g = LuaEnv.create(this, bridge, neo)
            globals = g
            g.load(StringReader(LuauCompat.luauToLua(source)), "ui.lua").call()
            if (bridge.windowCreated || neo.used) {
                if (bridge.windowCreated) bridge.scriptOk()
            } else {
                bridge.showError(
                    "Aucune UI",
                    "ui.lua n'a rien affiché (utilise UI.create ou WindUI:CreateWindow)"
                )
            }
        } catch (e: Throwable) {
            bridge.showError("Erreur de script", e.message ?: e.toString())
        }
    }

    private fun fetchUrl(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 10000
        conn.setRequestProperty("User-Agent", "LuauUI-Android")
        if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP " + conn.responseCode)
        return conn.inputStream.use { it.readBytes().decodeToString() }
    }

    companion object {
        const val SCRIPT_URL = "https://raw.githubusercontent.com/imfliby/.-/refs/heads/main/ui.lua"
    }
}
