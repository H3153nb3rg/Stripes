package stripes.android

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Toast
import stripes.core.Design
import stripes.core.Harmony
import stripes.core.PngFile
import java.util.Random
import kotlin.math.abs

/**
 * Full-screen stripes that move to sound.
 * Swipe left/right: next/previous picture. Double tap: roll a new one.
 * Long press: menu.
 */
class MainActivity : Activity() {

  private lateinit var view: StripesView
  private val mic = MicInput()
  private val presets = ArrayList<Pair<String, String>>()   // name, JSON
  private var index = 0
  private var current: Design? = null
  private var micWanted = true
  private val rnd = Random()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    view = StripesView(this)
    setContentView(view)
    hideSystemBars()

    val prefs = getPreferences(MODE_PRIVATE)
    loadPresets()
    index = prefs.getInt("preset", 0).coerceIn(0, maxOf(0, presets.size - 1))
    micWanted = prefs.getBoolean("mic", true)
    mic.sensitivity = prefs.getFloat("sensitivity", 1.5f)
    view.reaction = prefs.getFloat("reaction", 1f)
    val saved = prefs.getString("design", null)
    if (saved != null) runCatching { show(Design.fromJsonString(saved), null) }
    if (current == null) showPreset(index)

    val gestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
      override fun onDown(e: MotionEvent) = true

