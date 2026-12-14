package com.limaosou.pddrecorder;

public class Record {
    public long id;
    public String date;
    public String product;
    public double price;
    public int qty;
    public String shop;
    public String category;
    public String orderNo;
    public String note;
    public long createdAt;

    public Record() {}

    public Record(String date, String product, double price, int qty,
                  String shop, String category, String orderNo, String note) {
        this.date = date;
        this.product = product;
        this.price = price;
        this.qty = qty;
        this.shop = shop == null ? "" : shop;
        this.category = category == null ? "" : category;
        this.orderNo = orderNo == null ? "" : orderNo;
        this.note = note == null ? "" : note;
        this.createdAt = System.currentTimeMillis();
    }

    public double subtotal() {
        return price * qty;
    }
}
