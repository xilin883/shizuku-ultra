package moe.shizuku.manager.management

import android.content.Context
import android.content.pm.PackageInfo
import androidx.activity.ComponentActivity
import androidx.annotation.MainThread
import androidx.fragment.app.Fragment
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import moe.shizuku.manager.authorization.AuthorizationManager
import rikka.lifecycle.Resource
import rikka.lifecycle.activityViewModels
import rikka.lifecycle.viewModels
import java.util.concurrent.ConcurrentHashMap

@MainThread
fun ComponentActivity.appsViewModel() = viewModels { AppsViewModel(this) }

@MainThread
fun Fragment.appsViewModel() = activityViewModels { AppsViewModel(requireContext()) }

class AppsViewModel(context: Context) : ViewModel() {

    private val pm = context.packageManager

    private val _packages = MutableLiveData<Resource<List<PackageInfo>>>()
    val packages = _packages as LiveData<Resource<List<PackageInfo>>>

    private val _grantedCount = MutableLiveData<Resource<Int>>()
    val grantedCount = _grantedCount as LiveData<Resource<Int>>

    private val _isRefreshing = MutableLiveData(false)
    val isRefreshing = _isRefreshing as LiveData<Boolean>

    val labelCache = ConcurrentHashMap<String, String>()
    @Volatile
    private var lastSignature: List<String>? = null

    fun refreshIfNeeded() {
        if (_packages.value?.data == null) {
            load(onlyCount = false, force = true)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val raw = AuthorizationManager.getPackages()
                val sig = raw.map { "${it.packageName}:${it.lastUpdateTime}" }
                if (sig == lastSignature) {
                    return@launch
                }
                loadInternal(raw, sig, onlyCount = false)
            } catch (_: CancellationException) {
            } catch (_: Throwable) {
            }
        }
    }

    fun load(onlyCount: Boolean = false, force: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!onlyCount && force) {
                _isRefreshing.postValue(true)
            }
            try {
                val raw = AuthorizationManager.getPackages()
                val sig = raw.map { "${it.packageName}:${it.lastUpdateTime}" }
                loadInternal(raw, sig, onlyCount)
            } catch (_: CancellationException) {
            } catch (e: Throwable) {
                _packages.postValue(Resource.error(e, null))
                _grantedCount.postValue(Resource.error(e, 0))
            } finally {
                if (!onlyCount && force) {
                    _isRefreshing.postValue(false)
                }
            }
        }
    }

    private fun loadInternal(raw: List<PackageInfo>, sig: List<String>, onlyCount: Boolean) {
        val list: MutableList<PackageInfo> = ArrayList(raw.size)
        var count = 0
        for (pi in raw) {
            list.add(pi)
            val ai = pi.applicationInfo
            if (ai != null) {
                if (!onlyCount && !labelCache.containsKey(pi.packageName)) {
                    labelCache[pi.packageName] = ai.loadLabel(pm).toString()
                }
                if (AuthorizationManager.granted(pi.packageName, ai.uid)) {
                    count++
                }
            }
        }
        if (!onlyCount) {
            lastSignature = sig
            _packages.postValue(Resource.success(list))
        }
        _grantedCount.postValue(Resource.success(count))
    }
}
