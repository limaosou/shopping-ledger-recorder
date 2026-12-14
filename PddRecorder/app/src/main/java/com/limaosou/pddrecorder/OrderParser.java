package com.limaosou.pddrecorder;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 从拼多多订单页抓取到的文本片段中解析出订单字段。纯 Java，可独立测试。 */
public final class OrderParser {

    private OrderParser() {}

    public static class Result {
        public boolean isSuccessPage;
        public String date = "";
        public String product = "";
        public double price = 0;
        public int qty = 1;
        public String orderNo = "";
        public String shop = "";
        public String note = "";
        public String debug = "";
    }

    private static final Pattern[] SUCCESS_PATTERNS = {
            Pattern.compile("支付成功"),
            Pattern.compile("下单成功"),
            Pattern.compile("订单提交成功"),
            Pattern.compile("支付完成"),
            Pattern.compile("购买成功"),
            Pattern.compile("交易成功")
    };

    // 标签 + 金额，优先匹配
    private static final Pattern[] LABELED_PRICE = {
            Pattern.compile("(?:实付款|实付金额|实付|付款金额|支付金额|订单金额|应付金额|支付|合计|总计|订单总额)\\s*[：:]?\\s*[¥￥]?\\s*([0-9]+(?:\\.[0-9]{1,2})?)"),
            Pattern.compile("[¥￥]\\s*([0-9]+(?:\\.[0-9]{1,2})?)")
    };

    private static final Pattern ORDER_NO =
            Pattern.compile("订单(?:号|编号|号码)?\\s*[：:#]?\\s*([0-9A-Za-z\\-]{8,32})");
    private static final Pattern LONG_NUMBER = Pattern.compile("\\b([0-9]{15,28})\\b");
    private static final Pattern DATE_PATTERN =
            Pattern.compile("(20\\d{2})[-年/.](\\d{1,2})[-月/.](\\d{1,2})");
    private static final Pattern QTY_PATTERN = Pattern.compile("([0-9]+)\\s*件");

    // 这些是页面标签/按钮，不是商品名
    private static final String[] EXCLUDE_WORDS = {
            "拼多多", "支付成功", "下单成功", "订单提交成功", "支付完成", "交易成功", "购买成功",
            "实付款", "实付", "付款金额", "支付金额", "订单金额", "订单号", "订单编号",
            "下单时间", "付款时间", "支付方式", "订单状态", "商品总额", "运费", "优惠",
            "返回", "返回首页", "查看订单", "继续购物", "分享", "复制", "更多", "客服",
            "收货地址", "物流", "退款", "售后", "评价", "确认收货", "首页", "我的",
            "合计", "总计", "数量", "规格", "颜色", "已选", "店铺", "商家"
    };

    public static Result parse(List<String> texts) {
        Result r = new Result();
        if (texts == null || texts.isEmpty()) return r;

        StringBuilder all = new StringBuilder();
        for (String t : texts) {
            if (t != null && !t.trim().isEmpty()) all.append(t.trim()).append("\n");
        }
        String full = all.toString();

        // 1) 是否支付成功页
        for (Pattern p : SUCCESS_PATTERNS) {
            if (p.matcher(full).find()) { r.isSuccessPage = true; break; }
        }
        if (!r.isSuccessPage) {
            r.debug = "未检测到支付成功关键词";
            return r;
        }

        // 2) 日期：优先页面中的日期，否则今天
        Matcher dm = DATE_PATTERN.matcher(full);
        if (dm.find()) {
            r.date = dm.group(1) + "-" + pad(dm.group(2)) + "-" + pad(dm.group(3));
        } else {
            r.date = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        }

        // 3) 价格：带标签的优先，否则取所有 ¥ 金额里最大且合理的
        for (Pattern p : LABELED_PRICE) {
            Matcher pm = p.matcher(full);
            if (pm.find()) {
                double v = safeDouble(pm.group(1));
                if (v > 0 && v < 100000) { r.price = v; break; }
            }
        }

        // 4) 订单号：优先"订单号:"标签，否则长数字串
        Matcher om = ORDER_NO.matcher(full);
        if (om.find()) {
            r.orderNo = om.group(1).trim();
        } else {
            Matcher nm = LONG_NUMBER.matcher(full);
            if (nm.find()) r.orderNo = nm.group(1);
        }

        // 5) 数量
        Matcher qm = QTY_PATTERN.matcher(full);
        if (qm.find()) r.qty = clampQty(safeInt(qm.group(1)));

        // 6) 商品名：收集候选，排除标签，选最长的中文串
        String best = "";
        for (String t : texts) {
            if (t == null) continue;
            String s = t.trim();
            if (s.length() < 3 || s.length() > 120) continue;
            if (isExcluded(s)) continue;
            if (s.contains("¥") || s.contains("￥")) continue;
            if (!containsChinese(s)) continue;
            if (LONG_NUMBER.matcher(s).find()) continue;
            if (s.length() > best.length()) best = s;
        }
        r.product = best.isEmpty() ? "拼多多订单" : best;

        r.debug = "日期=" + r.date + " 商品=" + r.product + " 价格=" + r.price
                + " 数量=" + r.qty + " 订单号=" + r.orderNo;
        return r;
    }

    private static boolean isExcluded(String s) {
        for (String w : EXCLUDE_WORDS) {
            if (s.contains(w)) return true;
        }
        return false;
    }

    private static boolean containsChinese(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x4e00 && c <= 0x9fff) return true;
        }
        return false;
    }

    private static double safeDouble(String s) {
        try { return Double.parseDouble(s); } catch (Exception e) { return 0; }
    }

    private static int safeInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 1; }
    }

    private static int clampQty(int q) {
        return q < 1 ? 1 : (q > 999 ? 999 : q);
    }

    private static String pad(String s) {
        return s.length() == 1 ? "0" + s : s;
    }
}
