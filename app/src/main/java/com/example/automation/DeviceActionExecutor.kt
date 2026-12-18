package com.example.automation

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import com.example.data.model.AppFunctionInfo
import com.example.data.repository.TanjidRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "DeviceActionExecutor"

data class ActionExecutionResult(
    val success: Boolean,
    val actionName: String,
    val message: String,
)

class DeviceActionExecutor(
    private val context: Context,
    private val repository: TanjidRepository,
) {
    val registeredFunctions: List<AppFunctionInfo> = listOf(
        AppFunctionInfo(
            id = "sendWhatsAppMessage",
            name = "Send WhatsApp Message",
            description = "Opens WhatsApp with a pre-filled message for a contact or phone number.",
            sampleCommand = "Send a WhatsApp message to Rahim saying I will arrive at 6 PM",
        ),
        AppFunctionInfo(
            id = "setAlarm",
            name = "Set Device Alarm",
            description = "Creates a system alarm on the device for a specific hour, minute, and label.",
            sampleCommand = "Set an alarm for 7 AM labeled Morning Briefing",
        ),
        AppFunctionInfo(
            id = "openCamera",
            name = "Open Camera",
            description = "Opens the Android camera app or activates Tanjid AI vision.",
            sampleCommand = "Open the camera",
        ),
        AppFunctionInfo(
            id = "openApp",
            name = "Launch System App",
            description = "Launches installed apps like Settings, Clock, Calendar, Maps, or Browser.",
            sampleCommand = "Open Settings",
        ),
        AppFunctionInfo(
            id = "createTask",
            name = "Create HUD Task",
            description = "Adds a new task to Today Tasks in Cloud Firestore.",
            sampleCommand = "Add a high priority task to review launch telemetry",
        ),
        AppFunctionInfo(
            id = "saveMemory",
            name = "Store Neural Memory",
            description = "Saves a persistent personal preference or fact in Cloud Firestore.",
            sampleCommand = "Remember that I speak Bengali and English",
        ),
    )

    suspend fun sendWhatsAppMessage(
        recipient: String,
        message: String,
    ): ActionExecutionResult = withContext(Dispatchers.Main) {
        val cleanRecipient = recipient.trim()
        val cleanMessage = message.trim()
        if (cleanRecipient.isEmpty() || cleanMessage.isEmpty()) {
            return@withContext ActionExecutionResult(
                success = false,
                actionName = "sendWhatsAppMessage",
                message = "Both recipient and message text are required.",
            )
        }

        val digitsOnly = cleanRecipient.filter { it.isDigit() || it == '+' }
        val pm = context.packageManager
        val whatsAppPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            isPackageInstalled(pm, pkg)
        }

        return@withContext try {
            if (digitsOnly.length >= 7) {
                val cleanPhone = digitsOnly.removePrefix("+")
                val uri = Uri.parse("https://api.whatsapp.com/send?phone=$cleanPhone&text=${Uri.encode(cleanMessage)}")
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    if (whatsAppPackage != null) setPackage(whatsAppPackage)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                ActionExecutionResult(
                    success = true,
                    actionName = "sendWhatsAppMessage",
                    message = "Opened WhatsApp chat for $cleanRecipient with message ready.",
                )
            } else if (whatsAppPackage != null) {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage(whatsAppPackage)
                    putExtra(Intent.EXTRA_TEXT, cleanMessage)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(sendIntent)
                ActionExecutionResult(
                    success = true,
                    actionName = "sendWhatsAppMessage",
                    message = "Opened WhatsApp contact picker for $cleanRecipient with message ready.",
                )
            } else {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "$cleanRecipient: $cleanMessage")
                }
                val chooser = Intent.createChooser(shareIntent, "Send message to $cleanRecipient").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                ActionExecutionResult(
                    success = true,
                    actionName = "sendWhatsAppMessage",
                    message = "WhatsApp is not installed; opened system share sheet for $cleanRecipient.",
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch WhatsApp", e)
            ActionExecutionResult(
                success = false,
                actionName = "sendWhatsAppMessage",
                message = e.localizedMessage ?: "Unable to launch messaging app.",
            )
        }
    }

    suspend fun setAlarm(
        hour: Int,
        minute: Int,
        label: String?,
    ): ActionExecutionResult = withContext(Dispatchers.Main) {
        if (hour !in 0..23 || minute !in 0..59) {
            return@withContext ActionExecutionResult(
                success = false,
                actionName = "setAlarm",
                message = "Invalid alarm time ($hour:$minute). Hour must be 0-23 and minute 0-59.",
            )
        }
        val cleanLabel = label?.trim()?.takeIf { it.isNotEmpty() } ?: "Tanjid AI Alarm"
        return@withContext try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, cleanLabel)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                val formatted = String.format("%02d:%02d", hour, minute)
                ActionExecutionResult(
                    success = true,
                    actionName = "setAlarm",
                    message = "Alarm configured for $formatted ($cleanLabel).",
                )
            } else {
                ActionExecutionResult(
                    success = false,
                    actionName = "setAlarm",
                    message = "No compatible Clock app found to set alarm.",
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set alarm", e)
            ActionExecutionResult(
                success = false,
                actionName = "setAlarm",
                message = e.localizedMessage ?: "Failed to open alarm clock.",
            )
        }
    }

    suspend fun openCamera(): ActionExecutionResult = withContext(Dispatchers.Main) {
        return@withContext try {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                ActionExecutionResult(
                    success = true,
                    actionName = "openCamera",
                    message = "Launched device camera.",
                )
            } else {
                ActionExecutionResult(
                    success = false,
                    actionName = "openCamera",
                    message = "No external camera app resolved; use LIVE CAMERA in Tanjid HUD.",
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open camera", e)
            ActionExecutionResult(
                success = false,
                actionName = "openCamera",
                message = e.localizedMessage ?: "Failed to open camera.",
            )
        }
    }

    suspend fun openApp(appName: String): ActionExecutionResult = withContext(Dispatchers.Main) {
        val normalized = appName.trim().lowercase()
        return@withContext try {
            val intent: Intent? = when {
                "setting" in normalized -> Intent(Settings.ACTION_SETTINGS)
                "clock" in normalized || "alarm" in normalized -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
                "camera" in normalized -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                "whatsapp" in normalized -> context.packageManager.getLaunchIntentForPackage("com.whatsapp")
                "chrome" in normalized || "browser" in normalized ->
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
                "map" in normalized ->
                    Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
                "dial" in normalized || "phone" in normalized -> Intent(Intent.ACTION_DIAL)
                else -> {
                    val pm = context.packageManager
                    val packages = pm.getInstalledApplications(0)
                    val matched = packages.firstOrNull { appInfo ->
                        pm.getApplicationLabel(appInfo).toString().lowercase().contains(normalized)
                    }
                    matched?.let { pm.getLaunchIntentForPackage(it.packageName) }
                }
            }
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                ActionExecutionResult(
                    success = true,
                    actionName = "openApp",
                    message = "Opened $appName.",
                )
            } else {
                ActionExecutionResult(
                    success = false,
                    actionName = "openApp",
                    message = "Could not find an installed app matching '$appName'.",
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open app $appName", e)
            ActionExecutionResult(
                success = false,
                actionName = "openApp",
                message = e.localizedMessage ?: "Failed to launch $appName.",
            )
        }
    }

    suspend fun createTask(
        title: String,
        priority: String = "NORMAL",
        dueLabel: String? = null,
    ): ActionExecutionResult {
        val uid = Firebase.auth.currentUser?.uid
            ?: return ActionExecutionResult(
                success = false,
                actionName = "createTask",
                message = "User is not signed in; cannot persist task.",
            )
        val cleanPriority = priority.uppercase().let {
            if (it in listOf("HIGH", "NORMAL", "LOW")) it else "NORMAL"
        }
        val result = repository.addTask(
            userId = uid,
            title = title,
            priority = cleanPriority,
            dueLabel = dueLabel,
        )
        return if (result.isSuccess) {
            ActionExecutionResult(
                success = true,
                actionName = "createTask",
                message = "Added task: $title",
            )
        } else {
            ActionExecutionResult(
                success = false,
                actionName = "createTask",
                message = result.exceptionOrNull()?.localizedMessage ?: "Failed to save task.",
            )
        }
    }

    suspend fun saveMemory(
        fact: String,
        category: String = "PREFERENCE",
        source: String = "VOICE",
    ): ActionExecutionResult {
        val uid = Firebase.auth.currentUser?.uid
            ?: return ActionExecutionResult(
                success = false,
                actionName = "saveMemory",
                message = "User is not signed in; cannot save memory.",
            )
        val cleanCategory = category.uppercase().let {
            if (it in listOf("PREFERENCE", "PERSONAL", "WORK", "CONTEXT")) it else "PREFERENCE"
        }
        val result = repository.addMemory(
            userId = uid,
            fact = fact,
            category = cleanCategory,
            source = source,
        )
        return if (result.isSuccess) {
            ActionExecutionResult(
                success = true,
                actionName = "saveMemory",
                message = "Stored memory: $fact",
            )
        } else {
            ActionExecutionResult(
                success = false,
                actionName = "saveMemory",
                message = result.exceptionOrNull()?.localizedMessage ?: "Failed to save memory.",
            )
        }
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return try {
            pm.getPackageInfo(packageName, 0)
            true
        } catch (_: Exception) {
            false
        }
    }
}
