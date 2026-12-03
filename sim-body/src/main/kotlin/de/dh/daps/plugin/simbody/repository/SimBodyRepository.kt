package de.dh.daps.plugin.simbody.repository

import de.dh.daps.common.domain.model.data.Block
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.plugin.simbody.model.BodyProfile
import de.dh.daps.plugin.simbody.repository.db.BodyProfileEntity
import de.dh.daps.plugin.simbody.repository.db.SimBodyDao
import de.dh.daps.plugin.simbody.repository.db.SimulationStateEntity
import org.json.JSONArray
import org.json.JSONObject

class SimBodyRepository(private val simBodyDao: SimBodyDao) {
    suspend fun getSimulationState() = simBodyDao.getSimulationState()

    suspend fun updateSimulationState(
        lastSimulationTimestamp: Timestamp,
        exerciseIntensity: Double,
        stressLevel: Double,
        illnessFactor: Double
    ) {
        simBodyDao.updateSimulationState(
            SimulationStateEntity(
                last_simulation_timestamp = lastSimulationTimestamp,
                exercise_intensity = exerciseIntensity,
                stress_level = stressLevel,
                illness_factor = illnessFactor
            )
        )
    }

    suspend fun getActiveBodyProfile(): BodyProfile? {
        val entity = simBodyDao.getActiveBodyProfile() ?: return null
        return BodyProfile(
            crBlocks = parseBlocks(entity.cr_blocks),
            isfBlocks = parseBlocks(entity.isf_blocks),
            liverGlucoseOutputBlocks = parseBlocks(entity.liver_glucose_output_blocks)
        )
    }

    private fun parseBlocks(json: String): List<Block> {
        val array = JSONArray(json)
        val list = mutableListOf<Block>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(Block(
                duration = Minutes(obj.getInt("duration").toShort()),
                amount = obj.getDouble("amount")
            ))
        }
        return list
    }

    private fun blocksToJson(blocks: List<Block>): String {
        val array = JSONArray()
        blocks.forEach {
            val obj = JSONObject()
            obj.put("duration", it.duration.value)
            obj.put("amount", it.amount)
            array.put(obj)
        }
        return array.toString()
    }

    suspend fun saveBodyProfile(name: String, profile: BodyProfile, isActive: Boolean = false) {
        simBodyDao.insertBodyProfile(
            BodyProfileEntity(
                name = name,
                cr_blocks = blocksToJson(profile.crBlocks),
                isf_blocks = blocksToJson(profile.isfBlocks),
                liver_glucose_output_blocks = blocksToJson(profile.liverGlucoseOutputBlocks),
                is_active = isActive
            )
        )
    }
}