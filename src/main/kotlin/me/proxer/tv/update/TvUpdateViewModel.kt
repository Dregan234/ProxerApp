package me.proxer.tv.update

import android.content.Context
import androidx.lifecycle.ViewModel
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.CompositeDisposable
import io.reactivex.schedulers.Schedulers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.proxer.app.R
import me.proxer.tv.tvString
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class TvUpdateViewModel(
    private val repository: UpdateRepository,
    private val context: Context
) : ViewModel() {

    private val disposables = CompositeDisposable()
    private val _uiState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private val _isCheckingManually = MutableStateFlow(false)
    val isCheckingManually: StateFlow<Boolean> = _isCheckingManually.asStateFlow()

    val isUpdateCheckEnabled: Boolean
        get() = repository.isEnabled

    val currentVersionName: String
        get() = repository.currentVersionName()

    private var autoCheckStarted = false

    init {
        repository.cleanupPendingApk()
    }

    fun checkAutomatically() {
        if (autoCheckStarted) return
        autoCheckStarted = true
        if (!repository.isEnabled) return

        disposables.add(
            repository.checkForUpdate(force = false)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { result ->
                        if (result is UpdateCheckResult.UpdateAvailable &&
                            _uiState.value is UpdateUiState.Idle
                        ) {
                            _uiState.value = UpdateUiState.Available(result.update)
                        }
                    },
                    { /* Automatic checks fail silently. */ }
                )
        )
    }

    fun checkManually() {
        if (_isCheckingManually.value) return

        _isCheckingManually.value = true
        disposables.add(
            repository.checkForUpdate(force = true)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .doFinally { _isCheckingManually.value = false }
                .subscribe(
                    { result ->
                        _uiState.value = when (result) {
                            is UpdateCheckResult.UpdateAvailable ->
                                UpdateUiState.Available(result.update)
                            UpdateCheckResult.UpToDate ->
                                UpdateUiState.UpToDate(repository.currentVersionName())
                            UpdateCheckResult.Disabled ->
                                UpdateUiState.Error(context.tvString(R.string.tv_updates_disabled_debug))
                            UpdateCheckResult.NotApplicable ->
                                UpdateUiState.Error(context.tvString(R.string.tv_update_disabled_play))
                            UpdateCheckResult.Throttled,
                            UpdateCheckResult.Suppressed ->
                                UpdateUiState.UpToDate(repository.currentVersionName())
                        }
                    },
                    { error -> _uiState.value = UpdateUiState.Error(error.toUserMessage()) }
                )
        )
    }

    fun startUpdate() {
        val available = _uiState.value as? UpdateUiState.Available ?: return
        val update = available.update

        _uiState.value = UpdateUiState.Downloading(
            update = update,
            receivedBytes = 0L,
            totalBytes = update.apkSize.takeIf { it > 0L }
        )

        disposables.add(
            repository.downloadApk(update)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { event ->
                        when (event) {
                            is UpdateDownloadEvent.Progress -> {
                                val current = _uiState.value
                                if (current is UpdateUiState.Downloading) {
                                    _uiState.value = current.copy(
                                        receivedBytes = event.progress.receivedBytes,
                                        totalBytes = event.progress.totalBytes ?: current.totalBytes
                                    )
                                }
                            }
                            UpdateDownloadEvent.Completed -> installPendingApk()
                        }
                    },
                    { error -> _uiState.value = UpdateUiState.Error(error.toUserMessage()) }
                )
        )
    }

    private fun installPendingApk() {
        _uiState.value = when (repository.installPendingApk()) {
            InstallResult.Started -> UpdateUiState.Idle
            InstallResult.NeedsPermission -> UpdateUiState.PermissionRequired
            InstallResult.InvalidApk -> UpdateUiState.Error(context.tvString(R.string.tv_update_invalid_apk))
            InstallResult.Failed -> UpdateUiState.Error(context.tvString(R.string.tv_update_installer_failed))
        }
    }

    fun skipVersion() {
        val update = (_uiState.value as? UpdateUiState.Available)?.update ?: return
        repository.skipVersion(update.latestVersion)
        _uiState.value = UpdateUiState.Idle
    }

    fun dismissDialog() {
        if (_uiState.value !is UpdateUiState.Downloading) {
            _uiState.value = UpdateUiState.Idle
        }
    }

    fun openInstallSettings() {
        repository.openInstallPermissionSettings()
    }

    fun onAppResumed() {
        if (_uiState.value is UpdateUiState.PermissionRequired && repository.canInstallPackages()) {
            installPendingApk()
        }
    }

    private fun Throwable.toUserMessage(): String = when (this) {
        is UpdateException -> message ?: context.tvString(R.string.tv_update_failed)
        is UnknownHostException, is ConnectException, is SocketTimeoutException ->
            context.tvString(R.string.tv_update_no_connection)
        is IOException -> context.tvString(R.string.tv_update_no_connection)
        else -> message?.takeIf { it.isNotBlank() } ?: context.tvString(R.string.tv_update_failed)
    }

    override fun onCleared() {
        disposables.clear()
        super.onCleared()
    }
}
