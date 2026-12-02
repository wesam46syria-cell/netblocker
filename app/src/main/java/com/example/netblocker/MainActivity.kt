
package com.example.netblocker

import android.app.usage.UsageStatsManager
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private val prefs by lazy { getSharedPreferences("blocked", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)

        root.addView(title("قطع الإنترنت عن التطبيقات"))
        root.addView(button("تشغيل الحجب") { startBlocking() })
        root.addView(button("إيقاف الحجب") { stopBlocking() })

        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { pm.getApplicationLabel(it).toString() }

        val blockedSet = prefs.getStringSet("list", emptySet())!!
        apps.forEach { app ->
            val cb = CheckBox(this).apply {
                text = pm.getApplicationLabel(app).toString()
                isChecked = blockedSet.contains(app.packageName)
                setOnCheckedChangeListener { _, checked -> saveChoice(app.packageName, checked) }
            }
            root.addView(cb)
        }

        root.addView(title("التطبيقات اللي اشتغلت مؤخراً"))
        root.addView(button("صلاحية الاستخدام (مرة وحدة)") {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        })
        root.addView(button("عرض التطبيقات النشطة") { showRecentApps(root) })
    }

    private fun startBlocking() {
        val prepare = VpnService.prepare(this)
        if (prepare != null) {
            startActivityForResult(prepare, 1)
        } else {
            launchVpn()
        }
    }

    @Deprecated("for simplicity")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) launchVpn()
    }

    private fun launchVpn() {
        val list = ArrayList(prefs.getStringSet("list", emptySet())!!)
        if (list.isEmpty()) {
            Toast.makeText(this, "اختار تطبيقات أولاً", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(this, BlockVpnService::class.java)
            .putStringArrayListExtra("pkgs", list)
        startService(intent)
        Toast.makeText(this, "الحجب شغال", Toast.LENGTH_SHORT).show()
    }

    private fun stopBlocking() {
        stopService(Intent(this, BlockVpnService::class.java))
        Toast.makeText(this, "الحجب متوقف", Toast.LENGTH_SHORT).show()
    }

    private fun saveChoice(pkg: String, checked: Boolean) {
        val set = HashSet(prefs.getStringSet("list", emptySet())!!)
        if (checked) set.add(pkg) else set.remove(pkg)
        prefs.edit().putStringSet("list", set).apply()
    }

    private fun showRecentApps(root: LinearLayout) {
        val usm = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val from = Calendar.getInstance().apply { add(Calendar.HOUR, -1) }.timeInMillis
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, from, now)
            .filter { it.lastTimeUsed >= from }
            .sortedByDescending { it.lastTimeUsed }

        if (stats.isEmpty()) {
            Toast.makeText(this, "ما في تطبيقات، أو ما فعّلت صلاحية الاستخدام", Toast.LENGTH_LONG).show()
            return
        }

        val pm = packageManager
        stats.take(20).forEach { s ->
            val label = try {
                pm.getApplicationLabel(pm.getApplicationInfo(s.packageName, 0)).toString()
            } catch (_: Exception) { s.packageName }

            root.addView(button("إيقاف: $label") {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${s.packageName}")))
            })
        }
    }

    private fun title(t: String) = TextView(this).apply {
        text = t; textSize = 18f; setPadding(0, 32, 0, 12)
    }

    private fun button(t: String, onClick: () -> Unit) = Button(this).apply {
        text = t; setOnClickListener { onClick() }
    }
}
