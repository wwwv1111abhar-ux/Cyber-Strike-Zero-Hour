
package com.example.game.engine

import android.content.Context
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class GlbDocument(
    val json: JSONObject,
    val binaryData: ByteArray
)

data class GlbMeshInfo(
    val meshCount: Int,
    val primitiveCount: Int,
    val vertexCount: Int,
    val triangleCount: Int
)

object GlbModelLoader {

    private const val GLB_MAGIC = 0x46546C67
    private const val JSON_CHUNK = 0x4E4F534A
    private const val BIN_CHUNK = 0x004E4942

    fun loadFromAssets(
        context: Context,
        assetPath: String
    ): GlbDocument {
        val bytes = context.assets.open(assetPath).use {
            it.readBytes()
        }
        return parse(bytes)
    }

    fun parse(bytes: ByteArray): GlbDocument {
        require(bytes.size >= 20) {
            "GLB file is too small"
        }

        val buffer = ByteBuffer.wrap(bytes)
            .order(ByteOrder.LITTLE_ENDIAN)

        require(buffer.int == GLB_MAGIC) {
            "Invalid GLB magic header"
        }

        require(buffer.int == 2) {
            "Only GLB version 2 is supported"
        }

        val declaredLength = buffer.int

        require(declaredLength == bytes.size) {
            "GLB file length mismatch"
        }

        var json = JSONObject()
        var jsonFound = false
        var binaryData = ByteArray(0)

        while (buffer.remaining().compareTo(8) >= 0) {
            val chunkLength = buffer.int
            val chunkType = buffer.int

            require(chunkLength >= 0) {
                "Invalid GLB chunk length"
            }

            require(chunkLength.compareTo(buffer.remaining()) <= 0) {
                "GLB chunk exceeds file size"
            }

            val chunk = ByteArray(chunkLength)
            buffer.get(chunk)

            when (chunkType) {
                JSON_CHUNK -> {
                    val text = chunk.toString(Charsets.UTF_8)
                        .trimEnd('\u0000', ' ', '\n', '\r', '\t')

                    json = JSONObject(text)
                    jsonFound = true
                }

                BIN_CHUNK -> {
                    binaryData = chunk
                }
            }
        }

        require(jsonFound) {
            "GLB JSON chunk is missing"
        }

        val asset = json.optJSONObject("asset")

        require(asset != null) {
            "GLB asset information is missing"
        }

        require(asset.optString("version") == "2.0") {
            "Invalid glTF asset version"
        }

        val buffers = json.optJSONArray("buffers")

        if (buffers != null && buffers.length() > 0) {
            val expectedSize = buffers
                .getJSONObject(0)
                .optInt("byteLength", 0)

            require(expectedSize.compareTo(binaryData.size) <= 0) {
                "GLB binary data is incomplete"
            }
        }

        return GlbDocument(
            json = json,
            binaryData = binaryData
        )
    }

    fun inspect(document: GlbDocument): GlbMeshInfo {
        val meshes = document.json.optJSONArray("meshes")

        if (meshes == null || meshes.length() == 0) {
            return GlbMeshInfo(0, 0, 0, 0)
        }

        val accessors = document.json.optJSONArray("accessors")

        var primitiveCount = 0
        var vertexCount = 0
        var triangleCount = 0

        for (meshIndex in 0 until meshes.length()) {
            val mesh = meshes.getJSONObject(meshIndex)
            val primitives = mesh.optJSONArray("primitives")
                ?: continue

            for (primitiveIndex in 0 until primitives.length()) {
                val primitive = primitives.getJSONObject(primitiveIndex)
                val attributes = primitive.optJSONObject("attributes")
                    ?: continue

                primitiveCount++

                val positionIndex = attributes.optInt("POSITION", -1)

                if (positionIndex >= 0) {
                    if (accessors != null) {
                        if (positionIndex.compareTo(accessors.length()) < 0) {
                            vertexCount += accessors
                                .getJSONObject(positionIndex)
                                .optInt("count", 0)
                        }
                    }
                }

                val indexIndex = primitive.optInt("indices", -1)

                var elementCount = 0

                if (accessors != null) {
                    if (indexIndex >= 0) {
                        if (indexIndex.compareTo(accessors.length()) < 0) {
                            elementCount = accessors
                                .getJSONObject(indexIndex)
                                .optInt("count", 0)
                        }
                    } else if (positionIndex >= 0) {
                        if (positionIndex.compareTo(accessors.length()) < 0) {
                            elementCount = accessors
                                .getJSONObject(positionIndex)
                                .optInt("count", 0)
                        }
                    }
                }

                val mode = primitive.optInt("mode", 4)

                if (mode == 4) {
                    triangleCount += elementCount / 3
                }
            }
        }

        return GlbMeshInfo(
            meshCount = meshes.length(),
            primitiveCount = primitiveCount,
            vertexCount = vertexCount,
            triangleCount = triangleCount
        )
    }
}
