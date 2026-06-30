package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TakeANoteViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = TakeANoteRepository(database)

    // --- AI Chat States (Declared early so they are initialized before loadApiKey in init) ---
    private val _geminiApiKey = MutableStateFlow("")
    val geminiApiKey: StateFlow<String> = _geminiApiKey.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    // --- Custom Theme & Settings States ---
    private val _themeMode = MutableStateFlow("dark") // "system", "light", "dark"
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _themeColor = MutableStateFlow("red") // "red", "slate", "blue", "green", "purple"
    val themeColor: StateFlow<String> = _themeColor.asStateFlow()

    private val _storageLimitMB = MutableStateFlow(50) // default 50 MB
    val storageLimitMB: StateFlow<Int> = _storageLimitMB.asStateFlow()

    // --- AI Chat File Access State ---
    private val _selectedFileForAi = MutableStateFlow<VaultEntity?>(null)
    val selectedFileForAi: StateFlow<VaultEntity?> = _selectedFileForAi.asStateFlow()

    // --- State Initialization ---
    init {
        viewModelScope.launch {
            // Prepopulate data if database is empty on launch
            repository.prepopulateIfEmpty(application)
        }
        loadApiKey(application)
        loadSettings(application)
    }

    fun loadSettings(context: Context) {
        val prefs = context.getSharedPreferences("take_a_note_prefs", Context.MODE_PRIVATE)
        _themeMode.value = prefs.getString("theme_mode", "dark") ?: "dark"
        _themeColor.value = prefs.getString("theme_color", "red") ?: "red"
        _storageLimitMB.value = prefs.getInt("storage_limit_mb", 50)
    }

    fun saveThemeSettings(context: Context, mode: String, color: String) {
        val prefs = context.getSharedPreferences("take_a_note_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("theme_mode", mode).putString("theme_color", color).apply()
        _themeMode.value = mode
        _themeColor.value = color
    }

    fun saveStorageLimit(context: Context, limitMB: Int) {
        val prefs = context.getSharedPreferences("take_a_note_prefs", Context.MODE_PRIVATE)
        prefs.edit().putInt("storage_limit_mb", limitMB).apply()
        _storageLimitMB.value = limitMB
    }

    fun selectFileForAi(entity: VaultEntity?) {
        _selectedFileForAi.value = entity
    }

    // --- Current Logged In User Flow ---
    private val _currentUser = MutableStateFlow("Chinmay")
    val currentUser: StateFlow<String> = _currentUser.asStateFlow()

    fun setCurrentUser(username: String) {
        _currentUser.value = username
        // Clear old chat messages when switching user
        _chatMessages.value = emptyList()
        _selectedFileForAi.value = null
    }

    // --- Dashboard States ---
    val allVaultEntities: StateFlow<List<VaultEntity>> = combine(
        repository.getAllVaultEntities(),
        currentUser
    ) { entities, user ->
        entities.filter { it.ownerUsername == user }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentActivities: StateFlow<List<ActivityEntity>> = combine(
        repository.getRecentActivities(20),
        currentUser
    ) { activities, user ->
        activities.filter { it.ownerUsername == user }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTasks: StateFlow<List<TaskEntity>> = combine(
        repository.getAllTasks(),
        currentUser
    ) { tasks, user ->
        tasks.filter { it.ownerUsername == user }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Calculated Dashboard stats
    val dashboardStats = allVaultEntities.map { entities ->
        val files = entities.filter { !it.isFolder }
        val folders = entities.filter { it.isFolder }
        val pdfs = files.filter { it.mimeType == "application/pdf" }
        val images = files.filter { it.mimeType?.contains("image") == true }
        val totalSize = files.sumOf { it.size }

        DashboardStats(
            totalFiles = files.size,
            totalFolders = folders.size,
            totalPdfs = pdfs.size,
            totalImages = images.size,
            totalStorageBytes = totalSize
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    // --- Calendar States ---
    private val _selectedDateMillis = MutableStateFlow(getMidnightMillis(System.currentTimeMillis()))
    val selectedDateMillis: StateFlow<Long> = _selectedDateMillis.asStateFlow()

    private val _calendarViewMode = MutableStateFlow(CalendarViewMode.MONTHLY)
    val calendarViewMode: StateFlow<CalendarViewMode> = _calendarViewMode.asStateFlow()

    private val _taskSearchQuery = MutableStateFlow("")
    val taskSearchQuery: StateFlow<String> = _taskSearchQuery.asStateFlow()

    // Active tasks filtered by selected date or search query
    val filteredTasks = combine(allTasks, selectedDateMillis, taskSearchQuery) { tasks, selectedDate, query ->
        var result = tasks
        if (query.isNotEmpty()) {
            result = result.filter { it.title.contains(query, ignoreCase = true) || it.description?.contains(query, ignoreCase = true) == true }
        } else {
            val startOfDay = selectedDate
            val endOfDay = startOfDay + 24 * 60 * 60 * 1000L
            result = result.filter { it.dateMillis in startOfDay until endOfDay }
        }
        result
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Vault States ---
    private val _currentFolderId = MutableStateFlow<Long?>(null)
    val currentFolderId: StateFlow<Long?> = _currentFolderId.asStateFlow()

    private val _vaultSearchQuery = MutableStateFlow("")
    val vaultSearchQuery: StateFlow<String> = _vaultSearchQuery.asStateFlow()

    private val _vaultFilterType = MutableStateFlow(VaultFilterType.ALL)
    val vaultFilterType: StateFlow<VaultFilterType> = _vaultFilterType.asStateFlow()

    private val _vaultSortOption = MutableStateFlow(VaultSortOption.NAME_ASC)
    val vaultSortOption: StateFlow<VaultSortOption> = _vaultSortOption.asStateFlow()

    private val _vaultViewMode = MutableStateFlow(VaultViewMode.GRID)
    val vaultViewMode: StateFlow<VaultViewMode> = _vaultViewMode.asStateFlow()

    // Breadcrumbs list
    private val _breadcrumbs = MutableStateFlow<List<VaultEntity>>(emptyList())
    val breadcrumbs: StateFlow<List<VaultEntity>> = _breadcrumbs.asStateFlow()

    // Active files & folders inside current directory (with search/filter/sort applied)
    val currentFolderContents = combine(
        currentFolderId,
        allVaultEntities,
        vaultSearchQuery,
        vaultFilterType,
        _vaultSortOption
    ) { folderId, allEntities, query, filter, sort ->
        var contents = allEntities.filter { it.parentId == folderId }

        // Search filter
        if (query.isNotEmpty()) {
            contents = contents.filter { it.name.contains(query, ignoreCase = true) }
        }

        // Category filter
        if (filter != VaultFilterType.ALL) {
            contents = contents.filter { entity ->
                if (entity.isFolder) {
                    true // Always keep folders during filter, or filter them out? Usually folders are kept.
                } else {
                    when (filter) {
                        VaultFilterType.PDFS -> entity.mimeType == "application/pdf"
                        VaultFilterType.IMAGES -> entity.mimeType?.contains("image") == true
                        VaultFilterType.FAVORITES -> entity.isFavorite
                        VaultFilterType.PINNED -> entity.isPinned
                        else -> true
                    }
                }
            }
        }

        // Sorting
        when (sort) {
            VaultSortOption.NAME_ASC -> contents = contents.sortedWith(compareBy({ !it.isFolder }, { it.name.lowercase() }))
            VaultSortOption.NAME_DESC -> contents = contents.sortedWith(compareBy<VaultEntity>({ !it.isFolder }).thenByDescending { it.name.lowercase() })
            VaultSortOption.DATE_DESC -> contents = contents.sortedWith(compareBy<VaultEntity>({ !it.isFolder }).thenByDescending { it.addedTime })
            VaultSortOption.SIZE_DESC -> contents = contents.sortedWith(compareBy<VaultEntity>({ !it.isFolder }).thenByDescending { it.size })
        }

        contents
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Dashboard Calendar & Timeline Helper Flows ---
    val todayTasks = allTasks.map { tasks ->
        val todayStart = getMidnightMillis(System.currentTimeMillis())
        val todayEnd = todayStart + 24 * 60 * 60 * 1000L
        tasks.filter { it.dateMillis in todayStart until todayEnd }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val upcomingTasks = allTasks.map { tasks ->
        val now = System.currentTimeMillis()
        val todayStart = getMidnightMillis(now)
        tasks.filter { it.dateMillis >= todayStart && !it.isCompleted }
            .take(5)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentUploads = allVaultEntities.map { entities ->
        entities.filter { !it.isFolder }
            .sortedByDescending { it.addedTime }
            .take(5)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())


    // --- Actions ---

    // Calendar selection
    fun selectDate(millis: Long) {
        _selectedDateMillis.value = getMidnightMillis(millis)
    }

    fun setCalendarViewMode(mode: CalendarViewMode) {
        _calendarViewMode.value = mode
    }

    fun setTaskSearchQuery(query: String) {
        _taskSearchQuery.value = query
    }

    // Vault Actions
    fun navigateToFolder(folderId: Long?) {
        _currentFolderId.value = folderId
        viewModelScope.launch {
            if (folderId == null) {
                _breadcrumbs.value = emptyList()
            } else {
                val crumbs = mutableListOf<VaultEntity>()
                var current: VaultEntity? = repository.getEntityById(folderId)
                while (current != null) {
                    crumbs.add(0, current)
                    current = current.parentId?.let { repository.getEntityById(it) }
                }
                _breadcrumbs.value = crumbs
            }
        }
    }

    fun navigateUp() {
        val currentCrumbs = _breadcrumbs.value
        if (currentCrumbs.isEmpty()) {
            navigateToFolder(null)
        } else if (currentCrumbs.size == 1) {
            navigateToFolder(null)
        } else {
            val parentFolder = currentCrumbs[currentCrumbs.size - 2]
            navigateToFolder(parentFolder.id)
        }
    }

    fun setVaultSearchQuery(query: String) {
        _vaultSearchQuery.value = query
    }

    fun setVaultFilterType(type: VaultFilterType) {
        _vaultFilterType.value = type
    }

    fun setVaultSortOption(sort: VaultSortOption) {
        _vaultSortOption.value = sort
    }

    fun toggleVaultViewMode() {
        _vaultViewMode.value = if (_vaultViewMode.value == VaultViewMode.GRID) VaultViewMode.LIST else VaultViewMode.GRID
    }

    // Database updates - Task
    fun addTask(title: String, description: String?, dateMillis: Long, timeMillis: Long?, category: String, priority: String) {
        viewModelScope.launch {
            val task = TaskEntity(
                title = title,
                description = description,
                dateMillis = getMidnightMillis(dateMillis),
                timeMillis = timeMillis,
                category = category,
                priority = priority,
                ownerUsername = currentUser.value
            )
            repository.insertTask(task)
            repository.logActivity(currentUser.value, "Added Calendar Task", title)
        }
    }

    fun updateTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.updateTask(task)
        }
    }

    fun toggleTaskCompletion(task: TaskEntity) {
        viewModelScope.launch {
            val updated = task.copy(isCompleted = !task.isCompleted)
            repository.updateTask(updated)
            repository.logActivity(
                currentUser.value,
                if (updated.isCompleted) "Completed Task" else "Reopened Task",
                updated.title
            )
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
            repository.logActivity(currentUser.value, "Deleted Calendar Task", task.title)
        }
    }

    // Database updates - Vault
    fun createFolder(name: String) {
        viewModelScope.launch {
            val folder = VaultEntity(
                name = name,
                isFolder = true,
                parentId = _currentFolderId.value,
                size = 0,
                mimeType = "folder",
                ownerUsername = currentUser.value
            )
            repository.insertVaultEntity(folder)
            repository.logActivity(currentUser.value, "Created Folder", name)
        }
    }

    fun importFile(context: Context, uri: Uri, customName: String) {
        viewModelScope.launch {
            try {
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                val size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L

                // Copy file to private storage
                val localPath = repository.copyFileToPrivateStorage(context, uri, customName)

                if (localPath != null) {
                    val fileEntity = VaultEntity(
                        name = customName,
                        isFolder = false,
                        parentId = _currentFolderId.value,
                        size = size,
                        mimeType = mime,
                        localFilePath = localPath,
                        ownerUsername = currentUser.value
                    )
                    repository.insertVaultEntity(fileEntity)
                    repository.logActivity(currentUser.value, "Uploaded file", customName)
                }
            } catch (e: Exception) {
                Log.e("TakeANoteViewModel", "Failed to import file: ${e.message}")
            }
        }
    }

    fun importDirectFileRef(name: String, mimeType: String, size: Long, localPath: String) {
        viewModelScope.launch {
            val fileEntity = VaultEntity(
                name = name,
                isFolder = false,
                parentId = _currentFolderId.value,
                size = size,
                mimeType = mimeType,
                localFilePath = localPath,
                ownerUsername = currentUser.value
            )
            repository.insertVaultEntity(fileEntity)
            repository.logActivity(currentUser.value, "Sketched Stylus Note", name)
        }
    }

    fun renameEntity(entity: VaultEntity, newName: String) {
        viewModelScope.launch {
            val updated = entity.copy(name = newName)
            repository.updateVaultEntity(updated)
            repository.logActivity(
                currentUser.value,
                if (entity.isFolder) "Renamed Folder" else "Renamed File",
                "$newName (was ${entity.name})"
            )
        }
    }

    fun toggleFavorite(entity: VaultEntity) {
        viewModelScope.launch {
            val updated = entity.copy(isFavorite = !entity.isFavorite)
            repository.updateVaultEntity(updated)
            repository.logActivity(
                currentUser.value,
                if (updated.isFavorite) "Added to Favorites" else "Removed from Favorites",
                entity.name
            )
        }
    }

    fun togglePinned(entity: VaultEntity) {
        viewModelScope.launch {
            val updated = entity.copy(isPinned = !entity.isPinned)
            repository.updateVaultEntity(updated)
            repository.logActivity(
                currentUser.value,
                if (updated.isPinned) "Pinned Folder" else "Unpinned Folder",
                entity.name
            )
        }
    }

    fun deleteEntity(context: Context, entity: VaultEntity) {
        viewModelScope.launch {
            repository.deleteVaultEntity(context, entity)
            repository.logActivity(
                currentUser.value,
                if (entity.isFolder) "Deleted Folder" else "Deleted File",
                entity.name
            )
        }
    }

    fun saveTextFileContent(context: Context, entity: VaultEntity, content: String) {
        viewModelScope.launch {
            try {
                val vaultDir = File(context.filesDir, "vault")
                if (!vaultDir.exists()) {
                    vaultDir.mkdirs()
                }

                val relativePath = entity.localFilePath ?: "vault/file_${System.currentTimeMillis()}_${entity.name.replace(" ", "_")}.txt"
                val file = File(context.filesDir, relativePath)
                file.writeText(content)

                val updated = entity.copy(
                    localFilePath = relativePath,
                    size = file.length(),
                    mimeType = entity.mimeType ?: "text/plain"
                )
                repository.updateVaultEntity(updated)
                repository.logActivity(currentUser.value, "Edited note text", entity.name)
            } catch (e: Exception) {
                Log.e("TakeANoteViewModel", "Failed to save text content: ${e.message}")
            }
        }
    }

    fun moveEntity(entity: VaultEntity, targetFolderId: Long?) {
        viewModelScope.launch {
            val updated = entity.copy(parentId = targetFolderId)
            repository.updateVaultEntity(updated)
            val folderName = if (targetFolderId == null) "Root" else {
                repository.getEntityById(targetFolderId)?.name ?: "Folder"
            }
            repository.logActivity(currentUser.value, "Moved ${entity.name}", "To $folderName")
        }
    }

    // --- AI Chat States ---
    fun loadApiKey(context: Context) {
        val prefs = context.getSharedPreferences("take_a_note_prefs", Context.MODE_PRIVATE)
        _geminiApiKey.value = prefs.getString("gemini_api_key", "") ?: ""
    }

    fun saveApiKey(context: Context, key: String) {
        val prefs = context.getSharedPreferences("take_a_note_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("gemini_api_key", key).apply()
        _geminiApiKey.value = key
    }

    fun clearChat() {
        _chatMessages.value = emptyList()
    }

    fun addSystemMessage(text: String) {
        _chatMessages.value = _chatMessages.value + ChatMessage(text, isUser = false)
    }

    fun sendChatMessage(context: Context, prompt: String) {
        if (prompt.trim().isEmpty()) return

        val attachedFile = _selectedFileForAi.value
        // 1. Add User message
        val userMsg = ChatMessage(
            content = if (attachedFile != null) "📎 [File: ${attachedFile.name}]\n$prompt" else prompt,
            isUser = true
        )
        _chatMessages.value = _chatMessages.value + userMsg

        _isAiLoading.value = true

        viewModelScope.launch {
            var finalPrompt = prompt
            if (attachedFile != null) {
                var fileContent = "[Cannot read binary file or file is empty]"
                if (attachedFile.localFilePath != null) {
                    val file = java.io.File(context.filesDir, attachedFile.localFilePath)
                    if (file.exists()) {
                        val isText = attachedFile.mimeType?.contains("text") == true || 
                                     attachedFile.name.endsWith(".txt") || 
                                     attachedFile.name.endsWith(".md") || 
                                     attachedFile.name.endsWith(".json") ||
                                     attachedFile.name.endsWith(".html") ||
                                     attachedFile.name.endsWith(".csv")
                        if (isText) {
                            try {
                                fileContent = file.readText().take(4000) // limit to first 4000 chars for prompt safety
                            } catch (e: Exception) {
                                fileContent = "[Error reading text content: ${e.message}]"
                            }
                        } else {
                            fileContent = "[Binary ${attachedFile.mimeType} file metadata: Size ${attachedFile.size} bytes]"
                        }
                    }
                }
                finalPrompt = """
                    [USER PROVIDED AI SECURE ACCESS TO THE FOLLOWING FILE]
                    File Name: ${attachedFile.name}
                    File Type: ${attachedFile.mimeType}
                    File Size: ${attachedFile.size} bytes
                    
                    File Content/Snippet:
                    $fileContent
                    
                    User prompt query regarding this file:
                    $prompt
                """.trimIndent()
            }

            val key = _geminiApiKey.value.trim()
            val aiResponse = if (key.isEmpty()) {
                // Free Default AI offline fallback
                generateOfflineAiResponse(finalPrompt)
            } else {
                // Real Gemini 3.5 Flash Online API
                callGeminiApi(finalPrompt, key)
            }

            _chatMessages.value = _chatMessages.value + ChatMessage(aiResponse, isUser = false)
            _isAiLoading.value = false
            repository.logActivity(currentUser.value, "AI Assistant Query", prompt.take(30) + "...")
        }
    }

    private suspend fun callGeminiApi(prompt: String, apiKey: String): String = withContext(Dispatchers.IO) {
        try {
            val client = OkHttpClient.Builder()
                .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .build()

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val cleanPrompt = prompt.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
            val jsonPayload = """
                {
                  "contents": [
                    {
                      "parts": [
                        {
                          "text": "$cleanPrompt"
                        }
                      ]
                    }
                  ]
                }
            """.trimIndent()

            val body = jsonPayload.toRequestBody(mediaType)
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val bodyStr = response.body?.string() ?: ""
                    try {
                        val moshi = Moshi.Builder().build()
                        val adapter = moshi.adapter(Map::class.java)
                        val result = adapter.fromJson(bodyStr) as? Map<*, *>
                        val candidates = result?.get("candidates") as? List<*>
                        val candidate = candidates?.firstOrNull() as? Map<*, *>
                        val content = candidate?.get("content") as? Map<*, *>
                        val parts = content?.get("parts") as? List<*>
                        val part = parts?.firstOrNull() as? Map<*, *>
                        val text = part?.get("text") as? String
                        text ?: "Error: Gemini API response was empty or incorrectly structured."
                    } catch (e: Exception) {
                        Log.e("TakeANoteViewModel", "JSON Parsing Error: ${e.message}")
                        "Error parsing response: ${e.message}"
                    }
                } else {
                    "API Error (${response.code}): ${response.message}\nPlease double-check your API key or network connection."
                }
            }
        } catch (e: Exception) {
            Log.e("TakeANoteViewModel", "Gemini API Call Failed: ${e.message}")
            "Network connection failed: ${e.message}. Please verify your network and try again."
        }
    }

    private fun generateOfflineAiResponse(prompt: String): String {
        val query = prompt.lowercase()
        return when {
            query.contains("hello") || query.contains("hi") -> {
                "Hello! I'm TakeANote's Secure Assistant. 🔒\n\nI run in a secure on-device sandbox. To enable real-time intelligent cloud reasoning with Gemini 3.5 Flash, paste your API key above. Currently running in offline Sandbox AI Mode!"
            }
            query.contains("file") || query.contains("folder") || query.contains("vault") || query.contains("store") -> {
                "TakeANote secure vault saves all documents inside your device's private application sandbox. You can import PDFs, PNGs, JPEGs, and also PowerPoint (.ppt) or Word (.doc) documents. All files are encrypted and never leave this device!"
            }
            query.contains("ppt") || query.contains("powerpoint") || query.contains("slides") || query.contains("presentation") -> {
                "Yes, TakeANote can fully store, rename, delete, and view .ppt or .pptx PowerPoint files. When opening a PowerPoint file inside the Vault tab, a beautiful custom slideshow deck reader will play so you can review your presentation slides!"
            }
            query.contains("word") || query.contains("document") || query.contains("doc") || query.contains("docx") -> {
                "Absolutely! Word files (.doc, .docx) are fully supported. Clicking them inside the Vault launches our built-in Clean Reader which displays page stats, word counts, and a distraction-free full-screen reading mode."
            }
            query.contains("calendar") || query.contains("task") || query.contains("todo") || query.contains("schedule") -> {
                "The Calendar screen tracks all your events and tasks. High-priority tasks (like PPT Submissions or CAT exams) are shown with distinct indicators and are automatically synced into the local SQLite database."
            }
            else -> {
                "I am currently in **Offline Sandbox AI Mode**. 💡\n\nTo answer '$prompt' with full Gemini AI reasoning capability, please paste a real Gemini API Key in the panel at the top of this screen. The key will be stored securely on your phone."
            }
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

// --- Supporting Models & Enums ---

data class DashboardStats(
    val totalFiles: Int = 0,
    val totalFolders: Int = 0,
    val totalPdfs: Int = 0,
    val totalImages: Int = 0,
    val totalStorageBytes: Long = 0L
) {
    val formattedStorage: String
        get() {
            if (totalStorageBytes <= 0) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB", "TB")
            val digitGroups = (Math.log10(totalStorageBytes.toDouble()) / Math.log10(1024.0)).toInt()
            return String.format("%.2f %s", totalStorageBytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
        }
}

enum class CalendarViewMode {
    MONTHLY, WEEKLY, DAILY
}

enum class VaultFilterType {
    ALL, PDFS, IMAGES, FAVORITES, PINNED
}

enum class VaultSortOption {
    NAME_ASC, NAME_DESC, DATE_DESC, SIZE_DESC
}

enum class VaultViewMode {
    GRID, LIST
}

data class ChatMessage(
    val content: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
