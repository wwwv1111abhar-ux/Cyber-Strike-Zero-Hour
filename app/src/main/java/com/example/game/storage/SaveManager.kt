package com.example.game.storage

import android.content.Context
import com.example.game.model.GraphicsQuality
import com.example.game.model.SaveData
import com.example.game.model.WeaponType
import com.example.game.model.WeaponUpgradeLevels
import org.json.JSONArray
import org.json.JSONObject

class SaveManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SaveData {
        val raw = prefs.getString(KEY_SAVE_JSON, null) ?: return SaveData()
        return runCatching {
            val json = JSONObject(raw)
            val unlocked = mutableSetOf<WeaponType>()
            val unlockedArr = json.optJSONArray("unlockedWeapons")
            if (unlockedArr != null) {
                for (i in 0 until unlockedArr.length()) {
                    WeaponType.entries.find { it.name == unlockedArr.optString(i) }?.let(unlocked::add)
                }
            }
            unlocked.add(WeaponType.ASSAULT_RIFLE)
            unlocked.add(WeaponType.SMG)

            val upgrades = mutableMapOf<WeaponType, WeaponUpgradeLevels>()
            val upgradesObj = json.optJSONObject("upgrades")
            if (upgradesObj != null) {
                for (w in WeaponType.entries) {
                    val u = upgradesObj.optJSONObject(w.name) ?: continue
                    upgrades[w] = WeaponUpgradeLevels(
                        damageLevel = u.optInt("dmg", 0).coerceIn(0, 4),
                        magLevel = u.optInt("mag", 0).coerceIn(0, 4),
                        reloadLevel = u.optInt("rel", 0).coerceIn(0, 4),
                    )
                }
            }

            val completed = mutableSetOf<Int>()
            val compArr = json.optJSONArray("completedMissions")
            if (compArr != null) {
                for (i in 0 until compArr.length()) {
                    completed.add(compArr.optInt(i))
                }
            }

            val quality = GraphicsQuality.entries.find {
                it.name == json.optString("graphicsQuality", GraphicsQuality.AUTO.name)
            } ?: GraphicsQuality.AUTO

            SaveData(
                xp = json.optInt("xp", 0).coerceAtLeast(0),
                credits = json.optInt("credits", 300).coerceAtLeast(0),
                highScore = json.optInt("highScore", 0).coerceAtLeast(0),
                bestWave = json.optInt("bestWave", 0).coerceAtLeast(0),
                totalKills = json.optInt("totalKills", 0).coerceAtLeast(0),
                unlockedWeapons = unlocked,
                upgrades = upgrades,
                completedMissions = completed,
                sfxVolume = json.optDouble("sfxVolume", 0.85).toFloat().coerceIn(0f, 1f),
                musicVolume = json.optDouble("musicVolume", 0.45).toFloat().coerceIn(0f, 1f),
                muted = json.optBoolean("muted", false),
                lookSensitivity = json.optDouble("lookSensitivity", 1.8).toFloat().coerceIn(0.5f, 4.0f),
                invertY = json.optBoolean("invertY", false),
                autoFire = json.optBoolean("autoFire", false),
                graphicsQuality = quality,
            )
        }.getOrDefault(SaveData())
    }

    fun save(data: SaveData) {
        val json = JSONObject().apply {
            put("xp", data.xp)
            put("credits", data.credits)
            put("highScore", data.highScore)
            put("bestWave", data.bestWave)
            put("totalKills", data.totalKills)
            put("unlockedWeapons", JSONArray().apply {
                data.unlockedWeapons.forEach { put(it.name) }
            })
            put("upgrades", JSONObject().apply {
                data.upgrades.forEach { (w, u) ->
                    put(w.name, JSONObject().apply {
                        put("dmg", u.damageLevel)
                        put("mag", u.magLevel)
                        put("rel", u.reloadLevel)
                    })
                }
            })
            put("completedMissions", JSONArray().apply {
                data.completedMissions.forEach { put(it) }
            })
            put("sfxVolume", data.sfxVolume.toDouble())
            put("musicVolume", data.musicVolume.toDouble())
            put("muted", data.muted)
            put("lookSensitivity", data.lookSensitivity.toDouble())
            put("invertY", data.invertY)
            put("autoFire", data.autoFire)
            put("targetFps", data.targetFps)
            put("graphicsQuality", data.graphicsQuality.name)
        }
        prefs.edit().putString(KEY_SAVE_JSON, json.toString()).apply()
    }

    fun reset(): SaveData {
        val fresh = SaveData()
        save(fresh)
        return fresh
    }

    companion object {
        private const val PREFS_NAME = "cyber_strike_save_v1"
        private const val KEY_SAVE_JSON = "profile_json"
    }
}
