package com.example.game.engine

import android.content.Context
import android.opengl.GLES20
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight binary .glb (glTF 2.0) parser & OpenGL ES 2.0 static mesh loader.
 * Parses JSON header chunk (chunk 0) and binary buffer chunk (chunk 1),
 * extracting vertex positions, normals, and UVs with automatic procedural fallback.
 */
class GlbModelLoader(context: Context, assetName: String) {
    var loaded = false
    var vertexBuffer: FloatBuffer? = null
    var normalBuffer: FloatBuffer? = null
    var uvBuffer: FloatBuffer? = null
    var indexBuffer: ShortBuffer? = null
    var indexCount = 0
    var vertexCount = 0

    init {
        runCatching {
            val inputStream = context.assets.open(assetName)
            val bytes = inputStream.readBytes()
            inputStream.close()

            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            // Header: magic (4), version (4), length (4)
            val magic = bb.int
            if (magic != 0x46546C67) { // "glTF"
                Log.e("GlbLoader", "Invalid GLB magic header")
                return@runCatching
            }
            val version = bb.int
            val length = bb.int

            // Chunk 0: JSON
            val chunk0Len = bb.int
            val chunk0Type = bb.int
            val jsonBytes = ByteArray(chunk0Len)
            bb.get(jsonBytes)
            val jsonStr = String(jsonBytes, Charsets.UTF_8)
            val root = JSONObject(jsonStr)

            // Chunk 1: BIN
            val chunk1Len = bb.int
            val chunk1Type = bb.int
            val binBytes = ByteArray(chunk1Len)
            bb.get(binBytes)

            // Parse accessors & bufferViews
            val accessors = root.getJSONArray("accessors")
            val bufferViews = root.getJSONArray("bufferViews")
            val meshes = root.getJSONArray("meshes")
            val primitives = meshes.getJSONObject(0).getJSONArray("primitives")
            val prim = primitives.getJSONObject(0)

            val attributes = prim.getJSONObject("attributes")
            val posAccIdx = attributes.getInt("POSITION")
            val normAccIdx = attributes.optInt("NORMAL", -1)
            val uvAccIdx = attributes.optInt("TEXCOORD_0", -1)
            val indicesAccIdx = prim.optInt("indices", -1)

            vertexBuffer = parseAccessorFloat(posAccIdx, accessors, bufferViews, binBytes, 3)
            vertexCount = vertexBuffer?.capacity()?.div(3) ?: 0
            if (normAccIdx >= 0) {
                normalBuffer = parseAccessorFloat(normAccIdx, accessors, bufferViews, binBytes, 3)
            } else {
                // Generate default normals upward if missing
                normalBuffer = ByteBuffer.allocateDirect(vertexCount * 3 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                    for (i in 0 until vertexCount) { put(0f); put(1f); put(0f) }
                    position(0)
                }
            }

            if (uvAccIdx >= 0) {
                uvBuffer = parseAccessorFloat(uvAccIdx, accessors, bufferViews, binBytes, 2)
            } else {
                uvBuffer = ByteBuffer.allocateDirect(vertexCount * 2 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                    for (i in 0 until vertexCount) { put(0f); put(0f) }
                    position(0)
                }
            }

            if (indicesAccIdx >= 0) {
                val idxBuf = parseAccessorShort(indicesAccIdx, accessors, bufferViews, binBytes)
                indexBuffer = idxBuf
                indexCount = idxBuf?.capacity() ?: 0
            }

            loaded = vertexCount > 0
            Log.i("GlbLoader", "Successfully loaded GLB model: $assetName (verts=$vertexCount, indices=$indexCount)")
        }.onFailure { err ->
            Log.e("GlbLoader", "Failed to load GLB '$assetName', using procedural fallback", err)
            loaded = false
        }
    }

    private fun parseAccessorFloat(accIdx: Int, accessors: JSONArray, bufferViews: JSONArray, binBytes: ByteArray, comps: Int): FloatBuffer {
        val acc = accessors.getJSONObject(accIdx)
        val bvIdx = acc.getInt("bufferView")
        val byteOffset = acc.optInt("byteOffset", 0)
        val count = acc.getInt("count")

        val bv = bufferViews.getJSONObject(bvIdx)
        val bvOffset = bv.optInt("byteOffset", 0)
        val totalOffset = bvOffset + byteOffset

        val targetBytes = count * comps * 4
        val out = ByteBuffer.allocateDirect(targetBytes).order(ByteOrder.nativeOrder()).asFloatBuffer()
        out.put(ByteBuffer.wrap(binBytes, totalOffset, targetBytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer())
        out.position(0)
        return out
    }

    private fun parseAccessorShort(accIdx: Int, accessors: JSONArray, bufferViews: JSONArray, binBytes: ByteArray): ShortBuffer {
        val acc = accessors.getJSONObject(accIdx)
        val bvIdx = acc.getInt("bufferView")
        val byteOffset = acc.optInt("byteOffset", 0)
        val count = acc.getInt("count")
        val componentType = acc.getInt("componentType") // 5123 = UNSIGNED_SHORT, 5121 = UNSIGNED_BYTE

        val bv = bufferViews.getJSONObject(bvIdx)
        val bvOffset = bv.optInt("byteOffset", 0)
        val totalOffset = bvOffset + byteOffset

        if (componentType == 5123) {
            val targetBytes = count * 2
            val out = ByteBuffer.allocateDirect(targetBytes).order(ByteOrder.nativeOrder()).asShortBuffer()
            out.put(ByteBuffer.wrap(binBytes, totalOffset, targetBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer())
            out.position(0)
            return out
        } else {
            // Unsigned byte conversion to short
            val targetBytes = count
            val src = ByteBuffer.wrap(binBytes, totalOffset, targetBytes)
            val out = ByteBuffer.allocateDirect(count * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
            for (i in 0 until count) {
                out.put((src.get().toInt() and 0xFF).toShort())
            }
            out.position(0)
            return out
        }
    }
}
