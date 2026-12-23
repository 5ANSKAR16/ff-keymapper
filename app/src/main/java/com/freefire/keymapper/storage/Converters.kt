package com.freefire.keymapper.storage

import androidx.room.TypeConverter
import com.freefire.keymapper.model.ControlType
import com.freefire.keymapper.model.InputSource
import com.freefire.keymapper.model.TouchAction
import com.freefire.keymapper.model.JoystickConfig
import com.freefire.keymapper.model.MouseLookConfig
import com.freefire.keymapper.model.MultiKeyConfig
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class Converters {
    private val gson = Gson()

    // ControlType converter
    @TypeConverter
    fun controlTypeToString(type: ControlType?): String? = type?.name

    @TypeConverter
    fun stringToControlType(name: String?): ControlType? = name?.let { ControlType.valueOf(it) }

    // InputSource converter
    @TypeConverter
    fun inputSourceToJson(source: InputSource?): String? = source?.let { gson.toJson(it) }

    @TypeConverter
    fun jsonToInputSource(json: String?): InputSource? = json?.let {
        gson.fromJson(it, object : TypeToken<InputSource>() {}.type)
    }

    // TouchAction converter
    @TypeConverter
    fun touchActionToJson(action: TouchAction?): String? = action?.let { gson.toJson(it) }

    @TypeConverter
    fun jsonToTouchAction(json: String?): TouchAction? = json?.let {
        gson.fromJson(it, object : TypeToken<TouchAction>() {}.type)
    }

    // JoystickConfig converter
    @TypeConverter
    fun joystickConfigToJson(config: JoystickConfig?): String? = config?.let { gson.toJson(it) }

    @TypeConverter
    fun jsonToJoystickConfig(json: String?): JoystickConfig? = json?.let {
        gson.fromJson(it, JoystickConfig::class.java)
    }

    // MouseLookConfig converter
    @TypeConverter
    fun mouseLookConfigToJson(config: MouseLookConfig?): String? = config?.let { gson.toJson(it) }

    @TypeConverter
    fun jsonToMouseLookConfig(json: String?): MouseLookConfig? = json?.let {
        gson.fromJson(it, MouseLookConfig::class.java)
    }

    // MultiKeyConfig converter
    @TypeConverter
    fun multiKeyConfigToJson(config: MultiKeyConfig?): String? = config?.let { gson.toJson(it) }

    @TypeConverter
    fun jsonToMultiKeyConfig(json: String?): MultiKeyConfig? = json?.let {
        gson.fromJson(it, MultiKeyConfig::class.java)
    }

    // List<String> converter
    @TypeConverter
    fun stringListToJson(list: List<String>?): String? = list?.let { gson.toJson(it) }

    @TypeConverter
    fun jsonToStringList(json: String?): List<String>? = json?.let {
        gson.fromJson(it, object : TypeToken<List<String>>() {}.type)
    }

    // List<InputSource.KeyboardKey> converter
    @TypeConverter
    fun keyboardKeyListToJson(list: List<InputSource.KeyboardKey>?): String? = list?.let { gson.toJson(it) }

    @TypeConverter
    fun jsonToKeyboardKeyList(json: String?): List<InputSource.KeyboardKey>? = json?.let {
        gson.fromJson(it, object : TypeToken<List<InputSource.KeyboardKey>>() {}.type)
    }

    // List<TouchAction> converter
    @TypeConverter
    fun touchActionListToJson(list: List<TouchAction>?): String? = list?.let { gson.toJson(it) }

    @TypeConverter
    fun jsonToTouchActionList(json: String?): List<TouchAction>? = json?.let {
        gson.fromJson(it, object : TypeToken<List<TouchAction>>() {}.type)
    }

    // MouseLookConfig.RegionBounds converter
    @TypeConverter
    fun regionBoundsToJson(bounds: MouseLookConfig.RegionBounds?): String? = bounds?.let { gson.toJson(it) }

    @TypeConverter
    fun jsonToRegionBounds(json: String?): MouseLookConfig.RegionBounds? = json?.let {
        gson.fromJson(it, MouseLookConfig.RegionBounds::class.java)
    }
}