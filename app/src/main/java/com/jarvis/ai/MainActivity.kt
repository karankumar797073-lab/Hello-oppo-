package com.jarvis.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private lateinit var reply: TextView
    private lateinit var input: EditText
    private var torchOn = false
    private var cameraId: String? = null
    private val prefs by lazy { getSharedPreferences("jarvis_local", MODE_PRIVATE) }

    private val audioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) listenNow() else speak("माइक्रोफोन की अनुमति नहीं मिली।") }

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) executeCommand(spoken)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        tts = TextToSpeech(this, this)
        reply = findViewById(R.id.replyText)
        input = findViewById(R.id.commandInput)

        val group = findViewById<RadioGroup>(R.id.modeGroup)
        val offline = findViewById<RadioButton>(R.id.offlineMode)
        val online = findViewById<RadioButton>(R.id.onlineMode)
        if (prefs.getBoolean("online_mode", false)) online.isChecked = true
        group.setOnCheckedChangeListener { _, checked ->
            val isOnline = checked == R.id.onlineMode
            prefs.edit().putBoolean("online_mode", isOnline).apply()
            showReply(if (isOnline) "Online मोड चुना गया। Gemini कनेक्शन अगली सुरक्षित सेटअप प्रक्रिया में जोड़ा जाएगा।"
                     else "Offline Personal Mode चालू है। कमांड फोन पर ही प्रोसेस होंगी।")
        }

        findViewById<Button>(R.id.listenButton).setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) listenNow()
            else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
        findViewById<Button>(R.id.runButton).setOnClickListener {
            executeCommand(input.text.toString())
        }
        findViewById<Button>(R.id.memoryButton).setOnClickListener { editMemory() }
    }

    private fun listenNow() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "JARVIS को कमांड दें")
        }
        try { speechLauncher.launch(intent) }
        catch (_: Exception) { speak("इस फोन में वॉइस रिकग्निशन उपलब्ध नहीं है।") }
    }

    private fun executeCommand(raw: String) {
        val cmd = raw.trim().lowercase(Locale.ROOT)
        if (cmd.isBlank()) return
        val online = prefs.getBoolean("online_mode", false)
        if (online) {
            showReply("Online मोड में फोन कंट्रोल बंद है। Gemini सेवा जोड़ने के बाद यहाँ सामान्य सवाल पूछ सकेंगे।")
            return
        }
        when {
            cmd.contains("इंटरनेट") || cmd.contains("internet") || cmd.contains("वाईफाई") ||
                    cmd.contains("wi-fi") || cmd.contains("wifi") -> openInternetPanel()
            cmd.contains("ब्लूटूथ") || cmd.contains("bluetooth") -> openBluetoothSettings()
            cmd.contains("टॉर्च") || cmd.contains("torch") || cmd.contains("flashlight") -> toggleTorch()
            cmd.contains("आवाज़ कम") || cmd.contains("volume down") -> changeVolume(false)
            cmd.contains("आवाज़ बढ़") || cmd.contains("volume up") -> changeVolume(true)
            cmd.contains("अलार्म") || cmd.contains("alarm") -> setAlarm()
            cmd.contains("सेटिंग") || cmd.contains("settings") -> startActivity(Intent(Settings.ACTION_SETTINGS))
            cmd.contains("स्क्रीन पर") -> {
                val saved = prefs.getString("last_reply", "अभी दिखाने के लिए कोई जवाब नहीं है।") ?: ""
                reply.text = saved
                speak(saved)
            }
            cmd.startsWith("याद रखो") || cmd.startsWith("remember") -> saveMemory(raw.substringAfter(" ", ""))
            cmd.contains("मेरी मेमोरी") || cmd.contains("memory") -> editMemory()
            cmd.contains("खोलो") || cmd.contains("open ") -> launchAppFromCommand(raw)
            else -> speak("यह कमांड अभी उपलब्ध नहीं है। आप ऐप खोलने, टॉर्च, वॉल्यूम, अलार्म या सेटिंग की कमांड दे सकते हैं।")
        }
    }

    private fun openInternetPanel() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 29)
                startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
            else startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
            speak("इंटरनेट कंट्रोल पैनल खोल दिया है।")
        } catch (_: Exception) { speak("इंटरनेट सेटिंग नहीं खुल सकी।") }
    }

    private fun openBluetoothSettings() {
        try { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); speak("ब्लूटूथ सेटिंग खोल दी है।") }
        catch (_: Exception) { speak("ब्लूटूथ सेटिंग नहीं खुल सकी।") }
    }

    private fun toggleTorch() {
        try {
            val manager = getSystemService(CAMERA_SERVICE) as CameraManager
            if (cameraId == null) cameraId = manager.cameraIdList.firstOrNull()
            val id = cameraId ?: run { speak("इस फोन में टॉर्च उपलब्ध नहीं है।"); return }
            torchOn = !torchOn
            manager.setTorchMode(id, torchOn)
            speak(if (torchOn) "टॉर्च चालू कर दी।" else "टॉर्च बंद कर दी।")
        } catch (_: Exception) { speak("टॉर्च नियंत्रित नहीं कर सका।") }
    }

    private fun changeVolume(up: Boolean) {
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
            if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
        speak(if (up) "आवाज़ बढ़ा दी।" else "आवाज़ कम कर दी।")
    }

    private fun setAlarm() {
        try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, 7)
                .putExtra(AlarmClock.EXTRA_MINUTES, 0).putExtra(AlarmClock.EXTRA_MESSAGE, "JARVIS Alarm")
            startActivity(intent)
            speak("अलार्म सेट करने की स्क्रीन खोल दी है।")
        } catch (_: Exception) { speak("अलार्म ऐप उपलब्ध नहीं है।") }
    }

    private fun launchAppFromCommand(raw: String) {
        val name = raw.lowercase(Locale.ROOT)
            .replace("खोलो", "")
            .replace("खोल", "")
            .replace("open", "")
            .trim()
        if (name.isBlank()) { speak("किस ऐप को खोलना है?"); return }

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launchables = packageManager.queryIntentActivities(launcherIntent, 0)
        val match = launchables.firstOrNull {
            it.loadLabel(packageManager).toString().contains(name, ignoreCase = true)
        }
        if (match == null) { speak("उस नाम का ऐप नहीं मिला।"); return }
        val launch = packageManager.getLaunchIntentForPackage(match.activityInfo.packageName)
        if (launch != null) {
            startActivity(launch)
            speak("${match.loadLabel(packageManager)} खोल रहा हूँ।")
        } else speak("इस ऐप को सीधे नहीं खोला जा सकता।")
    }

    private fun saveMemory(value: String) {
        val old = prefs.getString("memory", "") ?: ""
        val updated = (old + "\n" + value).trim()
        prefs.edit().putString("memory", updated).apply()
        speak("यह जानकारी इसी फोन में सेव कर दी है।")
    }

    private fun editMemory() {
        val current = prefs.getString("memory", "") ?: ""
        val field = EditText(this).apply { setText(current); minLines = 4 }
        android.app.AlertDialog.Builder(this).setTitle("Local Memory")
            .setView(field)
            .setPositiveButton("Save") { _, _ -> prefs.edit().putString("memory", field.text.toString()).apply(); speak("मेमोरी सेव कर दी।") }
            .setNegativeButton("Cancel", null).show()
    }

    private fun showReply(message: String) {
        reply.text = message
        prefs.edit().putString("last_reply", message).apply()
        speak(message)
    }

    private fun speak(message: String) {
        if (::tts.isInitialized) tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
        if (prefs.getBoolean("show_text", false)) reply.text = message
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts.language = Locale("hi", "IN")
    }

    override fun onDestroy() {
        if (::tts.isInitialized) tts.shutdown()
        super.onDestroy()
    }
}
