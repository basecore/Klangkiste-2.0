package de.basecore.klangkiste2.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Gemeinsamer Zustand der Bewegungs-Controls (Einstellungen in SharedPreferences, keine Datenbankänderung). */
object MotionControls {
    private var prefs: SharedPreferences? = null
    private val _config = MutableStateFlow(MotionConfig())
    val config: StateFlow<MotionConfig> = _config.asStateFlow()
    private val _testActive = MutableStateFlow(false)
    val testActive: StateFlow<Boolean> = _testActive.asStateFlow()
    private val _lastDetected = MutableStateFlow("")
    val lastDetected: StateFlow<String> = _lastDetected.asStateFlow()
    private val _debug = MutableStateFlow<MotionDebugView?>(null)
    val debug: StateFlow<MotionDebugView?> = _debug.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("motion_controls", Context.MODE_PRIVATE)
        prefs = p
        _config.value = load(p)
    }

    fun update(change: (MotionConfig) -> MotionConfig) {
        val next = sanitize(change(_config.value))
        _config.value = next
        prefs?.let { save(it, next) }
    }

    fun resetToDefaults() = update { MotionConfig(enabled = it.enabled, confirmBeep = it.confirmBeep) }

    fun applyLayout(layout: MotionLayout) = update { it.copy(layout = layout, actions = layout.actions) }

    fun setTestActive(active: Boolean) {
        _testActive.value = active
        _lastDetected.value = ""
        _debug.value = null
    }

    fun report(text: String) {
        _lastDetected.value = text
    }

    fun publishDebug(view: MotionDebugView) {
        _debug.value = view
    }

    private fun sanitize(value: MotionConfig) = value.copy(
        seekStepSeconds = if (value.seekStepSeconds <= 10) 10 else 30,
        listenMs = value.listenMs.coerceIn(500, 5000),
        sensitivity = value.sensitivity.coerceIn(0, 2)
    )

    private fun load(p: SharedPreferences): MotionConfig = sanitize(
        MotionConfig(
            enabled = p.getBoolean("enabled", false),
            seekStepSeconds = p.getInt("seek_step_seconds", 30),
            listenMs = p.getInt("listen_ms", 2000),
            sensitivity = p.getInt("sensitivity", 1),
            faceDownMode = FaceDownMode.byId(p.getString("face_down_mode", null)) ?: FaceDownMode.SIDES,
            layout = MotionLayout.byId(p.getString("layout", null)) ?: MotionLayout.PORTRAIT,
            confirmBeep = p.getBoolean("confirm_beep", true),
            actions = MotionGesture.entries.associateWith { gesture ->
                MotionAction.byId(p.getString("action_${gesture.id}", null))
                    ?: MotionConfig.DEFAULT_ACTIONS.getValue(gesture)
            }
        )
    )

    private fun save(p: SharedPreferences, c: MotionConfig) {
        p.edit().apply {
            putBoolean("enabled", c.enabled)
            putInt("seek_step_seconds", c.seekStepSeconds)
            putInt("listen_ms", c.listenMs)
            putInt("sensitivity", c.sensitivity)
            putString("face_down_mode", c.faceDownMode.id)
            putString("layout", c.layout.id)
            putBoolean("confirm_beep", c.confirmBeep)
            MotionGesture.entries.forEach { putString("action_${it.id}", (c.actions[it] ?: MotionAction.NONE).id) }
        }.apply()
    }
}
