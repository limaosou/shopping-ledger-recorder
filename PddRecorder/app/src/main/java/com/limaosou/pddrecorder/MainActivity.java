package com.limaosou.pddrecorder;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final String PREFS = "pdd_recorder_prefs";
    private static final String KEY_ENABLED = "capture_enabled";

    private DbHelper db;
    private RecordAdapter adapter;
    private RecyclerView recyclerView;
    private TextView tvStats, tvLastCapture, tvEmpty;

    private EditText etSearch, etDateFrom, etDateTo;
    private Spinner spCategory, spSort;

    private String filterCategory = "";
    private String orderBy = "date DESC";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        db = new DbHelper(this);

        recyclerView = findViewById(R.id.recyclerView);
        tvStats = findViewById(R.id.tvStats);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvLastCapture = findViewById(R.id.tvLastCapture);
        etSearch = findViewById(R.id.etSearch);
        etDateFrom = findViewById(R.id.etDateFrom);
        etDateTo = findViewById(R.id.etDateTo);
        spCategory = findViewById(R.id.spCategory);
        spSort = findViewById(R.id.spSort);

        adapter = new RecordAdapter(new ArrayList<>());
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        setupListeners();
        refreshAll();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAll();
    }

    private void setupListeners() {
        findViewById(R.id.btnA11y).setOnClickListener(v -> openAccessibilitySettings());
        findViewById(R.id.btnManual).setOnClickListener(v -> showManualDialog());
        findViewById(R.id.btnExport).setOnClickListener(v -> exportCsv());
        findViewById(R.id.btnClear).setOnClickListener(v -> confirmClear());
        findViewById(R.id.btnSearch).setOnClickListener(v -> applyFilter());
        findViewById(R.id.btnReset).setOnClickListener(v -> {
            etSearch.setText("");
            etDateFrom.setText("");
            etDateTo.setText("");
            spCategory.setSelection(0);
            spSort.setSelection(0);
            filterCategory = "";
            orderBy = "date DESC";
            applyFilter();
        });

        spCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                filterCategory = pos == 0 ? "" : parent.getItemAtPosition(pos).toString();
                applyFilter();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        spSort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                String[] vals = {"date DESC", "date ASC", "price DESC", "price ASC"};
                orderBy = vals[Math.min(pos, vals.length - 1)];
                applyFilter();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        adapter.setOnItemClickListener(new RecordAdapter.OnItemClickListener() {
            @Override public void onEdit(Record r) { showEditDialog(r); }
            @Override public void onDelete(Record r) { confirmDelete(r); }
        });
    }

    private void openAccessibilitySettings() {
        boolean enabled = isAccessibilityServiceEnabled();
        if (enabled) {
            new AlertDialog.Builder(this)
                    .setTitle("自动录入状态")
                    .setMessage("无障碍服务已开启。\n\n在拼多多下单支付成功后，本应用会自动抓取订单信息并记录。\n\n如需关闭，可到系统设置中禁用。")
                    .setPositiveButton("去设置", (d, w) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                    .setNegativeButton("取消", null)
                    .show();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle("开启自动录入")
                    .setMessage("步骤：\n1. 点击「去设置」\n2. 找到「购物记账自动录入」\n3. 打开开关并允许\n\n开启后，拼多多支付成功时会自动记录。")
                    .setPositiveButton("去设置", (d, w) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                    .setNegativeButton("取消", null)
                    .show();
        }
    }

    private boolean isAccessibilityServiceEnabled() {
        String expected = getPackageName() + "/" + OrderAccessibilityService.class.getName();
        String setting;
        try {
            setting = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        } catch (Exception e) { return false; }
        if (setting == null) return false;
        String[] parts = setting.split(":");
        for (String p : parts) {
            if (p.equalsIgnoreCase(expected)) return true;
        }
        return false;
    }

    private void applyFilter() {
        String kw = etSearch.getText().toString();
        String from = etDateFrom.getText().toString();
        String to = etDateTo.getText().toString();
        adapter.setItems(db.query(kw, from, to, filterCategory, orderBy));
        updateStats();
    }

    private void refreshAll() {
        updateCategorySpinner();
        List<Record> all = db.queryAll();
        adapter.setItems(all);
        updateStats();
        updateLastCapture();
        updateA11yButton();
    }

    private void updateA11yButton() {
        Button btn = findViewById(R.id.btnA11y);
        btn.setText(isAccessibilityServiceEnabled() ? "自动录入：已开启 ✓" : "开启自动录入（无障碍）");
    }

    private void updateCategorySpinner() {
        List<String> cats = db.allCategories();
        List<String> items = new ArrayList<>();
        items.add("全部分类");
        items.addAll(cats);
        ArrayAdapter<String> a = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCategory.setAdapter(a);
    }

    private void updateStats() {
        int count = db.count();
        double total = db.sumTotal();
        double month = 0;
        String ym = new SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(new Date());
        for (Record r : db.queryAll()) {
            if (r.date != null && r.date.startsWith(ym)) month += r.price * r.qty;
        }
        tvStats.setText(String.format(Locale.getDefault(),
                "记录 %d 条    累计 ¥%.2f    本月 ¥%.2f", count, total, month));
        tvEmpty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
    }

    private void updateLastCapture() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String last = prefs.getString("last_capture", "");
        long at = prefs.getLong("last_capture_at", 0);
        if (TextUtils.isEmpty(last)) {
            tvLastCapture.setText("最近抓取：暂无（下单支付成功后自动出现）");
        } else {
            String time = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(new Date(at));
            tvLastCapture.setText("最近抓取 [" + time + "] " + last);
        }
    }

    private void showManualDialog() {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_manual, null);
        EditText etDate = v.findViewById(R.id.etDate);
        EditText etProduct = v.findViewById(R.id.etProduct);
        EditText etPrice = v.findViewById(R.id.etPrice);
        EditText etQty = v.findViewById(R.id.etQty);
        EditText etShop = v.findViewById(R.id.etShop);
        EditText etCategory = v.findViewById(R.id.etCategory);
        etDate.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date()));

        new AlertDialog.Builder(this)
                .setTitle("手动添加记录")
                .setView(v)
                .setPositiveButton("保存", (d, w) -> {
                    String product = etProduct.getText().toString().trim();
                    String priceStr = etPrice.getText().toString().trim();
                    if (TextUtils.isEmpty(product) || TextUtils.isEmpty(priceStr)) {
                        Toast.makeText(this, "商品和价格必填", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    double price;
                    try { price = Double.parseDouble(priceStr); }
                    catch (NumberFormatException e) { Toast.makeText(this, "价格格式错误", Toast.LENGTH_SHORT).show(); return; }
                    int qty = 1;
                    try { qty = Integer.parseInt(etQty.getText().toString().trim()); } catch (Exception ignored) {}
                    Record r = new Record(etDate.getText().toString().trim(), product, price, qty,
                            etShop.getText().toString().trim(), etCategory.getText().toString().trim(), "", "手动添加");
                    db.insert(r);
                    refreshAll();
                    Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showEditDialog(Record r) {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_manual, null);
        EditText etDate = v.findViewById(R.id.etDate);
        EditText etProduct = v.findViewById(R.id.etProduct);
        EditText etPrice = v.findViewById(R.id.etPrice);
        EditText etQty = v.findViewById(R.id.etQty);
        EditText etShop = v.findViewById(R.id.etShop);
        EditText etCategory = v.findViewById(R.id.etCategory);
        etDate.setText(r.date);
        etProduct.setText(r.product);
        etPrice.setText(String.valueOf(r.price));
        etQty.setText(String.valueOf(r.qty));
        etShop.setText(r.shop);
        etCategory.setText(r.category);

        new AlertDialog.Builder(this)
                .setTitle("编辑记录")
                .setView(v)
                .setPositiveButton("更新", (d, w) -> {
                    r.date = etDate.getText().toString().trim();
                    r.product = etProduct.getText().toString().trim();
                    try { r.price = Double.parseDouble(etPrice.getText().toString().trim()); } catch (Exception ignored) {}
                    try { r.qty = Integer.parseInt(etQty.getText().toString().trim()); } catch (Exception ignored) {}
                    r.shop = etShop.getText().toString().trim();
                    r.category = etCategory.getText().toString().trim();
                    db.update(r);
                    refreshAll();
                    Toast.makeText(this, "已更新", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmDelete(Record r) {
        new AlertDialog.Builder(this)
                .setTitle("删除记录")
                .setMessage("确认删除「" + r.product + "」？")
                .setPositiveButton("删除", (d, w) -> {
                    db.delete(r.id);
                    refreshAll();
                    Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("清空全部")
                .setMessage("确认删除全部记录？建议先导出备份。")
                .setPositiveButton("确认清空", (d, w) -> {
                    db.clear();
                    refreshAll();
                    Toast.makeText(this, "已清空", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void exportCsv() {
        List<Record> list = db.queryAll();
        if (list.isEmpty()) {
            Toast.makeText(this, "暂无数据", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File dir = new File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), "PddRecorder");
            if (!dir.exists()) dir.mkdirs();
            String name = "购物记账_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date()) + ".csv";
            File file = new File(dir, name);
            FileWriter fw = new FileWriter(file, false);
            fw.write("\ufeff日期,商品名称,单价,数量,小计,店铺,分类,订单号,备注\n");
            for (Record r : list) {
                fw.write(csv(r.date) + "," + csv(r.product) + "," + r.price + "," + r.qty + ","
                        + String.format(Locale.getDefault(), "%.2f", r.subtotal()) + ","
                        + csv(r.shop) + "," + csv(r.category) + "," + csv(r.orderNo) + "," + csv(r.note) + "\n");
            }
            fw.close();
            Toast.makeText(this, "已导出到 下载/PddRecorder/" + name, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "导出失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static String csv(String s) {
        if (s == null) return "";
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
