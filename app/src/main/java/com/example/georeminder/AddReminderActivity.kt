package com.example.georeminder

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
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
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.io.File

class AddReminderActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private lateinit var editTitle: EditText
    private lateinit var editDescription: EditText
    private lateinit var editRadius: EditText
    private lateinit var btnSave: Button
    private lateinit var databaseHelper: ReminderDatabaseHelper
    private lateinit var mapContainer: FrameLayout
    private lateinit var inputContainer: LinearLayout

    private var selectedLatitude = 55.7558
    private var selectedLongitude = 37.6173
    private var reminderId: Int? = null
    private var currentMarker: Marker? = null
    private var myLocationOverlay: MyLocationNewOverlay? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Configuration.getInstance().load(applicationContext, getSharedPreferences("osmdroid", MODE_PRIVATE))
        val osmdroidCache = File(cacheDir, "osmdroid")
        Configuration.getInstance().osmdroidBasePath = osmdroidCache
        Configuration.getInstance().osmdroidTileCache = File(osmdroidCache, "tiles")

        setContentView(R.layout.activity_add_reminder)

        val toolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        databaseHelper = ReminderDatabaseHelper(this)

        editTitle = findViewById(R.id.editTitle)
        editDescription = findViewById(R.id.editDescription)
        editRadius = findViewById(R.id.editRadius)
        btnSave = findViewById(R.id.btnSave)
        mapContainer = findViewById(R.id.mapContainer)
        inputContainer = findViewById(R.id.inputContainer)

        if (editRadius.text.isEmpty()) editRadius.setText("100")

        btnSave.setOnClickListener { saveReminder() }

        reminderId = intent.getIntExtra("reminder_id", -1).takeIf { it != -1 }
        reminderId?.let { loadReminder(it) }

        // ПРИНУДИТЕЛЬНО ПОКАЗЫВАЕМ ПОЛЯ
        inputContainer.visibility = View.VISIBLE
        inputContainer.requestFocus()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 200)
        } else {
            setupMap()
        }
    }

    private fun setupMap() {
        mapContainer.removeAllViews()

        mapView = MapView(this)
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setMultiTouchControls(true)
        mapView.setBuiltInZoomControls(true)
        mapView.controller.setZoom(17.0)

        // Кнопка "Мое местоположение"
        val btnMyLocation = FloatingActionButton(this)
        btnMyLocation.setImageResource(android.R.drawable.ic_dialog_map)
        btnMyLocation.setOnClickListener {
            myLocationOverlay?.lastFix?.let { fix ->
                selectedLatitude = fix.latitude
                selectedLongitude = fix.longitude
                mapView.controller.animateTo(GeoPoint(selectedLatitude, selectedLongitude))
                addMarker(selectedLatitude, selectedLongitude)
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

        // Геолокация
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

        // Выбор места нажатием
        val mapEventsReceiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                selectedLatitude = p.latitude
                selectedLongitude = p.longitude
                addMarker(selectedLatitude, selectedLongitude)
                Toast.makeText(this@AddReminderActivity, "📍 Место выбрано", Toast.LENGTH_SHORT).show()
                return true
            }
            override fun longPressHelper(p: GeoPoint): Boolean = false
        }
        mapView.overlays.add(0, MapEventsOverlay(mapEventsReceiver))

        addMarker(selectedLatitude, selectedLongitude)

        val mapParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        mapContainer.addView(mapView, 0, mapParams)

        mapView.invalidate()

        // Задержка для принудительной перерисовки
        Handler(Looper.getMainLooper()).postDelayed({
            inputContainer.requestLayout()
            mapContainer.requestLayout()
        }, 100)
    }

    private fun addMarker(latitude: Double, longitude: Double) {
        currentMarker?.let { mapView.overlays.remove(it) }
        val marker = Marker(mapView)
        marker.position = GeoPoint(latitude, longitude)
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        marker.title = "Выбранное место"
        marker.icon = ContextCompat.getDrawable(this, android.R.drawable.ic_dialog_map)
        mapView.overlays.add(marker)
        currentMarker = marker
        mapView.invalidate()
    }

    private fun loadReminder(id: Int) {
        databaseHelper.getReminderById(id)?.let {
            editTitle.setText(it.title)
            editDescription.setText(it.description)
            editRadius.setText(it.radius.toInt().toString())
            selectedLatitude = it.latitude
            selectedLongitude = it.longitude
            if (::mapView.isInitialized) {
                mapView.controller.setCenter(GeoPoint(selectedLatitude, selectedLongitude))
                addMarker(selectedLatitude, selectedLongitude)
            }
        }
    }

    private fun saveReminder() {
        val title = editTitle.text.toString().trim()
        val description = editDescription.text.toString().trim()
        val radiusText = editRadius.text.toString().trim()

        if (title.isEmpty()) {
            editTitle.error = "Введите название"
            return
        }
        if (radiusText.isEmpty()) {
            editRadius.error = "Введите радиус"
            return
        }
        val radius = radiusText.toFloatOrNull()
        if (radius == null || radius <= 0) {
            editRadius.error = "Радиус > 0"
            return
        }

        val reminder = Reminder(
            id = reminderId ?: 0,
            title = title,
            description = description,
            latitude = selectedLatitude,
            longitude = selectedLongitude,
            radius = radius,
            isActive = true
        )

        if (reminderId != null) {
            databaseHelper.updateReminder(reminder)
            Toast.makeText(this, "✅ Обновлено", Toast.LENGTH_SHORT).show()
        } else {
            databaseHelper.insertReminder(reminder)
            Toast.makeText(this, "✅ Сохранено", Toast.LENGTH_SHORT).show()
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
        if (::mapView.isInitialized) {
            mapView.onResume()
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