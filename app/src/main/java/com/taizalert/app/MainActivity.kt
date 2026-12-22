package com.taizalert.app

import android.app.*
import android.os.Bundle
import android.content.*
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import android.text.InputType
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("taiz_reports", MODE_PRIVATE)
    }
    private lateinit var layout: LinearLayout
    private val channelId = "taiz_alerts"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createChannel()
        showHome()

        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS")
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 10)
        }
    }

    private fun createChannel() {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                channelId, "تنبيهات إنذار تعز",
                NotificationManager.IMPORTANCE_HIGH
            )
            channel.description = "إشعارات البلاغات المدنية"
            channel.enableVibration(true)
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun showHome() {
        layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 35, 28, 24)
            setBackgroundColor(Color.rgb(245, 247, 250))
        }

        val scroll = ScrollView(this)
        scroll.addView(layout)

        val title = TextView(this).apply {
            text = "إنذار تعز"
            textSize = 30f
            setTextColor(Color.rgb(20, 48, 75))
            gravity = Gravity.CENTER
        }
        layout.addView(title)

        addText("نظام متابعة البلاغات المدنية", 16f)
        addText("مدينة تعز", 18f)
        addText("الأعداد التالية مأخوذة من البلاغات المسجلة يدوياً، وليست رصداً مباشراً.", 14f)

        val reports = readReports()
        var total = 0

        for (i in 0 until reports.length()) {
            total += reports.optJSONObject(i)?.optInt("count", 0) ?: 0
        }

        addText("عدد البلاغات المسجلة: ${reports.length()}", 20f)
        addText("مجموع الأعداد المذكورة في البلاغات: $total", 20f)

        addButton("＋ تسجيل بلاغ جديد") { showAddDialog() }
        addButton("عرض سجل البلاغات") { showHistory() }
        addButton("اختبار صوت وإشعار") { testNotification() }

        addText("حالة الاتصال: ${if (isOnline()) "متصل بالإنترنت" else "غير متصل"}", 15f)
        addText("مصادر البلاغات غير مربوطة آلياً في هذه النسخة.", 14f)
        addText("لا تعتمد على هذا التطبيق وحده لاتخاذ قرارات السلامة.", 13f)

        setContentView(scroll)
    }

    private fun addText(value: String, size: Float) {
        val t = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.rgb(35, 45, 55))
            setPadding(4, 15, 4, 15)
        }
        layout.addView(t)
    }

    private fun addButton(value: String, action: () -> Unit) {
        val b = Button(this).apply {
            text = value
            textSize = 16f
            setOnClickListener { action() }
        }
        layout.addView(b, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 8, 0, 8) })
    }

    private fun readReports(): JSONArray {
        return try {
            JSONArray(prefs.getString("reports", "[]"))
        } catch (e: Exception) {
            JSONArray()
        }
    }

    private fun showAddDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30, 10, 30, 10)
        }

        val number = EditText(this).apply {
            hint = "عدد المسيّرات المذكور في البلاغ (إن وجد)"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val source = EditText(this).apply {
            hint = "مصدر البلاغ"
        }
        val status = Spinner(this)
        status.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            listOf("غير مؤكد", "مؤكد من المصدر", "منفي")
        )

        box.addView(number)
        box.addView(source)
        box.addView(status)

        AlertDialog.Builder(this)
            .setTitle("تسجيل بلاغ مدني")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val n = number.text.toString().toIntOrNull() ?: 0
                val s = source.text.toString().trim()

                if (s.isEmpty()) {
                    Toast.makeText(this, "اكتب مصدر البلاغ", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }

                val arr = readReports()
                val item = JSONObject().apply {
                    put("count", n)
                    put("source", s)
                    put("status", status.selectedItem.toString())
                    put("time", SimpleDateFormat(
                        "yyyy-MM-dd HH:mm", Locale.getDefault()
                    ).format(Date()))
                }
                arr.put(item)
                prefs.edit().putString("reports", arr.toString()).apply()
                showHome()
                Toast.makeText(this, "تم حفظ البلاغ", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun showHistory() {
        val arr = readReports()
        val message = if (arr.length() == 0) {
            "لا توجد بلاغات مسجلة."
        } else {
            (0 until arr.length()).joinToString("\n\n") { i ->
                val r = arr.getJSONObject(i)
                "العدد المذكور: ${r.optInt("count")}\n" +
                "المصدر: ${r.optString("source")}\n" +
                "الحالة: ${r.optString("status")}\n" +
                "الوقت: ${r.optString("time")}"
            }
        }

        AlertDialog.Builder(this)
            .setTitle("سجل البلاغات")
            .setMessage(message)
            .setPositiveButton("إغلاق", null)
            .show()
    }

    private fun testNotification() {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS")
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 10)
            Toast.makeText(this, "اسمح بالإشعارات ثم أعد الاختبار", Toast.LENGTH_LONG).show()
            return
        }

        val notification = if (android.os.Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }.setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("إنذار تعز - اختبار")
            .setContentText("هذا إشعار تجريبي للتأكد من الصوت")
            .setAutoCancel(true)
            .build()

        getSystemService(NotificationManager::class.java)
            .notify(1001, notification)
    }

    private fun isOnline(): Boolean {
        return try {
            val cm = getSystemService(CONNECTIVITY_SERVICE)
                    as android.net.ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            false
        }
    }
}
