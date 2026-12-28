package ir.solosmarket.chargeyar.print

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import androidx.print.PrintHelper
import ir.solosmarket.chargeyar.data.BaseType
import ir.solosmarket.chargeyar.data.ChargePeriod
import ir.solosmarket.chargeyar.data.Expense
import ir.solosmarket.chargeyar.data.ExpenseCategory
import ir.solosmarket.chargeyar.data.Payment
import ir.solosmarket.chargeyar.data.PeriodCfg
import ir.solosmarket.chargeyar.data.Settings
import ir.solosmarket.chargeyar.data.UnitEntity
import ir.solosmarket.chargeyar.data.occupantLabel
import ir.solosmarket.chargeyar.logic.PeriodLine
import ir.solosmarket.chargeyar.logic.Split
import ir.solosmarket.chargeyar.ui.methodLabel
import ir.solosmarket.chargeyar.ui.payMethodLabel
import ir.solosmarket.chargeyar.util.Fmt
import java.io.File

object Receipts {

    fun file(ctx: Context, rel: String): File = File(ctx.filesDir, rel)

    fun mime(f: File): String = when (f.extension.lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "bmp" -> "image/bmp"
        "gif" -> "image/gif"
        "pdf" -> "application/pdf"
        "txt" -> "text/plain"
        else -> "*/*"
    }

    fun open(ctx: Context, rel: String) {
        val f = file(ctx, rel)
        if (!f.exists()) return
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mime(f))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            ctx.startActivity(i)
        } catch (e: Exception) {
        }
    }

    /** رمزگشایی تصویر با کاهش اندازه برای جلوگیری از کرش کمبود حافظه در عکس‌های بزرگ */
    private fun decodeScaled(f: File): Bitmap? = try {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, b)
        var sample = 1
        var w = b.outWidth
        var h = b.outHeight
        while (w / 2 >= 2000 || h / 2 >= 2000) {
            sample *= 2
            w /= 2
            h /= 2
        }
        val o = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(f.absolutePath, o)
    } catch (t: Throwable) {
        null
    }

    fun print(ctx: Context, rel: String) {
        val f = file(ctx, rel)
        if (!f.exists()) return
        val ext = f.extension.lowercase()
        if (ext == "jpg" || ext == "jpeg" || ext == "png" || ext == "webp" || ext == "bmp") {
            val bmp = decodeScaled(f)
            if (bmp != null) {
                try {
                    PrintHelper(ctx).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }
                        .printBitmap("رسید هزینه - شارژیار سولوس", bmp)
                    return
                } catch (t: Throwable) {
                    // در صورت خطای چاپ، تصویر با برنامه خارجی باز می‌شود
                }
            }
        }
        open(ctx, rel)
    }

    fun share(ctx: Context, rel: String) {
        val f = file(ctx, rel)
        if (!f.exists()) return
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = mime(f)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            ctx.startActivity(Intent.createChooser(i, "اشتراک رسید"))
        } catch (e: Exception) {
        }
    }
}

object Printer {

