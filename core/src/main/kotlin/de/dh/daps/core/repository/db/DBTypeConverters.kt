package de.dh.daps.core.repository.db

import androidx.room.TypeConverter
import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.reminder.ReminderStatus
import de.dh.daps.common.domain.model.reminder.ReminderType
import de.dh.daps.common.domain.model.retention.RetentionOption
import de.dh.daps.common.domain.model.engine.ApsMode
import de.dh.daps.common.domain.model.therapy.InsulinStatus
import de.dh.daps.core.aps.CoreReasoning
import de.dh.daps.core.repository.db.entities.DBBgBlock
import de.dh.daps.core.repository.db.entities.DBBlock
import de.dh.daps.core.repository.db.entities.DBInsulinSetting
import org.json.JSONArray
import org.json.JSONObject

class DbTypeConverters {
    @TypeConverter
    fun fromApsMode(mode: ApsMode): String = mode.name

    @TypeConverter
    fun toApsMode(value: String): ApsMode {
        try {
            return ApsMode.valueOf(value)
        } catch (_: Exception) {
            return ApsMode.Manual
        }
    }

    @TypeConverter
    fun fromInsulinStatus(status: InsulinStatus): String = status.name

    @TypeConverter
    fun toInsulinStatus(value: String): InsulinStatus {
        return try {
            InsulinStatus.valueOf(value)
        } catch (_: Exception) {
            InsulinStatus.Confirmed
        }
    }

    @TypeConverter
    fun fromMinutes(minutes: Minutes?): Short? = minutes?.value

    @TypeConverter
    fun toMinutes(value: Short?): Minutes? = value?.let { Minutes(it) }

    @TypeConverter
    fun fromTimestamp(timestamp: Timestamp?): Long? = timestamp?.ms

    @TypeConverter
    fun toTimestamp(value: Long?): Timestamp? = value?.let { Timestamp(it) }

    @TypeConverter
    fun fromBgValue(value: BgValue?): Int? = value?.scaled?.toInt()

    @TypeConverter
    fun toBgValue(value: Int?): BgValue? = value?.let { BgValue.fromMgDlScaled(it) }

    @TypeConverter
    fun fromBgDelta(value: BgDelta?): Int? = value?.scaled?.toInt()

    @TypeConverter
    fun toBgDelta(value: Int?): BgDelta? = value?.let { BgDelta.fromMgDlScaled(it) }

    @TypeConverter
    fun fromCoreReasoning(reasoning: CoreReasoning): String = reasoning.name

    @TypeConverter
    fun toCoreReasoning(value: String): CoreReasoning {
        return try {
            CoreReasoning.valueOf(value)
        } catch (_: Exception) {
            CoreReasoning.INTERNAL_ERROR
        }
    }

    @TypeConverter
    fun fromReminderType(type: ReminderType): String = type.name

    @TypeConverter
    fun toReminderType(value: String): ReminderType {
        return try {
            ReminderType.valueOf(value)
        } catch (_: Exception) {
            ReminderType.CUSTOM
        }
    }

    @TypeConverter
    fun fromReminderStatus(status: ReminderStatus): String = status.name

    @TypeConverter
    fun toReminderStatus(value: String): ReminderStatus {
        return try {
            ReminderStatus.valueOf(value)
        } catch (_: Exception) {
            ReminderStatus.ACTIVE
        }
    }

    @TypeConverter
    fun fromRetentionOption(option: RetentionOption): String = option.name

    @TypeConverter
    fun toRetentionOption(value: String): RetentionOption {
        return try {
            RetentionOption.valueOf(value)
        } catch (_: Exception) {
            RetentionOption.DAYS_30
        }
    }

    @TypeConverter
    fun fromListOfBlocks(blocks: List<DBBlock>?): String? {
        if (blocks == null) return null
        val jsonArray = JSONArray()
        blocks.forEach {
            val jsonObject = JSONObject()
            jsonObject.put("duration", it.duration)
            jsonObject.put("amount", it.amount)
            jsonArray.put(jsonObject)
        }
        return jsonArray.toString()
    }

    @TypeConverter
    fun toListOfBlocks(jsonString: String?): List<DBBlock>? {
        if (jsonString == null) return null
        val jsonArray = JSONArray(jsonString)
        val list = mutableListOf<DBBlock>()
        for (i in 0 until jsonArray.length()) {
            val jsonObject = jsonArray.getJSONObject(i)
            list.add(DBBlock(jsonObject.getInt("duration").toShort(), jsonObject.getDouble("amount")))
        }
        return list
    }

    @TypeConverter
    fun fromListOfBgBlocks(blocks: List<DBBgBlock>?): String? {
        if (blocks == null) return null
        val jsonArray = JSONArray()
        blocks.forEach {
            val jsonObject = JSONObject()
            jsonObject.put("duration", it.duration)
            jsonObject.put("target", it.target)
            jsonObject.put("lowThreshold", it.lowThreshold)
            jsonArray.put(jsonObject)
        }
        return jsonArray.toString()
    }

    @TypeConverter
    fun toListOfBgBlocks(jsonString: String?): List<DBBgBlock>? {
        if (jsonString == null) return null
        val jsonArray = JSONArray(jsonString)
        val list = mutableListOf<DBBgBlock>()
        for (i in 0 until jsonArray.length()) {
            val jsonObject = jsonArray.getJSONObject(i)
            list.add(
                DBBgBlock(
                    jsonObject.getInt("duration").toShort(),
                    jsonObject.getInt("target").toShort(),
                    jsonObject.getInt("lowThreshold").toShort()
                )
            )
        }
        return list
    }

    @TypeConverter
    fun fromListOfInsulinSettings(settings: List<DBInsulinSetting>?): String? {
        if (settings == null) return null
        val jsonArray = JSONArray()
        settings.forEach {
            val jsonObject = JSONObject()
            jsonObject.put("insulinTypeId", it.insulinTypeId)
            jsonObject.put("dia", it.dia)
            jsonObject.put("peak", it.peak)
            jsonArray.put(jsonObject)
        }
        return jsonArray.toString()
    }

    @TypeConverter
    fun toListOfInsulinSettings(jsonString: String?): List<DBInsulinSetting>? {
        if (jsonString.isNullOrBlank()) return emptyList()
        val jsonArray = JSONArray(jsonString)
        val list = mutableListOf<DBInsulinSetting>()
        for (i in 0 until jsonArray.length()) {
            val jsonObject = jsonArray.getJSONObject(i)
            list.add(
                DBInsulinSetting(
                    insulinTypeId = jsonObject.getString("insulinTypeId"),
                    dia = jsonObject.getInt("dia").toShort(),
                    peak = jsonObject.getInt("peak").toShort()
                )
            )
        }
        return list
    }

    @TypeConverter
    fun fromStringList(list: List<String>?): String? {
        if (list == null) return null
        val jsonArray = JSONArray()
        list.forEach { jsonArray.put(it) }
        return jsonArray.toString()
    }

    @TypeConverter
    fun toStringList(jsonString: String?): List<String>? {
        if (jsonString.isNullOrBlank()) return emptyList()
        val jsonArray = JSONArray(jsonString)
        val list = mutableListOf<String>()
        for (i in 0 until jsonArray.length()) {
            list.add(jsonArray.getString(i))
        }
        return list
    }
}