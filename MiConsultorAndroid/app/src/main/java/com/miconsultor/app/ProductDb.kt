package com.miconsultor.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Product(val id: Long, val name: String, val barcode: String, val price: Double)

class ProductDb(context: Context) : SQLiteOpenHelper(context, "miconsultor.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE products (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL,
            barcode TEXT NOT NULL DEFAULT '',
            price REAL NOT NULL CHECK(price >= 0)
        )""")
        db.execSQL("CREATE INDEX idx_products_barcode ON products(barcode)")
        db.execSQL("CREATE INDEX idx_products_name ON products(name)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun all(query: String = ""): List<Product> {
        val result = mutableListOf<Product>()
        val q = "%${query.trim()}%"
        readableDatabase.rawQuery(
            "SELECT id,name,barcode,price FROM products WHERE name LIKE ? OR barcode LIKE ? ORDER BY name COLLATE NOCASE",
            arrayOf(q, q)
        ).use { c ->
            while (c.moveToNext()) result += Product(c.getLong(0), c.getString(1), c.getString(2), c.getDouble(3))
        }
        return result
    }
    fun byBarcode(code: String): Product? {
        readableDatabase.rawQuery(
            "SELECT id,name,barcode,price FROM products WHERE barcode=? LIMIT 1", arrayOf(code)
        ).use { c ->
            if (c.moveToFirst()) return Product(c.getLong(0), c.getString(1), c.getString(2), c.getDouble(3))
        }
        return null
    }
    fun save(id: Long?, name: String, barcode: String, price: Double): Long {
        val values = ContentValues().apply {
            put("name", name.trim()); put("barcode", barcode.trim()); put("price", price)
        }
        return if (id == null) writableDatabase.insertOrThrow("products", null, values)
        else {
            writableDatabase.update("products", values, "id=?", arrayOf(id.toString()))
            id
        }
    }
    fun delete(id: Long) { writableDatabase.delete("products", "id=?", arrayOf(id.toString())) }
    fun barcodeExists(code: String, exceptId: Long? = null): Boolean {
        if (code.isBlank()) return false
        val sql = if (exceptId == null) "SELECT 1 FROM products WHERE barcode=? LIMIT 1"
                  else "SELECT 1 FROM products WHERE barcode=? AND id<>? LIMIT 1"
        val args = if (exceptId == null) arrayOf(code) else arrayOf(code, exceptId.toString())
        readableDatabase.rawQuery(sql, args).use { return it.moveToFirst() }
    }
}