    private fun esc(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun footer(owner: String?): String {
        val o = if (owner.isNullOrBlank()) "" else " — دارنده: " + esc(owner)
        return "<div class=\"footer\">solosmarket.ir | شارژیار سولوس<br/>" +
                "© حق کپی‌رایت برای تهیه‌کننده این برنامه محفوظ است" + o + "</div>"
    }

    private fun shell(title: String, body: String, owner: String?): String {
        return "<!DOCTYPE html><html dir=\"rtl\" lang=\"fa\"><head><meta charset=\"utf-8\"/>" +
                "<style>" +
                "body{font-family:Tahoma,'Vazirmatn',sans-serif;color:#222;margin:20px;font-size:13px}" +
                "h1{font-size:17px;color:#0E7C6B;margin:0 0 2px}" +
                ".sub{color:#666;font-size:12px;margin-bottom:12px}" +
                "h2{font-size:14px;margin:16px 0 6px;color:#0A5A4E}" +
                "table{width:100%;border-collapse:collapse;margin:8px 0}" +
                "th,td{border:1px solid #bbb;padding:5px;text-align:center}" +
                "th{background:#E8F3F0}" +
                ".r{color:#C0392B}.g{color:#1E8E5A}.b{font-weight:bold}" +
                ".kv td{text-align:right;border:none;padding:2px 6px}" +
                "</style></head><body>" +
                "<h1>شارژیار سولوس</h1><div class=\"sub\">" + esc(title) + "</div>" +
                body +
                footer(owner) +
                "</body></html>"
    }

    fun printHtml(ctx: Context, job: String, html: String) {
        val pm = ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val wv = WebView(ctx)
        wv.settings.javaScriptEnabled = false
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView, url: String?) {
                pm.print(job, v.createPrintDocumentAdapter(job), PrintAttributes.Builder().build())
            }
        }
        wv.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
    }

    fun shareText(ctx: Context, text: String) {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            ctx.startActivity(Intent.createChooser(i, "اشتراک‌گذاری"))
        } catch (e: Exception) {
        }
    }

    // ---------------- Period report ----------------

    fun periodHtml(
        s: Settings?,
        p: ChargePeriod,
        lines: List<PeriodLine>,
        cats: List<ExpenseCategory>,
        expList: List<Expense>,
        pays: List<Payment>,
        units: List<UnitEntity>
    ): String {
        val cfg = PeriodCfg.fromJson(p.configJson)
        val inRange = pays.filter { it.epochDay >= p.fromEpoch && it.epochDay <= p.toEpoch }
        val paid = inRange.sumOf { it.amount }
        val due = lines.sumOf { it.total }
        val sb = StringBuilder()
        sb.append("<h2>خلاصه هزینه‌های دوره</h2>")
        sb.append("<table><tr><th>دسته هزینه</th><th>روش تقسیم</th><th>مبلغ</th></tr>")
        cfg.cats.filter { it.include }.forEach { cc ->
            val amount = expList.filter { it.categoryId == cc.catId && it.epochDay >= p.fromEpoch && it.epochDay <= p.toEpoch }
                .sumOf { it.amount }
            val name = cats.firstOrNull { it.id == cc.catId }?.name ?: "دسته"
            if (amount > 0) {
                sb.append("<tr><td>").append(esc(name)).append("</td><td>").append(methodLabel(cc.method))
                if (cc.method == ir.solosmarket.chargeyar.data.SplitMethod.MIXED) {
                    sb.append(" (").append(Fmt.toFa(cc.fixedPct.toString())).append("٪ ثابت + ").append(methodLabel(cc.varMethod)).append(")")
                }
                sb.append("</td><td class=\"b\">").append(Fmt.money(amount, s?.rialMode ?: false)).append("</td></tr>")
            }
        }
        if (cfg.baseType != BaseType.NONE && cfg.baseAmount > 0) {
            val bt = when (cfg.baseType) {
                BaseType.PER_UNIT -> "شارژ پایه واحدی"
                BaseType.PER_AREA -> "شارژ پایه متراژی"
                BaseType.PER_PERSON -> "شارژ پایه نفراتی"
                else -> ""
            }
            sb.append("<tr><td>").append(bt).append("</td><td>—</td><td class=\"b\">")
                .append(Fmt.money(cfg.baseAmount, s?.rialMode ?: false)).append("</td></tr>")
        }
        sb.append("<tr><th colspan=\"2\">جمع کل شارژ</th><th>")
            .append(Fmt.money(due, s?.rialMode ?: false)).append("</th></tr>")
        sb.append("<tr><th colspan=\"2\">جمع وصول‌شده</th><th class=\"g\">")
            .append(Fmt.money(paid, s?.rialMode ?: false)).append("</th></tr>")
        sb.append("<tr><th colspan=\"2\">مانده</th><th class=\"r\">")
            .append(Fmt.money((due - paid).coerceAtLeast(0), s?.rialMode ?: false)).append("</th></tr>")
        sb.append("</table>")

        sb.append("<h2>وضعیت واحدها</h2>")
        sb.append("<table><tr><th>واحد</th><th>سهم شارژ</th><th>تعدیل</th><th>پرداخت</th><th>مانده</th></tr>")
        val payByUnit = HashMap<Long, Long>()
        inRange.forEach { payByUnit[it.unitId] = (payByUnit[it.unitId] ?: 0L) + it.amount }
        lines.forEach { l ->
            val paidU = payByUnit[l.unitId] ?: 0L
            val bal = l.total - paidU
            val cls = if (bal > 0) "r" else "g"
            sb.append("<tr><td>واحد ").append(Fmt.toFa(l.unitNo)).append("</td><td>")
                .append(Fmt.money(l.total, s?.rialMode ?: false))
                .append("</td><td>").append(if (l.adj != 0L) Fmt.money(l.adj, s?.rialMode ?: false) else "—")
                .append("</td><td class=\"g\">").append(Fmt.money(paidU, s?.rialMode ?: false))
                .append("</td><td class=\"").append(cls).append("\">")
                .append(Fmt.money(bal, s?.rialMode ?: false)).append("</td></tr>")
        }
        sb.append("</table>")
        return shell("گزارش دوره «" + p.title + "» — از " + Fmt.toFa(p.fromJ) + " تا " + Fmt.toFa(p.toJ), sb.toString(), s?.ownerName)
    }

    fun sharePeriodText(
        s: Settings?,
        p: ChargePeriod,
        lines: List<PeriodLine>,
        pays: List<Payment>
    ): String {
        val rial = s?.rialMode ?: false
        val inRange = pays.filter { it.epochDay >= p.fromEpoch && it.epochDay <= p.toEpoch }
        val paid = inRange.sumOf { it.amount }
        val due = lines.sumOf { it.total }
        val sb = StringBuilder()
        sb.append("شارژیار سولوس — گزارش دوره «").append(p.title).append("»\n")
        sb.append("از ").append(Fmt.toFa(p.fromJ)).append(" تا ").append(Fmt.toFa(p.toJ)).append("\n\n")
        lines.forEach { l ->
            val paidU = inRange.filter { it.unitId == l.unitId }.sumOf { it.amount }
            sb.append("واحد ").append(Fmt.toFa(l.unitNo))
                .append(" | سهم: ").append(Fmt.num(l.total))
                .append(" | پرداخت: ").append(Fmt.num(paidU))
                .append(" | مانده: ").append(Fmt.num(l.total - paidU)).append("\n")
        }
        sb.append("\nجمع شارژ: ").append(Fmt.num(due))
            .append("\nجمع وصول‌شده: ").append(Fmt.num(paid))
            .append("\nمانده: ").append(Fmt.num((due - paid).coerceAtLeast(0)))
        if (rial) sb.append(" ریال") else sb.append(" تومان")
        sb.append("\n\nsolosmarket.ir — © حق کپی‌رایت برای تهیه‌کننده این برنامه محفوظ است")
        return sb.toString()
    }

    // ---------------- Unit statement ----------------

    fun unitHtml(
        s: Settings?,
        unit: UnitEntity,
        periods: List<ChargePeriod>,
        cats: List<ExpenseCategory>,
        expList: List<Expense>,
        pays: List<Payment>
    ): String {
        val rial = s?.rialMode ?: false
        val unitPays = pays.filter { it.unitId == unit.id }
        val paidAll = unitPays.sumOf { it.amount }
        val sb = StringBuilder()
        sb.append("<h2>وضعیت دوره‌ها</h2>")
        sb.append("<table><tr><th>دوره</th><th>بازه</th><th>سهم شارژ</th><th>پرداخت دوره</th><th>مانده</th></tr>")
        var dueAll = 0L
        periods.forEach { p ->
            val line = Split.computePeriod(p, PeriodCfg.fromJson(p.configJson), listOf(unit), expList, cats)
                .firstOrNull()
            val due = line?.total ?: 0L
            dueAll += due
            val paidP = unitPays.filter { it.epochDay >= p.fromEpoch && it.epochDay <= p.toEpoch }.sumOf { it.amount }
            val bal = due - paidP
            val cls = if (bal > 0) "r" else "g"
            sb.append("<tr><td>").append(esc(p.title)).append("</td><td>")
                .append(Fmt.toFa(p.fromJ)).append(" تا ").append(Fmt.toFa(p.toJ))
                .append("</td><td>").append(Fmt.money(due, rial))
                .append("</td><td class=\"g\">").append(Fmt.money(paidP, rial))
                .append("</td><td class=\"").append(cls).append("\">").append(Fmt.money(bal, rial)).append("</td></tr>")
        }
        if (unit.initialDebt != 0L) {
            dueAll += unit.initialDebt
            sb.append("<tr><td>بدهی قبلی</td><td>مانده شارژ از قبل شروع ثبت در برنامه</td><td class=\"r\">")
                .append(Fmt.money(unit.initialDebt, rial)).append("</td><td>—</td><td class=\"r\">")
                .append(Fmt.money(unit.initialDebt, rial)).append("</td></tr>")
        }
        sb.append("<tr><th colspan=\"2\">جمع کل</th><th>")
            .append(Fmt.money(dueAll, rial)).append("</th><th class=\"g\">")
            .append(Fmt.money(paidAll, rial)).append("</th><th class=\"")
            .append(if (dueAll - paidAll > 0) "r" else "g").append("\">")
            .append(Fmt.money(dueAll - paidAll, rial)).append("</th></tr>")
        sb.append("</table>")

        sb.append("<h2>تاریخچه پرداخت‌ها</h2>")
        sb.append("<table><tr><th>تاریخ</th><th>روش</th><th>شماره رسید</th><th>مبلغ</th><th>توضیح</th></tr>")
        unitPays.forEach { pm ->
            sb.append("<tr><td>").append(Fmt.toFa(pm.jDate)).append("</td><td>")
                .append(payMethodLabel(pm.method)).append("</td><td>")
                .append(if (pm.receiptNo.isBlank()) "—" else Fmt.toFa(pm.receiptNo)).append("</td><td class=\"g\">")
                .append(Fmt.money(pm.amount, rial)).append("</td><td>")
                .append(esc(pm.note.ifBlank { "—" })).append("</td></tr>")
        }
        sb.append("</table>")
        return shell(
            "صورت‌حساب واحد " + Fmt.toFa(unit.number) +
                    (if (unit.occupantLabel().isNotBlank()) " — " + esc(unit.occupantLabel()) else ""),
            sb.toString(), s?.ownerName
        )
    }

    fun shareUnitText(
        s: Settings?,
        unit: UnitEntity,
        periods: List<ChargePeriod>,
        cats: List<ExpenseCategory>,
        expList: List<Expense>,
        pays: List<Payment>
    ): String {
        val rial = s?.rialMode ?: false
        val unitPays = pays.filter { it.unitId == unit.id }
        var dueAll = 0L
        val sb = StringBuilder()
        sb.append("شارژیار سولوس — صورت‌حساب واحد ").append(Fmt.toFa(unit.number)).append("\n")
        if (unit.occupantLabel().isNotBlank()) sb.append("ساکن: ").append(unit.occupantLabel()).append("\n")
        sb.append("\n")
        periods.forEach { p ->
            val line = Split.computePeriod(p, PeriodCfg.fromJson(p.configJson), listOf(unit), expList, cats).firstOrNull()
            val due = line?.total ?: 0L
            dueAll += due
            val paidP = unitPays.filter { it.epochDay >= p.fromEpoch && it.epochDay <= p.toEpoch }.sumOf { it.amount }
            sb.append("دوره ").append(p.title).append(": سهم ").append(Fmt.num(due))
                .append("، پرداخت ").append(Fmt.num(paidP))
                .append("، مانده ").append(Fmt.num(due - paidP)).append("\n")
        }
        if (unit.initialDebt != 0L) {
            dueAll += unit.initialDebt
            sb.append("بدهی قبلی (مانده از قبل): ").append(Fmt.num(unit.initialDebt)).append("\n")
        }
        val paidAll = unitPays.sumOf { it.amount }
        sb.append("\nجمع سهم: ").append(Fmt.num(dueAll))
            .append("\nجمع پرداخت: ").append(Fmt.num(paidAll))
            .append("\nمانده نهایی: ").append(Fmt.num(dueAll - paidAll))
        if (rial) sb.append(" ریال") else sb.append(" تومان")
        sb.append("\n\nsolosmarket.ir — © حق کپی‌رایت برای تهیه‌کننده این برنامه محفوظ است")
        return sb.toString()
    }

    // ---------------- Full building report ----------------

    fun fullHtml(
        s: Settings?,
        units: List<UnitEntity>,
        cats: List<ExpenseCategory>,
        expList: List<Expense>,
        pays: List<Payment>,
        incomes: List<ir.solosmarket.chargeyar.data.OtherIncome>,
        periods: List<ChargePeriod>,
        fund: Long,
        monthLabel: String,
        monthIncome: Long,
        monthExpense: Long,
        fixedOn: Boolean = false,
        fixedHistory: List<ir.solosmarket.chargeyar.data.FixedCharge> = emptyList()
    ): String {
        val rial = s?.rialMode ?: false
        val sb = StringBuilder()
        sb.append("<h2>اطلاعات ساختمان</h2>")
        sb.append("<table class=\"kv\">")
        sb.append("<tr><td>نام ساختمان:</td><td class=\"b\">").append(esc(s?.buildingName.ifBlankOrDefault())).append("</td></tr>")
        sb.append("<tr><td>مدیر:</td><td>").append(esc(s?.managerName.ifBlankOrDefault())).append("</td></tr>")
        sb.append("<tr><td>تعداد واحدها:</td><td>").append(Fmt.toFa(units.size.toString())).append("</td></tr>")
        sb.append("</table>")

        sb.append("<h2>وضعیت صندوق</h2>")
        sb.append("<table class=\"kv\">")
        sb.append("<tr><td>موجودی صندوق:</td><td class=\"b\">").append(Fmt.money(fund, rial)).append("</td></tr>")
        sb.append("<tr><td>دریافتی ").append(esc(monthLabel)).append(":</td><td class=\"g\">").append(Fmt.money(monthIncome, rial)).append("</td></tr>")
        sb.append("<tr><td>هزینه ").append(esc(monthLabel)).append(":</td><td class=\"r\">").append(Fmt.money(monthExpense, rial)).append("</td></tr>")
        sb.append("</table>")

        sb.append("<h2>جمع هزینه‌ها بر اساس دسته</h2>")
        sb.append("<table><tr><th>دسته</th><th>مبلغ کل</th></tr>")
        cats.forEach { c ->
            val amount = expList.filter { it.categoryId == c.id }.sumOf { it.amount }
            if (amount > 0) {
                sb.append("<tr><td>").append(esc(c.name)).append("</td><td class=\"b\">")
                    .append(Fmt.money(amount, rial)).append("</td></tr>")
            }
        }
        sb.append("</table>")

        sb.append("<h2>بدهی/بستانکاری واحدها</h2>")
        sb.append("<table><tr><th>واحد</th><th>ساکن / مالک</th><th>وضعیت</th></tr>")
        val debt = Split.overallDebt(
            periods, units, expList, cats, pays,
            fixedOn, fixedHistory
        )
        units.forEach { u ->
            val d = debt[u.id] ?: 0L
            val status = if (d > 0) "<span class=\"r\">بدهکار: " + Fmt.money(d, rial) + "</span>"
            else if (d < 0) "<span class=\"g\">بستانکار: " + Fmt.money(-d, rial) + "</span>"
            else "تسویه‌شده"
            sb.append("<tr><td>واحد ").append(Fmt.toFa(u.number)).append("</td><td>")
                .append(esc(u.occupantLabel().ifBlankOrDefault())).append("</td><td>").append(status).append("</td></tr>")
        }
        sb.append("</table>")
        return shell("گزارش کامل ساختمان", sb.toString(), s?.ownerName)
    }

    private fun String?.ifBlankOrDefault(): String = if (this.isNullOrBlank()) "—" else this
}
