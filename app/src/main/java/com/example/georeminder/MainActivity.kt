package com.example.georeminder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.georeminder.adapters.ReminderAdapter
import com.example.georeminder.database.ReminderDatabaseHelper
import com.example.georeminder.services.LocationService
import com.example.georeminder.utils.NotificationHelper
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.navigation.NavigationView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

class MainActivity : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var navigationView: NavigationView
    private lateinit var fabAdd: FloatingActionButton
    private lateinit var fabLocation: FloatingActionButton
    private lateinit var mapView: MapView
    private lateinit var databaseHelper: ReminderDatabaseHelper
    private lateinit var myLocationOverlay: MyLocationNewOverlay
    private lateinit var remindersRecyclerView: RecyclerView
    private lateinit var reminderAdapter: ReminderAdapter

    companion object {
        private const val PERMISSION_REQUEST_CODE = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        applySavedTheme()
        super.onCreate(savedInstanceState)

        Configuration.getInstance().load(applicationContext, getSharedPreferences("osmdroid", MODE_PRIVATE))

        setContentView(R.layout.activity_main)

        databaseHelper = ReminderDatabaseHelper(this)

        initViews()
        setupToolbar()
        setupNavigationDrawer()
        setupRecyclerView()
        setupMap()
        checkPermissions()
    }

    private fun applySavedTheme() {
        val sharedPreferences = getSharedPreferences(SettingsActivity.PREF_NAME, MODE_PRIVATE)
        val isDarkMode = sharedPreferences.getBoolean(SettingsActivity.KEY_DARK_THEME, false)

        if (isDarkMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
    }

    private fun initViews() {
        drawerLayout = findViewById(R.id.drawerLayout)
        navigationView = findViewById(R.id.navigationView)
        fabAdd = findViewById(R.id.fabAdd)
        fabLocation = findViewById(R.id.fabLocation)

        fabAdd.setOnClickListener {
            startActivity(Intent(this, AddReminderActivity::class.java))
        }

        fabLocation.setOnClickListener {
            centerOnMyLocation()
        }
    }

    private fun setupToolbar() {
        val toolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert)
        toolbar.setNavigationOnClickListener {
            drawerLayout.open()
        }
    }

    private fun setupNavigationDrawer() {
        navigationView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_map -> showMapView()
                R.id.nav_list -> showListView()
                R.id.nav_active -> showActiveReminders()
                R.id.nav_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                }
            }
            drawerLayout.close()
            true
        }
    }

    private fun setupMap() {
        try {
            val mapContainer = findViewById<FrameLayout>(R.id.mapContainer)
            mapContainer.removeAllViews()

            mapView = MapView(this)
            mapView.setTileSource(TileSourceFactory.MAPNIK)
            mapView.setMultiTouchControls(true)
            mapView.controller.setZoom(15.0)

            if (checkLocationPermission()) {
                myLocationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(this), mapView)
                myLocationOverlay.enableMyLocation()
                myLocationOverlay.enableFollowLocation()
                mapView.overlays.add(myLocationOverlay)
            }

            mapContainer.addView(mapView)
            loadRemindersOnMap()

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Ошибка загрузки карты: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun loadRemindersOnMap() {
        try {
            if (!::mapView.isInitialized) return

            val overlaysToRemove = mapView.overlays.filter { it !is MyLocationNewOverlay }
            mapView.overlays.removeAll(overlaysToRemove)

            val reminders = databaseHelper.getAllReminders()

            for (reminder in reminders) {
                // Маркер
                val marker = Marker(mapView)
                marker.position = GeoPoint(reminder.latitude, reminder.longitude)
                marker.title = reminder.title
                marker.snippet = "${reminder.description}\nРадиус: ${reminder.radius}м"
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)

                val iconRes = if (reminder.isActive) {
                    android.R.drawable.ic_dialog_info
                } else {
                    android.R.drawable.ic_menu_recent_history
                }
                marker.icon = ContextCompat.getDrawable(this, iconRes)

                marker.setOnMarkerClickListener { _, _ ->
                    Toast.makeText(this,
                        "📌 ${reminder.title}\n${reminder.description}\nРадиус: ${reminder.radius}м",
                        Toast.LENGTH_LONG).show()
                    true
                }

                mapView.overlays.add(marker)

                // Круг радиуса
                val circlePoints = ArrayList<GeoPoint>()
                val radiusInMeters = reminder.radius.toDouble()

                for (angle in 0..360 step 10) {
                    val deltaLat = radiusInMeters / 111320.0
                    val deltaLon = radiusInMeters / (111320.0 * Math.cos(Math.toRadians(reminder.latitude)))
                    val angleRad = Math.toRadians(angle.toDouble())
                    val lat = reminder.latitude + deltaLat * Math.sin(angleRad)
                    val lon = reminder.longitude + deltaLon * Math.cos(angleRad)
                    circlePoints.add(GeoPoint(lat, lon))
                }

                val circle = Polygon()
                circle.points = circlePoints
                circle.fillColor = Color.argb(40, 66, 133, 244)
                circle.strokeColor = Color.argb(200, 66, 133, 244)
                circle.strokeWidth = 2f

                mapView.overlays.add(circle)
            }

            mapView.invalidate()

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun setupRecyclerView() {
        remindersRecyclerView = findViewById(R.id.remindersRecyclerView)
        remindersRecyclerView.layoutManager = LinearLayoutManager(this)

        reminderAdapter = ReminderAdapter(
            reminders = databaseHelper.getAllReminders(),
            onItemClick = { reminder ->
                val intent = Intent(this, AddReminderActivity::class.java)
                intent.putExtra("reminder_id", reminder.id)
                startActivity(intent)
            },
            onDeleteClick = { reminder ->
                databaseHelper.deleteReminder(reminder.id)
                loadRemindersOnMap()
                updateRecyclerView()
                Toast.makeText(this, "🗑️ Напоминание удалено", Toast.LENGTH_SHORT).show()
            },
            context = this
        )

        remindersRecyclerView.adapter = reminderAdapter
    }

    private fun updateRecyclerView() {
        val currentMode = supportActionBar?.title.toString()
        val reminders = when {
            currentMode.contains("Активные") -> databaseHelper.getActiveReminders()
            else -> databaseHelper.getAllReminders()
        }
        reminderAdapter.updateReminders(reminders)
        reminderAdapter.notifyDataSetChanged()
    }

    private fun showMapView() {
        val mapContainer = findViewById<FrameLayout>(R.id.mapContainer)
        mapContainer.visibility = android.view.View.VISIBLE
        remindersRecyclerView.visibility = android.view.View.GONE
        fabLocation.show()
        supportActionBar?.title = "Карта"
        loadRemindersOnMap()
    }

    private fun showListView() {
        val mapContainer = findViewById<FrameLayout>(R.id.mapContainer)
        mapContainer.visibility = android.view.View.GONE
        remindersRecyclerView.visibility = android.view.View.VISIBLE
        fabLocation.hide()
        updateRecyclerView()
        supportActionBar?.title = "Все напоминания"
    }

    private fun showActiveReminders() {
        val mapContainer = findViewById<FrameLayout>(R.id.mapContainer)
        mapContainer.visibility = android.view.View.GONE
        remindersRecyclerView.visibility = android.view.View.VISIBLE
        fabLocation.hide()
        reminderAdapter.updateReminders(databaseHelper.getActiveReminders())
        supportActionBar?.title = "Активные напоминания"
    }

    private fun checkPermissions() {
        val permissionsNeeded = mutableListOf<String>()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            permissionsNeeded.add(Manifest.permission.ACCESS_FINE_LOCATION)
            permissionsNeeded.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (permissionsNeeded.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permissionsNeeded.toTypedArray(), PERMISSION_REQUEST_CODE)
        } else {
            allPermissionsGranted()
        }
    }

    private fun allPermissionsGranted() {
        startLocationService()
        NotificationHelper.createNotificationChannel(this)
        if (::mapView.isInitialized && checkLocationPermission()) {
            myLocationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(this), mapView)
            myLocationOverlay.enableMyLocation()
            myLocationOverlay.enableFollowLocation()
            mapView.overlays.add(myLocationOverlay)
            mapView.invalidate()
        }
    }

    private fun checkLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    private fun startLocationService() {
        try {
            if (checkLocationPermission()) {
                val intent = Intent(this, LocationService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun centerOnMyLocation() {
        try {
            if (::myLocationOverlay.isInitialized) {
                val lastFix = myLocationOverlay.lastFix
                if (lastFix != null) {
                    mapView.controller.animateTo(GeoPoint(lastFix.latitude, lastFix.longitude))
                    Toast.makeText(this, "📍 Перемещаю на ваше местоположение", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Местоположение не определено. Включите GPS", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "Сервис местоположения не активен", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Ошибка получения местоположения", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                Toast.makeText(this, "✅ Все разрешения получены", Toast.LENGTH_SHORT).show()
                allPermissionsGranted()
            } else {
                Toast.makeText(this, "⚠️ Для работы приложения нужны разрешения", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::mapView.isInitialized) {
            mapView.onResume()
            loadRemindersOnMap()
        }
        updateRecyclerView()
        reminderAdapter.notifyDataSetChanged()
    }

    override fun onPause() {
        super.onPause()
        if (::mapView.isInitialized) {
            mapView.onPause()
        }
    }
}