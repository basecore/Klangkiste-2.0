package de.basecore.klangkiste2

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import android.nfc.tech.TagTechnology
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import de.basecore.klangkiste2.core.MotionControls
import de.basecore.klangkiste2.ui.KlangKisteApp
import de.basecore.klangkiste2.ui.KlangKisteTheme
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private data class SensorNeed(val eco: Boolean, val motion: Boolean)

class MainActivity : ComponentActivity(), NfcAdapter.ReaderCallback, SensorEventListener {
    private val viewModel: KlangKisteViewModel by viewModels()
    private var nfcAdapter: NfcAdapter? = null
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private lateinit var motionRunner: MotionRunner
    @Volatile private var motionActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MotionControls.init(applicationContext)
        motionRunner = MotionRunner(applicationContext, lifecycleScope, viewModel)
        motionRunner.start()
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 41)
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                combine(viewModel.isChildMode, viewModel.settings, MotionControls.config, MotionControls.testActive) { child, prefs, motion, test ->
                    SensorNeed(eco = child && prefs.ecoMode, motion = (child && motion.enabled) || test)
                }.distinctUntilChanged().collectLatest { need ->
                    motionActive = false
                    if ((need.eco || need.motion) && accelerometer != null) {
                        motionRunner.stopAll()
                        motionActive = need.motion
                        val rate = if (need.motion) SensorManager.SENSOR_DELAY_GAME else SensorManager.SENSOR_DELAY_NORMAL
                        sensorManager.registerListener(this@MainActivity, accelerometer, rate)
                        try { awaitCancellation() } finally {
                            motionActive = false
                            sensorManager.unregisterListener(this@MainActivity)
                            motionRunner.stopAll()
                        }
                    } else {
                        sensorManager.unregisterListener(this@MainActivity)
                        motionRunner.stopAll()
                    }
                }
            }
        }
        setContent { KlangKisteTheme { KlangKisteApp(viewModel) { runCatching { startLockTask() }.onFailure { viewModel.showMessage("App-Pinning konnte nicht gestartet werden.") } } } }
    }
    @Volatile private var readerActive = false
    override fun onResume() {
        super.onResume()
        readerActive = true
        val options = Bundle().apply { putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 250) }
        nfcAdapter?.enableReaderMode(this, this, NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V, options)
    }
    override fun onPause() {
        readerActive = false
        nfcAdapter?.disableReaderMode(this)
        sensorManager.unregisterListener(this)
        motionActive = false
        MotionControls.setTestActive(false)
        motionRunner.stopAll()
        super.onPause()
    }
    override fun onDestroy() {
        motionRunner.close()
        super.onDestroy()
    }
    override fun onTagDiscovered(tag: Tag) {
        val uid = tag.id.joinToString("") { "%02X".format(it) }
        runOnUiThread { viewModel.onNfcTag(uid) }
        if (waitForRemoval(tag)) runOnUiThread { viewModel.onNfcTagRemoved(uid) }
    }
    private fun waitForRemoval(tag: Tag): Boolean {
        val tech: TagTechnology = NfcA.get(tag) ?: NfcV.get(tag) ?: NfcF.get(tag) ?: NfcB.get(tag) ?: return false
        try { tech.connect() } catch (_: Exception) { return false }
        try {
            while (readerActive && tech.isConnected) Thread.sleep(200)
        } catch (_: Exception) {
        } finally {
            runCatching { tech.close() }
        }
        return readerActive
    }
    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER && event.values.size >= 3) {
            viewModel.setFaceDown(event.values[2] < -8.0f)
            if (motionActive) motionRunner.onSample(event.values[0], event.values[1], event.values[2], event.timestamp)
        }
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
