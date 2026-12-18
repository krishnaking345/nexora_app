package com.example.ui.state

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.auth.isBootstrapAdminSession
import com.example.data.firebase.AdminPermission
import com.example.data.firebase.AdminRecordModel
import com.example.data.firebase.AdminRole
import com.example.data.firebase.AppSettingsModel
import com.example.data.firebase.AppUpdateModel
import com.example.data.firebase.AuthSessionInfo
import com.example.data.firebase.CategoryModel
import com.example.data.firebase.GithubReleaseUrlValidator
import com.example.data.firebase.NotificationModel
import com.example.data.firebase.UserProfileModel
import com.example.data.firebase.UserVisitModel
import com.example.data.firebase.WebsiteModel
import com.example.data.firebase.findFirestoreException
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.repository.NexoraFirestoreRepository
import com.example.data.repository.NexoraUpdateRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class WebsiteUiModel(
    val website: WebsiteModel,
    val categoryName: String,
    val categoryIconKey: String,
    val categoryAccentHex: Long,
    val favourite: Boolean = false,
    val visitCount: Long = 0L,
    val lastVisitedAtMillis: Long? = null
)

@Immutable
data class NovaMainUiState(
    val isLoaded: Boolean = false,
    val errorMessage: String? = null,
    val categories: List<CategoryModel> = emptyList(),
    val categoryCounts: Map<String, Int> = emptyMap(),
    val allWebsites: List<WebsiteUiModel> = emptyList(),
    val featuredWebsites: List<WebsiteUiModel> = emptyList(),
    val trendingWebsites: List<WebsiteUiModel> = emptyList(),
    val recentlyAddedWebsites: List<WebsiteUiModel> = emptyList(),
    val favourites: List<WebsiteUiModel> = emptyList(),
    val recentlyVisited: List<WebsiteUiModel> = emptyList(),
    val notifications: List<NotificationModel> = emptyList(),
    val latestActiveUpdate: AppUpdateModel? = null,
    val availableUpdate: AppUpdateModel? = null,
    val settings: AppSettingsModel = AppSettingsModel(),
    val userProfile: UserProfileModel? = null,
    val ownAdminRecord: AdminRecordModel? = null,
    val adminCheckLoaded: Boolean = false,
    val isVerifiedAdmin: Boolean = false,
    val currentRole: AdminRole = AdminRole.USER,
    val currentPermissions: Set<AdminPermission> = emptySet(),
    val session: AuthSessionInfo = AuthSessionInfo("", "", "", null, false),
    val searchQuery: String = "",
    val selectedCategoryId: String? = null,
    val searchResults: List<WebsiteUiModel> = emptyList(),
    val searchSuggestions: List<String> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val feedbackMessage: String? = null
)

