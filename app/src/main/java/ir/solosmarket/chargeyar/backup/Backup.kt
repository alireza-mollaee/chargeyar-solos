package ir.solosmarket.chargeyar.backup

import android.content.Context
import android.net.Uri
import ir.solosmarket.chargeyar.data.AppDatabase
import ir.solosmarket.chargeyar.data.BankAccount
import ir.solosmarket.chargeyar.data.BankTx
import ir.solosmarket.chargeyar.data.BankTxKind
import ir.solosmarket.chargeyar.data.BankTxSource
import ir.solosmarket.chargeyar.data.BaseType
import ir.solosmarket.chargeyar.data.CalendarEvent
import ir.solosmarket.chargeyar.data.ChargePeriod
import ir.solosmarket.chargeyar.data.EventType
import ir.solosmarket.chargeyar.data.Expense
import ir.solosmarket.chargeyar.data.ExpenseCategory
import ir.solosmarket.chargeyar.data.FixedCharge
import ir.solosmarket.chargeyar.data.InsurancePolicy
import ir.solosmarket.chargeyar.data.OtherIncome
import ir.solosmarket.chargeyar.data.OccupantType
import ir.solosmarket.chargeyar.data.Payment
import ir.solosmarket.chargeyar.data.PayMethod
import ir.solosmarket.chargeyar.data.Settings
import ir.solosmarket.chargeyar.data.SplitMethod
import ir.solosmarket.chargeyar.data.UnitEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object Backup {

    suspend fun export(ctx: Context, db: AppDatabase, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject()
            root.put("app", "chargeyar-solos")
            root.put("v", 2)

            val st = db.settingsDao().getOnce()
            root.put("settings", JSONArray().put(settingsJson(st ?: Settings(id = 1))))
            val ins = db.insDao().getOnce()
            root.put("insurance", JSONArray().put(insJson(ins ?: InsurancePolicy(id = 1))))

            root.put("units", JSONArray().apply { db.unitDao().listOnce().forEach { put(unitJson(it)) } })
            root.put("categories", JSONArray().apply { db.catDao().listOnce().forEach { put(catJson(it)) } })
            root.put("expenses", JSONArray().apply { db.expenseDao().listAll().forEach { put(expJson(it)) } })
            root.put("payments", JSONArray().apply { db.payDao().listOnce().forEach { put(payJson(it)) } })
            root.put("incomes", JSONArray().apply { db.incomeDao().listOnce().forEach { put(incJson(it)) } })
            root.put("periods", JSONArray().apply { db.periodDao().listOnce().forEach { put(perJson(it)) } })
            root.put("bankAccount", JSONArray().put(bankJson(db.bankDao().getOnce() ?: BankAccount(id = 1))))
            root.put("bankTxs", JSONArray().apply { db.bankDao().txsOnce().forEach { put(bankTxJson(it)) } })
            root.put("events", JSONArray().apply { db.eventDao().listOnce().forEach { put(eventJson(it)) } })
            root.put("fixedCharges", JSONArray().apply { db.fixedDao().listOnce().forEach { put(fixedJson(it)) } })

            val os = ctx.contentResolver.openOutputStream(uri)
            if (os == null) {
                false
            } else {
                os.use { it.write(root.toString().toByteArray(Charsets.UTF_8)); it.flush() }
                true
            }
        } catch (e: Exception) {
            false
        }
    }

    suspend fun import(ctx: Context, db: AppDatabase, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val input = ctx.contentResolver.openInputStream(uri)
            if (input == null) {
                false
            } else {
                val text = input.use { it.readBytes().toString(Charsets.UTF_8) }
                importText(db, text)
            }
        } catch (e: Exception) {
            false
        }
    }

    private suspend fun importText(db: AppDatabase, text: String): Boolean {
        return try {
            val root = JSONObject(text)
            if (root.optString("app") != "chargeyar-solos") return false

            db.expenseDao().deleteAll()
            db.payDao().deleteAll()
            db.incomeDao().deleteAll()
            db.periodDao().deleteAll()
            db.unitDao().deleteAll()
            db.catDao().deleteAll()
            db.eventDao().deleteAll()
            db.bankDao().deleteAllTxs()
            db.fixedDao().deleteAll()

            val sArr = root.optJSONArray("settings")
            if (sArr != null && sArr.length() > 0) db.settingsDao().upsert(settingsFrom(sArr.getJSONObject(0)))
            val iArr = root.optJSONArray("insurance")
            if (iArr != null && iArr.length() > 0) db.insDao().upsert(insFrom(iArr.getJSONObject(0)))

            val units = mutableListOf<UnitEntity>()
            root.optJSONArray("units")?.let { arr ->
                for (i in 0 until arr.length()) units.add(unitFrom(arr.getJSONObject(i)))
            }
            if (units.isNotEmpty()) db.unitDao().insertAll(units)

            val cats = mutableListOf<ExpenseCategory>()
            root.optJSONArray("categories")?.let { arr ->
                for (i in 0 until arr.length()) cats.add(catFrom(arr.getJSONObject(i)))
            }
            if (cats.isNotEmpty()) db.catDao().insertAll(cats)

            val exps = mutableListOf<Expense>()
            root.optJSONArray("expenses")?.let { arr ->
                for (i in 0 until arr.length()) exps.add(expFrom(arr.getJSONObject(i)))
            }
            if (exps.isNotEmpty()) db.expenseDao().insertAll(exps)

            val pays = mutableListOf<Payment>()
            root.optJSONArray("payments")?.let { arr ->
                for (i in 0 until arr.length()) pays.add(payFrom(arr.getJSONObject(i)))
            }
            if (pays.isNotEmpty()) db.payDao().insertAll(pays)

            val incs = mutableListOf<OtherIncome>()
            root.optJSONArray("incomes")?.let { arr ->
                for (i in 0 until arr.length()) incs.add(incFrom(arr.getJSONObject(i)))
            }
            if (incs.isNotEmpty()) db.incomeDao().insertAll(incs)

            val pers = mutableListOf<ChargePeriod>()
            root.optJSONArray("periods")?.let { arr ->
                for (i in 0 until arr.length()) pers.add(perFrom(arr.getJSONObject(i)))
            }
            if (pers.isNotEmpty()) db.periodDao().insertAll(pers)

            root.optJSONArray("bankAccount")?.let { arr ->
                if (arr.length() > 0) db.bankDao().upsert(bankFrom(arr.getJSONObject(0)))
            }
            val btxs = mutableListOf<BankTx>()
            root.optJSONArray("bankTxs")?.let { arr ->
                for (i in 0 until arr.length()) btxs.add(bankTxFrom(arr.getJSONObject(i)))
            }
            btxs.forEach { db.bankDao().insertTx(it) }

            val evts = mutableListOf<CalendarEvent>()
            root.optJSONArray("events")?.let { arr ->
                for (i in 0 until arr.length()) evts.add(eventFrom(arr.getJSONObject(i)))
            }
            if (evts.isNotEmpty()) db.eventDao().insertAll(evts)

            root.optJSONArray("fixedCharges")?.let { arr ->
                for (i in 0 until arr.length()) db.fixedDao().upsert(fixedFrom(arr.getJSONObject(i)))
            }

            true
        } catch (e: Exception) {
            false
        }
    }

    // ---------- entity <-> json ----------
    private fun unitJson(u: UnitEntity) = JSONObject()
        .put("id", u.id).put("number", u.number).put("floor", u.floor)
        .put("owner", u.ownerName).put("phone", u.phone).put("area", u.area)
        .put("residents", u.residents).put("parking", u.parking)
        .put("storage", u.storage).put("notes", u.notes)
        .put("occupantType", u.occupantType.name)
        .put("tenantName", u.tenantName).put("ownerPhone", u.ownerPhone)
        .put("initialDebt", u.initialDebt)

    private fun unitFrom(o: JSONObject) = UnitEntity(
        id = o.optLong("id", 0), number = o.optString("number", ""),
        floor = o.optString("floor", ""), ownerName = o.optString("owner", ""),
        phone = o.optString("phone", ""), area = o.optDouble("area", 0.0),
        residents = o.optInt("residents", 1), parking = o.optInt("parking", 0),
        storage = o.optInt("storage", 0), notes = o.optString("notes", ""),
        occupantType = safeEnum(o.optString("occupantType", "OWNER"), OccupantType.OWNER),
        tenantName = o.optString("tenantName", ""),
        ownerPhone = o.optString("ownerPhone", ""),
        initialDebt = o.optLong("initialDebt", 0)
    )

    private fun catJson(c: ExpenseCategory) = JSONObject()
        .put("id", c.id).put("name", c.name).put("color", c.colorIndex)
        .put("method", c.method.name).put("builtin", c.builtin)

    private fun catFrom(o: JSONObject) = ExpenseCategory(
        id = o.optLong("id", 0), name = o.optString("name", ""),
        colorIndex = o.optInt("color", 0),
        method = safeEnum(o.optString("method", "UNIT"), SplitMethod.UNIT),
        builtin = o.optBoolean("builtin", false)
    )

    private fun expJson(e: Expense) = JSONObject()
        .put("id", e.id).put("catId", e.categoryId).put("title", e.title)
        .put("amount", e.amount).put("epoch", e.epochDay).put("jDate", e.jDate)
        .put("desc", e.description)
        .put("mo", e.methodOverride?.name ?: "")
        .put("receipt", e.receiptPath ?: "")
        .put("receiptNo", e.receiptNo ?: "")
        .put("createdAt", e.createdAt)

    private fun expFrom(o: JSONObject) = Expense(
        id = o.optLong("id", 0), categoryId = o.optLong("catId", 0),
        title = o.optString("title", ""), amount = o.optLong("amount", 0),
        epochDay = o.optLong("epoch", 0), jDate = o.optString("jDate", ""),
        description = o.optString("desc", ""),
        methodOverride = if (o.optString("mo").isBlank()) null
        else safeEnum(o.optString("mo"), SplitMethod.UNIT),
        receiptPath = if (o.optString("receipt").isBlank()) null else o.optString("receipt"),
        receiptNo = o.optString("receiptNo", ""),
        createdAt = o.optLong("createdAt", 0)
    )

    private fun payJson(p: Payment) = JSONObject()
        .put("id", p.id).put("unitId", p.unitId).put("amount", p.amount)
        .put("epoch", p.epochDay).put("jDate", p.jDate).put("method", p.method.name)
        .put("receiptNo", p.receiptNo ?: "")
        .put("receipt", p.receiptPath ?: "")
        .put("note", p.note).put("createdAt", p.createdAt)

    private fun payFrom(o: JSONObject) = Payment(
        id = o.optLong("id", 0), unitId = o.optLong("unitId", 0),
        amount = o.optLong("amount", 0), epochDay = o.optLong("epoch", 0),
        jDate = o.optString("jDate", ""),
        method = safeEnum(o.optString("method", "CASH"), PayMethod.CASH),
        receiptNo = o.optString("receiptNo", ""),
        note = o.optString("note", ""), createdAt = o.optLong("createdAt", 0),
        receiptPath = if (o.optString("receipt").isBlank()) null else o.optString("receipt")
    )

    private fun incJson(i: OtherIncome) = JSONObject()
        .put("id", i.id).put("title", i.title).put("amount", i.amount)
        .put("epoch", i.epochDay).put("jDate", i.jDate).put("note", i.note)

    private fun incFrom(o: JSONObject) = OtherIncome(
        id = o.optLong("id", 0), title = o.optString("title", ""),
        amount = o.optLong("amount", 0), epochDay = o.optLong("epoch", 0),
        jDate = o.optString("jDate", ""), note = o.optString("note", "")
    )

    private fun perJson(p: ChargePeriod) = JSONObject()
        .put("id", p.id).put("title", p.title).put("fromEpoch", p.fromEpoch)
        .put("toEpoch", p.toEpoch).put("fromJ", p.fromJ).put("toJ", p.toJ)
        .put("config", p.configJson).put("createdAt", p.createdAt)

    private fun perFrom(o: JSONObject) = ChargePeriod(
        id = o.optLong("id", 0), title = o.optString("title", ""),
        fromEpoch = o.optLong("fromEpoch", 0), toEpoch = o.optLong("toEpoch", 0),
        fromJ = o.optString("fromJ", ""), toJ = o.optString("toJ", ""),
        configJson = o.optString("config", "{}"), createdAt = o.optLong("createdAt", 0)
    )

    private fun settingsJson(s: Settings) = JSONObject()
        .put("id", s.id).put("buildingName", s.buildingName).put("address", s.address)
        .put("managerName", s.managerName).put("phone", s.phone)
        .put("ownerName", s.ownerName).put("rialMode", s.rialMode)
        .put("startBalance", s.startBalance).put("remindOn", s.remindOn)
        .put("remindDay", s.remindDay)

    private fun settingsFrom(o: JSONObject) = Settings(
        id = 1,
        buildingName = o.optString("buildingName", ""),
        address = o.optString("address", ""),
        managerName = o.optString("managerName", ""),
        phone = o.optString("phone", ""),
        ownerName = o.optString("ownerName", ""),
        rialMode = o.optBoolean("rialMode", false),
        startBalance = o.optLong("startBalance", 0),
        remindOn = o.optBoolean("remindOn", true),
        remindDay = o.optInt("remindDay", 1)
    )

    private fun insJson(p: InsurancePolicy) = JSONObject()
        .put("company", p.company).put("policyNo", p.policyNo)
        .put("fromJ", p.fromJ).put("toJ", p.toJ)
        .put("premium", p.premium).put("note", p.note)

    private fun insFrom(o: JSONObject) = InsurancePolicy(
        id = 1,
        company = o.optString("company", ""),
        policyNo = o.optString("policyNo", ""),
        fromJ = o.optString("fromJ", ""),
        toJ = o.optString("toJ", ""),
        premium = o.optLong("premium", 0),
        note = o.optString("note", "")
    )

    private fun bankJson(a: BankAccount) = JSONObject()
        .put("bankName", a.bankName).put("branch", a.branch)
        .put("accountNo", a.accountNo).put("cardNo", a.cardNo)
        .put("sheba", a.sheba).put("holder", a.holder)
        .put("startBalance", a.startBalance).put("note", a.note)

    private fun bankFrom(o: JSONObject) = BankAccount(
        id = 1,
        bankName = o.optString("bankName", ""), branch = o.optString("branch", ""),
        accountNo = o.optString("accountNo", ""), cardNo = o.optString("cardNo", ""),
        sheba = o.optString("sheba", ""), holder = o.optString("holder", ""),
        startBalance = o.optLong("startBalance", 0), note = o.optString("note", "")
    )

    private fun bankTxJson(t: BankTx) = JSONObject()
        .put("id", t.id).put("epoch", t.epochDay).put("jDate", t.jDate)
        .put("kind", t.kind.name).put("source", t.source.name)
        .put("refId", t.refId).put("title", t.title).put("amount", t.amount)
        .put("note", t.note).put("createdAt", t.createdAt)

    private fun bankTxFrom(o: JSONObject) = BankTx(
        id = o.optLong("id", 0), epochDay = o.optLong("epoch", 0),
        jDate = o.optString("jDate", ""),
        kind = safeEnum(o.optString("kind", "DEPOSIT"), BankTxKind.DEPOSIT),
        source = safeEnum(o.optString("source", "MANUAL"), BankTxSource.MANUAL),
        refId = o.optLong("refId", 0), title = o.optString("title", ""),
        amount = o.optLong("amount", 0), note = o.optString("note", ""),
        createdAt = o.optLong("createdAt", 0)
    )

    private fun eventJson(e: CalendarEvent) = JSONObject()
        .put("id", e.id).put("epoch", e.epochDay).put("jDate", e.jDate)
        .put("type", e.type.name).put("refId", e.refId)
        .put("unitId", e.unitId ?: 0).put("title", e.title)
        .put("amount", e.amount).put("note", e.note).put("createdAt", e.createdAt)

    private fun eventFrom(o: JSONObject) = CalendarEvent(
        id = o.optLong("id", 0), epochDay = o.optLong("epoch", 0),
        jDate = o.optString("jDate", ""),
        type = safeEnum(o.optString("type", "NOTE"), EventType.NOTE),
        refId = o.optLong("refId", 0),
        unitId = if (o.optLong("unitId", 0) == 0L) null else o.optLong("unitId", 0),
        title = o.optString("title", ""), amount = o.optLong("amount", 0),
        note = o.optString("note", ""), createdAt = o.optLong("createdAt", 0)
    )

    private fun fixedJson(f: FixedCharge) = JSONObject()
        .put("id", f.id).put("fromYm", f.fromYm).put("amount", f.amount)
        .put("note", f.note).put("createdAt", f.createdAt)

    private fun fixedFrom(o: JSONObject) = FixedCharge(
        id = o.optLong("id", 0), fromYm = o.optInt("fromYm", 0),
        amount = o.optLong("amount", 0), note = o.optString("note", ""),
        createdAt = o.optLong("createdAt", 0)
    )

    private inline fun <reified T : Enum<T>> safeEnum(name: String, def: T): T =
        try { enumValueOf<T>(name) } catch (e: Exception) { def }
}
