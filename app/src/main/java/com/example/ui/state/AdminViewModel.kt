package com.example.ui.state

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ActivityLogModel
import com.example.data.firebase.AdminPermission
import com.example.data.firebase.AdminRecordModel
import com.example.data.firebase.AdminRole
import com.example.data.firebase.AppSettingsModel
import com.example.data.firebase.AppUpdateModel
import com.example.data.firebase.AuthSessionInfo
import com.example.data.firebase.CategoryModel
import com.example.data.firebase.FirebaseConstants
import com.example.data.firebase.GithubReleaseUrlValidator
import com.example.data.firebase.NotificationModel
import com.example.data.firebase.RoleChangeRequest
import com.example.data.firebase.UpdateType
import com.example.data.firebase.UserFavouriteModel
import com.example.data.firebase.UserProfileModel
import com.example.data.firebase.UserVisitModel
import com.example.data.firebase.WebsiteModel
import com.example.data.firebase.findFirestoreException
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.firebase.isBootstrapSuperAdminEmail
import com.example.data.firebase.isRoleAuditLog
import com.example.data.local.SeedData
import com.example.data.repository.NexoraAdminRepository
import com.example.data.repository.NexoraUpdateRepository
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AdminSection(val label: String) {
    OVERVIEW("Overview"),
    TOTAL_USERS("Total Users"),
    ACTIVE_USERS("Active Users"),
    USER_MANAGEMENT("User Management"),
    USER_DETAILS("User Details"),
    ADMIN_MANAGEMENT("Admin Management"),
    CONTENT("Content"),
    NOTIFICATIONS("Notifications"),
    APP_UPDATES("App Updates"),
    SETTINGS("App Settings"),
    ACTIVITY_LOGS("Activity Logs"),
    PROFILE("Admin Profile")
}

@Immutable
data class AdminStaffEntry(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?,
    val role: AdminRole,
    val roleLabel: String,
    val permissions: Set<AdminPermission>,
    val grantedByUid: String,
    val updatedByUid: String?,
    val createdAt: Timestamp?,
    val updatedAt: Timestamp?,
    val isBootstrapOwner: Boolean,
    val isSelf: Boolean,
    val isLastSuperAdmin: Boolean,
    val isPendingBackendRecord: Boolean
)

@Immutable
data class AdminDirectoryUser(
    val profile: UserProfileModel,
    val role: AdminRole,
    val permissions: Set<AdminPermission>,
    val isBootstrapOwner: Boolean,
    val isSelf: Boolean,
    val isLastSuperAdmin: Boolean
)

