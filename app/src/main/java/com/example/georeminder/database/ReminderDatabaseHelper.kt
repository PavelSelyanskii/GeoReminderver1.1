package com.example.georeminder.database

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.georeminder.data.Reminder

class ReminderDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "reminders.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_NAME = "reminders"

        private const val COLUMN_ID = "id"
        private const val COLUMN_TITLE = "title"
        private const val COLUMN_DESCRIPTION = "description"
        private const val COLUMN_LATITUDE = "latitude"
        private const val COLUMN_LONGITUDE = "longitude"
        private const val COLUMN_RADIUS = "radius"
        private const val COLUMN_IS_ACTIVE = "is_active"
        private const val COLUMN_CREATED_AT = "created_at"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE $TABLE_NAME (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_TITLE TEXT NOT NULL,
                $COLUMN_DESCRIPTION TEXT,
                $COLUMN_LATITUDE REAL NOT NULL,
                $COLUMN_LONGITUDE REAL NOT NULL,
                $COLUMN_RADIUS REAL NOT NULL,
                $COLUMN_IS_ACTIVE INTEGER DEFAULT 1,
                $COLUMN_CREATED_AT INTEGER
            )
        """.trimIndent()

        db.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    fun insertReminder(reminder: Reminder): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_TITLE, reminder.title)
            put(COLUMN_DESCRIPTION, reminder.description)
            put(COLUMN_LATITUDE, reminder.latitude)
            put(COLUMN_LONGITUDE, reminder.longitude)
            put(COLUMN_RADIUS, reminder.radius)
            put(COLUMN_IS_ACTIVE, if (reminder.isActive) 1 else 0)
            put(COLUMN_CREATED_AT, reminder.createdAt)
        }

        return db.insert(TABLE_NAME, null, values)
    }

    fun getAllReminders(): List<Reminder> {
        val reminders = mutableListOf<Reminder>()
        val db = readableDatabase
        val cursor = db.query(TABLE_NAME, null, null, null, null, null, "$COLUMN_CREATED_AT DESC")

        cursor.use {
            while (it.moveToNext()) {
                reminders.add(cursorToReminder(it))
            }
        }

        return reminders
    }

    fun getActiveReminders(): List<Reminder> {
        val reminders = mutableListOf<Reminder>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            null,
            "$COLUMN_IS_ACTIVE = 1",
            null,
            null,
            null,
            "$COLUMN_CREATED_AT DESC"
        )

        cursor.use {
            while (it.moveToNext()) {
                reminders.add(cursorToReminder(it))
            }
        }

        return reminders
    }

    fun updateReminder(reminder: Reminder): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_TITLE, reminder.title)
            put(COLUMN_DESCRIPTION, reminder.description)
            put(COLUMN_LATITUDE, reminder.latitude)
            put(COLUMN_LONGITUDE, reminder.longitude)
            put(COLUMN_RADIUS, reminder.radius)
            put(COLUMN_IS_ACTIVE, if (reminder.isActive) 1 else 0)
        }

        return db.update(TABLE_NAME, values, "$COLUMN_ID = ?", arrayOf(reminder.id.toString()))
    }

    fun deleteReminder(id: Int): Int {
        val db = writableDatabase
        return db.delete(TABLE_NAME, "$COLUMN_ID = ?", arrayOf(id.toString()))
    }

    fun getReminderById(id: Int): Reminder? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            null,
            "$COLUMN_ID = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        )

        return cursor.use {
            if (it.moveToFirst()) {
                cursorToReminder(it)
            } else {
                null
            }
        }
    }

    private fun cursorToReminder(cursor: Cursor): Reminder {
        return Reminder(
            id = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_ID)),
            title = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_TITLE)),
            description = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_DESCRIPTION)),
            latitude = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_LATITUDE)),
            longitude = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_LONGITUDE)),
            radius = cursor.getFloat(cursor.getColumnIndexOrThrow(COLUMN_RADIUS)),
            isActive = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_IS_ACTIVE)) == 1,
            createdAt = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_CREATED_AT))
        )
    }
}