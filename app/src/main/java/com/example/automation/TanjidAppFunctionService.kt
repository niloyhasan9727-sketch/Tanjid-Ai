package com.example.automation

import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionSerializable
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import com.example.TanjidApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Parameters for sending a WhatsApp message to a contact or phone number. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class SendWhatsAppParams(
    /** Display name or international phone number of the recipient. */
    val recipient: String,
    /** Text message body to compose in WhatsApp. */
    val message: String,
)

/** Parameters for setting an alarm on the device clock. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class SetAlarmParams(
    /** Hour of the day in 24-hour format (0 to 23). */
    val hour: Int,
    /** Minute of the hour (0 to 59). */
    val minute: Int,
    /** Optional descriptive label for the alarm. */
    val label: String?,
)

/** Parameters for creating a daily task in Tanjid AI. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class CreateHudTaskParams(
    /** Short title describing the task. */
    val title: String,
    /** Optional priority: HIGH, NORMAL, or LOW. */
    val priority: String?,
)

/** Parameters for saving a personal fact or preference into Tanjid AI memory. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class SaveMemoryParams(
    /** The user fact or preference to remember. */
    val fact: String,
    /** Optional category: PREFERENCE, PERSONAL, WORK, or CONTEXT. */
    val category: String?,
)

/** Outcome returned by Tanjid AI device automation AppFunctions. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class AutomationOutcome(
    /** Whether the action completed successfully. */
    val success: Boolean,
    /** Human-readable status message describing the action result. */
    val statusMessage: String,
)

@RequiresApi(36)
@AppFunctionServiceEntryPoint(
    serviceName = "TanjidAppFunctionService",
    appFunctionXmlFileName = "tanjid_app_function_service",
)
abstract class BaseTanjidAppFunctionService : AppFunctionService() {

    private val executor: DeviceActionExecutor by lazy {
        (applicationContext as TanjidApplication).appContainer.deviceActionExecutor
    }

    /**
     * Composes and opens a WhatsApp message to the specified contact or phone number.
     *
     * @param params Recipient name/phone and message text.
     * @return Execution status of launching WhatsApp.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun sendWhatsAppMessage(
        params: SendWhatsAppParams,
    ): AutomationOutcome = withContext(Dispatchers.IO) {
        if (params.recipient.isBlank() || params.message.isBlank()) {
            throw AppFunctionInvalidArgumentException("Recipient and message must not be blank.")
        }
        val result = executor.sendWhatsAppMessage(params.recipient, params.message)
        AutomationOutcome(success = result.success, statusMessage = result.message)
    }

    /**
     * Sets an alarm on the Android device for the requested hour and minute.
     *
     * @param params 24-hour time and optional label.
     * @return Execution status of configuring the alarm.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun setAlarm(
        params: SetAlarmParams,
    ): AutomationOutcome = withContext(Dispatchers.IO) {
        if (params.hour !in 0..23 || params.minute !in 0..59) {
            throw AppFunctionInvalidArgumentException("Hour must be 0..23 and minute 0..59.")
        }
        val result = executor.setAlarm(params.hour, params.minute, params.label)
        AutomationOutcome(success = result.success, statusMessage = result.message)
    }

    /**
     * Opens the device camera app.
     *
     * @return Execution status of launching the camera.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun openCamera(): AutomationOutcome = withContext(Dispatchers.IO) {
        val result = executor.openCamera()
        AutomationOutcome(success = result.success, statusMessage = result.message)
    }

    /**
     * Creates a task inside Tanjid AI Today Tasks.
     *
     * @param params Task title and optional priority.
     * @return Execution status of creating the task.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun createTask(
        params: CreateHudTaskParams,
    ): AutomationOutcome = withContext(Dispatchers.IO) {
        if (params.title.isBlank()) {
            throw AppFunctionInvalidArgumentException("Task title must not be blank.")
        }
        val result = executor.createTask(params.title, params.priority ?: "NORMAL")
        AutomationOutcome(success = result.success, statusMessage = result.message)
    }

    /**
     * Saves a fact or preference to the user's Tanjid AI long-term memory.
     *
     * @param params Fact text and optional category.
     * @return Execution status of saving the memory.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun saveMemory(
        params: SaveMemoryParams,
    ): AutomationOutcome = withContext(Dispatchers.IO) {
        if (params.fact.isBlank()) {
            throw AppFunctionInvalidArgumentException("Memory fact must not be blank.")
        }
        val result = executor.saveMemory(params.fact, params.category ?: "PREFERENCE", "VOICE")
        AutomationOutcome(success = result.success, statusMessage = result.message)
    }
}
