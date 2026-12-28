package ir.solosmarket.chargeyar.util

import android.content.Context
import android.provider.ContactsContract

/** خواندن مخاطبین گوشی برای واردکردن سریع شماره تلفن واحدها */
object Contacts {

    data class Contact(val name: String, val phone: String)

    /** همه مخاطبینی که شماره تلفن دارند، مرتب بر اساس نام */
    fun load(ctx: Context): List<Contact> {
        val out = mutableListOf<Contact>()
        val seen = HashSet<String>()
        try {
            val cr = ctx.contentResolver
            cr.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )?.use { c ->
                val ni = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val pi = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (c.moveToNext()) {
                    val name = c.getString(ni)?.trim() ?: ""
                    val phone = c.getString(pi)?.trim() ?: ""
                    if (phone.isNotBlank() && seen.add(phone)) out.add(Contact(name, phone))
                    if (out.size >= 500) break
                }
            }
        } catch (e: SecurityException) {
            return emptyList()
        } catch (e: Exception) {
            return emptyList()
        }
        return out
    }
}
