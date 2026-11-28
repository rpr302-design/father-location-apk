package com.example.locationtracker

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.work.*
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private val ADMIN_USER = "roshan"
    private val ADMIN_PASS = "2026"

    private var isAdminLoggedIn = false
    private var currentTab = "home" // "home" या "admin"

    private lateinit var statusText: TextView
    private lateinit var homeContainer: ScrollView
    private lateinit var adminContainer: ScrollView
    private lateinit var backBtn: Button
    private lateinit var navHomeBtn: Button
    private lateinit var navAdminBtn: Button

    private val foregroundLocationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        if (fineGranted) {
            checkBackgroundLocationPermission()
        } else {
            statusText.text = "कृपया लोकेशन की अनुमति दें।"
        }
    }

    private val backgroundLocationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            checkBatteryOptimization()
        } else {
            statusText.text = "कृपया 'Allow all the time' चुनें।"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F1F5F9"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 1. शानदार टॉप बैनर + बैक नेविगेशन बटन
        val topBanner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#EA580C"), Color.parseColor("#B91C1C"))
            )
        }

        val topBarRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        backBtn = Button(this).apply {
            text = "← बैक"
            textSize = 13f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#7C2D12"))
            visibility = View.INVISIBLE
            setOnClickListener { handleBackNavigation() }
        }

        val titleText = TextView(this).apply {
            text = "जय मां नर्मदे, जय मां टिकिटोरिया वाली, जय हनुमानजी महाराज"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(10, 0, 10, 0)
            }
        }

        topBarRow.addView(backBtn)
        topBarRow.addView(titleText)
        topBanner.addView(topBarRow)

        val subTitleText = TextView(this).apply {
            text = "स्मार्ट लोकेशन टाइमलाइन और एडमिन डैशबोर्ड (200m फ़िल्टर सक्रिय)"
            textSize = 12f
            setTextColor(Color.parseColor("#FFEDD5"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 0)
        }
        topBanner.addView(subTitleText)
        rootLayout.addView(topBanner)

        // 2. बीच का मुख्य कंटेंट एरिया
        val contentFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        homeContainer = buildHomeView()
        adminContainer = buildAdminView()
        adminContainer.visibility = View.GONE

        contentFrame.addView(homeContainer)
        contentFrame.addView(adminContainer)
        rootLayout.addView(contentFrame)

        // 3. नीचे नेविगेशन बार (होम / एडमिन)
        val bottomNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.WHITE)
            setPadding(12, 10, 12, 10)
            elevation = 8f
        }

        navHomeBtn = Button(this).apply {
            text = "📍 होम व परमिशन"
            setBackgroundColor(Color.parseColor("#0F766E"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(6, 0, 6, 0)
            }
            setOnClickListener { switchToHome() }
        }

        navAdminBtn = Button(this).apply {
            text = "🔐 एडमिन पैनल"
            setBackgroundColor(Color.parseColor("#1E293B"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(6, 0, 6, 0)
            }
            setOnClickListener { switchToAdmin() }
        }

        bottomNav.addView(navHomeBtn)
        bottomNav.addView(navAdminBtn)
        rootLayout.addView(bottomNav)

        setContentView(rootLayout)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleBackNavigation()
            }
        })

        startAllPermissionChecks()
    }

    private fun handleBackNavigation() {
        if (currentTab == "admin") {
            switchToHome()
        } else {
            finish()
        }
    }

    private fun switchToHome() {
        currentTab = "home"
        backBtn.visibility = View.INVISIBLE
        homeContainer.visibility = View.VISIBLE
        adminContainer.visibility = View.GONE
        navHomeBtn.setBackgroundColor(Color.parseColor("#0F766E"))
        navAdminBtn.setBackgroundColor(Color.parseColor("#1E293B"))
    }

    private fun switchToAdmin() {
        currentTab = "admin"
        backBtn.visibility = View.VISIBLE
        homeContainer.visibility = View.GONE
        adminContainer.visibility = View.VISIBLE
        navHomeBtn.setBackgroundColor(Color.parseColor("#64748B"))
        navAdminBtn.setBackgroundColor(Color.parseColor("#0F766E"))
    }

    private fun buildHomeView(): ScrollView {
        val scroll = ScrollView(this).apply {
            setPadding(20, 20, 20, 20)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(24, 24, 24, 24)
        }

        val heading = TextView(this).apply {
            text = "डिवाइस लोकेशन स्टेटस"
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
        }

        statusText = TextView(this).apply {
            text = "अनुमतियां जांची जा रही हैं..."
            textSize = 15f
            setTextColor(Color.parseColor("#334155"))
            setPadding(0, 12, 0, 18)
        }

        val permBtn = Button(this).apply {
            text = "सभी अनुमतियां सेट करें और लोकेशन भेजें"
            setBackgroundColor(Color.parseColor("#EA580C"))
            setTextColor(Color.WHITE)
            setOnClickListener { startAllPermissionChecks() }
        }

        val infoNote = TextView(this).apply {
            text = "• कम से कम 200 मीटर की दूरी चलने पर नया डेटा Google Sheet में दर्ज होगा।\n• बैकग्राउंड में ऑटोमैटिक सिंक सक्रिय है।"
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            setPadding(0, 18, 0, 0)
        }

        box.addView(heading)
        box.addView(statusText)
        box.addView(permBtn)
        box.addView(infoNote)
        scroll.addView(box)
        return scroll
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildAdminView(): ScrollView {
        val scroll = ScrollView(this).apply {
            setPadding(16, 16, 16, 16)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // लॉगिन कार्ड
        val loginCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(22, 22, 22, 22)
        }

        val loginTitle = TextView(this).apply {
            text = "एडमिन लॉगिन"
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
        }

        val userInput = EditText(this).apply {
            hint = "एडमिन आईडी (रोशन)"
            setText(ADMIN_USER)
        }

        val passInput = EditText(this).apply {
            hint = "पासवर्ड"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        val loginMsg = TextView(this).apply {
            text = ""
            setTextColor(Color.RED)
            setPadding(0, 6, 0, 6)
        }

        // डैशबोर्ड + टाइमलाइन मैप + लोकेशन नाम सेव करने वाला WebView
        val dashboardSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        val webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                1450
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            webViewClient = WebViewClient()
        }

        val loginBtn = Button(this).apply {
            text = "लॉगिन करें और डैशबोर्ड खोलें"
            setBackgroundColor(Color.parseColor("#1D4ED8"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                if (userInput.text.toString().trim() == ADMIN_USER && passInput.text.toString().trim() == ADMIN_PASS) {
                    isAdminLoggedIn = true
                    loginMsg.text = ""
                    loginCard.visibility = View.GONE
                    dashboardSection.visibility = View.VISIBLE
                    webView.loadDataWithBaseURL(null, buildTimelineDashboardHtml(LocationWorker.SCRIPT_URL), "text/html", "UTF-8", null)
                } else {
                    loginMsg.text = "गलत आईडी या पासवर्ड!"
                }
            }
        }

        loginCard.addView(loginTitle)
        loginCard.addView(userInput)
        loginCard.addView(passInput)
        loginCard.addView(loginMsg)
        loginCard.addView(loginBtn)

        dashboardSection.addView(webView)
        box.addView(loginCard)
        box.addView(dashboardSection)
        scroll.addView(box)
        return scroll
    }

    private fun buildTimelineDashboardHtml(scriptUrl: String): String {
        return """
<!DOCTYPE html>
<html lang="hi">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"/>
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<style>
  body { font-family: sans-serif; margin: 0; padding: 10px; background: #f8fafc; color: #0f172a; }
  .grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; margin-bottom: 10px; }
  .card { background: #fff; border-radius: 10px; padding: 10px; box-shadow: 0 2px 6px rgba(0,0,0,0.08); }
  .card small { color: #64748b; display: block; }
  .card strong { font-size: 17px; color: #0f766e; }
  .box { background: #fff; border-radius: 10px; padding: 10px; margin-bottom: 10px; box-shadow: 0 2px 6px rgba(0,0,0,0.08); }
  input, select, button { padding: 8px; margin: 4px 0; border-radius: 6px; border: 1px solid #cbd5e1; font-size: 13px; }
  button { background: #ea580c; color: #fff; border: none; font-weight: bold; cursor: pointer; }
  button.secondary { background: #1e293b; }
  #map { height: 320px; width: 100%; border-radius: 10px; margin-top: 8px; }
  .legend { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 6px; font-size: 11px; }
  .chip { padding: 3px 8px; border-radius: 999px; color: #fff; font-weight: bold; }
</style>
</head>
<body>
  <div class="grid">
    <div class="card"><small>आज की दूरी</small><strong id="todayKm">0 km</strong></div>
    <div class="card"><small>पिछले दिन (कल)</small><strong id="yesterdayKm">0 km</strong></div>
    <div class="card"><small>पिछले 7 दिन (सप्ताह)</small><strong id="weekKm">0 km</strong></div>
    <div class="card"><small>पिछले 30 दिन (माह)</small><strong id="monthKm">0 km</strong></div>
  </div>

  <div class="box">
    <strong>कस्टम तारीख अंतराल (Custom Range)</strong><br>
    <input type="date" id="fromDate"> से <input type="date" id="toDate">
    <button onclick="loadData()">दूरी देखें</button>
    <button class="secondary" onclick="loadData()">रिफ्रेश</button>
    <div>कस्टम दूरी: <strong id="customKm">0 km</strong></div>
  </div>

  <div class="box">
    <strong>गूगल टाइमलाइन मैप (प्रत्येक दिन अलग रंग में)</strong>
    <div id="map"></div>
    <div id="legend" class="legend"></div>
  </div>

  <div class="box">
    <strong>किसी लोकेशन का नाम दर्ज करें (Place Name)</strong><br>
    <select id="pointSelect" style="width:100%"></select>
    <input type="text" id="placeLabelInput" placeholder="जैसे: रहली बस स्टैंड, सागर रोड" style="width:72%">
    <button onclick="saveLabel()">नाम सेव करें</button>
    <div id="labelMsg" style="font-size:12px;color:#0f766e;"></div>
  </div>

<script>
const API_URL = "$scriptUrl";
const COLORS = ["#e11d48", "#2563eb", "#16a34a", "#d97706", "#7c3aed", "#0891b2", "#db2777"];
let map = L.map("map").setView([23.6352, 79.0815], 12);
L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", { maxZoom: 19 }).addTo(map);
let layerGroup = L.layerGroup().addTo(map);
let latestPoints = [];

async function loadData() {
  const from = document.getElementById("fromDate").value;
  const to = document.getElementById("toDate").value;
  const url = `${API_URL}?action=dashboard&from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`;
  const res = await fetch(url);
  const data = await res.json();
  if (!data.ok) return;

  document.getElementById("todayKm").innerText = data.todayKm + " km";
  document.getElementById("yesterdayKm").innerText = data.yesterdayKm + " km";
  document.getElementById("weekKm").innerText = data.weekKm + " km";
  document.getElementById("monthKm").innerText = data.monthKm + " km";
  document.getElementById("customKm").innerText = data.customKm + " km";

  latestPoints = data.points || [];
  renderTimelineMap(latestPoints);
  renderPointDropdown(latestPoints);
}

function renderTimelineMap(points) {
  layerGroup.clearLayers();
  const legend = document.getElementById("legend");
  legend.innerHTML = "";
  const byDay = {};

  points.forEach(p => {
    if (!byDay[p.dayKey]) byDay[p.dayKey] = [];
    byDay[p.dayKey].push(p);
  });

  const days = Object.keys(byDay);
  const allLatLngs = [];

  days.forEach((day, idx) => {
    const color = COLORS[idx % COLORS.length];
    const dayPts = byDay[day];
    const latLngs = dayPts.map(pt => [pt.lat, pt.lng]);
    allLatLngs.push(...latLngs);

    if (latLngs.length >= 2) {
      L.polyline(latLngs, { color: color, weight: 4 }).addTo(layerGroup);
    }

    dayPts.forEach(pt => {
      const title = pt.label ? `${pt.label} (${pt.time})` : `${pt.address} (${pt.time})`;
      L.circleMarker([pt.lat, pt.lng], { radius: 6, color: color, fillColor: color, fillOpacity: 0.9 })
        .bindPopup(title)
        .addTo(layerGroup);
    });

    const chip = document.createElement("span");
    chip.className = "chip";
    chip.style.background = color;
    chip.innerText = day;
    legend.appendChild(chip);
  });

  if (allLatLngs.length > 0) {
    map.fitBounds(allLatLngs, { padding: [20, 20] });
  }
}

function renderPointDropdown(points) {
  const sel = document.getElementById("pointSelect");
  sel.innerHTML = "";
  points.slice().reverse().forEach(p => {
    const opt = document.createElement("option");
    opt.value = p.row;
    const tag = p.label ? `[${p.label}] ` : "";
    opt.textContent = `Row ${p.row}: ${tag}${p.time} — ${p.address}`;
    sel.appendChild(opt);
  });
}

async function saveLabel() {
  const row = document.getElementById("pointSelect").value;
  const label = document.getElementById("placeLabelInput").value;
  if (!row) return;
  const url = `${API_URL}?action=label&row=${encodeURIComponent(row)}&label=${encodeURIComponent(label)}`;
  const res = await fetch(url);
  const data = await res.json();
  document.getElementById("labelMsg").innerText = data.ok ? "लोकेशन का नाम शीट में सेव हो गया!" : "नाम सेव नहीं हो सका।";
  loadData();
}

loadData();
</script>
</body>
</html>
""".trimIndent()
    }

    private fun startAllPermissionChecks() {
        val hasFine = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine) {
            val perms = mutableListOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            foregroundLocationLauncher.launch(perms.toTypedArray())
        } else {
            checkBackgroundLocationPermission()
        }
    }

    private fun checkBackgroundLocationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val hasBg = ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            if (!hasBg) {
                statusText.text = "अगली स्क्रीन पर 'Allow all the time' चुनें..."
                backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                return
            }
        }
        checkBatteryOptimization()
    }

    private fun checkBatteryOptimization() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            statusText.text = "बैटरी प्रतिबंध हटाने के लिए 'Allow' दबाएं..."
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
        startLocationTracking()
    }

    private fun startLocationTracking() {
        val instantWork = OneTimeWorkRequestBuilder<LocationWorker>().build()
        WorkManager.getInstance(this).enqueue(instantWork)

        val periodicWork = PeriodicWorkRequestBuilder<LocationWorker>(15, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "AutoLocationSync",
            ExistingPeriodicWorkPolicy.UPDATE,
            periodicWork
        )

        statusText.text = "सभी अनुमतियां सेट हैं। 200m दूरी नियम के साथ लोकेशन सिंक चालू है।"
    }
}
