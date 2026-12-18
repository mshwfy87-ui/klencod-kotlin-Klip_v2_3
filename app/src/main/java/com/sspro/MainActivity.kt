package com.sspro

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.animation.LinearInterpolator
import android.provider.Settings
import org.json.JSONObject
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.TextUtils
import android.util.Size
import android.view.Gravity
import android.view.View
import android.widget.*
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.io.FileInputStream

class MainActivity : Activity() {

    private var isEngineReady = false
    private var selectedMode = 0 // 0 = FHD MP4, 1 = 720p MP4, 2 = MP3
    private var historyFilterAudio = false
    private var lastSavedUri: Uri? = null
    private var isDark = true

    private lateinit var mainContainer: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var bottomNav: LinearLayout

    private lateinit var etUrl: EditText
    private lateinit var tvStatus: TextView
    private lateinit var tvPlatform: TextView
    private lateinit var previewBox: LinearLayout
    private lateinit var ivThumb: ImageView
    private lateinit var tvPreviewTitle: TextView
    private var lastPreviewUrl = ""
    private val previewHandler = Handler(Looper.getMainLooper())
    private var previewRunnable: Runnable? = null
    private lateinit var progressBar: ProgressBar
    private lateinit var btnDownload: Button
    private lateinit var btnOpenLast: Button

    private lateinit var scrollHome: ScrollView
    private lateinit var scrollDownloads: ScrollView
    private lateinit var scrollSettings: ScrollView
    private lateinit var downloadsGrid: LinearLayout

    private lateinit var tabVideo: TextView
    private lateinit var tabAudio: TextView
    private lateinit var navHome: TextView
    private lateinit var navDownloads: TextView
    private lateinit var navSettings: TextView

    private val accentRed = "#FF2D55"
    private val channelId = "klip_dl_channel"
    private val currentAppVersion = "2.3"
    private val githubLatestReleaseApi = "https://api.github.com/repos/mshwfy87-ui/klencod-kotlin-Klip_v2_2/releases/latest"
    private var isCheckingUpdate = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("klip_prefs", Context.MODE_PRIVATE)
        isDark = prefs.getBoolean("dark_mode", true)
        window.statusBarColor = bgPrimary()
        window.navigationBarColor = bgPrimary()

        createNotificationChannel()
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        val rootWrapper = FrameLayout(this)

        mainContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgPrimary())
        }

        // الشريط العلوي
        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(40, 44, 40, 28)
            setBackgroundColor(Color.parseColor(bgCard()))
        }
        val logoBadge = TextView(this).apply {
            text = "K"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = makeRoundBg(accentRed, accentRed, 16f)
            layoutParams = LinearLayout.LayoutParams(76, 76).apply { marginEnd = 20 }
        }
        val appTitle = TextView(this).apply {
            text = "Klip"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary())
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val freeBadge = TextView(this).apply {
            text = "PRO"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(20, 8, 20, 8)
            background = makeRoundBg("#6366F1", "#818CF8", 30f)
        }
        topBar.addView(logoBadge)
        topBar.addView(appTitle)
        topBar.addView(freeBadge)
        mainContainer.addView(topBar)

        val contentFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        // ================= 1. الرئيسية =================
        scrollHome = ScrollView(this)
        val pageHome = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        val topInputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        etUrl = EditText(this).apply {
            hint = "ألصق رابط الفيديو هنا..."
            setHintTextColor(Color.parseColor("#8B949E"))
            setTextColor(textPrimary())
            textSize = 14f
            isSingleLine = true
            setPadding(28, 28, 28, 28)
            background = makeRoundBg(bgCard(), borderCol(), 22f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 16
            }
        }

        btnDownload = Button(this).apply {
            text = "تحميل"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            isEnabled = false
            background = makeRoundBg(accentRed, accentRed, 22f)
            setPadding(36, 24, 36, 24)
        }

        topInputRow.addView(etUrl)
        topInputRow.addView(btnDownload)
        pageHome.addView(topInputRow)

        val quickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 18, 0, 24)
        }
        val btnPaste = Button(this).apply {
            text = "لصق من الحافظة"
            setTextColor(textPrimary())
            textSize = 12f
            background = makeRoundBg(bgCard(), borderCol(), 16f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 12
            }
            setOnClickListener { pasteFromClipboard() }
        }
        val btnClear = Button(this).apply {
            text = "مسح"
            setTextColor(Color.parseColor(accentRed))
            textSize = 12f
            background = makeRoundBg(bgCard(), borderCol(), 16f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.45f)
            setOnClickListener {
                etUrl.setText("")
                tvPlatform.text = "تيك توك • يوتيوب • إنستا • فيسبوك • بنترست"
            }
        }
        quickRow.addView(btnPaste)
        quickRow.addView(btnClear)
        pageHome.addView(quickRow)

        val centerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            background = makeRoundBg(bgCard(), borderCol(), 28f)
        }

        tvPlatform = TextView(this).apply {
            text = "تيك توك • يوتيوب • إنستا • فيسبوك • بنترست"
            textSize = 12f
            setTextColor(Color.parseColor("#8B949E"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 20)
        }

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
            setPadding(0, 8, 0, 16)
        }

        tvStatus = TextView(this).apply {
            text = "جاري تجهيز المحرك..."
            setTextColor(textPrimary())
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 28)
        }

        btnOpenLast = Button(this).apply {
            text = "تشغيل الفيديو المحمّل"
            setTextColor(Color.WHITE)
            background = makeRoundBg("#2563EB", "#3B82F6", 18f)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 24 }
            setOnClickListener {
                lastSavedUri?.let { uri ->
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, if (selectedMode == 2) "audio/*" else "video/mp4")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(intent, "فتح بواسطة"))
                }
            }
        }

        val divider = View(this).apply {
            setBackgroundColor(Color.parseColor(borderCol()))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2).apply {
                bottomMargin = 20
            }
        }

        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnFhd = Button(this).apply { text = "Full HD" }
        val btn720 = Button(this).apply { text = "720p" }
        val btnMp3 = Button(this).apply { text = "صوت MP3" }

        fun refreshModeButtons() {
            listOf(btnFhd, btn720, btnMp3).forEachIndexed { idx, b ->
                b.textSize = 12f
                b.setTypeface(null, if (selectedMode == idx) Typeface.BOLD else Typeface.NORMAL)
                b.setTextColor(if (selectedMode == idx) Color.WHITE else Color.parseColor("#8B949E"))
                b.background = if (selectedMode == idx) {
                    makeRoundBg(accentRed, accentRed, 16f)
                } else {
                    makeRoundBg(if (isDark) "#000000" else "#F4F6F8", borderCol(), 16f)
                }
                b.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < 2) marginEnd = 10
                }
            }
        }
        btnFhd.setOnClickListener { selectedMode = 0; refreshModeButtons() }
        btn720.setOnClickListener { selectedMode = 1; refreshModeButtons() }
        btnMp3.setOnClickListener { selectedMode = 2; refreshModeButtons() }
        refreshModeButtons()

        modeRow.addView(btnFhd)
        modeRow.addView(btn720)
        modeRow.addView(btnMp3)

        previewBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.GONE
            setPadding(0, 12, 0, 16)
        }
        ivThumb = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = makeRoundBg("#000000", borderCol(), 16f)
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 340
            ).apply { bottomMargin = 12 }
        }
        tvPreviewTitle = TextView(this).apply {
            setTextColor(textPrimary())
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
        }
        previewBox.addView(ivThumb)
        previewBox.addView(tvPreviewTitle)

        centerCard.addView(tvPlatform)
        centerCard.addView(previewBox)
        centerCard.addView(progressBar)
        centerCard.addView(tvStatus)
        centerCard.addView(btnOpenLast)
        centerCard.addView(divider)
        centerCard.addView(modeRow)
        pageHome.addView(centerCard)

        val infoCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 28, 32, 28)
            background = makeRoundBg(bgCard(), borderCol(), 24f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 24 }
        }
        infoCard.addView(TextView(this).apply {
            text = "مميزات Klip"
            setTextColor(textPrimary())
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 12)
        })
        infoCard.addView(TextView(this).apply {
            text = "• يدعم جميع المنصات (تيك توك، يوتيوب، إنستا، فيسبوك، X، سناب وغيرها)\n• تحميل بدون علامة مائية عند توفر نسخة نظيفة من المصدر\n• معاينة الصورة المصغرة والعنوان قبل التحميل\n• حفظ تلقائي في المعرض وإشعارات في الخلفية"
            setTextColor(Color.parseColor("#8B949E"))
            textSize = 13f
            setLineSpacing(8f, 1f)
        })
        pageHome.addView(infoCard)
        scrollHome.addView(pageHome)

        // ================= 2. السجل =================
        scrollDownloads = ScrollView(this).apply { visibility = View.GONE }
        val pageDownloads = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }

        val filterBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 24)
        }
        tabVideo = TextView(this).apply {
            text = "فيديو"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 20)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 12 }
        }
        tabAudio = TextView(this).apply {
            text = "موسيقى MP3"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 20)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        fun updateHistoryTabs() {
            tabVideo.setTextColor(if (!historyFilterAudio) Color.WHITE else Color.parseColor("#8B949E"))
            tabVideo.background = makeRoundBg(if (!historyFilterAudio) accentRed else bgCard(), borderCol(), 16f)
            tabAudio.setTextColor(if (historyFilterAudio) Color.WHITE else Color.parseColor("#8B949E"))
            tabAudio.background = makeRoundBg(if (historyFilterAudio) accentRed else bgCard(), borderCol(), 16f)
        }

        tabVideo.setOnClickListener { historyFilterAudio = false; updateHistoryTabs(); loadDownloadsGrid() }
        tabAudio.setOnClickListener { historyFilterAudio = true; updateHistoryTabs(); loadDownloadsGrid() }
        updateHistoryTabs()

        filterBar.addView(tabVideo)
        filterBar.addView(tabAudio)
        downloadsGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        pageDownloads.addView(filterBar)
        pageDownloads.addView(downloadsGrid)
        scrollDownloads.addView(pageDownloads)

        // ================= 3. الإعدادات =================
        scrollSettings = ScrollView(this).apply { visibility = View.GONE }
        val pageSettings = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        val proBanner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 36, 36, 36)
            background = makeGradientBg("#6366F1", "#8B5CF6", 24f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 28 }
        }
        proBanner.addView(TextView(this).apply {
            text = "Klip Downloader — النسخة الكاملة"
            setTextColor(Color.WHITE)
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
        })
        proBanner.addView(TextView(this).apply {
            text = "بدون إعلانات • أعلى جودة متاحة • مجاني 100%"
            setTextColor(Color.parseColor("#E0E7FF"))
            textSize = 12f
            setPadding(0, 8, 0, 0)
        })
        pageSettings.addView(proBanner)

        val swAutoPaste = Switch(this).apply {
            text = "لصق الرابط تلقائياً عند فتح التطبيق"
            setTextColor(textPrimary())
            textSize = 14f
            isChecked = prefs.getBoolean("auto_paste", false)
            setPadding(28, 30, 28, 30)
            background = makeRoundBg(bgCard(), borderCol(), 18f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 16 }
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("auto_paste", checked).apply() }
        }
        pageSettings.addView(swAutoPaste)

        val swAutoUpdate = Switch(this).apply {
            text = "التحديث التلقائي للتطبيق"
            setTextColor(textPrimary())
            textSize = 15f
            isChecked = prefs.getBoolean("auto_update", false)
            setPadding(28, 30, 28, 30)
            background = makeRoundBg(bgCard(), borderCol(), 18f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 16 }
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("auto_update", checked).apply()
                if (checked) {
                    Toast.makeText(this@MainActivity, "تم تفعيل التحديث التلقائي، جاري الفحص...", Toast.LENGTH_SHORT).show()
                    checkForAppUpdate(silent = true, autoDownload = true)
                } else {
                    Toast.makeText(this@MainActivity, "تم إيقاف التحديث التلقائي", Toast.LENGTH_SHORT).show()
                }
            }
        }
        pageSettings.addView(swAutoUpdate)

        pageSettings.addView(makeSettingRow("السمة الحالية", if (isDark) "الوضع الداكن" else "الوضع الفاتح") {
            prefs.edit().putBoolean("dark_mode", !isDark).apply()
            recreate()
        })

        pageSettings.addView(makeSettingRow("تحديث التطبيق", "الإصدار الحالي v$currentAppVersion — اضغط للفحص") {
            checkForAppUpdate(silent = false, autoDownload = false)
        })

        pageSettings.addView(makeSettingRow("تحديث محرك التحميل", "تحديث دعم المنصات في الخلفية") {
            Toast.makeText(this, "جاري تحديث المحرك...", Toast.LENGTH_SHORT).show()
            Thread {
                try {
                    val status = YoutubeDL.getInstance().updateYoutubeDL(application)
                    runOnUiThread {
                        val msg = if (status.toString().contains("ALREADY_UP_TO_DATE")) {
                            "المحرك محدّث لأحدث إصدار"
                        } else {
                            "تم تحديث المحرك بنجاح!"
                        }
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    }
                } catch (_: Exception) {
                    runOnUiThread { Toast.makeText(this, "تعذر التحديث، تحقق من الإنترنت", Toast.LENGTH_LONG).show() }
                }
            }.start()
        })

        pageSettings.addView(makeSettingRow("كيفية التحميل", "شرح سريع للاستخدام") {
            AlertDialog.Builder(this)
                .setTitle("كيفية التحميل")
                .setMessage("1. انسخ رابط أي فيديو من تيك توك أو يوتيوب أو إنستا أو فيسبوك أو بنترست واضغط لصق ثم تحميل.\n\n2. أو اضغط زر (مشاركة) داخل تلك التطبيقات واختر Klip مباشرة.\n\n3. ستجد الفيديوهات في معرض الصور وفي تبويب السجل.")
                .setPositiveButton("حسناً", null)
                .show()
        })

        pageSettings.addView(makeSettingRow("خدمة العملاء", "تواصل معنا للدعم والاقتراحات") {
            try {
                val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:mix712xr@gmail.com")
                    putExtra(Intent.EXTRA_SUBJECT, "دعم تطبيق Klip")
                }
                startActivity(Intent.createChooser(mailIntent, "التواصل عبر البريد"))
            } catch (_: Exception) {
                Toast.makeText(this, "لا يوجد تطبيق بريد إلكتروني متاح", Toast.LENGTH_SHORT).show()
            }
        })

        pageSettings.addView(TextView(this).apply {
            text = "Klip v$currentAppVersion • مجلد الحفظ: Movies/Klip"
            setTextColor(Color.parseColor("#8B949E"))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 40, 0, 0)
        })



        scrollSettings.addView(pageSettings)

        contentFrame.addView(scrollHome)
        contentFrame.addView(scrollDownloads)
        contentFrame.addView(scrollSettings)
        mainContainer.addView(contentFrame)

        // ================= شريط التنقل السفلي =================
        bottomNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor(bgCard()))
            setPadding(12, 24, 12, 24)
        }
        navHome = makeNavTab("الرئيسية")
        navDownloads = makeNavTab("السجل")
        navSettings = makeNavTab("الإعدادات")

        fun switchTab(tab: Int) {
            scrollHome.visibility = if (tab == 0) View.VISIBLE else View.GONE
                        scrollDownloads.visibility = if (tab == 1) View.VISIBLE else View.GONE
            scrollSettings.visibility = if (tab == 2) View.VISIBLE else View.GONE

            navHome.setTextColor(if (tab == 0) Color.parseColor(accentRed) else Color.parseColor("#8B949E"))
            navDownloads.setTextColor(if (tab == 1) Color.parseColor(accentRed) else Color.parseColor("#8B949E"))
            navSettings.setTextColor(if (tab == 2) Color.parseColor(accentRed) else Color.parseColor("#8B949E"))

            if (tab == 1) loadDownloadsGrid()
        }

        navHome.setOnClickListener { switchTab(0) }
        navDownloads.setOnClickListener { switchTab(1) }
        navSettings.setOnClickListener { switchTab(2) }
        switchTab(0)

        bottomNav.addView(navHome)
        bottomNav.addView(navDownloads)
        bottomNav.addView(navSettings)
        mainContainer.addView(bottomNav)

        val devFooter = TextView(this).apply {
            text = "تطوير ᴍ. ꜱʜᴀᴡǫɪ"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor(bgCard()))
            setPadding(0, 4, 0, 12)
        }
        applyGoldShimmer(devFooter)
        mainContainer.addView(devFooter)

        val splashOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        splashOverlay.addView(TextView(this).apply {
            text = "K"
            textSize = 42f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = makeRoundBg(accentRed, accentRed, 36f)
            layoutParams = LinearLayout.LayoutParams(180, 180).apply { bottomMargin = 28 }
        })
        splashOverlay.addView(TextView(this).apply {
            text = "Klip"
            textSize = 30f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        })
        splashOverlay.addView(TextView(this).apply {
            text = "تطوير ᴍ. ꜱʜᴀᴡǫɪ"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#FFD700"))
            setPadding(0, 24, 0, 0)
        })

        rootWrapper.addView(mainContainer)
        rootWrapper.addView(splashOverlay)
        setContentView(rootWrapper)

        Handler(Looper.getMainLooper()).postDelayed({
            splashOverlay.animate().alpha(0f).setDuration(350).withEndAction {
                splashOverlay.visibility = View.GONE
            }.start()
        }, 1400)

        etUrl.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val raw = s?.toString()?.trim() ?: ""
                val clean = extractUrl(raw)
                previewRunnable?.let { previewHandler.removeCallbacks(it) }
                if (clean.startsWith("http")) {
                    detectPlatform(clean)
                    val r = Runnable { fetchVideoPreview(clean) }
                    previewRunnable = r
                    previewHandler.postDelayed(r, 500)
                } else {
                    lastPreviewUrl = ""
                    previewBox.visibility = View.GONE
                    tvPlatform.text = "المنصة: تلقائي (جميع المنصات)"
                }
            }
        })

        handleIncomingIntent(intent)

        if (prefs.getBoolean("auto_paste", false) && etUrl.text.isEmpty()) {
            pasteFromClipboard()
        }

        if (prefs.getBoolean("auto_update", false)) {
            checkForAppUpdate(silent = true, autoDownload = true)
        }

        Thread {
            try {
                YoutubeDL.getInstance().init(application)
                FFmpeg.getInstance().init(application)
                isEngineReady = true
                runOnUiThread {
                    btnDownload.isEnabled = true
                    tvStatus.text = "جاهز! ألصق الرابط واضغط تحميل"
                    val cur = extractUrl(etUrl.text.toString().trim())
                    if (cur.startsWith("http")) fetchVideoPreview(cur)
                }
            } catch (e: Exception) {
                runOnUiThread { tvStatus.text = "خطأ في التهيئة: ${e.message}" }
            }
        }.start()

        btnDownload.setOnClickListener {
            val url = extractUrl(etUrl.text.toString().trim())
            if (url.isEmpty()) {
                tvStatus.text = "الرجاء وضع رابط صحيح أولاً"
                return@setOnClickListener
            }
            if (!isEngineReady) return@setOnClickListener

            detectPlatform(url)
            btnDownload.isEnabled = false
            btnOpenLast.visibility = View.GONE
            progressBar.visibility = View.VISIBLE
            progressBar.progress = 0
            tvStatus.text = "جاري جلب البيانات..."
            showProgressNotification("جاري بدء التحميل...", 0, true)

            Thread {
                try {
                    val tempDir = File(cacheDir, "dl_temp").apply {
                        if (exists()) deleteRecursively()
                        mkdirs()
                    }

                    val request = YoutubeDLRequest(url).apply {
                        addOption("--no-playlist")
                        when (selectedMode) {
                            0 -> {
                                addOption("-f", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best")
                                addOption("--merge-output-format", "mp4")
                            }
                            1 -> {
                                addOption("-f", "bestvideo[height<=720][ext=mp4]+bestaudio[ext=m4a]/best[height<=720]/best")
                                addOption("--merge-output-format", "mp4")
                            }
                            2 -> {
                                addOption("-x")
                                addOption("--audio-format", "mp3")
                            }
                        }
                        addOption("-o", "${tempDir.absolutePath}/%(title).70s.%(ext)s")
                    }

                    YoutubeDL.getInstance().execute(request, null) { progress, _, _ ->
                        val pct = if (progress >= 0) progress.toInt() else 0
                        runOnUiThread {
                            progressBar.progress = pct
                            tvStatus.text = "جاري التحميل: $pct%"
                        }
                        if (pct % 10 == 0 || pct == 100) {
                            showProgressNotification("جاري التحميل: $pct%", pct, false)
                        }
                    }

                    val downloadedFile = tempDir.listFiles()?.firstOrNull()
                        ?: throw Exception("لم يتم العثور على الملف بعد التحميل")

                    val savedUri = saveToMediaGallery(downloadedFile, selectedMode == 2)
                    downloadedFile.delete()
                    lastSavedUri = savedUri

                    showDoneNotification("تم التحميل بنجاح", downloadedFile.name)
                    runOnUiThread {
                        btnDownload.isEnabled = true
                        progressBar.progress = 100
                        tvStatus.text = "تم الحفظ بنجاح في معرض الصور والسجل!"
                        if (savedUri != null) btnOpenLast.visibility = View.VISIBLE
                    }
                } catch (e: Exception) {
                    val (reason, solution) = explainDownloadError(e.message ?: "")
                    showDoneNotification("فشل التحميل", reason)
                    runOnUiThread {
                        btnDownload.isEnabled = true
                        progressBar.visibility = View.GONE
                        tvStatus.text = "فشل التحميل: $reason"
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle("تعذر إتمام التحميل")
                            .setMessage("السبب:\n$reason\n\nالحل المقترح:\n$solution")
                            .setPositiveButton("إعادة المحاولة") { _, _ ->
                                btnDownload.performClick()
                            }
                            .setNegativeButton("إغلاق", null)
                            .show()
                    }
                }
            }.start()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "التحميلات", NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun showProgressNotification(text: String, progress: Int, indeterminate: Boolean) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, channelId)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }
            val notif = builder
                .setContentTitle("Klip")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setProgress(100, progress, indeterminate)
                .setOngoing(true)
                .build()
            nm.notify(1, notif)
        } catch (_: Exception) {}
    }

    private fun showDoneNotification(title: String, text: String) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, channelId)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }
            val notif = builder
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setAutoCancel(true)
                .build()
            nm.notify(1, notif)
        } catch (_: Exception) {}
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun pasteFromClipboard() {
        val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cb.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val txt = clip.getItemAt(0).text?.toString() ?: ""
            val clean = extractUrl(txt)
            etUrl.setText(clean)
            detectPlatform(clean)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            val cleanUrl = extractUrl(sharedText)
            if (cleanUrl.isNotEmpty()) {
                etUrl.setText(cleanUrl)
                detectPlatform(cleanUrl)
            }
        }
    }

    private fun extractUrl(text: String): String {
        val regex = Regex("https?://\\S+")
        return regex.find(text)?.value ?: text
    }

    private fun detectPlatform(url: String) {
        val name = when {
            url.contains("tiktok", true) -> "تيك توك (بدون علامة مائية عند التوفر)"
            url.contains("youtu", true) -> "يوتيوب"
            url.contains("instagram", true) -> "إنستغرام (بدون علامة مائية عند التوفر)"
            url.contains("facebook", true) || url.contains("fb.", true) -> "فيسبوك"
            url.contains("pin", true) -> "بنترست"
            url.contains("twitter", true) || url.contains("x.com", true) -> "منصة X (تويتر)"
            url.contains("snapchat", true) -> "سناب شات"
            url.contains("threads", true) -> "ثريدز"
            url.contains("reddit", true) -> "ريديت"
            url.contains("twitch", true) -> "تويتش"
            url.contains("vimeo", true) -> "فيميو"
            url.contains("soundcloud", true) -> "ساوند كلاود"
            else -> "منصة مدعومة تلقائياً"
        }
        tvPlatform.text = "المنصة: $name"
    }

    private fun fetchVideoPreview(url: String) {
        if (!isEngineReady || url == lastPreviewUrl) return
        lastPreviewUrl = url
        runOnUiThread {
            tvStatus.text = "جاري جلب معاينة الفيديو..."
        }
        Thread {
            try {
                val info = YoutubeDL.getInstance().getInfo(url)
                val title = info.title ?: "فيديو جاهز للتحميل"
                val thumbUrl = info.thumbnail ?: ""
                var bmp: Bitmap? = null
                if (thumbUrl.startsWith("http")) {
                    try {
                        URL(thumbUrl).openStream().use { stream ->
                            bmp = BitmapFactory.decodeStream(stream)
                        }
                    } catch (_: Exception) {}
                }
                runOnUiThread {
                    if (extractUrl(etUrl.text.toString().trim()) == url) {
                        tvPreviewTitle.text = title
                        if (bmp != null) {
                            ivThumb.setImageBitmap(bmp)
                            ivThumb.visibility = View.VISIBLE
                        } else {
                            ivThumb.visibility = View.GONE
                        }
                        previewBox.visibility = View.VISIBLE
                        tvStatus.text = "جاهز للتحميل!"
                    }
                }
            } catch (_: Exception) {
                runOnUiThread {
                    if (extractUrl(etUrl.text.toString().trim()) == url) {
                        previewBox.visibility = View.GONE
                        tvStatus.text = "جاهز! اضغط تحميل"
                    }
                }
            }
        }.start()
    }

    private fun applyGoldShimmer(tv: TextView) {
        tv.post {
            val width = tv.paint.measureText(tv.text.toString()).coerceAtLeast(200f)
            val shader = LinearGradient(
                0f, 0f, width, 0f,
                intArrayOf(
                    Color.parseColor("#C59B27"),
                    Color.parseColor("#FFF8DC"),
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#FFD700")
                ),
                floatArrayOf(0f, 0.35f, 0.5f, 1f),
                Shader.TileMode.MIRROR
            )
            tv.paint.shader = shader
            val matrix = Matrix()
            ValueAnimator.ofFloat(0f, width * 2f).apply {
                duration = 2600L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { anim ->
                    val dx = anim.animatedValue as Float
                    matrix.setTranslate(dx, 0f)
                    shader.setLocalMatrix(matrix)
                    tv.invalidate()
                }
                start()
            }
        }
    }

    private fun saveToMediaGallery(sourceFile: File, isAudio: Boolean): Uri? {
        val mime = if (isAudio) "audio/mpeg" else "video/mp4"
        val collection = if (isAudio) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, sourceFile.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    if (isAudio) "${Environment.DIRECTORY_MUSIC}/Klip" else "${Environment.DIRECTORY_MOVIES}/Klip"
                )
            }
            val uri = contentResolver.insert(collection, values)
            if (uri != null) {
                contentResolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                }
            }
            return uri
        } else {
            val baseDir = Environment.getExternalStoragePublicDirectory(
                if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
            )
            val destDir = File(baseDir, "Klip").apply { if (!exists()) mkdirs() }
            val destFile = File(destDir, sourceFile.name)
            sourceFile.copyTo(destFile, overwrite = true)
            MediaScannerConnection.scanFile(this, arrayOf(destFile.absolutePath), arrayOf(mime), null)
            return Uri.fromFile(destFile)
        }
    }

    private fun loadDownloadsGrid() {
        downloadsGrid.removeAllViews()
        val uriCollection = if (historyFilterAudio) {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME)
        val selection = "${MediaStore.MediaColumns.DATA} LIKE ?"
        val args = arrayOf("%Klip%")

        val items = mutableListOf<Triple<Long, String, Uri>>()
        contentResolver.query(
            uriCollection, projection, selection, args, "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val name = cursor.getString(nameCol)
                val contentUri = Uri.withAppendedPath(uriCollection, id.toString())
                items.add(Triple(id, name, contentUri))
            }
        }

        if (items.isEmpty()) {
            downloadsGrid.addView(TextView(this).apply {
                text = "لا توجد ملفات محمّلة في هذا القسم بعد."
                setTextColor(Color.parseColor("#8B949E"))
                gravity = Gravity.CENTER
                setPadding(0, 80, 0, 0)
            })
            return
        }

        val mime = if (historyFilterAudio) "audio/*" else "video/mp4"
        var rowLayout: LinearLayout? = null

        items.forEachIndexed { index, (id, name, contentUri) ->
            if (index % 2 == 0) {
                rowLayout = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = 16 }
                }
                downloadsGrid.addView(rowLayout)
            }

            val cardFrame = FrameLayout(this).apply {
                background = makeRoundBg(bgCard(), borderCol(), 24f)
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(0, 440, 1f).apply {
                    if (index % 2 == 0) marginEnd = 12
                }
                setOnClickListener {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(contentUri, mime)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(intent, "تشغيل بواسطة"))
                }
            }

            val thumbView = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            cardFrame.addView(thumbView)

            if (!historyFilterAudio) {
                Thread {
                    val bmp: Bitmap? = try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            contentResolver.loadThumbnail(contentUri, Size(400, 400), null)
                        } else {
                            @Suppress("DEPRECATION")
                            MediaStore.Video.Thumbnails.getThumbnail(
                                contentResolver, id, MediaStore.Video.Thumbnails.MINI_KIND, null
                            )
                        }
                    } catch (_: Exception) { null }
                    if (bmp != null) runOnUiThread { thumbView.setImageBitmap(bmp) }
                }.start()
            }

            val btnShare = TextView(this).apply {
                text = "مشاركة"
                textSize = 11f
                setTextColor(Color.WHITE)
                setPadding(18, 8, 18, 8)
                background = makeRoundBg("#AA000000", "#44FFFFFF", 20f)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.START
                ).apply { setMargins(14, 14, 14, 14) }
                setOnClickListener {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = mime
                        putExtra(Intent.EXTRA_STREAM, contentUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(shareIntent, "مشاركة الملف"))
                }
            }
            cardFrame.addView(btnShare)

            val btnDelete = TextView(this).apply {
                text = "حذف"
                textSize = 11f
                setTextColor(Color.parseColor("#FF6B6B"))
                setPadding(18, 8, 18, 8)
                background = makeRoundBg("#AA000000", "#44FF6B6B", 20f)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply { setMargins(14, 14, 14, 14) }
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("حذف الملف")
                        .setMessage("هل تريد حذف هذا الملف من الجهاز؟")
                        .setPositiveButton("حذف") { _, _ ->
                            try {
                                contentResolver.delete(contentUri, null, null)
                                loadDownloadsGrid()
                            } catch (_: Exception) {
                                Toast.makeText(this@MainActivity, "تعذر الحذف", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .setNegativeButton("إلغاء", null)
                        .show()
                }
            }
            cardFrame.addView(btnDelete)

            val nameTv = TextView(this).apply {
                text = name
                textSize = 12f
                setTextColor(Color.WHITE)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(18, 14, 18, 14)
                setBackgroundColor(Color.parseColor("#B3000000"))
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM
                )
            }
            cardFrame.addView(nameTv)

            rowLayout?.addView(cardFrame)
        }

        if (items.size % 2 == 1) {
            rowLayout?.addView(Space(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            })
        }
    }

    private fun makeSettingRow(title: String, subtitle: String, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 26, 28, 26)
            background = makeRoundBg(bgCard(), borderCol(), 18f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 16 }
            addView(TextView(this@MainActivity).apply {
                text = title
                setTextColor(textPrimary())
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
            })
            addView(TextView(this@MainActivity).apply {
                text = subtitle
                setTextColor(Color.parseColor("#8B949E"))
                textSize = 12f
                setPadding(0, 6, 0, 0)
            })
            setOnClickListener { onClick() }
        }
    }
    private fun makeNavTab(title: String): TextView {
        return TextView(this).apply {
            text = title
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
    }

    private fun bgPrimary(): Int = Color.parseColor(if (isDark) "#000000" else "#F4F6F8")
    private fun bgCard(): String = if (isDark) "#09090C" else "#FFFFFF"
    private fun borderCol(): String = if (isDark) "#1A1A22" else "#E2E8F0"
    private fun textPrimary(): Int = if (isDark) Color.WHITE else Color.parseColor("#111827")

    private fun makeRoundBg(fillHex: String, strokeHex: String, radius: Float): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            setStroke(2, Color.parseColor(strokeHex))
            cornerRadius = radius
        }
    }

    private fun makeGradientBg(startHex: String, endHex: String, radius: Float): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor(startHex), Color.parseColor(endHex))
        ).apply { cornerRadius = radius }
    }

    private fun checkForAppUpdate(silent: Boolean, autoDownload: Boolean) {
        if (isCheckingUpdate) return
        isCheckingUpdate = true
        if (!silent) {
            Toast.makeText(this, "جاري فحص التحديثات...", Toast.LENGTH_SHORT).show()
        }
        Thread {
            try {
                val conn = (URL(githubLatestReleaseApi).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 10000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Klip-Android")
                }
                if (conn.responseCode != 200) {
                    throw Exception("HTTP ${conn.responseCode}")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                val remoteVersion = tag.removePrefix("v").removePrefix("V").trim()
                val notes = json.optString("body", "تحسينات عامة وإصلاحات")
                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val name = a.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = a.optString("browser_download_url", "")
                            break
                        }
                    }
                }

                runOnUiThread {
                    isCheckingUpdate = false
                    if (apkUrl.isNotEmpty() && isNewerVersion(remoteVersion, currentAppVersion)) {
                        if (autoDownload) {
                            Toast.makeText(this, "يتوفر تحديث جديد v$remoteVersion — جاري التحميل تلقائياً...", Toast.LENGTH_LONG).show()
                            downloadAndInstallApk(apkUrl, remoteVersion)
                        } else {
                            AlertDialog.Builder(this)
                                .setTitle("تحديث جديد متاح (v$remoteVersion)")
                                .setMessage("الإصدار الحالي: v$currentAppVersion\nالإصدار الجديد: v$remoteVersion\n\n$notes")
                                .setPositiveButton("تحديث الآن") { _, _ ->
                                    downloadAndInstallApk(apkUrl, remoteVersion)
                                }
                                .setNegativeButton("لاحقاً", null)
                                .show()
                        }
                    } else if (!silent) {
                        Toast.makeText(this, "التطبيق محدّث لأحدث إصدار (v$currentAppVersion)", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (_: Exception) {
                runOnUiThread {
                    isCheckingUpdate = false
                    if (!silent) {
                        Toast.makeText(this, "تعذر فحص التحديثات، تحقق من الإنترنت", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }.start()
    }

    private fun isNewerVersion(remote: String, local: String): Boolean {
        val rParts = remote.split(".").map { it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val lParts = local.split(".").map { it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val lv = lParts.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        return false
    }

    private fun downloadAndInstallApk(apkUrl: String, versionName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            Toast.makeText(this, "فعّل خيار السماح بتثبيت التطبيقات من Klip ثم أعد المحاولة", Toast.LENGTH_LONG).show()
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (_: Exception) {}
            return
        }

        showProgressNotification("جاري تحميل تحديث Klip v$versionName...", 0, true)
        Thread {
            try {
                val updatesDir = File(cacheDir, "updates").apply { mkdirs() }
                val apkFile = File(updatesDir, "klip_update.apk")
                if (apkFile.exists()) apkFile.delete()

                val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "Klip-Android")
                }
                val total = conn.contentLength
                var downloaded = 0L
                var lastPct = -1

                conn.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buf = ByteArray(8192)
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0) {
                                val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct && pct % 5 == 0) {
                                    lastPct = pct
                                    showProgressNotification("تحديث Klip v$versionName ($pct%)", pct, false)
                                }
                            }
                        }
                    }
                }
                conn.disconnect()

                showDoneNotification("التحديث جاهز للتثبيت", "اضغط لإكمال تثبيت Klip v$versionName")
                runOnUiThread {
                    val contentUri = Uri.parse("content://$packageName.apkprovider/${apkFile.name}")
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(contentUri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    try {
                        startActivity(installIntent)
                    } catch (_: Exception) {
                        Toast.makeText(this, "تم تحميل التحديث ولكن تعذر فتح المثبّت", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                val (reason, solution) = explainDownloadError(e.message ?: "")
                showDoneNotification("فشل تحميل التحديث", reason)
                runOnUiThread {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("فشل تحميل التحديث")
                        .setMessage("السبب:\n$reason\n\nالحل المقترح:\n$solution")
                        .setPositiveButton("حسناً", null)
                        .show()
                }
            }
        }.start()
    }


    private fun explainDownloadError(raw: String): Pair<String, String> {
        val msg = raw.lowercase()
        return when {
            msg.contains("unable to resolve host") || msg.contains("no address associated") ||
            msg.contains("network is unreachable") || msg.contains("failed to connect") ||
            msg.contains("connection reset") || msg.contains("sockettimeout") || msg.contains("timed out") ->
                "لا يوجد اتصال إنترنت مستقر أو انقطع الاتصال بالخادم." to
                "تأكد من تشغيل Wi-Fi أو البيانات، أو جرّب تغيير الشبكة ثم اضغط إعادة المحاولة."

            msg.contains("private") || msg.contains("login required") || msg.contains("sign in") ||
            msg.contains("cookies") || msg.contains("members-only") || msg.contains("this content isn't available") ->
                "الفيديو خاص أو يتطلب تسجيل دخول للمشاهدة." to
                "تأكد أن الفيديو عام (Public) وليس من حساب خاص أو للمشتركين فقط."

            msg.contains("unavailable") || msg.contains("removed") || msg.contains("deleted") ||
            msg.contains("does not exist") || msg.contains("not found") || msg.contains("http error 404") ->
                "الفيديو محذوف أو تم تغيير رابطه أو غير متاح." to
                "انسخ الرابط الجديد مباشرة من التطبيق الأصلي وتأكد أن المقطع ما زال يعمل."

            msg.contains("403") || msg.contains("forbidden") || msg.contains("429") || msg.contains("too many requests") ->
                "المنصة رفضت الطلب مؤقتاً أو تم حظر الطلبات المتكررة." to
                "انتظر دقيقة ثم أعد المحاولة، أو افتح الإعدادات واضغط «تحديث محرك التحميل»."

            msg.contains("unsupported url") || msg.contains("no suitable extractor") ->
                "هذا الرابط غير صحيح أو غير مدعوم حالياً." to
                "تأكد أنك نسخت رابط فيديو مباشر وليس رابط صفحة رئيسية، ثم حدّث محرك التحميل من الإعدادات."

            msg.contains("requested format") || msg.contains("format is not available") ->
                "الجودة المختارة غير متوفرة لهذا الفيديو." to
                "جرّب تغيير الدقة من Full HD إلى 720p أو MP3 ثم أعد المحاولة."

            msg.contains("enospc") || msg.contains("no space left") ->
                "مساحة التخزين على الهاتف ممتلئة." to
                "احذف بعض الملفات أو الفيديوهات القديمة لتوفير مساحة ثم أعد التحميل."

            msg.contains("geo") || msg.contains("not available in your country") ->
                "الفيديو محجوب جغرافياً في منطقتك." to
                "هذا القيد من المنصة نفسها ولا يمكن تحميل المقطع إلا إذا كان متاحاً في بلدك."

            msg.contains("permission") || msg.contains("eacces") ->
                "لا توجد صلاحية لحفظ الملف في ذاكرة الهاتف." to
                "امنح التطبيق صلاحية التخزين من إعدادات الهاتف ثم أعد المحاولة."

            msg.contains("copyright") || msg.contains("blocked") ->
                "الفيديو محظور بسبب حقوق النشر." to
                "المنصة أوقفت الوصول إلى هذا المقطع ولا يمكن تحميله."

            else ->
                "حدث خطأ غير متوقع أثناء التحميل${if (raw.isNotBlank()) " (${raw.take(80)})" else ""}." to
                "حدّث محرك التحميل من الإعدادات، وتحقق من الرابط والإنترنت، أو جرّب دقة 720p."
        }
    }

}