@Immutable
data class AdminDashboardUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
    val activeSection: AdminSection = AdminSection.OVERVIEW,
    val currentRole: AdminRole = AdminRole.USER,
    val currentPermissions: Set<AdminPermission> = emptySet(),
    val allowedSections: Set<AdminSection> = setOf(AdminSection.OVERVIEW, AdminSection.PROFILE),
    val isRoleBackendConfigured: Boolean = false,
    val roleBackendUrl: String = "",
    val categories: List<CategoryModel> = emptyList(),
    val websites: List<WebsiteModel> = emptyList(),
    val categoryCounts: Map<String, Int> = emptyMap(),
    val users: List<UserProfileModel> = emptyList(),
    val admins: List<AdminRecordModel> = emptyList(),
    val staffEntries: List<AdminStaffEntry> = emptyList(),
    val userRolesByUid: Map<String, AdminRole> = emptyMap(),
    val superAdminCount: Int = 0,
    val adminCount: Int = 0,
    val moderatorCount: Int = 0,
    val notifications: List<NotificationModel> = emptyList(),
    val appUpdates: List<AppUpdateModel> = emptyList(),
    val activeAppUpdate: AppUpdateModel? = null,
    val activityLogs: List<ActivityLogModel> = emptyList(),
    val roleChangeLogs: List<ActivityLogModel> = emptyList(),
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
    val adminMgmtSearchQuery: String = "",
    val adminMgmtRoleFilter: String = "all",
    val filteredAdminMgmtUsers: List<AdminDirectoryUser> = emptyList(),
    val logTargetFilter: String = "all",
    val filteredLogs: List<ActivityLogModel> = emptyList(),
    val activeUserWindow24h: Boolean = true
) {
    fun hasPermission(permission: AdminPermission): Boolean =
        currentRole.isSuperAdmin || permission in currentPermissions
}

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val adminRepository: NexoraAdminRepository,
    private val updateRepository: NexoraUpdateRepository,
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
    private val _adminMgmtSearchQuery = MutableStateFlow("")
    private val _adminMgmtRoleFilter = MutableStateFlow("all")
    private val _logTargetFilter = MutableStateFlow("all")
    private val _activeUserWindow24h = MutableStateFlow(true)
    private val _selectedUserId = MutableStateFlow<String?>(null)

    private val initialRole = if (isBootstrapAdmin) AdminRole.SUPER_ADMIN else AdminRole.USER
    private val initialPermissions = if (isBootstrapAdmin) AdminPermission.entries.toSet() else emptySet()

    private val accessStateFlow: StateFlow<AdminAccessSnapshot> =
        adminRepository.observeOwnAdminRecord(adminUid)
            .map { record ->
                val role = AdminRole.fromAdminRecord(record, isBootstrapAdmin)
                val perms = AdminPermission.resolve(record, isBootstrapAdmin)
                AdminAccessSnapshot(
                    loaded = true,
                    record = record,
                    role = role,
                    permissions = perms
                )
            }
            .catch { error ->
                val fsError = findFirestoreException(error)
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing own admin role", fsError ?: error)
                emit(
                    AdminAccessSnapshot(
                        loaded = true,
                        record = null,
                        role = initialRole,
                        permissions = initialPermissions
                    )
                )
            }
            .onEach {
                adminRepository.setCurrentActorRole(it.role)
                updateRepository.setCurrentActorRole(it.role)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = AdminAccessSnapshot(
                    loaded = isBootstrapAdmin,
                    record = null,
                    role = initialRole,
                    permissions = initialPermissions
                )
            )

    init {
        adminRepository.setCurrentActorRole(initialRole)
        updateRepository.setCurrentActorRole(initialRole)
        viewModelScope.launch {
            if (isBootstrapAdmin) {
                adminRepository.bootstrapSuperAdminIfConfigured().onFailure { err ->
                    Log.w(TAG, "Bootstrap Super Admin backend sync skipped", err)
                }
            }
            val access = accessStateFlow.first { it.loaded }
            if (access.canManageContent) {
                adminRepository.seedDefaultDirectoryIfEmpty(
                    canManageSettings = access.canManageSettings,
                    canManageNotifications = access.canManageNotifications
                )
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

    private val usersStream: Flow<Pair<Boolean, List<UserProfileModel>>> =
        accessStateFlow
            .map { it.loaded to it.canManageUsers }
            .distinctUntilChanged()
            .flatMapLatest { (loaded, canManageUsers) ->
                when {
                    !loaded -> flowOf(false to emptyList())
                    !canManageUsers -> flowOf(true to emptyList())
                    else -> adminRepository.observeAllUsers(adminUid)
                        .map { true to it }
                        .safeAdminStream("users", true to emptyList())
                        .onStart { emit(false to emptyList()) }
                }
            }

    private val adminsStream: Flow<List<AdminRecordModel>> =
        accessStateFlow
            .map { it.role.isSuperAdmin }
            .distinctUntilChanged()
            .flatMapLatest { isSuperAdmin ->
                if (!isSuperAdmin) {
                    flowOf(emptyList())
                } else {
                    adminRepository.observeAllAdmins(adminUid)
                        .safeAdminStream("admins", emptyList())
                        .onStart { emit(emptyList()) }
                }
            }

    private val notificationsStream = adminRepository.observeAllNotifications(adminUid)
        .safeAdminStream("notifications", emptyList())
        .onStart { emit(emptyList()) }

    private val logsStream: Flow<List<ActivityLogModel>> =
        accessStateFlow
            .map { it.canViewLogs }
            .distinctUntilChanged()
            .flatMapLatest { canViewLogs ->
                if (!canViewLogs) {
                    flowOf(emptyList())
                } else {
                    adminRepository.observeActivityLogs(adminUid)
                        .safeAdminStream("activity logs", emptyList())
                        .onStart { emit(emptyList()) }
                }
            }

    private val selectedUserActivityStream: Flow<Pair<List<UserFavouriteModel>, List<UserVisitModel>>> =
        combine(
            _selectedUserId,
            accessStateFlow.map { it.canManageUsers }.distinctUntilChanged()
        ) { targetUid, canManageUsers -> targetUid to canManageUsers }
            .flatMapLatest { (targetUid, canManageUsers) ->
                if (targetUid.isNullOrBlank() || !canManageUsers) {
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

    private val appUpdatesStream: Flow<List<AppUpdateModel>> =
        accessStateFlow
            .map { it.canManageSettings }
            .distinctUntilChanged()
            .flatMapLatest { canManageSettings ->
                if (!canManageSettings) {
                    flowOf(emptyList())
                } else {
                    updateRepository.observeAllAppUpdates(adminUid)
                        .safeAdminStream("app updates", emptyList())
                        .onStart { emit(emptyList()) }
                }
            }

    private val logsAndUserActivityFlow = combine(
        logsStream,
        selectedUserActivityStream,
        appUpdatesStream
    ) { logs, (favs, visits), appUpdates ->
        LogsAndActivity(logs, favs, visits, appUpdates)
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

    private val adminMgmtFilterFlow = combine(
        _adminMgmtSearchQuery,
        _adminMgmtRoleFilter
    ) { query, roleFilter -> query to roleFilter }

    private val filterFlow = combine(
        _userSearchQuery,
        _userStatusFilter,
        _logTargetFilter,
        _activeUserWindow24h,
        adminMgmtFilterFlow
    ) { userQuery, statusFilter, logFilter, window24h, (mgmtQuery, mgmtRoleFilter) ->
        FilterState(userQuery, statusFilter, logFilter, window24h, mgmtQuery, mgmtRoleFilter)
    }

    val uiState: StateFlow<AdminDashboardUiState> = combine(
        coreDataFlow,
        accessStateFlow,
        logsAndUserActivityFlow,
        controlFlow,
        filterFlow
    ) { core, access, logsData, ctrl, filters ->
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

        val userByUid = core.users.associateBy { it.uid.ifBlank { it.id } }
        val staffEntries = if (access.role.isSuperAdmin) {
            buildStaffEntries(core.admins, userByUid)
        } else {
            emptyList()
        }
        val superAdminCount = staffEntries.count { it.role == AdminRole.SUPER_ADMIN }
        val adminCount = staffEntries.count { it.role == AdminRole.ADMIN }
        val moderatorCount = staffEntries.count { it.role == AdminRole.MODERATOR }

        val staffByUid = staffEntries.associateBy { it.uid }
        val userRolesByUid = if (access.role.isSuperAdmin) {
            buildMap {
                staffEntries.forEach { put(it.uid, it.role) }
                core.users.forEach { u ->
                    val uid = u.uid.ifBlank { u.id }
                    if (uid !in this && isBootstrapSuperAdminEmail(u.email)) {
                        put(uid, AdminRole.SUPER_ADMIN)
                    }
                }
            }
        } else {
            mapOf(adminUid to access.role)
        }

        val mgmtQuery = filters.adminMgmtSearchQuery.trim()
        val filteredAdminMgmtUsers = if (access.role.isSuperAdmin) {
            core.users.map { profile ->
                val uid = profile.uid.ifBlank { profile.id }
                val staff = staffByUid[uid]
                val isOwner = staff?.isBootstrapOwner == true || isBootstrapSuperAdminEmail(profile.email)
                val resolvedRole = staff?.role ?: if (isOwner) AdminRole.SUPER_ADMIN else AdminRole.USER
                val resolvedPerms = staff?.permissions ?: if (isOwner) AdminPermission.entries.toSet() else emptySet()
                AdminDirectoryUser(
                    profile = profile,
                    role = resolvedRole,
                    permissions = resolvedPerms,
                    isBootstrapOwner = isOwner,
                    isSelf = uid == adminUid,
                    isLastSuperAdmin = resolvedRole == AdminRole.SUPER_ADMIN && superAdminCount <= 1
                )
            }.filter { entry ->
                val matchesRole = filters.adminMgmtRoleFilter == "all" ||
                    entry.role.key == filters.adminMgmtRoleFilter
                val u = entry.profile
                val matchesQuery = mgmtQuery.isBlank() ||
                    u.displayName.contains(mgmtQuery, ignoreCase = true) ||
                    u.email.contains(mgmtQuery, ignoreCase = true) ||
                    u.uid.contains(mgmtQuery, ignoreCase = true) ||
                    entry.role.displayName.contains(mgmtQuery, ignoreCase = true)
                matchesRole && matchesQuery
            }.sortedWith(
                compareByDescending<AdminDirectoryUser> { it.role.rank }
                    .thenBy { it.profile.displayName.lowercase() }
            )
        } else {
            emptyList()
        }

        val logs = logsData.logs
        val filteredLogs = if (filters.logTargetFilter == "all") {
            logs
        } else {
            logs.filter { it.targetType.equals(filters.logTargetFilter, ignoreCase = true) }
        }
        val roleChangeLogs = logs.filter(::isRoleAuditLog)

        val selectedUser = ctrl.selectedUserId?.let { id ->
            core.users.firstOrNull { it.uid == id || it.id == id }
        }
        val allowedSections = computeAllowedSections(access.role, access.permissions)

        AdminDashboardUiState(
            isLoading = !access.loaded || core.isLoading,
            isBusy = ctrl.isBusy,
            errorMessage = ctrl.errorMessage,
            feedbackMessage = ctrl.feedbackMessage,
            activeSection = ctrl.activeSection,
            currentRole = access.role,
            currentPermissions = access.permissions,
            allowedSections = allowedSections,
            isRoleBackendConfigured = adminRepository.isRoleBackendConfigured,
            roleBackendUrl = adminRepository.roleBackendUrl,
            categories = core.categories,
            websites = core.websites,
            categoryCounts = counts,
            users = core.users,
            admins = core.admins,
            staffEntries = staffEntries,
            userRolesByUid = userRolesByUid,
            superAdminCount = superAdminCount,
            adminCount = adminCount,
            moderatorCount = moderatorCount,
            notifications = core.notifications,
            appUpdates = logsData.appUpdates,
            activeAppUpdate = logsData.appUpdates.firstOrNull { it.isActive },
            activityLogs = logs,
            roleChangeLogs = roleChangeLogs,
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
            selectedUserFavourites = logsData.favourites,
            selectedUserVisits = logsData.visits,
            adminMgmtSearchQuery = filters.adminMgmtSearchQuery,
            adminMgmtRoleFilter = filters.adminMgmtRoleFilter,
            filteredAdminMgmtUsers = filteredAdminMgmtUsers,
            logTargetFilter = filters.logTargetFilter,
            filteredLogs = filteredLogs,
            activeUserWindow24h = filters.activeUserWindow24h
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = AdminDashboardUiState(
                currentRole = initialRole,
                currentPermissions = initialPermissions,
                allowedSections = computeAllowedSections(initialRole, initialPermissions),
                isRoleBackendConfigured = adminRepository.isRoleBackendConfigured,
                roleBackendUrl = adminRepository.roleBackendUrl
            )
        )

    private fun buildStaffEntries(
        records: List<AdminRecordModel>,
        userByUid: Map<String, UserProfileModel>
    ): List<AdminStaffEntry> {
        val raw = mutableListOf<AdminStaffEntry>()
        var hasSelfBootstrap = false

        for (rec in records) {
            val uid = rec.uid.ifBlank { rec.id }
            val profile = userByUid[uid]
            val isSelf = uid == adminUid
            val isOwner = isBootstrapSuperAdminEmail(rec.email) || (isSelf && isBootstrapAdmin)
            if (isSelf && isBootstrapAdmin) hasSelfBootstrap = true
            val role = AdminRole.fromAdminRecord(rec, isOwner)
            val perms = AdminPermission.resolve(rec, isOwner)
            val pendingSync = isOwner && rec.role != AdminRole.SUPER_ADMIN.key
            raw.add(
                AdminStaffEntry(
                    uid = uid,
                    displayName = rec.displayName.ifBlank { profile?.displayName.orEmpty() }
                        .ifBlank { rec.email.substringBefore('@') }
                        .ifBlank { "Administrator" },
                    email = rec.email.ifBlank { profile?.email.orEmpty() },
                    photoUrl = profile?.photoUrl ?: if (isSelf) session.photoUrl else null,
                    role = role,
                    roleLabel = role.displayName,
                    permissions = perms,
                    grantedByUid = rec.grantedByUid,
                    updatedByUid = rec.updatedByUid,
                    createdAt = rec.createdAt,
                    updatedAt = rec.updatedAt,
                    isBootstrapOwner = isOwner,
                    isSelf = isSelf,
                    isLastSuperAdmin = false,
                    isPendingBackendRecord = pendingSync
                )
            )
        }

        if (isBootstrapAdmin && !hasSelfBootstrap) {
            val profile = userByUid[adminUid]
            raw.add(
                AdminStaffEntry(
                    uid = adminUid,
                    displayName = session.displayName.ifBlank { profile?.displayName.orEmpty() }
                        .ifBlank { "Primary Owner" },
                    email = session.email,
                    photoUrl = session.photoUrl ?: profile?.photoUrl,
                    role = AdminRole.SUPER_ADMIN,
                    roleLabel = AdminRole.SUPER_ADMIN.displayName,
                    permissions = AdminPermission.entries.toSet(),
                    grantedByUid = adminUid,
                    updatedByUid = null,
                    createdAt = profile?.createdAt,
                    updatedAt = null,
                    isBootstrapOwner = true,
                    isSelf = true,
                    isLastSuperAdmin = false,
                    isPendingBackendRecord = true
                )
            )
        }

        val superCount = raw.count { it.role == AdminRole.SUPER_ADMIN }
        return raw.map { entry ->
            entry.copy(isLastSuperAdmin = entry.role == AdminRole.SUPER_ADMIN && superCount <= 1)
        }.sortedWith(
            compareByDescending<AdminStaffEntry> { it.role.rank }
                .thenByDescending { it.isBootstrapOwner }
                .thenBy { it.displayName.lowercase() }
        )
    }

    fun selectSection(section: AdminSection) {
        val current = accessStateFlow.value
        val allowed = computeAllowedSections(current.role, current.permissions)
        if (section !in allowed && section != AdminSection.OVERVIEW && section != AdminSection.PROFILE) {
            return
        }
        if (section != AdminSection.USER_DETAILS) {
            previousSectionBeforeDetails = section
        }
        _activeSection.value = section
    }

    fun openUserDetails(user: UserProfileModel) {
        if (!accessStateFlow.value.canManageUsers) return
        if (_activeSection.value != AdminSection.USER_DETAILS) {
            previousSectionBeforeDetails = _activeSection.value
        }
        _selectedUserId.value = user.uid.ifBlank { user.id }
        _activeSection.value = AdminSection.USER_DETAILS
    }

    fun navigateBackFromDetails() {
        val allowed = computeAllowedSections(accessStateFlow.value.role, accessStateFlow.value.permissions)
        _activeSection.value = if (previousSectionBeforeDetails in allowed) {
            previousSectionBeforeDetails
        } else {
            AdminSection.OVERVIEW
        }
    }

    fun updateUserSearch(query: String) {
        _userSearchQuery.value = query
    }

    fun updateUserStatusFilter(filter: String) {
        _userStatusFilter.value = filter
    }

    fun updateAdminMgmtSearch(query: String) {
        _adminMgmtSearchQuery.value = query
    }

    fun updateAdminMgmtRoleFilter(roleKey: String) {
        _adminMgmtRoleFilter.value = roleKey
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

    fun setUserRole(request: RoleChangeRequest, onSuccess: () -> Unit) {
        if (!accessStateFlow.value.role.isSuperAdmin) {
            _errorMessage.value = "Only a Super Admin can modify administrator roles."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val result = if (request.newRole == AdminRole.USER) {
                adminRepository.revokeAdminAccess(request.targetUid, request.reason)
            } else {
                adminRepository.setUserRole(
                    targetUid = request.targetUid,
                    role = request.newRole,
                    permissions = request.newPermissions,
                    reason = request.reason
                )
            }
            _isBusy.value = false
            result.onSuccess { res ->
                val suffix = if (res.changed && !res.claimsSynced) {
                    " (Firestore role saved; Auth claim sync will retry.)"
                } else {
                    ""
                }
                _feedbackMessage.value = res.message + suffix
                onSuccess()
            }.onFailure { err ->
                _errorMessage.value = err.message?.takeIf { it.isNotBlank() }
                    ?: "Could not update administrator role."
            }
        }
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
        val canManageSettings = accessStateFlow.value.canManageSettings
        runMutation(successMessage = "Default curated directory restored.") {
            adminRepository.restoreDefaultDirectory(canManageSettings = canManageSettings)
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

    fun saveAppUpdate(
        id: String?,
        versionName: String,
        versionCode: Int,
        releaseNotes: String,
        downloadUrl: String,
        updateType: UpdateType,
        isActive: Boolean,
        onSuccess: () -> Unit
    ) {
        val cleanVersion = GithubReleaseUrlValidator.normalizeVersionName(versionName)
        val successMsg = when {
            id.isNullOrBlank() && isActive -> "Published NEXORA v$cleanVersion (Build $versionCode)."
            id.isNullOrBlank() -> "Saved draft release v$cleanVersion."
            else -> "Updated NEXORA v$cleanVersion."
        }
        runMutation(successMessage = successMsg, onSuccess = onSuccess) {
            updateRepository.saveAppUpdate(
                id = id,
                rawVersionName = versionName,
                versionCode = versionCode,
                rawReleaseNotes = releaseNotes,
                rawDownloadUrl = downloadUrl,
                updateType = updateType,
                isActive = isActive
            )
        }
    }

    fun toggleAppUpdateActive(update: AppUpdateModel, active: Boolean) {
        runMutation(
            successMessage = if (active) {
                "Activated ${update.formattedVersion}."
            } else {
                "Deactivated ${update.formattedVersion}."
            }
        ) {
            updateRepository.toggleAppUpdateActive(update, active)
        }
    }

    fun deleteAppUpdate(update: AppUpdateModel) {
        runMutation(successMessage = "Deleted release ${update.formattedVersion}.") {
            updateRepository.deleteAppUpdate(update)
        }
    }

    fun sendAppUpdateNotification(updateId: String, onSuccess: () -> Unit) {
        if (!accessStateFlow.value.canManageSettings) {
            _errorMessage.value = "You need the Manage Settings permission to send update notifications."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val result = updateRepository.notifyAppUpdate(updateId)
            _isBusy.value = false
            result.onSuccess { res ->
                val summary = if (res.targetCount == 0) {
                    res.message.ifBlank { "No eligible registered Android devices to notify." }
                } else {
                    "Sent to ${res.sentCount}/${res.targetCount} device(s)" +
                        (if (res.failureCount > 0) " (${res.failureCount} failed)" else "") +
                        (if (res.invalidTokensRemoved > 0) ", ${res.invalidTokensRemoved} stale removed" else "") +
                        "."
                }
                _feedbackMessage.value = summary
                onSuccess()
            }.onFailure { err ->
                _errorMessage.value = err.message?.takeIf { it.isNotBlank() }
                    ?: "Could not send app update notification."
            }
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

    private data class AdminAccessSnapshot(
        val loaded: Boolean,
        val record: AdminRecordModel?,
        val role: AdminRole,
        val permissions: Set<AdminPermission>
    ) {
        val canManageUsers: Boolean get() = role.isSuperAdmin || AdminPermission.MANAGE_USERS in permissions
        val canManageContent: Boolean get() = role.isSuperAdmin || AdminPermission.MANAGE_CONTENT in permissions
        val canManageSettings: Boolean get() = role.isSuperAdmin || AdminPermission.MANAGE_SETTINGS in permissions
        val canManageNotifications: Boolean get() = role.isSuperAdmin || AdminPermission.MANAGE_NOTIFICATIONS in permissions
        val canViewLogs: Boolean get() = role.isSuperAdmin || AdminPermission.VIEW_LOGS in permissions
    }

    private data class CoreAdminData(
        val isLoading: Boolean,
        val categories: List<CategoryModel>,
        val websites: List<WebsiteModel>,
        val users: List<UserProfileModel>,
        val admins: List<AdminRecordModel>,
        val notifications: List<NotificationModel>
    )

    private data class LogsAndActivity(
        val logs: List<ActivityLogModel>,
        val favourites: List<UserFavouriteModel>,
        val visits: List<UserVisitModel>,
        val appUpdates: List<AppUpdateModel>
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
        val activeUserWindow24h: Boolean,
        val adminMgmtSearchQuery: String,
        val adminMgmtRoleFilter: String
    )

    private companion object {
        const val TAG = "AdminViewModel"
        const val STOP_TIMEOUT_MS = 5000L

        fun computeAllowedSections(
            role: AdminRole,
            permissions: Set<AdminPermission>
        ): Set<AdminSection> {
            val allowed = mutableSetOf(AdminSection.OVERVIEW, AdminSection.PROFILE)
            if (role.isSuperAdmin || AdminPermission.MANAGE_USERS in permissions) {
                allowed += AdminSection.TOTAL_USERS
                allowed += AdminSection.ACTIVE_USERS
                allowed += AdminSection.USER_MANAGEMENT
                allowed += AdminSection.USER_DETAILS
            }
            if (role.isSuperAdmin) {
                allowed += AdminSection.ADMIN_MANAGEMENT
            }
            if (role.isSuperAdmin || AdminPermission.MANAGE_CONTENT in permissions) {
                allowed += AdminSection.CONTENT
            }
            if (role.isSuperAdmin || AdminPermission.MANAGE_NOTIFICATIONS in permissions) {
                allowed += AdminSection.NOTIFICATIONS
            }
            if (role.isSuperAdmin || AdminPermission.MANAGE_SETTINGS in permissions) {
                allowed += AdminSection.APP_UPDATES
                allowed += AdminSection.SETTINGS
            }
            if (role.isSuperAdmin || AdminPermission.VIEW_LOGS in permissions) {
                allowed += AdminSection.ACTIVITY_LOGS
            }
            return allowed
        }
    }
}
