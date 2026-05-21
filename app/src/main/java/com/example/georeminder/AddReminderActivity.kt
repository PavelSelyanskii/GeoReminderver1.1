package com.example.georeminder

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.georeminder.data.Reminder
import com.example.georeminder.database.ReminderDatabaseHelper
import com.google.android.material.floatingactionbutton.FloatingActionButton
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.io.File

class AddReminderActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private lateinit var editTitle: EditText
    private lateinit var editDescription: EditText
    private lateinit var btnSave: Button
    private lateinit var radiusSeekBar: SeekBar
    private lateinit var tvRadiusValue: TextView
    private lateinit var tvRadiusUnit: TextView
    private lateinit var databaseHelper: ReminderDatabaseHelper
    private lateinit var mapContainer: FrameLayout
    private lateinit var inputContainer: LinearLayout
    private lateinit var sharedPreferences: SharedPreferences

    private var selectedLatitude = 55.7558
    private var selectedLongitude = 37.6173
    private var selectedRadiusMeters = 100f
    private var reminderId: Int? = null
    private var currentMarker: Marker? = null
    private var currentCircle: Polygon? = null
    private var myLocationOverlay: MyLocationNewOverlay? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        applySavedTheme()
        super.onCreate(savedInstanceState)

        Configuration.getInstance().load(applicationContext, getSharedPreferences("osmdroid", MODE_PRIVATE))
        val osmdroidCache = File(cacheDir, "osmdroid")
        Configuration.getInstance().osmdroidBasePath = osmdroidCache
        Configuration.getInstance().osmdroidTileCache = File(osmdroidCache, "tiles")

        setContentView(R.layout.activity_add_reminder)

        sharedPreferences = getSharedPreferences(SettingsActivity.PREF_NAME, Context.MODE_PRIVATE)

        val toolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        databaseHelper = ReminderDatabaseHelper(this)

        initViews()
        setupRadiusSeekBar()

        reminderId = intent.getIntExtra("reminder_id", -1).takeIf { it != -1 }
        reminderId?.let { loadReminder(it) }

        inputContainer.visibility = View.VISIBLE

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 200)
        } else {
            setupMap()
        }
    }

    private fun applySavedTheme() {
        val sharedPref = getSharedPreferences(SettingsActivity.PREF_NAME, MODE_PRIVATE)
        val isDarkMode = sharedPref.getBoolean(SettingsActivity.KEY_DARK_THEME, false)

        if (isDarkMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
    }

    private fun initViews() {
        editTitle = findViewById(R.id.editTitle)
        editDescription = findViewById(R.id.editDescription)
        btnSave = findViewById(R.id.btnSave)
        radiusSeekBar = findViewById(R.id.radiusSeekBar)
        tvRadiusValue = findViewById(R.id.tvRadiusValue)
        tvRadiusUnit = findViewById(R.id.tvRadiusUnit)
        mapContainer = findViewById(R.id.mapContainer)
        inputContainer = findViewById(R.id.inputContainer)

        btnSave.setOnClickListener { saveReminder() }
        updateRadiusDisplay()
    }

    private fun updateRadiusDisplay() {
        val useMeters = sharedPreferences.getBoolean(SettingsActivity.KEY_UNIT_METRIC, true)

        // Обновляем единицы измерения на экране
        if (useMeters) {
            tvRadiusUnit.text = "м"
            // Обновляем ползунок: максимальное значение 500 метров
            radiusSeekBar.max = 500
            radiusSeekBar.progress = selectedRadiusMeters.toInt()
            tvRadiusValue.text = selectedRadiusMeters.toInt().toString()
        } else {
            tvRadiusUnit.text = "км"
            // В километрах: максимальное значение 0.5 км (500 метров)
            radiusSeekBar.max = 50 // 0.0 до 5.0 км (шаг 0.1 км)
            val kmValue = selectedRadiusMeters / 100f // 100м = 1.0, 500м = 5.0
            radiusSeekBar.progress = kmValue.toInt()
            tvRadiusValue.text = String.format("%.1f", kmValue / 10f)
        }
    }

    private fun setupRadiusSeekBar() {
        radiusSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val useMeters = sharedPreferences.getBoolean(SettingsActivity.KEY_UNIT_METRIC, true)

                if (useMeters) {
                    selectedRadiusMeters = maxOf(progress.toFloat(), 10f)
                    tvRadiusValue.text = selectedRadiusMeters.toInt().toString()
                } else {
                    // Преобразуем прогресс (0-50) в километры (0.0 - 5.0)
                    val kmValue = progress / 10f
                    selectedRadiusMeters = kmValue * 100f
                    tvRadiusValue.text = String.format("%.1f", kmValue)
                }

                if (::mapView.isInitialized) {
                    updateRadiusCircle()
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    private fun setupMap() {
        mapContainer.removeAllViews()

        mapView = MapView(this)
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setMultiTouchControls(true)
        mapView.setBuiltInZoomControls(true)
        mapView.controller.setZoom(17.0)

        val btnMyLocation = FloatingActionButton(this)
        btnMyLocation.setImageResource(android.R.drawable.ic_dialog_map)
        btnMyLocation.setOnClickListener {
            myLocationOverlay?.lastFix?.let { fix ->
                selectedLatitude = fix.latitude
                selectedLongitude = fix.longitude
                mapView.controller.animateTo(GeoPoint(selectedLatitude, selectedLongitude))
                updateMarkerAndCircle()
                Toast.makeText(this, "📍 Моё местоположение", Toast.LENGTH_SHORT).show()
            } ?: Toast.makeText(this, "Включите GPS", Toast.LENGTH_SHORT).show()
        }
        val paramsBtn = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        )
        paramsBtn.gravity = android.view.Gravity.BOTTOM or android.view.Gravity.END
        paramsBtn.setMargins(0, 0, 16, 16)
        mapContainer.addView(btnMyLocation, paramsBtn)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            myLocationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(this), mapView)
            myLocationOverlay?.enableMyLocation()
            mapView.overlays.add(myLocationOverlay)
            myLocationOverlay?.lastFix?.let { fix ->
                selectedLatitude = fix.latitude
                selectedLongitude = fix.longitude
                mapView.controller.setCenter(GeoPoint(selectedLatitude, selectedLongitude))
            }
        } else {
            mapView.controller.setCenter(GeoPoint(selectedLatitude, selectedLongitude))
        }

        val mapEventsReceiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                selectedLatitude = p.latitude
                selectedLongitude = p.longitude
                updateMarkerAndCircle()
                Toast.makeText(this@AddReminderActivity, "📍 Место выбрано", Toast.LENGTH_SHORT).show()
                return true
            }
            override fun longPressHelper(p: GeoPoint): Boolean = false
        }
        mapView.overlays.add(0, MapEventsOverlay(mapEventsReceiver))

        updateMarkerAndCircle()

        val mapParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        mapContainer.addView(mapView, 0, mapParams)

        mapView.invalidate()

        Handler(Looper.getMainLooper()).postDelayed({
            inputContainer.requestLayout()
            mapContainer.requestLayout()
        }, 100)
    }

    private fun updateMarkerAndCircle() {
        addMarker(selectedLatitude, selectedLongitude)
        updateRadiusCircle()
    }

    private fun updateRadiusCircle() {
        currentCircle?.let { mapView.overlays.remove(it) }

        val circlePoints = ArrayList<GeoPoint>()
        val radiusInMeters = selectedRadiusMeters.toDouble()

        for (angle in 0..360 step 10) {
            val deltaLat = radiusInMeters / 111320.0
            val deltaLon = radiusInMeters / (111320.0 * Math.cos(Math.toRadians(selectedLatitude)))
            val angleRad = Math.toRadians(angle.toDouble())
            val lat = selectedLatitude + deltaLat * Math.sin(angleRad)
            val lon = selectedLongitude + deltaLon * Math.cos(angleRad)
            circlePoints.add(GeoPoint(lat, lon))
        }

        val circle = Polygon()
        circle.points = circlePoints
        circle.fillColor = Color.argb(50, 66, 133, 244)
        circle.strokeColor = Color.argb(255, 66, 133, 244)
        circle.strokeWidth = 3f

        val useMeters = sharedPreferences.getBoolean(SettingsActivity.KEY_UNIT_METRIC, true)
        val radiusText = if (useMeters) {
            "Радиус: ${selectedRadiusMeters.toInt()} м"
        } else {
            "Радиус: ${String.format("%.2f", selectedRadiusMeters / 1000f)} км"
        }
        circle.title = radiusText

        mapView.overlays.add(circle)
        currentCircle = circle
        mapView.invalidate()
    }

    private fun addMarker(latitude: Double, longitude: Double) {
        currentMarker?.let { mapView.overlays.remove(it) }

        val marker = Marker(mapView)
        marker.position = GeoPoint(latitude, longitude)
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        marker.title = "📍 Центр напоминания"

        val useMeters = sharedPreferences.getBoolean(SettingsActivity.KEY_UNIT_METRIC, true)
        val radiusText = if (useMeters) {
            "Радиус: ${selectedRadiusMeters.toInt()} м"
        } else {
            "Радиус: ${String.format("%.2f", selectedRadiusMeters / 1000f)} км"
        }
        marker.snippet = radiusText
        marker.icon = ContextCompat.getDrawable(this, android.R.drawable.ic_dialog_map)

        mapView.overlays.add(marker)
        currentMarker = marker
        mapView.invalidate()
    }

    private fun loadReminder(id: Int) {
        databaseHelper.getReminderById(id)?.let {
            editTitle.setText(it.title)
            editDescription.setText(it.description)
            selectedRadiusMeters = it.radius
            updateRadiusDisplay()

            selectedLatitude = it.latitude
            selectedLongitude = it.longitude

            if (::mapView.isInitialized) {
                mapView.controller.setCenter(GeoPoint(selectedLatitude, selectedLongitude))
                updateMarkerAndCircle()
            }
        }
    }

    private fun saveReminder() {
        val title = editTitle.text.toString().trim()
        val description = editDescription.text.toString().trim()

        if (title.isEmpty()) {
            editTitle.error = "Введите название"
            return
        }

        val reminder = Reminder(
            id = reminderId ?: 0,
            title = title,
            description = description,
            latitude = selectedLatitude,
            longitude = selectedLongitude,
            radius = selectedRadiusMeters,
            isActive = true
        )

        if (reminderId != null) {
            databaseHelper.updateReminder(reminder)
            Toast.makeText(this, "✅ Напоминание обновлено", Toast.LENGTH_SHORT).show()
        } else {
            databaseHelper.insertReminder(reminder)
            Toast.makeText(this, "✅ Напоминание сохранено", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) finish()
        return super.onOptionsItemSelected(item)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 200) setupMap()
    }

    override fun onResume() {
        super.onResume()
        updateRadiusDisplay()
        if (::mapView.isInitialized) {
            mapView.onResume()
            updateMarkerAndCircle()
            mapContainer.requestLayout()
            inputContainer.requestLayout()
        }
    }

    override fun onPause() {
        super.onPause()
        if (::mapView.isInitialized) {
            mapView.onPause()
        }
    }
}