      override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
        if (e1 == null) return false
        val dx = e2.x - e1.x
        if (abs(dx) < abs(e2.y - e1.y) || abs(dx) < view.width / 8f) return false
        showPreset(if (dx < 0) index + 1 else index - 1)
        return true
      }

      override fun onDoubleTap(e: MotionEvent): Boolean {
        rollAll()
        return true
      }

      override fun onLongPress(e: MotionEvent) = showMenu()
    })
    view.setOnTouchListener { _, ev -> gestures.onTouchEvent(ev) }

    view.flash(getString(R.string.hint_gestures), 5000)
  }

  override fun onResume() {
    super.onResume()
    hideSystemBars()
    view.resume()
    if (micWanted) startMic(ask = true)
  }

  override fun onPause() {
    super.onPause()
    stopMic()
    view.pause()
    val e = getPreferences(MODE_PRIVATE).edit()
      .putInt("preset", index)
      .putBoolean("mic", micWanted)
      .putFloat("sensitivity", mic.sensitivity)
      .putFloat("reaction", view.reaction)
    current?.let { e.putString("design", it.toJson().toString()) }
    e.apply()
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) hideSystemBars()
  }

  // ---------------- pictures ----------------

  private fun loadPresets() {
    val files = assets.list("presets")?.filter { it.endsWith(".json") }?.sorted() ?: emptyList()
    for (f in files) {
      val json = assets.open("presets/$f").bufferedReader(Charsets.UTF_8).use { it.readText() }
      val name = f.removeSuffix(".json").replace(Regex("^\\d+-"), "").replace('-', ' ')
      presets.add(name to json)
    }
  }

  private fun showPreset(i: Int) {
    if (presets.isEmpty()) {
      show(Design(), null)
      return
    }
    index = i.mod(presets.size)
    val (name, json) = presets[index]
    show(Design.fromJsonString(json), "${index + 1}/${presets.size}  $name")
  }

  // The view reads the design on its own thread, so a shown design is never changed, only replaced.
  private fun show(d: Design, label: String?) {
    current = d
    view.design = d
    if (label != null) view.flash(label)
  }

  private fun rollAll() {
    val d = current?.copy() ?: return
    d.source = Design.HARMONY
    d.randomize(rnd)
    show(d, getString(R.string.msg_rolled, Harmony.SCHEMES[d.scheme]))
  }

  private fun rollColours() {
    val d = current?.copy() ?: return
    d.randomizeHarmony(rnd)
    d.newSeed(Design.SEED_COLOR, rnd)
    show(d, getString(R.string.msg_rolled, Harmony.SCHEMES[d.scheme]))
  }

  private fun toggleMargin() {
    val d = current?.copy() ?: return
    d.marginOn = !d.marginOn
    show(d, null)
  }

  // ---------------- menu ----------------

  private fun showMenu() {
    val items = listOf<Pair<String, () -> Unit>>(
      getString(R.string.menu_roll_all) to ::rollAll,
      getString(R.string.menu_roll_colours) to ::rollColours,
      getString(if (current?.marginOn == true) R.string.menu_margin_off else R.string.menu_margin_on) to ::toggleMargin,
      getString(R.string.menu_open_file) to ::openFile,
      getString(R.string.menu_reaction_more) to { setReaction(view.reaction + 0.25f) },
      getString(R.string.menu_reaction_less) to { setReaction(view.reaction - 0.25f) },
      getString(if (mic.running) R.string.menu_mic_off else R.string.menu_mic_on) to ::toggleMic,
      getString(R.string.menu_more_sensitive) to { setSensitivity(mic.sensitivity * 1.35f) },
      getString(R.string.menu_less_sensitive) to { setSensitivity(mic.sensitivity / 1.35f) },
      getString(if (view.showInfo) R.string.menu_info_hide else R.string.menu_info_show) to { view.showInfo = !view.showInfo }
    )
    AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
      .setItems(items.map { it.first }.toTypedArray()) { _, which -> items[which].second() }
      .show()
  }

  private fun setReaction(v: Float) {
    view.reaction = v.coerceIn(0f, 2f)
    view.flash(getString(R.string.msg_reaction, Math.round(view.reaction * 100)))
  }

  private fun setSensitivity(v: Float) {
    mic.sensitivity = v.coerceIn(0.2f, 8f)
    view.flash(getString(R.string.msg_sensitivity, mic.sensitivity))
  }

  // ---------------- microphone ----------------

  private fun toggleMic() {
    micWanted = !mic.running
    if (micWanted) startMic(ask = true)
    else {
      stopMic()
      view.flash(getString(R.string.info_mic_off))
    }
  }

  private fun stopMic() {
    view.sound = null
    mic.stop()
  }

  private fun startMic(ask: Boolean) {
    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
      if (ask) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
      return
    }
    if (mic.start()) view.sound = mic.source()
    else view.flash(getString(R.string.msg_mic_error, mic.errorDetail ?: getString(mic.errorRes)))
  }

  override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    // empty when the request was interrupted, e.g. by turning the phone: onResume asks again
    if (requestCode != REQ_MIC || grantResults.isEmpty()) return
    if (grantResults[0] == PackageManager.PERMISSION_GRANTED) startMic(ask = false)
    else {
      micWanted = false
      view.flash(getString(R.string.msg_no_mic_permission), 4000)
    }
  }

  // ---------------- files ----------------

  private fun openFile() {
    val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
      addCategory(Intent.CATEGORY_OPENABLE)
      type = "*/*"
      putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/json", "image/png", "text/plain", "application/octet-stream"))
    }
    startActivityForResult(i, REQ_OPEN)
  }

  @Deprecated("Activity result API without AndroidX")
  override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
    super.onActivityResult(requestCode, resultCode, data)
    if (requestCode != REQ_OPEN || resultCode != RESULT_OK) return
    val uri = data?.data ?: return
    try {
      val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return
      val json = PngFile.readJson(bytes) ?: String(bytes, Charsets.UTF_8)
      show(Design.fromJsonString(json), getString(R.string.msg_loaded))
    } catch (e: Exception) {
      Toast.makeText(this, R.string.msg_unreadable, Toast.LENGTH_LONG).show()
    }
  }

  // ---------------- full screen ----------------

  @Suppress("DEPRECATION")
  private fun hideSystemBars() {
    if (Build.VERSION.SDK_INT >= 30) {
      window.insetsController?.let {
        it.hide(WindowInsets.Type.systemBars())
        it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      }
    } else {
      window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
    }
  }

  private companion object {
    const val REQ_MIC = 1
    const val REQ_OPEN = 2
  }
}
