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
import android.webkit.JavascriptInterface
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
    private var currentTab = "home"
    private var isFullTimelineOpen = false

    private lateinit var statusText: TextView
    private lateinit var homeContainer: ScrollView
    private lateinit var adminContainer: ScrollView
    private lateinit var fullTimelineContainer: FrameLayout
    private lateinit var fullTimelineWebView: WebView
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

    @SuppressLint("SetJavaScriptEnabled")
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

        fullTimelineContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#F1F5F9"))
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        fullTimelineWebView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            webViewClient = WebViewClient()
            addJavascriptInterface(NativeMapsBridge(), "NativeBridge")
        }
        fullTimelineContainer.addView(fullTimelineWebView)

        contentFrame.addView(homeContainer)
        contentFrame.addView(adminContainer)
        contentFrame.addView(fullTimelineContainer)
        rootLayout.addView(contentFrame)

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

    inner class NativeMapsBridge {
        @JavascriptInterface
        fun openGoogleMapsApp(lat: String, lng: String, label: String) {
            runOnUiThread {
                openLocationInGoogleMapsApp(lat, lng, label)
            }
        }

        @JavascriptInterface
        fun openFullTimelinePage() {
            runOnUiThread {
                openFullScreenTimeline()
            }
        }
    }

    private fun openLocationInGoogleMapsApp(lat: String, lng: String, label: String) {
        try {
            val encodedLabel = Uri.encode(if (label.isNotBlank()) label else "पापा की वर्तमान लोकेशन")
            val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
            val mapIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                setPackage("com.google.android.apps.maps")
            }
            if (mapIntent.resolveActivity(packageManager) != null) {
                startActivity(mapIntent)
                return
            }
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lng")
            )
            startActivity(webIntent)
        } catch (e: Exception) {
            Toast.makeText(this, "Google Maps ऐप खोलने में समस्या आई।", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openFullScreenTimeline() {
        isFullTimelineOpen = true
        backBtn.visibility = View.VISIBLE
        homeContainer.visibility = View.GONE
        adminContainer.visibility = View.GONE
        fullTimelineContainer.visibility = View.VISIBLE
        fullTimelineWebView.loadDataWithBaseURL(
            null,
            buildFullScreenTimelineHtml(LocationWorker.SCRIPT_URL),
            "text/html",
            "UTF-8",
            null
        )
    }

    private fun closeFullScreenTimeline() {
        isFullTimelineOpen = false
        fullTimelineContainer.visibility = View.GONE
        if (currentTab == "admin") {
            backBtn.visibility = View.VISIBLE
            adminContainer.visibility = View.VISIBLE
        } else {
            backBtn.visibility = View.INVISIBLE
            homeContainer.visibility = View.VISIBLE
        }
    }

    private fun handleBackNavigation() {
        if (isFullTimelineOpen) {
            closeFullScreenTimeline()
        } else if (currentTab == "admin") {
            switchToHome()
        } else {
            finish()
        }
    }

    private fun switchToHome() {
        isFullTimelineOpen = false
        currentTab = "home"
        backBtn.visibility = View.INVISIBLE
        fullTimelineContainer.visibility = View.GONE
        homeContainer.visibility = View.VISIBLE
        adminContainer.visibility = View.GONE
        navHomeBtn.setBackgroundColor(Color.parseColor("#0F766E"))
        navAdminBtn.setBackgroundColor(Color.parseColor("#1E293B"))
    }

    private fun switchToAdmin() {
        isFullTimelineOpen = false
        currentTab = "admin"
        backBtn.visibility = View.VISIBLE
        fullTimelineContainer.visibility = View.GONE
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
            text = "• कम से कम 200 मीटर की दूरी चलने पर नया डेटा Google Sheet में दर्ज होगा।\n• बैकग्राउंड में ऑटोमैटिक सिंक और लाइव पिंग सक्रिय है।"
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
            hint = "एडमिन आईडी (roshan)"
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

        val dashboardSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        val openTimelineBtn = Button(this).apply {
            text = "🗺️ गूगल टाइमलाइन देखें (फुल स्क्रीन पेज)"
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setBackgroundColor(Color.parseColor("#0F766E"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, 12)
            }
            setOnClickListener { openFullScreenTimeline() }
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
            addJavascriptInterface(NativeMapsBridge(), "NativeBridge")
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
                    webView.loadDataWithBaseURL(
                        null,
                        buildTimelineDashboardHtml(LocationWorker.SCRIPT_URL),
                        "text/html",
                        "UTF-8",
                        null
                    )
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

        dashboardSection.addView(openTimelineBtn)
        dashboardSection.addView(webView)
        box.addView(loginCard)
        box.addView(dashboardSection)
        scroll.addView(box)
        return scroll
    }

    private fun buildTimelineDashboardHtml(scriptUrl: String): String {
        val rawHtml = """
<!DOCTYPE html>
<html lang="hi">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<style>
  body { font-family: sans-serif; margin: 0; padding: 8px; background: #f8fafc; color: #0f172a; }
  .grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; margin-bottom: 10px; }
  .card { background: #fff; border-radius: 10px; padding: 10px; box-shadow: 0 2px 6px rgba(0,0,0,0.08); }
  .card small { color: #64748b; display: block; }
  .card strong { font-size: 17px; color: #0f766e; }
  .box { background: #fff; border-radius: 10px; padding: 12px; margin-bottom: 10px; box-shadow: 0 2px 6px rgba(0,0,0,0.08); }
  input, select, button { padding: 9px; margin: 5px 0; border-radius: 6px; border: 1px solid #cbd5e1; font-size: 13px; width: 100%; box-sizing: border-box; }
  button { background: #ea580c; color: #fff; border: none; font-weight: bold; cursor: pointer; }
  button.secondary { background: #1e293b; }
  button.teal { background: #0f766e; }
  button.blue { background: #1d4ed8; }
</style>
</head>
<body>
  <div class="grid">
    <div class="card"><small>आज की दूरी</small><strong id="todayKm">0 km</strong></div>
    <div class="card"><small>पिछले दिन (कल)</small><strong id="yesterdayKm">0 km</strong></div>
    <div class="card"><small>पिछले 7 दिन (सप्ताह)</small><strong id="weekKm">0 km</strong></div>
    <div class="card"><small>पिछले 30 दिन (माह)</small><strong id="monthKm">0 km</strong></div>
  </div>

  <div class="box" style="border-left: 4px solid #0f766e;">
    <strong>📍 अभी पापा कहाँ हैं?</strong>
    <div id="currentLocInfo" style="margin-top:6px;font-size:13px;color:#334155;">
      रिफ्रेश दबाकर नवीनतम लोकेशन देखें...
    </div>
    <button onclick="refreshCurrentLocation()">अभी रिफ्रेश करें</button>
    <button class="blue" id="gmapsAppBtn" onclick="openInMapsApp()" style="display:none;">🗺️ Google Maps ऐप में खोलें</button>
  </div>

  <div class="box">
    <button class="teal" onclick="openFullTimeline()">🖥️ पूरा गूगल टाइमलाइन मैप खोलें</button>
  </div>

  <div class="box">
    <strong>कस्टम तारीख अंतराल (Custom Range)</strong>
    <input type="date" id="fromDate">
    <input type="date" id="toDate">
    <button onclick="loadData()">दूरी देखें</button>
    <button class="secondary" onclick="loadData()">रिफ्रेश</button>
    <div style="margin-top:6px;">कस्टम दूरी: <strong id="customKm">0 km</strong></div>
  </div>

  <div class="box">
    <strong>किसी लोकेशन का नाम दर्ज करें (Place Name)</strong>
    <select id="pointSelect"></select>
    <input type="text" id="placeLabelInput" placeholder="जैसे: रहली बस स्टैंड, सागर रोड">
    <button onclick="saveLabel()">नाम सेव करें</button>
    <div id="labelMsg" style="font-size:12px;color:#0f766e;"></div>
  </div>

<script>
const API_URL = "__API_URL__";
let latestPointData = null;

function openFullTimeline() {
  if (window.NativeBridge && window.NativeBridge.openFullTimelinePage) {
    window.NativeBridge.openFullTimelinePage();
  }
}

function openInMapsApp() {
  if (!latestPointData) return;
  const label = latestPointData.label || latestPointData.address || "वर्तमान लोकेशन";
  if (window.NativeBridge && window.NativeBridge.openGoogleMapsApp) {
    window.NativeBridge.openGoogleMapsApp(String(latestPointData.lat), String(latestPointData.lng), String(label));
  }
}

async function refreshCurrentLocation() {
  document.getElementById("currentLocInfo").innerText = "लाइव लोकेशन अनुरोध भेजा जा रहा है...";
  try {
    await fetch(API_URL + "?action=request_live");
  } catch (e) {}
  setTimeout(function() {
    loadData();
  }, 1500);
}

function renderLatestLocation(pt) {
  latestPointData = pt;
  const infoEl = document.getElementById("currentLocInfo");
  const btnEl = document.getElementById("gmapsAppBtn");
  if (!pt) {
    infoEl.innerText = "शीट में अभी तक कोई लोकेशन दर्ज नहीं हुई है।";
    btnEl.style.display = "none";
    return;
  }
  const placeName = pt.label ? (pt.label + " — " + pt.address) : pt.address;
  infoEl.innerHTML =
    "<strong>स्थान:</strong> " + placeName + "<br>" +
    "<strong>समय:</strong> " + pt.time + "<br>" +
    "<strong>दूरी:</strong> " + pt.distanceM + " मीटर";
  btnEl.style.display = "block";
}

async function loadData() {
  const from = document.getElementById("fromDate").value;
  const to = document.getElementById("toDate").value;
  const url = API_URL + "?action=dashboard&from=" + encodeURIComponent(from) + "&to=" + encodeURIComponent(to);
  const res = await fetch(url);
  const data = await res.json();
  if (!data || !data.ok) return;

  document.getElementById("todayKm").innerText = data.todayKm + " km";
  document.getElementById("yesterdayKm").innerText = data.yesterdayKm + " km";
  document.getElementById("weekKm").innerText = data.weekKm + " km";
  document.getElementById("monthKm").innerText = data.monthKm + " km";
  document.getElementById("customKm").innerText = data.customKm + " km";

  renderLatestLocation(data.latestPoint);
  renderPointDropdown(data.points || []);
}

function renderPointDropdown(points) {
  const sel = document.getElementById("pointSelect");
  sel.innerHTML = "";
  points.slice().reverse().forEach(p => {
    const opt = document.createElement("option");
    opt.value = p.row;
    const tag = p.label ? ("[" + p.label + "] ") : "";
    opt.textContent = "Row " + p.row + ": " + tag + p.time + " — " + p.address;
    sel.appendChild(opt);
  });
}

async function saveLabel() {
  const row = document.getElementById("pointSelect").value;
  const label = document.getElementById("placeLabelInput").value;
  if (!row) return;
  const url = API_URL + "?action=label&row=" + encodeURIComponent(row) + "&label=" + encodeURIComponent(label);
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
        return rawHtml.replace("__API_URL__", scriptUrl)
    }

    private fun buildFullScreenTimelineHtml(scriptUrl: String): String {
        val rawHtml = """
<!DOCTYPE html>
<html lang="hi">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"/>
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<style>
  html, body { height: 100%; width: 100%; margin: 0; padding: 0; font-family: sans-serif; background: #0f172a; }
  .wrap { display: flex; flex-direction: column; height: 100vh; width: 100vw; }
  .controls { background: #ffffff; padding: 8px 10px; box-shadow: 0 2px 8px rgba(0,0,0,0.15); z-index: 1000; }
  .row { display: flex; gap: 6px; flex-wrap: wrap; align-items: center; margin-bottom: 6px; }
  .row:last-child { margin-bottom: 0; }
  select, input, button { padding: 7px 8px; border-radius: 6px; border: 1px solid #cbd5e1; font-size: 12px; }
  button { background: #ea580c; color: #fff; border: none; font-weight: bold; cursor: pointer; }
  button.teal { background: #0f766e; }
  button.dark { background: #1e293b; }
  #fullMap { flex: 1; width: 100%; height: 100%; }
  .legend { display: flex; flex-wrap: wrap; gap: 5px; font-size: 11px; }
  .chip { padding: 2px 7px; border-radius: 999px; color: #fff; font-weight: bold; }
</style>
</head>
<body>
<div class="wrap">
  <div class="controls">
    <div class="row">
      <select id="modeSelect" onchange="onModeChange()">
        <option value="day">📅 दिन (Day)</option>
        <option value="month">🗓️ माह (Month)</option>
        <option value="year">📆 वर्ष (Year)</option>
        <option value="all">🌐 सभी</option>
      </select>
      <input type="date" id="dayPicker" onchange="applyFilterAndDraw()">
      <input type="month" id="monthPicker" onchange="applyFilterAndDraw()" style="display:none;">
      <select id="yearPicker" onchange="applyFilterAndDraw()" style="display:none;"></select>
    </div>
    <div class="row">
      <button class="teal" onclick="drawRoadLines()" id="roadBtn">🛣️ सड़क रूट</button>
      <button onclick="toggleLayer()" id="layerBtn">🛰️ सैटेलाइट</button>
      <button class="dark" onclick="applyFilterAndDraw()">🔄 रिफ्रेश</button>
      <span id="summaryText" style="font-size:12px;font-weight:bold;color:#0f766e;margin-left:auto;">0 km</span>
    </div>
    <div id="legend" class="legend"></div>
  </div>
  <div id="fullMap"></div>
</div>

<script>
const API_URL = "__API_URL__";
const COLORS = ["#e11d48", "#2563eb", "#16a34a", "#d97706", "#7c3aed", "#0891b2", "#db2777"];

const cleanStreetLayer = L.tileLayer("https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png", {
  subdomains: "abcd",
  maxZoom: 20
});
const satelliteLayer = L.tileLayer("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}", {
  maxZoom: 19
});
const labelsOverlay = L.tileLayer("https://{s}.basemaps.cartocdn.com/light_only_labels/{z}/{x}/{y}{r}.png", {
  subdomains: "abcd",
  maxZoom: 20
});

const map = L.map("fullMap", {
  center: [23.6352, 79.0815],
  zoom: 13,
  layers: [cleanStreetLayer]
});
const layerGroup = L.layerGroup().addTo(map);
let isSat = false;
let allPoints = [];
let filteredPoints = [];
const routeCache = {};

function toggleLayer() {
  const btn = document.getElementById("layerBtn");
  if (!isSat) {
    map.removeLayer(cleanStreetLayer);
    map.addLayer(satelliteLayer);
    map.addLayer(labelsOverlay);
    isSat = true;
    btn.innerText = "🗺️ सामान्य मैप";
  } else {
    map.removeLayer(satelliteLayer);
    map.removeLayer(labelsOverlay);
    map.addLayer(cleanStreetLayer);
    isSat = false;
    btn.innerText = "🛰️ सैटेलाइट";
  }
}

function onModeChange() {
  const mode = document.getElementById("modeSelect").value;
  document.getElementById("dayPicker").style.display = (mode === "day") ? "inline-block" : "none";
  document.getElementById("monthPicker").style.display = (mode === "month") ? "inline-block" : "none";
  document.getElementById("yearPicker").style.display = (mode === "year") ? "inline-block" : "none";
  applyFilterAndDraw();
}

function populateYears(points) {
  const sel = document.getElementById("yearPicker");
  const years = new Set();
  points.forEach(p => {
    if (p.dayKey && p.dayKey.length >= 4) years.add(p.dayKey.slice(0, 4));
  });
  const nowYear = new Date().toISOString().slice(0, 4);
  years.add(nowYear);
  const sorted = Array.from(years).sort().reverse();
  sel.innerHTML = "";
  sorted.forEach(y => {
    const opt = document.createElement("option");
    opt.value = y;
    opt.textContent = y;
    sel.appendChild(opt);
  });
}

async function fetchAllPoints() {
  const res = await fetch(API_URL + "?action=dashboard");
  const data = await res.json();
  if (!data || !data.ok) return;
  allPoints = data.points || [];

  const todayStr = new Date().toISOString().slice(0, 10);
  const monthStr = new Date().toISOString().slice(0, 7);
  const dayInput = document.getElementById("dayPicker");
  const monthInput = document.getElementById("monthPicker");
  if (!dayInput.value) dayInput.value = todayStr;
  if (!monthInput.value) monthInput.value = monthStr;

  populateYears(allPoints);
  applyFilterAndDraw();
}

function applyFilterAndDraw() {
  const mode = document.getElementById("modeSelect").value;
  const dayVal = document.getElementById("dayPicker").value;
  const monthVal = document.getElementById("monthPicker").value;
  const yearVal = document.getElementById("yearPicker").value;

  filteredPoints = allPoints.filter(p => {
    if (!p.dayKey) return false;
    if (mode === "day") return p.dayKey === dayVal;
    if (mode === "month") return p.dayKey.startsWith(monthVal);
    if (mode === "year") return p.dayKey.startsWith(yearVal);
    return true;
  });

  let meters = 0;
  filteredPoints.forEach(p => { meters += (parseFloat(p.distanceM) || 0); });
  document.getElementById("summaryText").innerText = (meters / 1000).toFixed(2) + " km (" + filteredPoints.length + " प्वाइंट)";

  drawMarkersAndLines(filteredPoints);
}

function drawMarkersAndLines(points) {
  layerGroup.clearLayers();
  const legend = document.getElementById("legend");
  legend.innerHTML = "";
  const byDay = {};

  points.forEach(p => {
    if (!byDay[p.dayKey]) byDay[p.dayKey] = [];
    byDay[p.dayKey].push(p);
  });

  const days = Object.keys(byDay);
  const bounds = [];

  days.forEach((day, idx) => {
    const color = COLORS[idx % COLORS.length];
    const dayPts = byDay[day];
    const latLngs = dayPts.map(pt => [pt.lat, pt.lng]);
    bounds.push(...latLngs);

    if (latLngs.length >= 2) {
      L.polyline(latLngs, { color: color, weight: 4, dashArray: "6,6" }).addTo(layerGroup);
    }

    dayPts.forEach(pt => {
      const place = pt.label ? (pt.label + " — " + pt.address) : pt.address;
      const popupHtml = "<b>" + place + "</b><br>" + pt.time + "<br><a href='#' onclick=\"window.NativeBridge.openGoogleMapsApp('" + pt.lat + "','" + pt.lng + "','" + encodeURIComponent(place) + "');return false;\">Google Maps ऐप में खोलें</a>";
      L.circleMarker([pt.lat, pt.lng], {
        radius: 7,
        color: "#ffffff",
        weight: 2,
        fillColor: color,
        fillOpacity: 0.95
      }).bindPopup(popupHtml).addTo(layerGroup);
    });

    const chip = document.createElement("span");
    chip.className = "chip";
    chip.style.background = color;
    chip.innerText = day;
    legend.appendChild(chip);
  });

  if (bounds.length > 0) {
    map.fitBounds(bounds, { padding: [25, 25] });
  }
}

async function drawRoadLines() {
  if (!filteredPoints.length) return;
  const btn = document.getElementById("roadBtn");
  btn.innerText = "⏳ रूट...";
  btn.disabled = true;

  const byDay = {};
  filteredPoints.forEach(p => {
    if (!byDay[p.dayKey]) byDay[p.dayKey] = [];
    byDay[p.dayKey].push(p);
  });

  const days = Object.keys(byDay);
  for (let idx = 0; idx < days.length; idx++) {
    const color = COLORS[idx % COLORS.length];
    const dayPts = byDay[days[idx]];
    for (let i = 0; i < dayPts.length - 1; i++) {
      const p1 = dayPts[i];
      const p2 = dayPts[i + 1];
      const key = p1.lat + "," + p1.lng + "->" + p2.lat + "," + p2.lng;
      let coords = routeCache[key];
      if (!coords) {
        try {
          const url = "https://router.project-osrm.org/route/v1/driving/" +
            p1.lng + "," + p1.lat + ";" + p2.lng + "," + p2.lat + "?overview=full&geometries=geojson";
          const res = await fetch(url);
          const json = await res.json();
          if (json && json.code === "Ok" && json.routes && json.routes[0] && json.routes[0].geometry) {
            coords = json.routes[0].geometry.coordinates.map(c => [c[1], c[0]]);
            routeCache[key] = coords;
          }
        } catch (e) {}
      }
      if (coords && coords.length >= 2) {
        L.polyline(coords, { color: color, weight: 4, opacity: 0.95 }).addTo(layerGroup);
      }
    }
  }

  btn.innerText = "🛣️ सड़क रूट";
  btn.disabled = false;
}

fetchAllPoints();
</script>
</body>
</html>
""".trimIndent()
        return rawHtml.replace("__API_URL__", scriptUrl)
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
