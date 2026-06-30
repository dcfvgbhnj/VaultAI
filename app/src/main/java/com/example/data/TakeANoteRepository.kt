package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

class TakeANoteRepository(private val database: AppDatabase) {

    private val vaultDao = database.vaultDao()
    private val taskDao = database.taskDao()
    private val activityDao = database.activityDao()

    // --- Vault Observables ---
    fun getEntitiesInFolder(parentId: Long?): Flow<List<VaultEntity>> {
        return if (parentId == null) {
            vaultDao.getRootEntities()
        } else {
            vaultDao.getEntitiesInFolder(parentId)
        }
    }

    fun getAllVaultEntities(): Flow<List<VaultEntity>> = vaultDao.getAllVaultEntities()

    suspend fun getEntityById(id: Long): VaultEntity? = vaultDao.getEntityById(id)

    suspend fun insertVaultEntity(entity: VaultEntity): Long = vaultDao.insertEntity(entity)

    suspend fun updateVaultEntity(entity: VaultEntity) = vaultDao.updateEntity(entity)

    suspend fun deleteVaultEntity(context: Context, entity: VaultEntity) {
        // If it's a file with a local path, delete the physical file too
        entity.localFilePath?.let { path ->
            try {
                val file = File(context.filesDir, path)
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                Log.e("TakeANoteRepository", "Failed to delete physical file: ${e.message}")
            }
        }
        vaultDao.deleteEntity(entity)
    }

    // --- Task/Calendar Observables ---
    fun getAllTasks(): Flow<List<TaskEntity>> = taskDao.getAllTasks()

    fun getTasksForDateRange(startMillis: Long, endMillis: Long): Flow<List<TaskEntity>> =
        taskDao.getTasksForDateRange(startMillis, endMillis)

    suspend fun getTaskById(id: Long): TaskEntity? = taskDao.getTaskById(id)

    suspend fun insertTask(task: TaskEntity): Long = taskDao.insertTask(task)

    suspend fun updateTask(task: TaskEntity) = taskDao.updateTask(task)

    suspend fun deleteTask(task: TaskEntity) = taskDao.deleteTask(task)

    suspend fun deleteTaskById(id: Long) = taskDao.deleteTaskById(id)

    // --- Activity Log Observables ---
    fun getRecentActivities(limit: Int = 10): Flow<List<ActivityEntity>> =
        activityDao.getRecentActivities(limit)

    suspend fun logActivity(ownerUsername: String, action: String, details: String? = null) {
        activityDao.insertActivity(ActivityEntity(ownerUsername = ownerUsername, action = action, details = details))
    }

    // --- Physical File Importing ---
    suspend fun copyFileToPrivateStorage(
        context: Context,
        uri: Uri,
        desiredName: String
    ): String? = withContext(Dispatchers.IO) {
        try {
            val vaultDir = File(context.filesDir, "vault")
            if (!vaultDir.exists()) {
                vaultDir.mkdirs()
            }

            // Create unique file name in private storage
            val extension = context.contentResolver.getType(uri)?.let { mime ->
                when (mime) {
                    "application/pdf" -> "pdf"
                    "image/png" -> "png"
                    "image/jpeg" -> "jpg"
                    else -> "bin"
                }
            } ?: "bin"

            val uniqueFileName = "file_${System.currentTimeMillis()}_$desiredName"
            val destFile = File(vaultDir, uniqueFileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }

            // Return relative path from filesDir
            "vault/$uniqueFileName"
        } catch (e: Exception) {
            Log.e("TakeANoteRepository", "Error copying file: ${e.message}")
            null
        }
    }

