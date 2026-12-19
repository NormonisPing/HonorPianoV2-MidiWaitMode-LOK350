package com.example.honorpiano

import android.os.Bundle
import android.view.KeyEvent
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class PlayActivity : AppCompatActivity() {

    private lateinit var waterfallView: PianoWaterfallView
    private lateinit var tvHud: TextView
    private lateinit var btnWaitMode: Button
    private lateinit var btnMidiPerm: Button
    private lateinit var btnSpeed: Button
    private lateinit var btnHand: Button
    private lateinit var btnHandsOverlay: Button
    private lateinit var btnZoom: Button

    private val synthEngine = PianoSynthEngine()
    private lateinit var midiBridge: UsbMidiBridge

    private val speeds = floatArrayOf(1.0f, 0.75f, 0.5f)
    private var speedIndex = 0
    private var handMode = 0
    private var handsOverlayOn = true
    private var full88Keys = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_play)

        val songId = intent.getStringExtra("song_id") ?: return finish()
        val allSongs = SongRepository.getCustomSongs(this) + SongRepository.getAllBuiltInSongs(this)
        val song = allSongs.find { it.id == songId } ?: return finish()

        findViewById<TextView>(R.id.tv_song_info).text = "${song.title} · ${song.artist} (${song.key})"
        tvHud = findViewById(R.id.tv_hud)
        waterfallView = findViewById(R.id.waterfall_view)

        btnWaitMode = findViewById(R.id.btn_wait_mode)
        btnMidiPerm = findViewById(R.id.btn_midi_perm)
        btnSpeed = findViewById(R.id.btn_speed)
        btnHand = findViewById(R.id.btn_hand)
        btnHandsOverlay = findViewById(R.id.btn_hands_overlay)
        btnZoom = findViewById(R.id.btn_zoom)

        waterfallView.onHudUpdate = { hit, combo, acc, feedback, latencyMs ->
            runOnUiThread {
                val modeText = if (waterfallView.playMode == PianoWaterfallView.PlayMode.WAIT_MODE) "等弹模式" else "自由跟弹"
                tvHud.text = "$modeText · $feedback | 命中 $hit | 连击 $combo | 准确率 $acc% | 间隔 ${latencyMs}ms"
            }
        }

        btnWaitMode.setOnClickListener {
            val isWait = waterfallView.playMode == PianoWaterfallView.PlayMode.WAIT_MODE
            waterfallView.playMode = if (isWait) {
                PianoWaterfallView.PlayMode.FREE_PLAY
            } else {
                PianoWaterfallView.PlayMode.WAIT_MODE
            }
            btnWaitMode.text = if (isWait) "模式: 自由" else "模式: 等弹"
        }

        btnMidiPerm.setOnClickListener {
            midiBridge.requestPermission()
        }

        findViewById<Button>(R.id.btn_play_pause).setOnClickListener { waterfallView.togglePlayPause() }
        btnSpeed.setOnClickListener {
            speedIndex = (speedIndex + 1) % speeds.size
            val sp = speeds[speedIndex]
            waterfallView.speedMultiplier = sp
            btnSpeed.text = "速度: ${sp}x"
        }
        btnHand.setOnClickListener {
            handMode = (handMode + 1) % 3
            waterfallView.handMode = handMode
            btnHand.text = when (handMode) {
                1 -> "声部: 仅右手"
                2 -> "声部: 仅左手"
                else -> "声部: 双手"
            }
        }
        btnHandsOverlay.setOnClickListener {
            handsOverlayOn = !handsOverlayOn
            waterfallView.showHandsOverlay = handsOverlayOn
            btnHandsOverlay.text = if (handsOverlayOn) "手形: 开" else "手形: 关"
            waterfallView.invalidate()
        }
        btnZoom.setOnClickListener {
            full88Keys = !full88Keys
            waterfallView.setFull88Keys(full88Keys)
            btnZoom.text = if (full88Keys) "键盘: 88键" else "键盘: 37键"
        }
        findViewById<Button>(R.id.btn_back_list).setOnClickListener { finish() }

        midiBridge = UsbMidiBridge(
            context = this,
            onStatusChange = { connected, label ->
                runOnUiThread {
                    waterfallView.midiConnected = connected
                    btnMidiPerm.text = label
                }
            },
            onNoteEvent = { pitch, noteOn, velocity, ts ->
                runOnUiThread {
                    waterfallView.handleHardwareMidiNote(pitch, noteOn, velocity, ts)
                }
            }
        )

        waterfallView.setFull88Keys(true)
        waterfallView.loadSong(song, synthEngine)
        midiBridge.register()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            waterfallView.togglePlayPause()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        super.onDestroy()
        midiBridge.unregister()
    }
}
