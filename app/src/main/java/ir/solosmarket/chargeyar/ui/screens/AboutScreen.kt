package ir.solosmarket.chargeyar.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.util.Fmt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(nav: NavController) {
    val items = listOf(
        Triple("calendar", "تقویم وقایع", Icons.Filled.CalendarMonth) to "پرداخت‌ها، قبض‌ها، تعمیرات و یادداشت هر روز",
        Triple("bank", "حساب بانکی", Icons.Filled.AccountBalance) to "مشخصات حساب و گردش واریز و برداشت",
        Triple("payments", "پرداخت‌ها", Icons.Filled.Savings) to "ثبت و ویرایش پرداخت هر واحد",
        Triple("fund", "صندوق", Icons.Filled.Savings) to "موجودی و تراکنش‌های صندوق",
        Triple("basics", "هزینه‌های اساسی", Icons.Filled.Handyman) to "هزینه‌های پایه ساختمان خارج از شارژ واحدها، با وضعیت پرداخت و فیش",
        Triple("categories", "دسته‌بندی هزینه‌ها", Icons.Filled.Category) to "دسته‌های پیش‌فرض و دسته دلخواه",
        Triple("insurance", "بیمه", Icons.Filled.Security) to "مشخصات بیمه‌نامه و هزینه‌های بیمه",
        Triple("reports", "گزارش‌ها و چاپ", Icons.Filled.Print) to "صورت‌حساب واحد، خلاصه دوره و گزارش کامل",
        Triple("settings", "تنظیمات", Icons.Filled.Settings) to "اطلاعات ساختمان، پشتیبان‌گیری و یادآوری",
        Triple("about", "درباره برنامه", Icons.Filled.Info) to "نسخه، سازنده و کپی‌رایت"
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(
            "بیشتر",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        items.forEach { (item, sub) ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                onClick = { nav.navigate(item.first) }
            ) {
                androidx.compose.foundation.layout.Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(item.third, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
                    androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                        Text(item.second, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsState()
    val ctx = LocalContext.current
    val rial = LocalRial.current

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Filled.Home,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "شارژیار سولوس",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "مدیریت شارژ و صندوق ساختمان و آپارتمان",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "نسخه " + Fmt.toFa("1.4.0"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(16.dp))

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "امکانات برنامه",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                listOf(
                    "قفل برنامه با گذرواژه یا اثر انگشت و چهره",
                    "حالت شارژ ثابت ماهانه یا متغیر بر اساس هزینه‌ها",
                    "ساخت خودکار دوره شارژ ماهانه و هزینه‌های دائمی",
                    "هزینه‌های اساسی ساختمان با فیش و تصویر پرداخت",
                    "حساب بانکی ساختمان با گردش کامل واریز/برداشت",
                    "تقویم وقایع: پرداخت، قبض، تعمیر و اقساط هر روز",
                    "دکمهٔ پرداخت سریع برای هر واحد در صفحهٔ واحدها",
                    "شمارهٔ رسید پرداخت و شمارهٔ قبض در همهٔ اسناد",
                    "محاسبه شارژ به روش نفراتی، واحدی، متراژی و ترکیبی",
                    "دسته‌بندی کامل هزینه‌ها با امکان افزودن دسته دلخواه",
                    "پیوست و چاپ رسید هزینه‌ها و پرداخت‌ها",
                    "صندوق با موجودی لحظه‌ای و تراکنش‌ها",
                    "گزارش بدهی/بستانکاری هر واحد با تفکیک شفاف و چاپ آن",
                    "داشبورد مدیر با نمودار ۶ ماه اخیر",
                    "یادآوری ماهانه پرداخت و پشتیبان‌گیری فایل",
                    "وارد کردن شماره تماس واحد از دفترچه تلفن گوشی",
                    "تعیین هدف هر پرداخت: شارژ، قبض‌ها، هزینه‌های اساسی یا دسته‌بندی",
                    "دریافت هزینه هر دسته از مالک یا مستأجر",
                    "تقویم شمسی و واحد پول " + if (rial) "ریال" else "تومان"
                ).forEach {
                    Text("• " + it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "کپی‌رایت",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "حق کپی‌رایت برای تهیه‌کننده این برنامه محفوظ است.",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!settings?.ownerName.isNullOrBlank()) {
                    Text(
                        "دارنده برنامه: " + settings?.ownerName,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://solosmarket.ir")))
                    } catch (e: Exception) {
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = null)
                    Text("solosmarket.ir")
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "سازنده: solosmarket.ir | پشتیبانی و سفارش نسخه‌های جدید در سایت",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
