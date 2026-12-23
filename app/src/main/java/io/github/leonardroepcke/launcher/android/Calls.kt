package io.github.leonardroepcke.launcher.android

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import io.github.leonardroepcke.launcher.core.CallTarget
import io.github.leonardroepcke.launcher.core.ContactNumber
import io.github.leonardroepcke.launcher.core.Line
import io.github.leonardroepcke.launcher.core.callMessage
import io.github.leonardroepcke.launcher.core.callNotFound
import io.github.leonardroepcke.launcher.core.contactNames
import io.github.leonardroepcke.launcher.core.error
import io.github.leonardroepcke.launcher.core.findCallTarget
import io.github.leonardroepcke.launcher.core.isPhoneNumber
import io.github.leonardroepcke.launcher.core.output

val callPermissions = arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)

fun isGranted(context: Context, permission: String): Boolean =
    context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

fun placeCall(context: Context, query: String): Line? {
    val number = query.trim()
    if (isPhoneNumber(number)) return startCall(context, CallTarget(number, number))
    if (!isGranted(context, Manifest.permission.READ_CONTACTS)) return null
    val target = findCallTarget(query, loadContactNumbers(context)) ?: return error(callNotFound(query))
    return startCall(context, target)
}

fun loadContactNames(context: Context): List<String>? {
    if (!isGranted(context, Manifest.permission.READ_CONTACTS)) return null
    return contactNames(loadContactNumbers(context))
}

private fun loadContactNumbers(context: Context): List<ContactNumber> {
    val projection = arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.IS_SUPER_PRIMARY, Phone.IS_PRIMARY)
    val cursor = runCatching { context.contentResolver.query(Phone.CONTENT_URI, projection, null, null, null) }
        .getOrNull() ?: return emptyList()
    return cursor.use {
        generateSequence { if (it.moveToNext()) it else null }
            .mapNotNull { row ->
                val name = row.getString(0) ?: return@mapNotNull null
                val number = row.getString(1) ?: return@mapNotNull null
                ContactNumber(name, number, primary = row.getInt(2) != 0 || row.getInt(3) != 0)
            }
            .toList()
    }
}

private fun startCall(context: Context, target: CallTarget): Line {
    val uri = Uri.fromParts("tel", target.number, null)
    val direct = isGranted(context, Manifest.permission.CALL_PHONE)
    if (direct && launch(context, Intent(Intent.ACTION_CALL, uri))) return output(callMessage(target, direct = true))
    if (launch(context, Intent(Intent.ACTION_DIAL, uri))) return output(callMessage(target, direct = false))
    return error("call: no phone app")
}

private fun launch(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (failure: ActivityNotFoundException) {
    false
} catch (failure: SecurityException) {
    false
}