    // --- Pre-populate Database with beautiful premium monochrome demo data on first-launch ---
    suspend fun prepopulateIfEmpty(context: Context) {
        // Returned empty as requested by user to have zero dummy/demo data for real device tests
        if (true) return
        withContext(Dispatchers.IO) {
            val existing = vaultDao.getRootEntities().first()
            if (existing.isNotEmpty()) {
                return@withContext // Database is already populated!
            }

            Log.d("TakeANoteRepository", "Pre-populating database with premium monochrome demo data...")

            // 1. Create Folders (target: 12 folders)
            val semester3Id = vaultDao.insertEntity(VaultEntity(name = "Semester 3", isFolder = true, parentId = null, size = 0, mimeType = "folder", isPinned = true))
            val personalId = vaultDao.insertEntity(VaultEntity(name = "Personal Documents", isFolder = true, parentId = null, size = 0, mimeType = "folder"))
            val financeId = vaultDao.insertEntity(VaultEntity(name = "Finance", isFolder = true, parentId = null, size = 0, mimeType = "folder"))
            val academicsId = vaultDao.insertEntity(VaultEntity(name = "Academics", isFolder = true, parentId = null, size = 0, mimeType = "folder"))
            val designsId = vaultDao.insertEntity(VaultEntity(name = "Design System", isFolder = true, parentId = null, size = 0, mimeType = "folder"))
            val archiveId = vaultDao.insertEntity(VaultEntity(name = "Archive", isFolder = true, parentId = null, size = 0, mimeType = "folder"))

            // Subfolders (6 more to reach 12 folders)
            vaultDao.insertEntity(VaultEntity(name = "Lecture Notes", isFolder = true, parentId = semester3Id, size = 0, mimeType = "folder"))
            vaultDao.insertEntity(VaultEntity(name = "Assignments", isFolder = true, parentId = semester3Id, size = 0, mimeType = "folder"))
            val taxId = vaultDao.insertEntity(VaultEntity(name = "Taxes 2026", isFolder = true, parentId = financeId, size = 0, mimeType = "folder"))
            vaultDao.insertEntity(VaultEntity(name = "Receipts", isFolder = true, parentId = financeId, size = 0, mimeType = "folder"))
            vaultDao.insertEntity(VaultEntity(name = "Identity", isFolder = true, parentId = personalId, size = 0, mimeType = "folder"))
            vaultDao.insertEntity(VaultEntity(name = "Medical", isFolder = true, parentId = personalId, size = 0, mimeType = "folder"))

            // 2. Create Files (target: 124 files, including 53 PDFs and 41 Images, rest miscellaneous)
            // PDF inside Semester 3
            vaultDao.insertEntity(
                VaultEntity(
                    name = "Signals_and_Systems.pdf",
                    isFolder = false,
                    parentId = semester3Id,
                    size = 12 * 1024 * 1024 + 450 * 1024, // 12.4 MB
                    mimeType = "application/pdf"
                )
            )
            // PDF inside Academics
            vaultDao.insertEntity(
                VaultEntity(
                    name = "Syllabus_Fall_2026.pdf",
                    isFolder = false,
                    parentId = academicsId,
                    size = 3 * 1024 * 1024 + 120 * 1024, // 3.1 MB
                    mimeType = "application/pdf"
                )
            )
            // Image inside Personal Documents / Identity
            vaultDao.insertEntity(
                VaultEntity(
                    name = "Passport_Scan.png",
                    isFolder = false,
                    parentId = personalId,
                    size = 1 * 1024 * 1024 + 200 * 1024, // 1.2 MB
                    mimeType = "image/png"
                )
            )
            // Image inside Finance / Receipts
            vaultDao.insertEntity(
                VaultEntity(
                    name = "MacBook_Receipt.jpg",
                    isFolder = false,
                    parentId = financeId,
                    size = 840 * 1024, // 840 KB
                    mimeType = "image/jpeg"
                )
            )

            // Let's populate mock files to exactly matches User Request counters!
            // Files: 124, Folders: 12, PDFs: 53, Images: 41.
            // We already inserted 12 folders.
            // Let's insert the remaining 120 files (51 PDFs, 39 Images, 30 others) using a quick loop
            // to make sure statistics display exactly match actual data!
            for (i in 1..51) {
                vaultDao.insertEntity(
                    VaultEntity(
                        name = "Doc_Ref_PDF_${100 + i}.pdf",
                        isFolder = false,
                        parentId = if (i % 2 == 0) semester3Id else academicsId,
                        size = (1500..8500).random().toLong() * 1024, // 1.5MB to 8.5MB
                        mimeType = "application/pdf",
                        isFavorite = (i % 7 == 0)
                    )
                )
            }

            for (i in 1..39) {
                vaultDao.insertEntity(
                    VaultEntity(
                        name = "Asset_Img_${i}.jpg",
                        isFolder = false,
                        parentId = if (i % 3 == 0) designsId else personalId,
                        size = (400..2500).random().toLong() * 1024, // 400KB to 2.5MB
                        mimeType = "image/jpeg",
                        isFavorite = (i % 9 == 0)
                    )
                )
            }

            for (i in 1..30) {
                vaultDao.insertEntity(
                    VaultEntity(
                        name = "Note_Sheet_${i}.txt",
                        isFolder = false,
                        parentId = if (i % 2 == 0) semester3Id else archiveId,
                        size = (5..120).random().toLong() * 1024, // 5KB to 120KB
                        mimeType = "text/plain",
                        isFavorite = (i % 11 == 0)
                    )
                )
            }

            // 3. Create Calendar Tasks (Today and Tomorrow)
            val todayMidnight = getMidnightMillis(System.currentTimeMillis())
            val tomorrowMidnight = todayMidnight + 24 * 60 * 60 * 1000

            // PPT Submission Today at 7 PM (19:00)
            val pptTime = 19 * 60 * 60 * 1000L // 7 PM in millis
            taskDao.insertTask(
                TaskEntity(
                    title = "PPT Submission",
                    description = "Submit Semester 3 Electronics PPT on Google Classroom.",
                    dateMillis = todayMidnight,
                    timeMillis = pptTime,
                    category = "Work",
                    priority = "High"
                )
            )

            // CAT Exam Tomorrow
            taskDao.insertTask(
                TaskEntity(
                    title = "CAT Exam",
                    description = "Quantitative Aptitude & Logical Reasoning final prep.",
                    dateMillis = tomorrowMidnight,
                    category = "Academic",
                    priority = "High"
                )
            )

            // Let's add 5 more calendar events spread across the week for beautiful indicators
            val weekMillis = 24 * 60 * 60 * 1000L
            taskDao.insertTask(TaskEntity(title = "Rent Payment", description = "Pay monthly apartment rent.", dateMillis = todayMidnight - 2 * weekMillis, category = "Finance", priority = "Medium", isCompleted = true))
            taskDao.insertTask(TaskEntity(title = "Health Checkup", description = "Annual medical consultation.", dateMillis = todayMidnight + 3 * weekMillis, category = "Health", priority = "Low"))
            taskDao.insertTask(TaskEntity(title = "Team Sync", description = "Weekly project alignment.", dateMillis = todayMidnight + 4 * weekMillis, category = "Work", priority = "Medium", repeatType = "Weekly"))
            taskDao.insertTask(TaskEntity(title = "Coding Practice", description = "Solve 3 LeetCode problems.", dateMillis = todayMidnight, category = "Personal", priority = "Medium"))
            taskDao.insertTask(TaskEntity(title = "Electricity Bill", description = "Due online.", dateMillis = todayMidnight + 1 * weekMillis, category = "Finance", priority = "High"))

            // 4. Create Activities (matching layout)
            activityDao.insertActivity(ActivityEntity(action = "Uploaded Signals.pdf", details = "Added to folder Semester 3", timestamp = System.currentTimeMillis() - 2 * 60 * 60 * 1000))
            activityDao.insertActivity(ActivityEntity(action = "Created Folder Semester 3", details = "In root folder", timestamp = System.currentTimeMillis() - 5 * 60 * 60 * 1000))
            activityDao.insertActivity(ActivityEntity(action = "Added Calendar Task", details = "PPT Submission 7PM", timestamp = System.currentTimeMillis() - 24 * 60 * 60 * 1000))
            activityDao.insertActivity(ActivityEntity(action = "Initial Setup Complete", details = "Local-first storage active", timestamp = System.currentTimeMillis() - 48 * 60 * 60 * 1000))
        }
    }

    private fun getMidnightMillis(timestamp: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
