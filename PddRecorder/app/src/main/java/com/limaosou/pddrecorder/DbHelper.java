package com.limaosou.pddrecorder;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class DbHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "pdd_records.db";
    private static final int DB_VERSION = 1;

    public static final String TABLE = "records";
    public static final String COL_ID = "id";
    public static final String COL_DATE = "date";
    public static final String COL_PRODUCT = "product";
    public static final String COL_PRICE = "price";
    public static final String COL_QTY = "qty";
    public static final String COL_SHOP = "shop";
    public static final String COL_CATEGORY = "category";
    public static final String COL_ORDER = "order_no";
    public static final String COL_NOTE = "note";
    public static final String COL_CREATED = "created_at";

    public DbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " (" +
                COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT," +
                COL_DATE + " TEXT," +
                COL_PRODUCT + " TEXT," +
                COL_PRICE + " REAL," +
                COL_QTY + " INTEGER DEFAULT 1," +
                COL_SHOP + " TEXT," +
                COL_CATEGORY + " TEXT," +
                COL_ORDER + " TEXT," +
                COL_NOTE + " TEXT," +
                COL_CREATED + " INTEGER" +
                ")");
        db.execSQL("CREATE INDEX idx_date ON " + TABLE + "(" + COL_DATE + ")");
        db.execSQL("CREATE INDEX idx_order ON " + TABLE + "(" + COL_ORDER + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE);
        onCreate(db);
    }

    public long insert(Record r) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_DATE, r.date);
        cv.put(COL_PRODUCT, r.product);
        cv.put(COL_PRICE, r.price);
        cv.put(COL_QTY, r.qty);
        cv.put(COL_SHOP, r.shop);
        cv.put(COL_CATEGORY, r.category);
        cv.put(COL_ORDER, r.orderNo);
        cv.put(COL_NOTE, r.note);
        cv.put(COL_CREATED, r.createdAt > 0 ? r.createdAt : System.currentTimeMillis());
        return db.insert(TABLE, null, cv);
    }

    /** 按订单号去重；无订单号时按 日期+商品+价格 去重。返回 true 表示成功插入新记录。 */
    public boolean insertIfNew(Record r) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c;
        if (r.orderNo != null && !r.orderNo.trim().isEmpty()) {
            c = db.rawQuery("SELECT 1 FROM " + TABLE + " WHERE " + COL_ORDER + "=? LIMIT 1",
                    new String[]{r.orderNo.trim()});
        } else {
            c = db.rawQuery("SELECT 1 FROM " + TABLE + " WHERE " + COL_DATE + "=? AND "
                            + COL_PRODUCT + "=? AND " + COL_PRICE + "=? LIMIT 1",
                    new String[]{r.date, r.product, String.valueOf(r.price)});
        }
        boolean exists = c.moveToFirst();
        c.close();
        if (exists) return false;
        return insert(r) > 0;
    }

    public List<Record> queryAll() {
        return query("", "", "", "", "date DESC");
    }

    public List<Record> query(String keyword, String dateFrom, String dateTo, String category, String orderBy) {
        List<Record> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE + " WHERE 1=1 ");
        List<String> args = new ArrayList<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append("AND (").append(COL_PRODUCT).append(" LIKE ? OR ").append(COL_SHOP)
                    .append(" LIKE ? OR ").append(COL_ORDER).append(" LIKE ? OR ").append(COL_NOTE)
                    .append(" LIKE ?) ");
            String kw = "%" + keyword.trim() + "%";
            args.add(kw); args.add(kw); args.add(kw); args.add(kw);
        }
        if (dateFrom != null && !dateFrom.isEmpty()) {
            sql.append("AND ").append(COL_DATE).append(" >= ? ");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isEmpty()) {
            sql.append("AND ").append(COL_DATE).append(" <= ? ");
            args.add(dateTo);
        }
        if (category != null && !category.isEmpty()) {
            sql.append("AND ").append(COL_CATEGORY).append(" = ? ");
            args.add(category);
        }
        sql.append("ORDER BY ").append(orderBy == null || orderBy.isEmpty() ? COL_DATE + " DESC" : orderBy);
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]));
        if (c.moveToFirst()) {
            do {
                Record r = new Record();
                r.id = c.getLong(c.getColumnIndexOrThrow(COL_ID));
                r.date = c.getString(c.getColumnIndexOrThrow(COL_DATE));
                r.product = c.getString(c.getColumnIndexOrThrow(COL_PRODUCT));
                r.price = c.getDouble(c.getColumnIndexOrThrow(COL_PRICE));
                r.qty = c.getInt(c.getColumnIndexOrThrow(COL_QTY));
                r.shop = c.getString(c.getColumnIndexOrThrow(COL_SHOP));
                r.category = c.getString(c.getColumnIndexOrThrow(COL_CATEGORY));
                r.orderNo = c.getString(c.getColumnIndexOrThrow(COL_ORDER));
                r.note = c.getString(c.getColumnIndexOrThrow(COL_NOTE));
                r.createdAt = c.getLong(c.getColumnIndexOrThrow(COL_CREATED));
                list.add(r);
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    public List<String> allCategories() {
        List<String> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT DISTINCT " + COL_CATEGORY + " FROM " + TABLE
                + " WHERE " + COL_CATEGORY + " <> '' ORDER BY " + COL_CATEGORY, null);
        if (c.moveToFirst()) {
            do { list.add(c.getString(0)); } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    public boolean update(Record r) {
        ContentValues cv = new ContentValues();
        cv.put(COL_DATE, r.date);
        cv.put(COL_PRODUCT, r.product);
        cv.put(COL_PRICE, r.price);
        cv.put(COL_QTY, r.qty);
        cv.put(COL_SHOP, r.shop);
        cv.put(COL_CATEGORY, r.category);
        cv.put(COL_ORDER, r.orderNo);
        cv.put(COL_NOTE, r.note);
        return getWritableDatabase().update(TABLE, cv, COL_ID + "=?",
                new String[]{String.valueOf(r.id)}) > 0;
    }

    public boolean delete(long id) {
        return getWritableDatabase().delete(TABLE, COL_ID + "=?", new String[]{String.valueOf(id)}) > 0;
    }

    public void clear() {
        getWritableDatabase().delete(TABLE, null, null);
    }

    public double sumTotal() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT SUM(" + COL_PRICE + " * " + COL_QTY + ") FROM " + TABLE, null);
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }

    public int count() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE, null);
        int v = 0;
        if (c.moveToFirst()) v = c.getInt(0);
        c.close();
        return v;
    }
}
