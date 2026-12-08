package com.m7md.wallrotator

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import java.io.FileOutputStream

class ClockDesignerActivity : AppCompatActivity() {

    private lateinit var p: Prefs
    private lateinit var preview: ClockPreviewView
    private lateinit var options: LinearLayout
    private lateinit var fontGroup: ChipGroup
    private var cityRow: View? = null
    private var wide = false

    private val gold by lazy { ContextCompat.getColor(this, R.color.gold) }
    private val ivory by lazy { ContextCompat.getColor(this, R.color.ivory) }
    private val muted by lazy { ContextCompat.getColor(this, R.color.muted) }

    private val fontPicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let { importFont(it) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_clock)
        p = Prefs(this)
        preview = findViewById(R.id.preview)
        options = findViewById(R.id.options)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnReset).setOnClickListener { resetDefaults() }

        wide = resources.configuration.screenWidthDp >= 600 &&
            resources.configuration.screenWidthDp > resources.configuration.screenHeightDp
        findViewById<LinearLayout>(R.id.body).orientation =
            if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        sizePreview()
        buildOptions()
        refresh()
        loadPreviewBackground()
    }

    // ───────────────────────── المعاينة ─────────────────────────

    private fun sizePreview() {
        val dm = resources.displayMetrics
        val h = (dm.heightPixels * if (wide) 0.78f else 0.40f).toInt()
        val w = h * 9 / 16
        preview.layoutParams = FrameLayout.LayoutParams(w, h, Gravity.CENTER)
        val box = findViewById<FrameLayout>(R.id.previewBox)
        box.layoutParams = if (wide)
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.42f)
        else
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h + dp(20))
        val scroll = findViewById<View>(R.id.optionsScroll)
        scroll.layoutParams = if (wide)
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.58f)
        else
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
    }

    private fun loadPreviewBackground() {
        val set = if (p.syncMode) ImageStore.SYNC else ImageStore.LOCK
        val id = Rotation.current(this, set) ?: return
        Bg.io.execute {
            val b = runCatching {
                BitmapUtils.decodeFileFor(ImageStore.imageFile(applicationContext, set, id), 540, 960)
            }.getOrNull()
            runOnUiThread { if (!isDestroyed) preview.setBackgroundBitmap(b) }
        }
    }

    private fun refresh() {
        val cfg = p.clock()
        preview.config = cfg
        cityRow?.visibility = if (cfg.layout == ClockConfig.DUAL) View.VISIBLE else View.GONE
    }

    private fun save(block: android.content.SharedPreferences.Editor.() -> Unit) {
        p.editClock(block)
        refresh()
    }

    // ───────────────────────── الخيارات ─────────────────────────

    private fun buildOptions() {
        options.removeAllViews()
        val cfg = p.clock()

        section("شكل الساعة")
        chipRow(ClockConfig.LAYOUTS, cfg.layout, null) { id -> save { putString("clk_layout", id) } }

        section("الخط")
        hint("الأسماء زي أنماط الآيفون وسامسونج، والخطوط بدائل مجانية شبهها")
        fontGroup = chipRow(fontItems(), cfg.font, { ClockFonts.spec(this, it).tf }) { id ->
            save { putString("clk_font", id) }
        }
        val importBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "استيراد خط من عندك (TTF / OTF)"
            setTextColor(ContextCompat.getColor(this@ClockDesignerActivity, R.color.gold_light))
            strokeColor = ColorStateList.valueOf(0x80D4AF37.toInt())
            cornerRadius = dp(14)
            setOnClickListener { fontPicker.launch("*/*") }
        }
        options.addView(importBtn, lp(top = 6))

        section("لون الساعة")
        swatches(cfg.color) { c -> save { putInt("clk_color", c) } }

        section("اللون المميز (عقرب الثواني / الشَرط / الإطار)")
        swatches(cfg.accent) { c -> save { putInt("clk_accent", c) } }

        section("الحجم")
        slider(60f, 150f, 5f, cfg.sizePct.toFloat(), "%") { v -> save { putInt("clk_size", v) } }

        section("المكان من فوق")
        slider(3f, 70f, 1f, cfg.posPct.toFloat(), "%") { v -> save { putInt("clk_pos", v) } }

        section("خيارات")
        switchRow("إظهار الثواني", cfg.seconds) { b -> save { putBoolean("clk_sec", b) } }
        switchRow("إظهار التاريخ", cfg.date) { b -> save { putBoolean("clk_date", b) } }
        switchRow("نظام 24 ساعة", cfg.h24) { b -> save { putBoolean("clk_24", b) } }
        switchRow("أرقام عربية (١٢:٣٠) وتاريخ بالعربي", cfg.arabic) { b -> save { putBoolean("clk_ar", b) } }
        switchRow("إطار نيون حوالين الشاشة", cfg.neon) { b -> save { putBoolean("clk_neon", b) } }

        val cityTitle = section("المدينة التانية (لشكل الساعتين)")
        val row = chipRow(ClockConfig.CITIES, cfg.dualTz, null) { id -> save { putString("clk_tz", id) } }
        val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        options.removeView(cityTitle); options.removeView(row.parent as View)
        holder.addView(cityTitle); holder.addView(row.parent as View)
        options.addView(holder)
        cityRow = holder

        val note = TextView(this).apply {
            text = "ملحوظة: ساعة النظام الأصلية هتفضل ظاهرة فوق الخلفية — لو موبايلك بيسمح، اخفيها أو صغّرها من إعدادات شاشة القفل، أو حرّك ساعتنا لمكان تاني بشريط «المكان»."
            setTextColor(muted); textSize = 12.5f; setLineSpacing(0f, 1.15f)
        }
        options.addView(note, lp(top = 20))
    }

    private fun fontItems(): List<Pair<String, String>> =
        ClockFonts.ALL.filter { it.id != ClockFonts.CUSTOM || ClockFonts.hasCustom(this) }
            .map { it.id to it.label }

    private fun section(title: String): TextView {
        val t = TextView(this).apply {
            text = title; setTextColor(ivory); textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        }
        options.addView(t, lp(top = 18))
        return t
    }

    private fun hint(text: String) {
        options.addView(TextView(this).apply {
            this.text = text; setTextColor(muted); textSize = 12f
        }, lp(top = 2))
    }

    private fun chipRow(
        items: List<Pair<String, String>>,
        selected: String,
        typefaceFor: ((String) -> Typeface)?,
        onSelect: (String) -> Unit
    ): ChipGroup {
        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val group = ChipGroup(this).apply {
            isSingleLine = true; isSingleSelection = true; isSelectionRequired = true
        }
        fillChips(group, items, selected, typefaceFor)
        group.setOnCheckedStateChangeListener { g, ids ->
            val id = ids.firstOrNull() ?: return@setOnCheckedStateChangeListener
            (g.findViewById<Chip>(id)?.tag as? String)?.let(onSelect)
        }
        scroll.addView(group)
        options.addView(scroll, lp(top = 8))
        return group
    }

    private fun fillChips(
        group: ChipGroup, items: List<Pair<String, String>>, selected: String,
        typefaceFor: ((String) -> Typeface)?
    ) {
        group.removeAllViews()
        val bgStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(0x40D4AF37, 0x14FFFFFF)
        )
        val strokeStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(gold, 0x33FFFFFF)
        )
        items.forEach { (id, label) ->
            val chip = Chip(this).apply {
                this.id = View.generateViewId()
                tag = id
                text = label
                isCheckable = true
                isCheckedIconVisible = false
                chipBackgroundColor = bgStates
                chipStrokeColor = strokeStates
                chipStrokeWidth = dp(1).toFloat()
                setTextColor(ivory)
                textSize = 14f
                typefaceFor?.let { typeface = it(id) }
            }
            group.addView(chip)
            if (id == selected) chip.isChecked = true
        }
    }

    private fun swatches(selected: Int, onSelect: (Int) -> Unit) {
        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val views = ArrayList<View>()
        fun styleOf(v: View, color: Int, on: Boolean) {
            v.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke(dp(if (on) 3 else 1), if (on) gold else 0x55FFFFFF)
            }
            v.animate().scaleX(if (on) 1.12f else 1f).scaleY(if (on) 1.12f else 1f).setDuration(140).start()
        }
        ClockConfig.COLORS.forEach { color ->
            val v = View(this)
            styleOf(v, color, color == selected)
            v.setOnClickListener {
                views.forEachIndexed { i, o -> styleOf(o, ClockConfig.COLORS[i], o === v) }
                onSelect(color)
            }
            views.add(v)
            row.addView(v, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) })
        }
        row.setPadding(dp(4), dp(6), dp(4), dp(6))
        scroll.addView(row)
        options.addView(scroll, lp(top = 6))
    }

    private fun slider(from: Float, to: Float, step: Float, value: Float, suffix: String, onChange: (Int) -> Unit) {
        val s = Slider(this).apply {
            valueFrom = from; valueTo = to; stepSize = step
            this.value = value.coerceIn(from, to)
            setLabelFormatter { "${it.toInt()}$suffix" }
            thumbTintList = ColorStateList.valueOf(gold)
            trackActiveTintList = ColorStateList.valueOf(gold)
            trackInactiveTintList = ColorStateList.valueOf(0x33FFFFFF)
            haloTintList = ColorStateList.valueOf(0x33D4AF37)
            addOnChangeListener { _, v, fromUser -> if (fromUser) onChange(v.toInt()) }
        }
        options.addView(s, lp(top = 0))
    }

    private fun switchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        val sw = MaterialSwitch(this).apply {
            text = label; isChecked = checked; setTextColor(ivory); textSize = 14f
            setOnCheckedChangeListener { _, b -> onChange(b) }
        }
        options.addView(sw, lp(top = 2))
    }

    private fun lp(top: Int) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(top) }

    // ───────────────────────── خط مخصص ─────────────────────────

    private fun importFont(uri: Uri) {
        val f = ClockFonts.customFile(this)
        f.parentFile?.mkdirs()
        val ok = runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(f).use { input.copyTo(it) }
            } ?: error("no stream")
            Typeface.createFromFile(f) // يتأكد إن الملف خط سليم
            f.length() > 1000
        }.getOrDefault(false)
        if (!ok) {
            f.delete()
            toast("الملف ده مش خط سليم — اختار ملف .ttf أو .otf")
            return
        }
        ClockFonts.invalidate()
        p.editClock { putString("clk_font", ClockFonts.CUSTOM) }
        fillChips(fontGroup, fontItems(), ClockFonts.CUSTOM) { ClockFonts.spec(this, it).tf }
        refresh()
        toast("اتضاف الخط ✨")
    }

    private fun resetDefaults() {
        val e = p.sp.edit()
        p.sp.all.keys.filter { it.startsWith("clk_") }.forEach { e.remove(it) }
        e.apply()
        buildOptions()
        refresh()
        toast("رجّعت الإعدادات الأصلية")
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()
}
