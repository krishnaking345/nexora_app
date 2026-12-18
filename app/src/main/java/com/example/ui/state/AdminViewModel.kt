package com.example.ui.state

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ActivityLogModel
import com.example.data.firebase.AdminRecordModel
import com.example.data.firebase.AppSettingsModel
import com.example.data.firebase.AuthSessionInfo
import com.example.data.firebase.CategoryModel
import com.example.data.firebase.FirebaseConstants
import com.example.data.firebase.NotificationModel
import com.example.data.firebase.UserFavouriteModel
import com.example.data.firebase.UserProfileModel
import com.example.data.firebase.UserVisitModel
import com.example.data.firebase.WebsiteModel
import com.example.data.firebase.findFirestoreException
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.local.SeedData
import com.example.data.repository.NexoraAdminRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AdminSection(val label: String) {
    OVERVIEW("Overview"),
    TOTAL_USERS("Total Users"),
    ACTIVE_USERS("Active Users"),
    USER_MANAGEMENT("User Management"),
    USER_DETAILS("User Details"),
    CONTENT("Content"),
    NOTIFICATIONS("Notifications"),
    SETTINGS("App Settings"),
    ACTIVITY_LOGS("Activity Logs"),
    PROFILE("Admin Profile")
}

@Immutable
data class AdminDashboardUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
    val activeSection: AdminSection = AdminSection.OVERVIEW,
    val categories: List<CategoryModel> = emptyList(),
    val websites: List<WebsiteModel> = emptyList(),
    val categoryCounts: Map<String, Int> = emptyMap(),
    val users: List<UserProfileModel> = emptyList(),
    val admins: List<AdminRecordModel> = emptyList(),
    val notifications: List<NotificationModel> = emptyList(),
    val activityLogs: List<ActivityLogModel> = emptyList(),
    val totalUsers: Int = 0,
    val activeUsers24h: List<UserProfileModel> = emptyList(),
    val activeUsers7d: List<UserProfileModel> = emptyList(),
    val suspendedUsersCount: Int = 0,
    val publishedWebsitesCount: Int = 0,
    val hiddenWebsitesCount: Int = 0,
    val featuredWebsitesCount: Int = 0,
    val trendingWebsitesCount: Int = 0,
    val activeNotificationsCount: Int = 0,
    val userSearchQuery: String = "",
    val userStatusFilter: String = "all",
    val filteredUsers: List<UserProfileModel> = emptyList(),
    val selectedUser: UserProfileModel? = null,
    val selectedUserFavourites: List<UserFavouriteModel> = emptyList(),
    val selectedUserVisits: List<UserVisitModel> = emptyList(),
    val logTargetFilter: String = "all",
    val filteredLogs: List<ActivityLogModel> = emptyList(),
    val activeUserWindow24h: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val adminRepository: NexoraAdminRepository,
    val session: AuthSessionInfo,
    val isBootstrapAdmin: Boolean
) : ViewModel() {

    private val adminUid: String = session.uid

    private val _isBusy = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _feedbackMessage = MutableStateFlow<String?>(null)
    private val _activeSection = MutableStateFlow(AdminSection.OVERVIEW)
    private var previousSectionBeforeDetails: AdminSection = AdminSection.USER_MANAGEMENT

    private val _userSearchQuery = MutableStateFlow("")
    private val _userStatusFilter = MutableStateFlow("all")
    private val _logTargetFilter = MutableStateFlow("all")
    private val _activeUserWindow24h = MutableStateFlow(true)
    private val _selectedUserId = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            if (isBootstrapAdmin) {
                adminRepository.ensureBootstrapAdminRecord(session)
            }
            adminRepository.seedDefaultDirectoryIfEmpty()
                .onSuccess { seeded ->
                    if (seeded) {
                        _feedbackMessage.value =
                            "Initialized directory with ${SeedData.defaultCategories.size} categories and ${SeedData.defaultWebsites.size} official platforms."
                    }
                }
                .onFailure { err ->
                    Log.w(TAG, "Auto-seed skipped or failed", err)
                }
        }
    }

    private fun <T> Flow<T>.safeAdminStream(label: String, fallback: T): Flow<T> =
        catch { error ->
            val fsError = findFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Admin stream error [$label]", root)
            _errorMessage.value = friendlyFirestoreMessage(root, "Could not load $label.")
            emit(fallback)
        }

    private val categoriesStream = adminRepository.observeAllCategories(adminUid)
        .map { true to it }
        .safeAdminStream("categories", true to emptyList())
        .onStart { emit(false to emptyList()) }

    private val websitesStream = adminRepository.observeAllWebsites(adminUid)
        .map { true to it }
        .safeAdminStream("websites", true to emptyList())
        .onStart { emit(false to emptyList()) }

    private val usersStream = adminRepository.observeAllUsers(adminUid)
        .map { true to it }
        .safeAdminStream("users", true to emptyList())
        .onStart { emit(false to emptyList()) }

    private val adminsStream = adminRepository.observeAllAdmins(adminUid)
        .safeAdminStream("admins", emptyList())
        .onStart { emit(emptyList()) }

    private val notificationsStream = adminRepository.observeAllNotifications(adminUid)
        .safeAdminStream("notifications", emptyList())
        .onStart { emit(emptyList()) }

    private val logsStream = adminRepository.observeActivityLogs(adminUid)
        .safeAdminStream("activity logs", emptyList())
        .onStart { emit(emptyList()) }

    private val selectedUserActivityStream: Flow<Pair<List<UserFavouriteModel>, List<UserVisitModel>>> =
        _selectedUserId.flatMapLatest { targetUid ->
            if (targetUid.isNullOrBlank()) {
                flowOf(emptyList<UserFavouriteModel>() to emptyList())
            } else {
                combine(
                    adminRepository.observeUserFavourites(adminUid, targetUid)
                        .safeAdminStream("user favourites", emptyList())
                        .onStart { emit(emptyList()) },
                    adminRepository.observeUserVisits(adminUid, targetUid)
                        .safeAdminStream("user visits", emptyList())
                        .onStart { emit(emptyList()) }
                ) { favs, visits -> favs to visits }
            }
        }

    private val coreDataFlow = combine(
        categoriesStream,
        websitesStream,
        usersStream,
        adminsStream,
        notificationsStream
    ) { (catsLoaded, categories), (sitesLoaded, websites), (usersLoaded, users), admins, notifications ->
        CoreAdminData(
            isLoading = !(catsLoaded && sitesLoaded && usersLoaded),
            categories = categories,
            websites = websites,
            users = users,
            admins = admins,
            notifications = notifications
        )
    }

    private val controlFlow = combine(
        _isBusy,
        _errorMessage,
        _feedbackMessage,
        _activeSection,
        _selectedUserId
    ) { busy, err, msg, section, selectedUid ->
        ControlState(busy, err, msg, section, selectedUid)
    }

    private val filterFlow = combine(
        _userSearchQuery,
        _userStatusFilter,
        _logTargetFilter,
        _activeUserWindow24h
    ) { userQuery, statusFilter, logFilter, window24h ->
        FilterState(userQuery, statusFilter, logFilter, window24h)
    }

    val uiState: StateFlow<AdminDashboardUiState> = combine(
        coreDataFlow,
        logsStream,
        selectedUserActivityStream,
        controlFlow,
        filterFlow
    ) { core, logs, (userFavs, userVisits), ctrl, filters ->
        val nowMs = System.currentTimeMillis()
        val cutoff24h = nowMs - FirebaseConstants.ACTIVE_WINDOW_24H_MS
        val cutoff7d = nowMs - FirebaseConstants.ACTIVE_WINDOW_7D_MS

        val counts = HashMap<String, Int>(core.categories.size)
        var publishedSites = 0
        var hiddenSites = 0
        var featuredSites = 0
        var trendingSites = 0
        for (site in core.websites) {
            counts[site.categoryId] = (counts[site.categoryId] ?: 0) + 1
            if (site.published) publishedSites++ else hiddenSites++
            if (site.featured) featuredSites++
            if (site.trending) trendingSites++
        }

        val active24h = core.users.filter { (it.lastActiveAt?.toDate()?.time ?: 0L) >= cutoff24h }
        val active7d = core.users.filter { (it.lastActiveAt?.toDate()?.time ?: 0L) >= cutoff7d }
        val suspendedCount = core.users.count { it.accountStatus == FirebaseConstants.STATUS_SUSPENDED }

        val q = filters.userSearchQuery.trim()
        val filteredUsers = core.users.filter { user ->
            val matchesStatus = when (filters.userStatusFilter) {
                FirebaseConstants.STATUS_ACTIVE -> user.accountStatus == FirebaseConstants.STATUS_ACTIVE
                FirebaseConstants.STATUS_SUSPENDED -> user.accountStatus == FirebaseConstants.STATUS_SUSPENDED
                else -> true
            }
            val matchesQuery = q.isBlank() ||
                user.displayName.contains(q, ignoreCase = true) ||
                user.email.contains(q, ignoreCase = true) ||
                user.uid.contains(q, ignoreCase = true)
            matchesStatus && matchesQuery
        }

        val filteredLogs = if (filters.logTargetFilter == "all") {
            logs
        } else {
            logs.filter { it.targetType.equals(filters.logTargetFilter, ignoreCase = true) }
        }

        val selectedUser = ctrl.selectedUserId?.let { id ->
            core.users.firstOrNull { it.uid == id || it.id == id }
        }

        AdminDashboardUiState(
            isLoading = core.isLoading,
            isBusy = ctrl.isBusy,
            errorMessage = ctrl.errorMessage,
            feedbackMessage = ctrl.feedbackMessage,
            activeSection = ctrl.activeSection,
            categories = core.categories,
            websites = core.websites,
            categoryCounts = counts,
            users = core.users,
            admins = core.admins,
            notifications = core.notifications,
            activityLogs = logs,
            totalUsers = core.users.size,
            activeUsers24h = active24h,
            activeUsers7d = active7d,
            suspendedUsersCount = suspendedCount,
            publishedWebsitesCount = publishedSites,
            hiddenWebsitesCount = hiddenSites,
            featuredWebsitesCount = featuredSites,
            trendingWebsitesCount = trendingSites,
            activeNotificationsCount = core.notifications.count { it.active },
            userSearchQuery = filters.userSearchQuery,
            userStatusFilter = filters.userStatusFilter,
            filteredUsers = filteredUsers,
            selectedUser = selectedUser,
            selectedUserFavourites = userFavs,
            selectedUserVisits = userVisits,
            logTargetFilter = filters.logTargetFilter,
            filteredLogs = filteredLogs,
            activeUserWindow24h = filters.activeUserWindow24h
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = AdminDashboardUiState()
        )

    fun selectSection(section: AdminSection) {
        if (section != AdminSection.USER_DETAILS) {
            previousSectionBeforeDetails = section
        }
        _activeSection.value = section
    }

    fun openUserDetails(user: UserProfileModel) {
        if (_activeSection.value != AdminSection.USER_DETAILS) {
            previousSectionBeforeDetails = _activeSection.value
        }
        _selectedUserId.value = user.uid.ifBlank { user.id }
        _activeSection.value = AdminSection.USER_DETAILS
    }

    fun navigateBackFromDetails() {
        _activeSection.value = previousSectionBeforeDetails
    }

    fun updateUserSearch(query: String) {
        _userSearchQuery.value = query
    }

    fun updateUserStatusFilter(filter: String) {
        _userStatusFilter.value = filter
    }

    fun setActiveUserWindow24h(use24h: Boolean) {
        _activeUserWindow24h.value = use24h
    }

    fun updateLogFilter(targetType: String) {
        _logTargetFilter.value = targetType
    }

    fun clearMessages() {
        _errorMessage.value = null
        _feedbackMessage.value = null
    }

    fun saveWebsite(
        id: String?,
        name: String,
        description: String,
        rawUrl: String,
        categoryId: String,
        rawLogoUrl: String?,
        accentHex: Long,
        featured: Boolean,
        trending: Boolean,
        published: Boolean,
        onSuccess: () -> Unit
    ) {
        runMutation(
            successMessage = if (id.isNullOrBlank()) "Website added." else "Website updated.",
            onSuccess = onSuccess
        ) {
            adminRepository.saveWebsite(
                id = id,
                name = name,
                description = description,
                rawUrl = rawUrl,
                categoryId = categoryId,
                rawLogoUrl = rawLogoUrl,
                accentHex = accentHex,
                featured = featured,
                trending = trending,
                published = published
            )
        }
    }

    fun toggleWebsiteFlag(website: WebsiteModel, field: String, newValue: Boolean) {
        runMutation(successMessage = "Updated ${website.name}.") {
            adminRepository.toggleWebsiteFlag(website, field, newValue)
        }
    }

    fun deleteWebsite(website: WebsiteModel) {
        runMutation(successMessage = "Deleted ${website.name}.") {
            adminRepository.deleteWebsite(website)
        }
    }

    fun saveCategory(
        id: String?,
        name: String,
        iconKey: String,
        accentHex: Long,
        sortOrder: Int,
        published: Boolean,
        onSuccess: () -> Unit
    ) {
        runMutation(
            successMessage = if (id.isNullOrBlank()) "Category created." else "Category updated.",
            onSuccess = onSuccess
        ) {
            adminRepository.saveCategory(id, name, iconKey, accentHex, sortOrder, published)
        }
    }

    fun deleteCategory(category: CategoryModel, linkedCount: Int) {
        runMutation(successMessage = "Deleted ${category.name}.") {
            adminRepository.deleteCategory(category, linkedCount)
        }
    }

    fun restoreDefaultDirectory() {
        runMutation(successMessage = "Default curated directory restored.") {
            adminRepository.restoreDefaultDirectory()
        }
    }

    fun updateUserAccount(user: UserProfileModel, newStatus: String, adminNotes: String?) {
        runMutation(
            successMessage = if (newStatus == FirebaseConstants.STATUS_SUSPENDED) {
                "Suspended ${user.displayName}."
            } else {
                "Saved changes for ${user.displayName}."
            }
        ) {
            adminRepository.updateUserAccount(user, newStatus, adminNotes)
        }
    }

    fun grantAdminAccess(
        targetUid: String,
        email: String,
        displayName: String,
        roleLabel: String,
        onSuccess: () -> Unit
    ) {
        runMutation(successMessage = "Admin access saved for $email.", onSuccess = onSuccess) {
            adminRepository.grantAdminAccess(targetUid, email, displayName, roleLabel)
        }
    }

    fun revokeAdminAccess(record: AdminRecordModel) {
        runMutation(successMessage = "Revoked admin access for ${record.email}.") {
            adminRepository.revokeAdminAccess(record)
        }
    }

    fun saveNotification(
        id: String?,
        title: String,
        message: String,
        severity: String,
        rawActionUrl: String?,
        active: Boolean,
        onSuccess: () -> Unit
    ) {
        runMutation(
            successMessage = if (id.isNullOrBlank()) "Notification published." else "Notification updated.",
            onSuccess = onSuccess
        ) {
            adminRepository.saveNotification(id, title, message, severity, rawActionUrl, active)
        }
    }

    fun toggleNotificationActive(notification: NotificationModel, active: Boolean) {
        runMutation(
            successMessage = if (active) "Notification activated." else "Notification archived."
        ) {
            adminRepository.toggleNotificationActive(notification, active)
        }
    }

    fun deleteNotification(notification: NotificationModel) {
        runMutation(successMessage = "Notification deleted.") {
            adminRepository.deleteNotification(notification)
        }
    }

    fun saveGlobalSettings(settings: AppSettingsModel) {
        runMutation(successMessage = "Global app settings saved.") {
            adminRepository.saveGlobalSettings(settings)
        }
    }

    private fun runMutation(
        successMessage: String,
        onSuccess: () -> Unit = {},
        block: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val result = block()
            _isBusy.value = false
            result.onSuccess {
                _feedbackMessage.value = successMessage
                onSuccess()
            }.onFailure { err ->
                _errorMessage.value = friendlyFirestoreMessage(err, "Operation failed.")
            }
        }
    }

    private data class CoreAdminData(
        val isLoading: Boolean,
        val categories: List<CategoryModel>,
        val websites: List<WebsiteModel>,
        val users: List<UserProfileModel>,
        val admins: List<AdminRecordModel>,
        val notifications: List<NotificationModel>
    )

    private data class ControlState(
        val isBusy: Boolean,
        val errorMessage: String?,
        val feedbackMessage: String?,
        val activeSection: AdminSection,
        val selectedUserId: String?
    )

    private data class FilterState(
        val userSearchQuery: String,
        val userStatusFilter: String,
        val logTargetFilter: String,
        val activeUserWindow24h: Boolean
    )

    private companion object {
        const val TAG = "AdminViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