class NovaViewModel(
    private val repository: NexoraFirestoreRepository,
    private val updateRepository: NexoraUpdateRepository,
    val session: AuthSessionInfo
) : ViewModel() {

    private val uid: String = session.uid
    private val bootstrapAdmin: Boolean = isBootstrapAdminSession(session)

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _feedbackMessage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            repository.syncCurrentUserProfile().onFailure { err ->
                Log.w(TAG, "Profile sync warning", err)
            }
        }
    }

    private fun <T> Flow<T>.safeStream(label: String, fallback: T): Flow<T> =
        catch { error ->
            val fsError = findFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing $label", root)
            _errorMessage.value = friendlyFirestoreMessage(root, "Could not sync $label.")
            emit(fallback)
        }

    private val categoriesStream: Flow<Pair<Boolean, List<CategoryModel>>> =
        repository.observePublishedCategories(uid)
            .map { true to it }
            .safeStream("categories", true to emptyList())
            .onStart { emit(false to emptyList()) }

    private val websitesStream: Flow<Pair<Boolean, List<WebsiteModel>>> =
        repository.observePublishedWebsites(uid)
            .map { true to it }
            .safeStream("websites", true to emptyList())
            .onStart { emit(false to emptyList()) }

    private val favouritesStream: Flow<Set<String>> =
        repository.observeUserFavourites(uid)
            .safeStream("favourites", emptySet())
            .onStart { emit(emptySet()) }

    private val visitsStream: Flow<Map<String, UserVisitModel>> =
        repository.observeUserVisits(uid)
            .safeStream("visits", emptyMap())
            .onStart { emit(emptyMap()) }

    private val notificationsStream: Flow<List<NotificationModel>> =
        repository.observeActiveNotifications(uid)
            .safeStream("notifications", emptyList())
            .onStart { emit(emptyList()) }

    private val settingsStream: Flow<AppSettingsModel> =
        repository.observeGlobalSettings(uid)
            .safeStream("settings", AppSettingsModel())
            .onStart { emit(AppSettingsModel()) }

    private val profileStream: Flow<UserProfileModel?> =
        repository.observeUserProfile(uid)
            .safeStream("profile", null)
            .onStart { emit(null) }

    private val adminRecordStream: Flow<Pair<Boolean, AdminRecordModel?>> =
        repository.observeOwnAdminRecord(uid)
            .map { true to it }
            .catch { error ->
                val fsError = findFirestoreException(error)
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error checking admin record", fsError ?: error)
                emit(true to null)
            }
            .onStart { emit(bootstrapAdmin to null) }

    private val activeUpdatesStream: Flow<List<AppUpdateModel>> =
        updateRepository.observeActiveAppUpdates(uid)
            .catch { error ->
                val fsError = findFirestoreException(error)
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error checking active app updates", fsError ?: error)
                emit(emptyList())
            }
            .onStart { emit(emptyList()) }

    private val catalogSnapshotFlow: Flow<CatalogSnapshot> = combine(
        categoriesStream,
        websitesStream,
        favouritesStream,
        visitsStream
    ) { (catsLoaded, categories), (sitesLoaded, websites), favouriteIds, visitMap ->
        val catMap = categories.associateBy { it.id }
        val counts = HashMap<String, Int>(categories.size)
        for (site in websites) {
            counts[site.categoryId] = (counts[site.categoryId] ?: 0) + 1
        }
        val allUi = websites.map { site ->
            val cat = catMap[site.categoryId]
            val visit = visitMap[site.id]
            WebsiteUiModel(
                website = site,
                categoryName = cat?.name ?: "General",
                categoryIconKey = cat?.iconKey ?: "language",
                categoryAccentHex = cat?.accentHex ?: site.accentHex,
                favourite = site.id in favouriteIds,
                visitCount = visit?.visitCount ?: 0L,
                lastVisitedAtMillis = visit?.lastVisitedAt?.toDate()?.time
            )
        }
        val featuredUi = allUi.filter { it.website.featured }
        val trendingUi = allUi.filter { it.website.trending }
        val recentAddedUi = allUi.sortedByDescending { it.website.createdAt?.toDate()?.time ?: 0L }.take(8)
        val favUi = allUi.filter { it.favourite }
        val visitedUi = allUi
            .filter { it.visitCount > 0L }
            .sortedByDescending { it.lastVisitedAtMillis ?: 0L }

        CatalogSnapshot(
            isLoaded = catsLoaded && sitesLoaded,
            categories = categories,
            categoryCounts = counts,
            all = allUi,
            featured = featuredUi,
            trending = trendingUi,
            recentlyAdded = recentAddedUi,
            favourites = favUi,
            recentlyVisited = visitedUi
        )
    }.flowOn(Dispatchers.Default)

    private val accountSnapshotFlow: Flow<AccountSnapshot> = combine(
        notificationsStream,
        activeUpdatesStream,
        settingsStream,
        profileStream,
        adminRecordStream
    ) { notifications, activeUpdates, settings, profile, (adminLoaded, adminRecord) ->
        val resolvedRole = AdminRole.fromAdminRecord(adminRecord, bootstrapAdmin)
        val resolvedPermissions = AdminPermission.resolve(adminRecord, bootstrapAdmin)
        val latestUpdate = activeUpdates.firstOrNull()
        val availableUpdate = latestUpdate?.takeIf {
            GithubReleaseUrlValidator.isNewerThanInstalled(it, BuildConfig.VERSION_CODE)
        }
        AccountSnapshot(
            notifications = notifications,
            latestActiveUpdate = latestUpdate,
            availableUpdate = availableUpdate,
            settings = settings,
            userProfile = profile,
            ownAdminRecord = adminRecord,
            adminCheckLoaded = adminLoaded || bootstrapAdmin,
            isVerifiedAdmin = resolvedRole.hasPanelAccess,
            currentRole = resolvedRole,
            currentPermissions = resolvedPermissions
        )
    }

    private val uiFiltersFlow: Flow<UiFilterSnapshot> = combine(
        _searchQuery,
        _selectedCategoryId,
        repository.preferencesFlow,
        _errorMessage,
        _feedbackMessage
    ) { query, catId, prefs, errorMsg, feedbackMsg ->
        UiFilterSnapshot(query, catId, prefs, errorMsg, feedbackMsg)
    }

    val mainUiState: StateFlow<NovaMainUiState> = combine(
        catalogSnapshotFlow,
        accountSnapshotFlow,
        uiFiltersFlow
    ) { catalog, account, filters ->
        val trimmed = filters.query.trim()
        val filtered = catalog.all.filter { item ->
            val matchesCategory = filters.selectedCategoryId == null ||
                item.website.categoryId == filters.selectedCategoryId
            val matchesQuery = if (trimmed.isBlank()) {
                true
            } else {
                item.website.name.contains(trimmed, ignoreCase = true) ||
                    item.website.description.contains(trimmed, ignoreCase = true) ||
                    item.categoryName.contains(trimmed, ignoreCase = true) ||
                    item.website.url.contains(trimmed, ignoreCase = true)
            }
            matchesCategory && matchesQuery
        }

        val suggestions = if (trimmed.isBlank()) {
            filters.preferences.recentSearches
        } else {
            catalog.all
                .filter {
                    it.website.name.contains(trimmed, ignoreCase = true) ||
                        it.categoryName.contains(trimmed, ignoreCase = true)
                }
                .flatMap { listOf(it.website.name, it.categoryName) }
                .distinct()
                .take(6)
        }

        NovaMainUiState(
            isLoaded = catalog.isLoaded,
            errorMessage = filters.errorMessage,
            categories = catalog.categories,
            categoryCounts = catalog.categoryCounts,
            allWebsites = catalog.all,
            featuredWebsites = catalog.featured,
            trendingWebsites = catalog.trending,
            recentlyAddedWebsites = catalog.recentlyAdded,
            favourites = catalog.favourites,
            recentlyVisited = catalog.recentlyVisited,
            notifications = account.notifications,
            latestActiveUpdate = account.latestActiveUpdate,
            availableUpdate = account.availableUpdate,
            settings = account.settings,
            userProfile = account.userProfile,
            ownAdminRecord = account.ownAdminRecord,
            adminCheckLoaded = account.adminCheckLoaded,
            isVerifiedAdmin = account.isVerifiedAdmin,
            currentRole = account.currentRole,
            currentPermissions = account.currentPermissions,
            session = session,
            searchQuery = filters.query,
            selectedCategoryId = filters.selectedCategoryId,
            searchResults = filtered,
            searchSuggestions = suggestions,
            preferences = filters.preferences,
            feedbackMessage = filters.feedbackMessage
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = NovaMainUiState(
                session = session,
                adminCheckLoaded = bootstrapAdmin,
                isVerifiedAdmin = bootstrapAdmin,
                currentRole = if (bootstrapAdmin) AdminRole.SUPER_ADMIN else AdminRole.USER,
                currentPermissions = if (bootstrapAdmin) AdminPermission.entries.toSet() else emptySet()
            )
        )

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun submitSearchQuery(query: String) {
        _searchQuery.value = query
        viewModelScope.launch {
            repository.addSearchQuery(query)
        }
    }

    fun selectCategoryFilter(categoryId: String?) {
        _selectedCategoryId.value = categoryId
    }

    fun toggleFavourite(item: WebsiteUiModel) {
        viewModelScope.launch {
            repository.toggleFavourite(item.website.id, item.favourite).onFailure { err ->
                _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not update favourite.")
            }
        }
    }

    fun recordVisit(websiteId: String) {
        viewModelScope.launch {
            repository.recordVisit(websiteId).onFailure { err ->
                Log.w(TAG, "Failed to record visit", err)
            }
        }
    }

    fun clearRecentVisits() {
        viewModelScope.launch {
            repository.clearRecentVisits()
                .onSuccess { _feedbackMessage.value = "Recently visited history cleared." }
                .onFailure { err ->
                    _feedbackMessage.value = friendlyFirestoreMessage(err, "Could not clear history.")
                }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
            _feedbackMessage.value = "Search suggestions cleared."
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setLowEndPerformanceMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setLowEndPerformanceMode(enabled)
        }
    }

    fun dismissUpdateLater(versionCode: Int) {
        if (versionCode <= 0) return
        viewModelScope.launch {
            repository.setDismissedUpdateVersionCode(versionCode)
        }
    }

    fun markNotificationPromptShown() {
        viewModelScope.launch {
            repository.setNotificationPromptShown(true)
        }
    }

    fun syncFcmToken(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            updateRepository.registerDeviceFcmToken(appContext)
        }
    }

    suspend fun unregisterFcmToken() {
        updateRepository.unregisterCurrentDeviceFcmToken()
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
        _errorMessage.value = null
    }

    private data class CatalogSnapshot(
        val isLoaded: Boolean,
        val categories: List<CategoryModel>,
        val categoryCounts: Map<String, Int>,
        val all: List<WebsiteUiModel>,
        val featured: List<WebsiteUiModel>,
        val trending: List<WebsiteUiModel>,
        val recentlyAdded: List<WebsiteUiModel>,
        val favourites: List<WebsiteUiModel>,
        val recentlyVisited: List<WebsiteUiModel>
    )

    private data class AccountSnapshot(
        val notifications: List<NotificationModel>,
        val latestActiveUpdate: AppUpdateModel?,
        val availableUpdate: AppUpdateModel?,
        val settings: AppSettingsModel,
        val userProfile: UserProfileModel?,
        val ownAdminRecord: AdminRecordModel?,
        val adminCheckLoaded: Boolean,
        val isVerifiedAdmin: Boolean,
        val currentRole: AdminRole,
        val currentPermissions: Set<AdminPermission>
    )

    private data class UiFilterSnapshot(
        val query: String,
        val selectedCategoryId: String?,
        val preferences: UserPreferences,
        val errorMessage: String?,
        val feedbackMessage: String?
    )

    private companion object {
        const val TAG = "NovaViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
