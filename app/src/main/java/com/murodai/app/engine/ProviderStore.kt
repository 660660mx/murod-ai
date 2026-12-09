package com.murodai.app.engine

import android.content.Context
import com.murodai.app.core.SecretStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Onlayn AI hisoblari: sozlamalar SharedPreferences'da, kalitlar Android Keystore bilan shifrlangan. */
class ProviderStore(context: Context, private val secrets: SecretStore) {
    private val prefs = context.getSharedPreferences("murod_providers", Context.MODE_PRIVATE)
    private val _accounts = MutableStateFlow(read())
    val accounts: StateFlow<List<ProviderAccount>> = _accounts.asStateFlow()

    fun keys(id: String): List<String> =
        secrets.get("keys_$id")?.let { raw -> JSONArray(raw).let { a -> (0 until a.length()).map { a.getString(it) } } }.orEmpty()

    fun save(account: ProviderAccount, newKeys: List<String>?) {
        val k = newKeys?.map { it.trim() }?.filter { it.isNotEmpty() }?.distinct()
        if (k != null) secrets.put("keys_${account.id}", JSONArray(k).toString())
        val count = k?.size ?: keys(account.id).size
        val list = _accounts.value.filterNot { it.id == account.id } + account.copy(keyCount = count)
        write(list)
    }

    fun addKeys(id: String, extra: List<String>) {
        val acc = _accounts.value.firstOrNull { it.id == id } ?: return
        save(acc, keys(id) + extra)
    }

    fun remove(id: String) {
        secrets.remove("keys_$id")
        write(_accounts.value.filterNot { it.id == id })
    }

    fun setEnabled(id: String, enabled: Boolean) {
        write(_accounts.value.map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    private fun write(list: List<ProviderAccount>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("baseUrl", it.baseUrl)
                .put("model", it.model).put("keyCount", it.keyCount).put("enabled", it.enabled))
        }
        prefs.edit().putString("accounts", arr.toString()).apply()
        _accounts.value = list
    }

    private fun read(): List<ProviderAccount> = runCatching {
        val arr = JSONArray(prefs.getString("accounts", "[]"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            ProviderAccount(o.getString("id"), o.getString("name"), o.getString("baseUrl"), o.getString("model"),
                o.optInt("keyCount"), o.optBoolean("enabled", true))
        }
    }.getOrDefault(emptyList())
}
