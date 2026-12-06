package com.movieapp.tv.data.source

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * Readers for upstream payloads whose types drift: VSMov sends ids as numbers,
 * ratings as strings and some image urls as `{}`; NguonC sends years as strings.
 * Each reader returns null for a missing key or a value of the wrong kind instead
 * of throwing, and the adapters decide the fallback.
 */

fun JsonElement?.obj(): JsonObject? = this as? JsonObject

fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

fun JsonObject.array(key: String): List<JsonElement> = (this[key] as? JsonArray).orEmpty()

/** A string, or a number rendered as one. */
fun JsonObject.str(key: String): String? {
  val value = this[key] as? JsonPrimitive ?: return null
  if (value is JsonNull) return null
  return value.content
}

/** A string only: objects, numbers and booleans read as null. */
fun JsonObject.strictStr(key: String): String? {
  val value = this[key] as? JsonPrimitive ?: return null
  return if (value.isString) value.content else null
}

/** A number, or a string holding one. */
fun JsonObject.num(key: String): Double? = str(key)?.trim()?.toDoubleOrNull()
