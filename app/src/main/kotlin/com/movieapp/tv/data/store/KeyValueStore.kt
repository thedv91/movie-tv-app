package com.movieapp.tv.data.store

import com.tencent.mmkv.MMKV
import java.util.concurrent.ConcurrentHashMap

/** The string slice of MMKV the app uses, so storage logic can run in JVM tests. */
interface KeyValueStore {
  fun getString(key: String): String?
  fun putString(key: String, value: String)
}

class MmkvStore(private val mmkv: MMKV) : KeyValueStore {
  override fun getString(key: String): String? = mmkv.decodeString(key)
  override fun putString(key: String, value: String) {
    mmkv.encode(key, value)
  }
}

class InMemoryStore : KeyValueStore {
  private val values = ConcurrentHashMap<String, String>()
  override fun getString(key: String): String? = values[key]
  override fun putString(key: String, value: String) {
    values[key] = value
  }
}
