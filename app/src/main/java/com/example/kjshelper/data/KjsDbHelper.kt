package com.example.kjshelper.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.kjshelper.model.KlasaStartowa
import com.example.kjshelper.model.Przejazd
import com.example.kjshelper.model.Zawodnik

class KjsDbHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "kjs_helper.db"
        private const val DB_VERSION = 1

        private const val T_ZAWODNICY = "zawodnicy"
        private const val Z_ID = "id"
        private const val Z_IMIE = "imie_nazwisko"
        private const val Z_KOD = "kod_startowy"
        private const val Z_KLASA = "klasa"
        private const val Z_TESTOWY = "testowy_zaliczony"

        private const val T_PRZEJAZDY = "przejazdy"
        private const val P_ID = "id"
        private const val P_ZAWODNIK_ID = "zawodnik_id"
        private const val P_PETLA = "petla"
        private const val P_ODCINEK = "odcinek"
        private const val P_CZAS = "czas_sekundy"
        private const val P_KARA = "kara_sekundy"

        private const val T_HISTORIA = "historia"
        private const val H_ID = "id"
        private const val H_WPIS = "wpis"
        private const val H_CZAS = "utworzono_ms"
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $T_ZAWODNICY (
                $Z_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $Z_IMIE TEXT NOT NULL,
                $Z_KOD TEXT NOT NULL UNIQUE,
                $Z_KLASA TEXT NOT NULL,
                $Z_TESTOWY INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $T_PRZEJAZDY (
                $P_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $P_ZAWODNIK_ID INTEGER NOT NULL,
                $P_PETLA INTEGER NOT NULL,
                $P_ODCINEK INTEGER NOT NULL,
                $P_CZAS REAL NOT NULL,
                $P_KARA REAL NOT NULL DEFAULT 0,
                UNIQUE($P_ZAWODNIK_ID, $P_PETLA, $P_ODCINEK),
                FOREIGN KEY($P_ZAWODNIK_ID) REFERENCES $T_ZAWODNICY($Z_ID) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $T_HISTORIA (
                $H_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $H_WPIS TEXT NOT NULL,
                $H_CZAS INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $T_PRZEJAZDY")
        db.execSQL("DROP TABLE IF EXISTS $T_HISTORIA")
        db.execSQL("DROP TABLE IF EXISTS $T_ZAWODNICY")
        onCreate(db)
    }


    fun insertZawodnik(zawodnik: Zawodnik): Long {
        val values = ContentValues().apply {
            put(Z_IMIE, zawodnik.imieNazwisko.trim())
            put(Z_KOD, zawodnik.kodStartowy.trim().uppercase())
            put(Z_KLASA, zawodnik.klasa.name)
            put(Z_TESTOWY, if (zawodnik.testowyZaliczony) 1 else 0)
        }
        return writableDatabase.insertOrThrow(T_ZAWODNICY, null, values)
    }

    fun updateZawodnik(zawodnik: Zawodnik): Int {
        val values = ContentValues().apply {
            put(Z_IMIE, zawodnik.imieNazwisko.trim())
            put(Z_KOD, zawodnik.kodStartowy.trim().uppercase())
            put(Z_KLASA, zawodnik.klasa.name)
            put(Z_TESTOWY, if (zawodnik.testowyZaliczony) 1 else 0)
        }
        return writableDatabase.update(
            T_ZAWODNICY,
            values,
            "$Z_ID = ?",
            arrayOf(zawodnik.id.toString())
        )
    }

    fun deleteZawodnik(id: Long): Int {
        return writableDatabase.delete(
            T_ZAWODNICY,
            "$Z_ID = ?",
            arrayOf(id.toString())
        )
    }

    fun getAllZawodnicy(): List<Zawodnik> {
        val result = mutableListOf<Zawodnik>()
        readableDatabase.rawQuery(
            "SELECT $Z_ID, $Z_IMIE, $Z_KOD, $Z_KLASA, $Z_TESTOWY FROM $T_ZAWODNICY ORDER BY $Z_ID ASC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    Zawodnik(
                        id = cursor.getLong(0),
                        imieNazwisko = cursor.getString(1),
                        kodStartowy = cursor.getString(2),
                        klasa = KlasaStartowa.fromNameOrDefault(cursor.getString(3)),
                        testowyZaliczony = cursor.getInt(4) == 1
                    )
                )
            }
        }
        return result
    }


    fun upsertPrzejazd(przejazd: Przejazd): Long {
        val values = ContentValues().apply {
            put(P_ZAWODNIK_ID, przejazd.zawodnikId)
            put(P_PETLA, przejazd.petla)
            put(P_ODCINEK, przejazd.odcinek)
            put(P_CZAS, przejazd.czasSekundy)
            put(P_KARA, przejazd.karaSekundy)
        }
        return writableDatabase.insertWithOnConflict(
            T_PRZEJAZDY,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun getPrzejazdyDlaZawodnika(zawodnikId: Long): List<Przejazd> {
        val result = mutableListOf<Przejazd>()
        readableDatabase.rawQuery(
            """
            SELECT $P_ID, $P_ZAWODNIK_ID, $P_PETLA, $P_ODCINEK, $P_CZAS, $P_KARA
            FROM $T_PRZEJAZDY
            WHERE $P_ZAWODNIK_ID = ?
            ORDER BY $P_PETLA ASC, $P_ODCINEK ASC
            """.trimIndent(),
            arrayOf(zawodnikId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    Przejazd(
                        id = cursor.getLong(0),
                        zawodnikId = cursor.getLong(1),
                        petla = cursor.getInt(2),
                        odcinek = cursor.getInt(3),
                        czasSekundy = cursor.getDouble(4),
                        karaSekundy = cursor.getDouble(5)
                    )
                )
            }
        }
        return result
    }

    fun getAllPrzejazdy(): List<Przejazd> {
        val result = mutableListOf<Przejazd>()
        readableDatabase.rawQuery(
            """
            SELECT $P_ID, $P_ZAWODNIK_ID, $P_PETLA, $P_ODCINEK, $P_CZAS, $P_KARA
            FROM $T_PRZEJAZDY
            ORDER BY $P_ZAWODNIK_ID ASC, $P_PETLA ASC, $P_ODCINEK ASC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    Przejazd(
                        id = cursor.getLong(0),
                        zawodnikId = cursor.getLong(1),
                        petla = cursor.getInt(2),
                        odcinek = cursor.getInt(3),
                        czasSekundy = cursor.getDouble(4),
                        karaSekundy = cursor.getDouble(5)
                    )
                )
            }
        }
        return result
    }


    fun addLog(wpis: String) {
        val values = ContentValues().apply {
            put(H_WPIS, wpis)
            put(H_CZAS, System.currentTimeMillis())
        }
        writableDatabase.insert(T_HISTORIA, null, values)
    }

    fun getHistoria(limit: Int = 50): List<String> {
        val result = mutableListOf<String>()
        readableDatabase.rawQuery(
            "SELECT $H_WPIS FROM $T_HISTORIA ORDER BY $H_ID DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0))
            }
        }
        return result
    }

    fun clearHistoria() {
        writableDatabase.delete(T_HISTORIA, null, null)
    }
}