package com.example.georeminder

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.georeminder.data.Reminder
import com.example.georeminder.database.ReminderDatabaseHelper
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

class AddReminderActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private lateinit var editTitle: EditText
    private lateinit var editDescription: EditText
    private lateinit var editRadius: EditText
    private lateinit var btnSave: Button
    private lateinit var databaseHelper: ReminderDatabaseHelper
    private lateinit var myLocationOverlay: MyLocationNewOverlay

    private var selectedLatitude = 55.7558 // Москва по умолчанию
    private var selectedLongitude = 37.6173
    private var reminderId: Int? = null
    private var currentMarker: Marker? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ВАЖНО: Загружаем конфигурацию OSMDroid ДО setContentView
        Configuration.getInstance().load(applicationContext, getSharedPreferences("osmdroid", MODE_PRIVATE))

        setContentView(R.layout.activity_add_reminder)

        databaseHelper = ReminderDatabaseHelper(this)

        initViews()

        reminderId = intent.getIntExtra("reminder_id", -1).takeIf { it != -1 }

        // Сначала инициализируем карту
        setupMap()

        // Потом загружаем данные если есть
        reminderId?.let { loadReminder(it) }
    }

    private fun initViews() {
        editTitle = findViewById(R.id.editTitle)
        editDescription = findViewById(R.id.editDescription)
        editRadius = findViewById(R.id.editRadius)
        btnSave = findViewById(R.id.btnSave)

        // Устанавливаем радиус по умолчанию
        if (editRadius.text.isEmpty()) {
            editRadius.setText("100")
        }

        btnSave.setOnClickListener {
            saveReminder()
        }
    }

    private fun setupMap() {
        try {
            mapView = findViewById(R.id.mapContainer)

            // Настройка карты
            mapView.setTileSource(TileSourceFactory.MAPNIK)
            mapView.setMultiTouchControls(true)
            mapView.controller.setZoom(17.0)

            // Добавляем слой с текущим местоположением
            myLocationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(this), mapView)
            myLocationOverlay.enableMyLocation()
            mapView.overlays.add(myLocationOverlay)

            // Добавляем обработчик нажатий на карту
            val mapEventsReceiver = object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(geoPoint: GeoPoint): Boolean {
                    // При одиночном нажатии выбираем место
                    selectedLatitude = geoPoint.latitude
                    selectedLongitude = geoPoint.longitude
                    addMarker(selectedLatitude, selectedLongitude)
                    Toast.makeText(this@AddReminderActivity,
                        "Место выбрано: ${String.format("%.4f", selectedLatitude)}, ${String.format("%.4f", selectedLongitude)}",
                        Toast.LENGTH_SHORT).show()
                    return true
                }

                override fun longPressHelper(geoPoint: GeoPoint): Boolean {
                    // При долгом нажатии тоже выбираем место
                    selectedLatitude = geoPoint.latitude
                    selectedLongitude = geoPoint.longitude
                    addMarker(selectedLatitude, selectedLongitude)
                    Toast.makeText(this@AddReminderActivity,
                        "Место выбрано: ${String.format("%.4f", selectedLatitude)}, ${String.format("%.4f", selectedLongitude)}",
                        Toast.LENGTH_SHORT).show()
                    return true
                }
            }

            val mapEventsOverlay = MapEventsOverlay(mapEventsReceiver)
            mapView.overlays.add(0, mapEventsOverlay)

            // Пытаемся получить текущее местоположение
            val lastFix = myLocationOverlay.lastFix
            if (lastFix != null) {
                selectedLatitude = lastFix.latitude
                selectedLongitude = lastFix.longitude
            }

            // Центрируем карту на выбранной точке
            mapView.controller.setCenter(GeoPoint(selectedLatitude, selectedLongitude))

            // Добавляем маркер
            addMarker(selectedLatitude, selectedLongitude)

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Ошибка загрузки карты: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun addMarker(latitude: Double, longitude: Double) {
        try {
            // Удаляем старый маркер
            currentMarker?.let { mapView.overlays.remove(it) }

            val marker = Marker(mapView)
            marker.position = GeoPoint(latitude, longitude)
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            marker.title = "Выбранное место"
            marker.snippet = "Нажмите чтобы изменить"
            marker.icon = ContextCompat.getDrawable(this, android.R.drawable.ic_dialog_map)

            // Обработчик нажатия на маркер
            marker.setOnMarkerClickListener { _, _ ->
                Toast.makeText(this,
                    "Координаты: ${String.format("%.4f", latitude)}, ${String.format("%.4f", longitude)}",
                    Toast.LENGTH_SHORT).show()
                true
            }

            mapView.overlays.add(marker)
            currentMarker = marker
            mapView.invalidate()

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun loadReminder(id: Int) {
        try {
            val reminder = databaseHelper.getReminderById(id)
            reminder?.let {
                editTitle.setText(it.title)
                editDescription.setText(it.description)
                editRadius.setText(it.radius.toInt().toString())
                selectedLatitude = it.latitude
                selectedLongitude = it.longitude

                // Обновляем карту
                mapView.controller.setCenter(GeoPoint(selectedLatitude, selectedLongitude))
                addMarker(selectedLatitude, selectedLongitude)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Ошибка загрузки напоминания", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveReminder() {
        try {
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
                editRadius.error = "Введите корректный радиус"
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
                Toast.makeText(this, "Напоминание обновлено", Toast.LENGTH_SHORT).show()
            } else {
                databaseHelper.insertReminder(reminder)
                Toast.makeText(this, "Напоминание сохранено", Toast.LENGTH_SHORT).show()
            }

            finish()

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Ошибка сохранения: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            mapView.onResume()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onPause() {
        super.onPause()
        try {
            mapView.onPause()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}