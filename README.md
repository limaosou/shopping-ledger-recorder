# 购物记账 · 比价存档（拼多多）

手机端购物记账与比价网页（单文件 HTML + PWA）。下单后把订单文字粘进去，自动识别商品名、单价、数量、日期、店铺、订单号；数据只保存在浏览器本地（localStorage），不上传服务器。

## 在线使用

**https://limaosou.github.io/shopping-ledger-recorder/?sharecode=PWJH6V4SXH**

## 功能

- 一键录入：iOS 快捷指令「截屏 → 提取文本 → 拷贝到剪贴板 → 打开本页」，页面自动解析并填入表单
- 价格口径：实付摊薄（单价 = 实付 ÷ 数量，小计回到实付）
- 记录列表：卡片式布局，每页 10 条分页，支持搜索 / 日期区间 / 排序
- 比价分析：同一商品的历史价格对比（最低价 / 最高价 / 均价 / 最近价）
- 订单号：点击复制订单号并唤起拼多多 App（基础 `pinduoduo://`，拼多多未开放订单搜索深链）
- 统计：累计支出 / 记录条数 / 本月支出 / 最高单价，手机上一行四格
- 备份：JSON 备份与导入、CSV 导出（导出全部记录，不受分页影响）

## 目录

- `index.html` 网页本体（可直接静态托管）
- `manifest.webmanifest`、`icon-192.png`、`icon-512.png` PWA 配置与图标
- `PddRecorder/` 安卓自动录入 App 源码（无障碍服务读取订单页并录入）
- `apk/pdd-recorder-android.apk` 安卓安装包（iPhone 不适用，iPhone 用上面的在线网页 + 快捷指令）

## 部署

仓库根目录即 GitHub Pages 站点，推送 `main` 分支后自动更新。
